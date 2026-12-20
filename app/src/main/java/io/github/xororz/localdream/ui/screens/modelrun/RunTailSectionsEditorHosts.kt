package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import kotlinx.coroutines.CoroutineScope

/**
 * Hosts the editors layered above the run screen: the crop editor for a newly
 * picked base image and the inpaint/draw editors for the cropped image. Reads
 * the live edit slice and canvas parameters, then forwards every editor result
 * to the existing cleanup handlers with the screen's save-failure and
 * unknown-error messages. Renders nothing when no editor is active.
 */
@Composable
internal fun RunTailSectionsEditorHosts(
    editFlow: RunCleanupAndroidEditFlow,
    parameterState: GenerationParameterStateHolder,
    usesFixedCanvas: Boolean,
    scope: CoroutineScope,
) {
    val context = LocalContext.current
    val msgSaveFailed = stringResource(R.string.save_failed_detail)
    val msgUnknownError = stringResource(R.string.unknown_error)

    val editState = editFlow.state
    val aspectRatio by parameterState.aspectRatioState
    val currentWidth by parameterState.widthState
    val currentHeight by parameterState.heightState

    RunPromptHostsCropEditor(
        visible = editState.showCropScreen,
        imageUri = editState.imageUriForCrop,
        usesFixedCanvas = usesFixedCanvas,
        aspectRatio = aspectRatio,
        currentWidth = currentWidth,
        currentHeight = currentHeight,
        onCropComplete = { bitmap, rect ->
            handleRunCleanupCropComplete(
                context = context,
                scope = scope,
                editFlow = editFlow,
                bitmap = bitmap,
                rect = rect,
                usesFixedCanvas = usesFixedCanvas,
                aspectRatio = aspectRatio,
                currentWidth = currentWidth,
                currentHeight = currentHeight,
                saveFailedMessage = msgSaveFailed,
                unknownErrorMessage = msgUnknownError,
            )
        },
        onCancel = editFlow::cancelCrop,
    )
    RunPromptHostsMaskDrawingEditors(
        croppedBitmap = editState.croppedBitmap,
        maskBitmap = editState.maskBitmap,
        isInpaintMode = editState.isInpaintMode,
        savedPathHistory = editState.savedPathHistory,
        savedMaskInverted = editState.savedMaskInverted,
        showInpaintScreen = editState.showInpaintScreen,
        showDrawScreen = editState.showDrawScreen,
        onInpaintComplete = { maskBase64, maskBmp, pathHistory, maskInverted ->
            handleRunCleanupInpaintComplete(
                context = context,
                scope = scope,
                editFlow = editFlow,
                maskBase64 = maskBase64,
                maskBmp = maskBmp,
                pathHistory = pathHistory,
                maskInverted = maskInverted,
                currentWidth = currentWidth,
                currentHeight = currentHeight,
                saveFailedMessage = msgSaveFailed,
                unknownErrorMessage = msgUnknownError,
            )
        },
        onInpaintCancel = editFlow::cancelInpaintEditor,
        onDrawingSaved = { sketchedBitmap, drawing ->
            saveRunCleanupDrawing(
                context = context,
                editFlow = editFlow,
                sketchedBitmap = sketchedBitmap,
                drawing = drawing,
                currentWidth = currentWidth,
                currentHeight = currentHeight,
            )
        },
        onDrawCancel = editFlow::cancelDrawEditor,
    )
}
