package io.github.xororz.localdream.ui.screens.upscale

import org.junit.Assert.assertEquals
import org.junit.Test

class CurtainCompareTest {
    @Test
    fun applyCurtainDrag_movesByFractionOfContainerWidth() {
        assertEquals(0.6f, applyCurtainDrag(0.5f, 100f, 1000f), 1e-4f)
        assertEquals(0.4f, applyCurtainDrag(0.5f, -100f, 1000f), 1e-4f)
    }

    @Test
    fun applyCurtainDrag_clampsToVisibleBand() {
        assertEquals(MAX_CURTAIN_SPLIT, applyCurtainDrag(0.95f, 500f, 1000f), 1e-4f)
        assertEquals(MIN_CURTAIN_SPLIT, applyCurtainDrag(0.05f, -500f, 1000f), 1e-4f)
    }

    @Test
    fun applyCurtainDrag_ignoresUnmeasuredContainer() {
        assertEquals(0.5f, applyCurtainDrag(0.5f, 100f, 0f), 1e-4f)
        assertEquals(0.5f, applyCurtainDrag(0.5f, 100f, -1f), 1e-4f)
    }
}
