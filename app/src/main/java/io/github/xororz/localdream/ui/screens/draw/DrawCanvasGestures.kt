package io.github.xororz.localdream.ui.screens.draw

import android.graphics.Bitmap
import android.graphics.BitmapShader
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.core.graphics.get

/**
 * Canvas gesture loop extracted from DrawScreen: zoom mode transforms the
 * viewport, while the other modes paint, sample a color, move the clone
 * selector or drag the relative touchpad. Callers key pointerInput on the tool
 * modes and isSaving so a mode change cancels any in-flight gesture, matching
 * the previous inline behavior.
 */
internal suspend fun PointerInputScope.handleDrawCanvasGestures(
    tools: DrawToolModeStateHolder,
    viewport: DrawViewportStateHolder,
    history: DrawHistoryStateHolder<StrokePath>,
    settings: BrushSettingsStateHolder,
    activeStroke: DrawActiveStrokeStateHolder,
    originalBitmap: Bitmap,
    cloneShader: () -> BitmapShader?,
    onColorPicked: (Int) -> Unit,
    onPickerFinished: () -> Unit,
) {
    if (tools.zoomMode) {
        detectTransformGestures { _, pan, zoom, _ ->
            viewport.onZoomGesture(pan.x, pan.y, zoom)
        }
        return
    }
    awaitEachGesture {
        var isMultiTouch = false
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!tools.pickerMode && tools.cloneMode != CloneMode.SELECTING) {
            val startPoint = if (tools.touchpadMode) {
                Offset(viewport.previewOffsetX, viewport.previewOffsetY)
            } else {
                down.position
            }
            activeStroke.startAt(startPoint.x, startPoint.y)
        }
        do {
            val event = awaitPointerEvent()
            if (event.changes.size > 1) {
                isMultiTouch = true
                activeStroke.clear()
            }
            val pointerChange = event.changes.first()
            val dragAmount = pointerChange.position - pointerChange.previousPosition
            if (tools.touchpadMode || tools.cloneMode == CloneMode.SELECTING) {
                viewport.movePreviewBy(dragAmount.x, dragAmount.y)
            } else {
                viewport.setPreview(pointerChange.position.x, pointerChange.position.y)
            }

            if (tools.pickerMode) {
                if (viewport.width > 0 && viewport.height > 0) {
                    val targetPoint = if (tools.touchpadMode) {
                        Offset(viewport.previewOffsetX, viewport.previewOffsetY)
                    } else {
                        pointerChange.position
                    }
                    val pixel = mapViewportPointToBitmap(
                        pointX = targetPoint.x,
                        pointY = targetPoint.y,
                        viewportWidth = viewport.width,
                        viewportHeight = viewport.height,
                        bitmapWidth = originalBitmap.width,
                        bitmapHeight = originalBitmap.height,
                    )
                    onColorPicked(
                        averageSampledColor(
                            centerX = pixel.x,
                            centerY = pixel.y,
                            bitmapWidth = originalBitmap.width,
                            bitmapHeight = originalBitmap.height,
                            pixelAt = { x, y -> originalBitmap[x, y] },
                        ),
                    )
                }
            } else if (!isMultiTouch && tools.cloneMode != CloneMode.SELECTING) {
                val currentPoint = if (tools.touchpadMode) {
                    Offset(viewport.previewOffsetX, viewport.previewOffsetY)
                } else {
                    pointerChange.position
                }
                activeStroke.lineTo(currentPoint.x, currentPoint.y)
            }
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })

        if (tools.pickerMode) {
            tools.updatePickerMode(false)
            onPickerFinished()
        } else if (!isMultiTouch && tools.cloneMode != CloneMode.SELECTING) {
            val finishedPath = activeStroke.activePath
            if (finishedPath != null) {
                val isEraser = tools.eraserMode
                val snapColor = if (isEraser) Color.Transparent else Color(settings.colorArgb)
                val snapWidth = if (isEraser) settings.eraserSize else settings.brushSize
                val snapAlpha = if (isEraser) settings.eraserAlpha else settings.brushAlpha
                val snapBlur = if (isEraser) settings.eraserBlur else settings.brushBlur
                val snapShader = if (tools.cloneMode == CloneMode.DRAWING && !isEraser) cloneShader() else null
                // One StrokePath per pen-up segment: every stroke
                // is its own undo step, even with identical brush
                // settings.
                history.record(
                    StrokePath(
                        finishedPath,
                        snapColor,
                        snapWidth,
                        snapAlpha,
                        isEraser,
                        snapBlur,
                        snapShader,
                    ),
                )
            }
        }
        activeStroke.clear()
    }
}
