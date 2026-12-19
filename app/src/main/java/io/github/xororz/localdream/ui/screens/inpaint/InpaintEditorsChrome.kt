package io.github.xororz.localdream.ui.screens.inpaint

import androidx.compose.runtime.Composable

/** Shows the clear-mask confirmation and brush color picker for [editor]. */
@Composable
fun InpaintEditorsDialogs(editor: InpaintEditorStateHolder) {
    if (editor.showClearMaskConfirm) {
        InpaintClearMaskDialog(
            onDismiss = editor::dismissClearMask,
            onConfirm = editor::confirmClearMask,
        )
    }

    if (editor.showColorPicker) {
        BrushColorPickerDialog(
            colorOptions = INPAINT_BRUSH_COLOR_OPTIONS,
            selectedColor = editor.brushColor,
            onSelectColor = editor::selectColor,
            onDismiss = editor::dismissColorPicker,
        )
    }
}

/** Wires the brush/tool controls panel to [editor]; loading gates the buttons. */
@Composable
fun InpaintEditorsControls(editor: InpaintEditorStateHolder) {
    InpaintControlsPanel(
        toolMode = editor.currentToolMode,
        brushSizeDp = editor.brushSizeDp,
        brushColor = editor.brushColor,
        undoEnabled = editor.undoEnabled,
        redoEnabled = editor.redoEnabled,
        clearEnabled = editor.clearEnabled,
        invertEnabled = editor.invertEnabled,
        resetViewEnabled = editor.resetViewEnabled,
        onToolModeSelect = editor::selectToolMode,
        onBrushSizeChange = editor::updateBrushSizeDp,
        onColorSwatchClick = editor::requestColorPicker,
        onUndo = { editor.undo() },
        onRedo = { editor.redo() },
        onClearRequest = editor::requestClearMask,
        onToggleInvert = editor::toggleInvert,
        onResetView = editor::resetView,
    )
}

/** Loading scrim and dismissible error card overlays for [editor]. */
@Composable
fun InpaintEditorsOverlays(editor: InpaintEditorStateHolder) {
    InpaintLoadingOverlay(visible = editor.isLoading)

    editor.errorMessage?.let { message ->
        InpaintErrorOverlay(
            message = message,
            onDismiss = editor::dismissError,
        )
    }
}
