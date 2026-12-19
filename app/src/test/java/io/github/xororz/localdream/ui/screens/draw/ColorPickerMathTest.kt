package io.github.xororz.localdream.ui.screens.draw

import org.junit.Assert.assertEquals
import org.junit.Test

class ColorPickerMathTest {
    @Test
    fun colorFieldSelection_mapsCornersCenterAndQuarterPoints() {
        val topLeft = colorFieldSelection(0f, 0f, 200f, 200f)
        assertEquals(0f, topLeft.saturation, 0.0001f)
        assertEquals(1f, topLeft.value, 0.0001f)

        val bottomRight = colorFieldSelection(200f, 200f, 200f, 200f)
        assertEquals(1f, bottomRight.saturation, 0.0001f)
        assertEquals(0f, bottomRight.value, 0.0001f)

        val center = colorFieldSelection(100f, 100f, 200f, 200f)
        assertEquals(0.5f, center.saturation, 0.0001f)
        assertEquals(0.5f, center.value, 0.0001f)

        val quarter = colorFieldSelection(50f, 150f, 200f, 200f)
        assertEquals(0.25f, quarter.saturation, 0.0001f)
        assertEquals(0.25f, quarter.value, 0.0001f)
    }

    @Test
    fun colorFieldSelection_clampsTouchesOutsideTheSquare() {
        val pastLeftTop = colorFieldSelection(-40f, -10f, 200f, 200f)
        assertEquals(0f, pastLeftTop.saturation, 0.0001f)
        assertEquals(1f, pastLeftTop.value, 0.0001f)

        val pastRightBottom = colorFieldSelection(260f, 240f, 200f, 200f)
        assertEquals(1f, pastRightBottom.saturation, 0.0001f)
        assertEquals(0f, pastRightBottom.value, 0.0001f)
    }

    @Test
    fun colorFieldSelection_usesIndependentWidthAndHeight() {
        val selection = colorFieldSelection(x = 25f, y = 20f, width = 100f, height = 80f)
        assertEquals(0.25f, selection.saturation, 0.0001f)
        assertEquals(0.75f, selection.value, 0.0001f)

        val topRight = colorFieldSelection(x = 100f, y = 0f, width = 100f, height = 80f)
        assertEquals(1f, topRight.saturation, 0.0001f)
        assertEquals(1f, topRight.value, 0.0001f)
    }
}
