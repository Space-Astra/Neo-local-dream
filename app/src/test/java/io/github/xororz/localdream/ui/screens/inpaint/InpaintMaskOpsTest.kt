package io.github.xororz.localdream.ui.screens.inpaint

import org.junit.Assert.assertEquals
import org.junit.Test

class InpaintMaskOpsTest {
    @Test
    fun invertedAlpha_complementsAndClamps() {
        assertEquals(255, invertedAlpha(0))
        assertEquals(0, invertedAlpha(255))
        assertEquals(128, invertedAlpha(127))
        assertEquals(0, invertedAlpha(300))
        assertEquals(255, invertedAlpha(-5))
    }

    @Test
    fun contrastTint_picksBlackOnLightAndWhiteOnDark() {
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        assertEquals(black, contrastTintFor(white))
        assertEquals(black, contrastTintFor(0xFFFFFF00.toInt()))
        assertEquals(black, contrastTintFor(0xFF00FFFF.toInt()))
        assertEquals(white, contrastTintFor(black))
        assertEquals(white, contrastTintFor(0xFFFF0000.toInt()))
        assertEquals(white, contrastTintFor(0xFF0000FF.toInt()))
        assertEquals(white, contrastTintFor(0xFF00FF00.toInt()))
    }
}
