package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.compose.foundation.pager.PagerState
import io.github.xororz.localdream.ui.screens.PathData
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Concrete run-screen types for the generic prompt image-edit state holder.
 * Screens and hosts pass only these aliases; the holder itself stays free of
 * Android bitmap, URI, rectangle and drawing-path types.
 */
internal typealias RunCleanupAndroidEditState =
    RunCleanupImageEditState<Bitmap, Uri, AndroidRect, EditReferenceSelection, PathData>

internal typealias RunCleanupAndroidEditFlow =
    RunCleanupImageEditStateHolder<Bitmap, Uri, AndroidRect, EditReferenceSelection, PathData>

/**
 * Clears the img2img/unified-edit inputs in memory, then removes the persisted
 * native-edit reference scratch file off the main thread.
 */
internal fun runCleanupClearImg2imgState(
    context: Context,
    scope: CoroutineScope,
    editFlow: RunCleanupAndroidEditFlow,
) {
    editFlow.clearImg2imgState()
    val refFile = File(context.filesDir, "dit_references.json")
    scope.launch(Dispatchers.IO) { refFile.delete() }
}

/**
 * Completes the crop flow: accepts the picked source immediately, re-crops the
 * reported rectangle from the full-resolution original when possible, scales
 * to the aspect target, pads to the upload canvas and writes tmp.txt. State
 * transitions live in [RunCleanupAndroidEditFlow]; the bitmap and file work is
 * delegated to [completeRunCleanupCropPayload].
 */
internal fun handleRunCleanupCropComplete(
    context: Context,
    scope: CoroutineScope,
    editFlow: RunCleanupAndroidEditFlow,
    bitmap: Bitmap,
    rect: AndroidRect,
    usesFixedCanvas: Boolean,
    aspectRatio: String,
    currentWidth: Int,
    currentHeight: Int,
    saveFailedMessage: String,
    unknownErrorMessage: String,
) {
    val sourceUri = editFlow.acceptCrop()
    scope.launch(Dispatchers.IO) {
        completeRunCleanupCropPayload(
            context = context,
            editFlow = editFlow,
            sourceUri = sourceUri,
            bitmap = bitmap,
            rect = rect,
            usesFixedCanvas = usesFixedCanvas,
            aspectRatio = aspectRatio,
            currentWidth = currentWidth,
            currentHeight = currentHeight,
            saveFailedMessage = saveFailedMessage,
            unknownErrorMessage = unknownErrorMessage,
        )
    }
}

/**
 * Completes the inpaint-mask dialog: stores the returned mask and path history
 * for editing, then re-pads and writes mask.txt when the mask does not match
 * the upload canvas. The mask bitmap itself is kept for later save stitching.
 */
internal fun handleRunCleanupInpaintComplete(
    context: Context,
    scope: CoroutineScope,
    editFlow: RunCleanupAndroidEditFlow,
    maskBase64: String,
    maskBmp: Bitmap,
    pathHistory: List<PathData>,
    maskInverted: Boolean,
    currentWidth: Int,
    currentHeight: Int,
    saveFailedMessage: String,
    unknownErrorMessage: String,
) {
    editFlow.acceptInpaint(
        mask = maskBmp,
        pathHistory = pathHistory,
        maskInverted = maskInverted,
    )
    scope.launch(Dispatchers.IO) {
        completeRunCleanupInpaintPayload(
            context = context,
            editFlow = editFlow,
            maskBase64 = maskBase64,
            maskBmp = maskBmp,
            currentWidth = currentWidth,
            currentHeight = currentHeight,
            saveFailedMessage = saveFailedMessage,
            unknownErrorMessage = unknownErrorMessage,
        )
    }
}

/**
 * Decodes newly picked native-edit references off the main thread, downscaling
 * large images to about one megapixel and encoding each as quality-95 JPEG.
 * Already selected URIs are skipped by the holder before any work starts.
 */
internal fun addRunCleanupEditReferences(
    context: Context,
    scope: CoroutineScope,
    editFlow: RunCleanupAndroidEditFlow,
    uris: List<Uri>,
    saveFailedMessage: String,
    unknownErrorMessage: String,
) {
    val selected = editFlow.beginAddingReferences(uris) ?: return
    scope.launch {
        try {
            val decoded = withContext(Dispatchers.IO) {
                selected.map { uri -> decodeRunCleanupReference(context, uri) }
            }
            editFlow.appendReferences(decoded)
        } catch (e: Exception) {
            showRunCleanupActionErrorToast(
                context = context,
                template = saveFailedMessage,
                causeMessage = e.message,
                unknownErrorMessage = unknownErrorMessage,
            )
        } finally {
            editFlow.finishAddingReferences()
        }
    }
}

/**
 * Seeds img2img/native edit from a result or history bitmap: center-crops and
 * scales it to the aspect target, pads it to the upload canvas, writes
 * tmp.txt and selects a synthetic URI for that scratch file. On success the
 * prompt page is brought forward so the user sees the progress card.
 */
internal fun sendRunCleanupBitmapToImg2img(
    context: Context,
    scope: CoroutineScope,
    editFlow: RunCleanupAndroidEditFlow,
    pagerState: PagerState,
    bitmap: Bitmap,
    usesFixedCanvas: Boolean,
    aspectRatio: String,
    currentWidth: Int,
    currentHeight: Int,
    img2imgFailedMessage: String,
    unknownErrorMessage: String,
) {
    scope.launch {
        val ready = completeRunCleanupImg2imgReplacement(
            context = context,
            editFlow = editFlow,
            bitmap = bitmap,
            usesFixedCanvas = usesFixedCanvas,
            aspectRatio = aspectRatio,
            currentWidth = currentWidth,
            currentHeight = currentHeight,
            img2imgFailedMessage = img2imgFailedMessage,
            unknownErrorMessage = unknownErrorMessage,
        )

        if (ready) {
            try {
                pagerState.animateScrollToPage(0)
            } catch (_: CancellationException) {
                // Animation interrupted by another scroll — img2img data is already set, ignore
            }
        }
    }
}

/**
 * Persists a drawing-editor result: merges the new stroke layer over the
 * previous overlay, pads the sketched base to the upload canvas (matching crop
 * and inpaint) and writes tmp.txt before publishing the new bitmaps to state.
 */
internal suspend fun saveRunCleanupDrawing(
    context: Context,
    editFlow: RunCleanupAndroidEditFlow,
    sketchedBitmap: Bitmap,
    drawing: Bitmap,
    currentWidth: Int,
    currentHeight: Int,
) {
    val combinedDrawing = persistRunCleanupDrawing(
        context = context,
        previousDrawing = editFlow.state.drawingOverlayBitmap,
        sketchedBitmap = sketchedBitmap,
        drawing = drawing,
        currentWidth = currentWidth,
        currentHeight = currentHeight,
    )
    editFlow.onDrawingSaved(sketchedBitmap = sketchedBitmap, drawingLayer = combinedDrawing)
}
