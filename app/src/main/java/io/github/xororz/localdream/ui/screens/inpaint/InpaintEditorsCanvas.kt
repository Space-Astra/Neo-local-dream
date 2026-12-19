package io.github.xororz.localdream.ui.screens.inpaint

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Interactive inpaint canvas: feeds container measurements and brush/pinch
 * gestures into [holder] and renders the transformed preview.
 */
@Composable
fun InpaintEditorsCanvas(
    holder: InpaintEditorStateHolder,
    originalImageBitmap: ImageBitmap,
    committedMaskImage: ImageBitmap,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                holder.onContainerMeasured(
                    containerWidth = coordinates.size.width.toFloat(),
                    containerHeight = coordinates.size.height.toFloat(),
                )
            }
            .pointerInput(holder) {
                val containerWidth = size.width.toFloat()
                val containerHeight = size.height.toFloat()
                val pivotX = containerWidth / 2f
                val pivotY = containerHeight / 2f

                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    var isMultiTouch = false
                    var drawStarted = holder.startStrokeAt(
                        canvasPoint = firstDown.position,
                        pivotX = pivotX,
                        pivotY = pivotY,
                    )
                    var prevPointers: List<Offset> = listOf(firstDown.position)

                    while (true) {
                        val event = awaitPointerEvent()
                        val activeChanges = event.changes.filter { it.pressed }

                        if (activeChanges.isEmpty()) {
                            if (drawStarted && !isMultiTouch) {
                                holder.finishStroke()
                            } else {
                                holder.cancelStroke()
                            }
                            break
                        }

                        if (activeChanges.size >= 2) {
                            val positions = activeChanges.map { it.position }
                            if (!isMultiTouch) {
                                isMultiTouch = true
                                holder.abandonStrokeForMultiTouch()
                                drawStarted = false
                                prevPointers = positions
                            }

                            holder.applyZoomPan(
                                prevPointers = prevPointers,
                                currentPointers = positions,
                                containerWidth = containerWidth,
                                containerHeight = containerHeight,
                            )
                            prevPointers = positions
                            activeChanges.forEach { it.consume() }
                        } else if (!isMultiTouch && drawStarted) {
                            val change = activeChanges.first()
                            holder.extendStrokeTo(
                                canvasPoint = change.position,
                                pivotX = pivotX,
                                pivotY = pivotY,
                            )
                            change.consume()
                            prevPointers = listOf(change.position)
                        }
                    }
                }
            },
    ) {
        InpaintTransformedPreview(
            originalImageBitmap = originalImageBitmap,
            committedMaskImage = committedMaskImage,
            imageWidth = holder.imageWidth,
            imageHeight = holder.imageHeight,
            imageRect = holder.imageRect,
            zoomScale = holder.scale,
            offsetX = holder.offsetX,
            offsetY = holder.offsetY,
            redrawTick = holder.liveStrokeTick,
            isDrawing = holder.isDrawing,
            currentPathPoints = holder.currentPathPoints,
            brushSizeDp = holder.brushSizeDp,
            toolMode = holder.currentToolMode,
            brushColor = holder.brushColor,
        )
    }
}
