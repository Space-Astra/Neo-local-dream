package io.github.xororz.localdream.ui.screens.draw

import android.graphics.Bitmap
import androidx.compose.runtime.Composable

@Composable
internal fun DrawRemainingTopBar(
    originalBitmap: Bitmap,
    viewport: DrawViewportStateHolder,
    history: DrawHistoryStateHolder<StrokePath>,
    remaining: DrawRemainingStateHolder,
    exportExecutor: DrawRemainingExportExecutor,
    onNavigateBack: () -> Unit,
    onDrawingSaved: suspend (Bitmap, Bitmap) -> Unit,
    onSaveError: (Exception) -> Unit,
) {
    DrawTopBar(
        isSaving = remaining.isSaving,
        onNavigateBack = onNavigateBack,
        onDone = {
            when (
                remaining.resolveDoneAction(
                    strokeCount = history.strokeCount,
                    hasViewport = viewport.hasViewport,
                    viewportWidth = viewport.width,
                    viewportHeight = viewport.height,
                )
            ) {
                DrawRemainingDoneAction.NAVIGATE_BACK -> onNavigateBack()

                DrawRemainingDoneAction.SAVE -> {
                    val saveViewportWidth = viewport.width
                    val saveViewportHeight = viewport.height
                    // Keep the saved strokes stable while rendering off the UI thread.
                    val savedPaths = snapshotStrokes(history.snapshot())
                    if (remaining.beginSave()) {
                        exportExecutor.launch(
                            render = {
                                renderDrawingForExport(
                                    originalBitmap = originalBitmap,
                                    paths = savedPaths,
                                    viewportWidth = saveViewportWidth,
                                    viewportHeight = saveViewportHeight,
                                )
                            },
                            onSuccess = { (result, drawing) -> onDrawingSaved(result, drawing) },
                            onFailure = onSaveError,
                            onFinished = remaining::finishSave,
                        )
                    }
                }

                DrawRemainingDoneAction.IGNORE -> Unit
            }
        },
    )
}
