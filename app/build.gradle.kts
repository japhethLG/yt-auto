import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val commits = providers.gradleProperty("versionCode").map { it.toInt() }.orNull ?: runCatching {
    providers.exec { commandLine("git", "rev-list", "--count", "HEAD") }.standardOutput.asText.get().trim().toInt()
}.getOrDefault(15).coerceAtLeast(15)

val verName = providers.gradleProperty("versionName").orNull ?: "1.9.$commits"

val keystoreProps = Properties().apply {
    rootProject.file("signing/keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "dev.begati.youtubeauto"
    compileSdk = 35
    defaultConfig {
        applicationId = "dev.begati.youtubeauto"
        minSdk = 29
        targetSdk = 35
        versionCode = commits
        versionName = verName
    }
    signingConfigs {
        create("release") {
            val file = keystoreProps.getProperty("storeFile")?.let { rootProject.file(it) }
            if (file != null && file.exists()) {
                storeFile = file
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            val releaseKey = signingConfigs.getByName("release").storeFile
            signingConfig = if (releaseKey != null && releaseKey.exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    // Lists the values-* languages for Android 13+'s per-app language setting (Settings > Apps > YT Auto > Language);
    // the default language is in res/resources.properties.
    androidResources { generateLocaleConfig = true }
}

// APK named yt-auto-<version>-<buildType>.apk
base.archivesName = "yt-auto-" + android.defaultConfig.versionName

// One line per passed test: the spec checks are proven by these lines.
tasks.withType<Test>().configureEach {
    testLogging { events("passed", "failed", "skipped") }
}

tasks.register("copyApk") {
    val apk = layout.buildDirectory.file("outputs/apk/release/yt-auto-$verName-release.apk")
    val out = rootDir.resolve("YTAuto.apk")
    doLast {
        apk.get().asFile.copyTo(out, overwrite = true)
    }
}

afterEvaluate {
    tasks.named("assembleRelease") {
        finalizedBy("copyApk")
    }
}

dependencies {
    implementation("androidx.car.app:app:1.4.0")
    // Document-start script (ad data stripped before the page reads it).
    implementation("androidx.webkit:webkit:1.12.1")
    testImplementation("junit:junit:4.13.2")
    // android.jar's org.json is a throwing stub on the JVM; the real one runs the feed parser in tests.
    testImplementation("org.json:json:20240303")
}
