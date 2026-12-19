package io.github.xororz.localdream.ui.screens.draw

import org.junit.Assert.assertEquals
import org.junit.Test

class BrushSettingsStateHolderTest {
    @Test
    fun defaults_matchBrushDefaults() {
        val holder = BrushSettingsStateHolder()
        assertEquals(0xFFFF0000.toInt(), holder.colorArgb)
        assertEquals(BrushDefaults.COLOR_ARGB, holder.colorArgb)
        assertEquals(60f, holder.brushSize, 0.0001f)
        assertEquals(1f, holder.brushAlpha, 0.0001f)
        assertEquals(10f, holder.brushBlur, 0.0001f)
        assertEquals(60f, holder.eraserSize, 0.0001f)
        assertEquals(1f, holder.eraserAlpha, 0.0001f)
        assertEquals(0f, holder.eraserBlur, 0.0001f)
    }

    @Test
    fun constructor_seedsBrushAndEraserChannelsFromPersistedValues() {
        val holder = BrushSettingsStateHolder(
            initialColorArgb = 0xFF123456.toInt(),
            initialBrushSize = 42f,
            initialBrushAlpha = 0.5f,
            initialBrushBlur = 3f,
            initialEraserSize = 80f,
            initialEraserAlpha = 0.8f,
            initialEraserBlur = 7f,
        )
        assertEquals(0xFF123456.toInt(), holder.colorArgb)
        assertEquals(42f, holder.activeSize(isEraser = false), 0.0001f)
        assertEquals(0.5f, holder.activeAlpha(isEraser = false), 0.0001f)
        assertEquals(3f, holder.activeBlur(isEraser = false), 0.0001f)
        assertEquals(80f, holder.activeSize(isEraser = true), 0.0001f)
        assertEquals(0.8f, holder.activeAlpha(isEraser = true), 0.0001f)
        assertEquals(7f, holder.activeBlur(isEraser = true), 0.0001f)
    }

    @Test
    fun brushAndEraserChannels_areUpdatedIndependently() {
        val holder = BrushSettingsStateHolder()
        holder.setColor(0xFF00FF00.toInt())
        holder.setSize(120f, isEraser = false)
        holder.setAlpha(0.4f, isEraser = false)
        holder.setBlur(25f, isEraser = false)

        assertEquals(0xFF00FF00.toInt(), holder.colorArgb)
        assertEquals(120f, holder.brushSize, 0.0001f)
        assertEquals(0.4f, holder.brushAlpha, 0.0001f)
        assertEquals(25f, holder.brushBlur, 0.0001f)
        // Eraser values were not touched.
        assertEquals(60f, holder.eraserSize, 0.0001f)
        assertEquals(1f, holder.eraserAlpha, 0.0001f)
        assertEquals(0f, holder.eraserBlur, 0.0001f)

        holder.setSize(30f, isEraser = true)
        holder.setAlpha(0.75f, isEraser = true)
        holder.setBlur(9f, isEraser = true)

        assertEquals(30f, holder.eraserSize, 0.0001f)
        assertEquals(0.75f, holder.eraserAlpha, 0.0001f)
        assertEquals(9f, holder.eraserBlur, 0.0001f)
        // Brush values were not touched by eraser updates.
        assertEquals(120f, holder.brushSize, 0.0001f)
        assertEquals(0.4f, holder.brushAlpha, 0.0001f)
        assertEquals(25f, holder.brushBlur, 0.0001f)
    }

    @Test
    fun activeAccessors_switchChannelsWithEraserMode() {
        val holder = BrushSettingsStateHolder()
        holder.setSize(100f, isEraser = false)
        holder.setSize(45f, isEraser = true)
        holder.setAlpha(0.6f, isEraser = false)
        holder.setAlpha(0.9f, isEraser = true)
        holder.setBlur(15f, isEraser = false)
        holder.setBlur(4f, isEraser = true)

        assertEquals(100f, holder.activeSize(isEraser = false), 0.0001f)
        assertEquals(0.6f, holder.activeAlpha(isEraser = false), 0.0001f)
        assertEquals(15f, holder.activeBlur(isEraser = false), 0.0001f)

        assertEquals(45f, holder.activeSize(isEraser = true), 0.0001f)
        assertEquals(0.9f, holder.activeAlpha(isEraser = true), 0.0001f)
        assertEquals(4f, holder.activeBlur(isEraser = true), 0.0001f)
    }
}
