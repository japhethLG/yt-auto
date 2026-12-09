package dev.begati.youtubeauto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for overlay-controls tap recovery and performance/thermal fixes. */
class OverlayAndPerformanceTest {
    @Test
    fun `tiny capacitive scroll jitter does not commit drag and counts as a jitter tap`() {
        assertFalse(scrollCommitted(3f, 2f))
        assertFalse(scrollCommitted(-12f, 5f))
        assertFalse(scrollCommitted(0f, 23f))
        assertTrue(isScrollJitterTap(3f, 2f))
        assertTrue(isScrollJitterTap(-12f, 5f))
        assertTrue(isScrollJitterTap(0f, 27f))
    }

    @Test
    fun `intentional drag commits and is not treated as a jitter tap`() {
        assertTrue(scrollCommitted(24f, 0f))
        assertTrue(scrollCommitted(-30f, 4f))
        assertTrue(scrollCommitted(18f, 18f)) // hypot ~25.45 >= 24
        assertFalse(isScrollJitterTap(28f, 0f))
        assertFalse(isScrollJitterTap(-40f, 5f))
    }

    @Test
    fun `bar tap requires strips already visible past the grace window`() {
        assertFalse(barTapAllowed(stripsUp = false, stripsShownAtMs = 1_000L, nowMs = 5_000L))
        assertFalse(barTapAllowed(stripsUp = true, stripsShownAtMs = 1_000L, nowMs = 1_000L))
        assertFalse(barTapAllowed(stripsUp = true, stripsShownAtMs = 1_000L, nowMs = 1_349L))
        assertTrue(barTapAllowed(stripsUp = true, stripsShownAtMs = 1_000L, nowMs = 1_350L))
        assertTrue(barTapAllowed(stripsUp = true, stripsShownAtMs = 1_000L, nowMs = 3_000L))
    }

    @Test
    fun `temporary reveal pins strips on Car API 4+ and exposes fullscreen overlay`() {
        val stable = listOf(12, 88, 712, 388)
        val hiddenArea = listOf(12, 12, 788, 388)
        val splitArea = listOf(336, 88, 712, 388)

        // Pinning rules: native pause pin unchanged, temp reveal pins only on watch + Car API >= 4.
        assertTrue(stripsPinnedWithReveal(onWatch = true, playing = true, carApi = 4, tempReveal = true))
        assertTrue(stripsPinnedWithReveal(onWatch = true, playing = true, carApi = 7, tempReveal = true))
        assertFalse(stripsPinnedWithReveal(onWatch = true, playing = true, carApi = 3, tempReveal = true))
        assertFalse(stripsPinnedWithReveal(onWatch = false, playing = true, carApi = 7, tempReveal = true))
        assertFalse(stripsPinnedWithReveal(onWatch = true, playing = true, carApi = 7, tempReveal = false))
        assertTrue(stripsPinnedWithReveal(onWatch = true, playing = false, carApi = 4, tempReveal = false))

        // Effective strip state: reveals fullscreen overlay while keeping split view hidden.
        assertFalse(effectiveStripsShown(800, 400, hiddenArea, stable, tempReveal = false))
        assertTrue(effectiveStripsShown(800, 400, hiddenArea, stable, tempReveal = true))
        assertTrue(effectiveStripsShown(800, 400, stable, stable, tempReveal = false))
        assertFalse(effectiveStripsShown(800, 400, splitArea, splitArea, tempReveal = true))
    }

    @Test
    fun `jsConfig produces valid config snapshot for all 6 flags`() {
        val js = jsConfig(
            fullscreen = true,
            aspect = "cover",
            skipAds = true,
            autoplay = false,
            captions = false,
            background = true,
        )
        assertEquals(
            "window.__ytaCfg={fullscreen:true,aspect:'cover',skipAds:true,autoplay:false,captions:false,background:true};",
            js,
        )
    }

    @Test
    fun `PAGE_JS and PHONE_JS include caching and background pause guards`() {
        assertTrue(PAGE_JS.contains("window.__ytaCfg"))
        assertTrue(PAGE_JS.contains("window.__ytaFit"))
        assertTrue(PAGE_JS.contains("window.__ytaMetaKey"))
        assertTrue(PAGE_JS.contains("window.__ytaTimeKey"))
        assertTrue(PAGE_JS.contains("window.__ytaDetached"))
        assertTrue(PHONE_JS.contains("if(document.hidden)return;"))
    }

    @Test
    fun `offline retry delay backs off exponentially up to 30 s`() {
        assertEquals(10_000L, nextRetryDelayMs(5_000L))
        assertEquals(20_000L, nextRetryDelayMs(10_000L))
        assertEquals(30_000L, nextRetryDelayMs(20_000L))
        assertEquals(30_000L, nextRetryDelayMs(30_000L))
    }
}
