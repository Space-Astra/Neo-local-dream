package io.github.xororz.localdream.ui.screens.draw

import android.graphics.Bitmap
import android.graphics.BitmapShader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
internal fun DrawRemainingBottomBar(
    settings: BrushSettingsStateHolder,
    tools: DrawToolModeStateHolder,
    history: DrawHistoryStateHolder<StrokePath>,
    viewport: DrawViewportStateHolder,
    originalBitmap: Bitmap,
    isSaving: Boolean,
    onColorClick: () -> Unit,
    onClearAllClick: () -> Unit,
    onCloneShaderChanged: (BitmapShader?) -> Unit,
) {
    val isEraserMode = tools.eraserMode
    Box(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Column {
            BrushToolsComponent(
                currentColor = Color(settings.colorArgb),
                onColorClick = onColorClick,
                currentSize = settings.activeSize(isEraserMode),
                onSizeChange = { value ->
                    settings.setSize(value, tools.eraserMode)
                    tools.updateAdjustingBrush(true)
                },
                currentAlpha = settings.activeAlpha(isEraserMode),
                onAlphaChange = { value ->
                    settings.setAlpha(value, tools.eraserMode)
                    tools.updateAdjustingBrush(true)
                },
                currentBlur = settings.activeBlur(isEraserMode),
                onBlurChange = { value ->
                    settings.setBlur(value, tools.eraserMode)
                    tools.updateAdjustingBrush(true)
                },
                isEraserMode = tools.eraserMode,
                onEraserModeChange = { tools.updateEraserMode(it) },
                isPickerMode = tools.pickerMode,
                onPickerModeChange = { tools.updatePickerMode(it) },
                isZoomMode = tools.zoomMode,
                onZoomModeChange = { tools.updateZoomMode(it) },
                isTouchpadMode = tools.touchpadMode,
                onTouchpadModeChange = { tools.updateTouchpadMode(it) },
                onUndo = { history.undo() },
                onRedo = { history.redo() },
                canUndo = history.canUndo && !isSaving,
                canRedo = history.canRedo && !isSaving,
                onClearAll = onClearAllClick,
                onAdjustmentStateChange = { isDragging -> tools.updateAdjustingBrush(isDragging) },
                cloneMode = tools.cloneMode,
                onCloneModeClick = {
                    tools.toggleCloneMode(
                        confirmSelection = {
                            val crop = resolveCloneSelectionCrop(
                                hasViewport = viewport.hasViewport,
                                viewportWidth = viewport.width,
                                viewportHeight = viewport.height,
                                previewOffsetX = viewport.previewOffsetX,
                                previewOffsetY = viewport.previewOffsetY,
                                bitmapWidth = originalBitmap.width,
                                bitmapHeight = originalBitmap.height,
                                brushSize = settings.activeSize(tools.eraserMode),
                            )
                            if (crop != null) {
                                onCloneShaderChanged(createCloneShader(originalBitmap, crop))
                                true
                            } else {
                                false
                            }
                        },
                        onCloneCleared = { onCloneShaderChanged(null) },
                    )
                },
            )
        }
    }
}
