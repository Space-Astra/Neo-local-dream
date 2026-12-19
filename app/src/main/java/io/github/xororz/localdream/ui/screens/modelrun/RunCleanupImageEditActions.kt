package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ImageDecoder
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.pager.PagerState
import androidx.core.graphics.scale
import io.github.xororz.localdream.ui.screens.PathData
import io.github.xororz.localdream.ui.screens.bitmapToBase64Jpeg
import io.github.xororz.localdream.ui.screens.bitmapToBase64Png
import io.github.xororz.localdream.ui.screens.computeAspectTargetSize
import io.github.xororz.localdream.ui.screens.mergeDrawingLayers
import io.github.xororz.localdream.ui.screens.padBitmapToCanvas
import io.github.xororz.localdream.ui.screens.snapInpaintCropRect
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.sqrt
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
 * transitions live in [RunCleanupAndroidEditFlow]; only Android bitmap and file
 * work happens here.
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
        try {
            editFlow.beginEncodingBaseImage()
            val aspectTarget = computeAspectTargetSize(usesFixedCanvas, aspectRatio)
            val targetW = aspectTarget?.first ?: currentWidth
            val targetH = aspectTarget?.second ?: currentHeight

            var clampedRect = rect
            val freshCropped: Bitmap? = try {
                sourceUri?.let { uri ->
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        @Suppress("DEPRECATION")
                        val decoder = BitmapRegionDecoder.newInstance(input, false)
                            ?: throw IllegalStateException(
                                "BitmapRegionDecoder.newInstance returned null",
                            )
                        try {
                            val safeLeft = rect.left.coerceAtLeast(0)
                            val safeTop = rect.top.coerceAtLeast(0)
                            val safeRight = rect.right.coerceAtMost(decoder.width)
                            val safeBottom = rect.bottom.coerceAtMost(decoder.height)
                            if (safeRight > safeLeft && safeBottom > safeTop) {
                                val region = snapInpaintCropRect(
                                    rect = AndroidRect(safeLeft, safeTop, safeRight, safeBottom),
                                    imageWidth = decoder.width,
                                    imageHeight = decoder.height,
                                    tolerance = (2f * context.resources.displayMetrics.density)
                                        .roundToInt().coerceAtLeast(1),
                                )
                                clampedRect = region
                                decoder.decodeRegion(region, BitmapFactory.Options())
                            } else {
                                null
                            }
                        } finally {
                            decoder.recycle()
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(
                    "ModelRunScreen",
                    "BitmapRegionDecoder failed, falling back to crop bitmap: ${e.message}",
                )
                null
            }

            val sourceBitmap = freshCropped ?: bitmap

            val scaled = withContext(Dispatchers.Default) {
                if (sourceBitmap.width != targetW || sourceBitmap.height != targetH) {
                    sourceBitmap.scale(targetW, targetH)
                } else {
                    sourceBitmap
                }
            }

            val needsPad = scaled.width != currentWidth || scaled.height != currentHeight
            val payload = if (needsPad) {
                bitmapToBase64Png(padBitmapToCanvas(scaled, currentWidth, currentHeight))
            } else {
                bitmapToBase64Png(scaled)
            }

            withContext(Dispatchers.Main) {
                editFlow.onCropImageReady(bitmap = scaled, rect = clampedRect)
            }

            val tmpFile = File(context.filesDir, "tmp.txt")
            tmpFile.writeText(payload)
            editFlow.markBaseImageEncoded()
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    saveFailedMessage.format(e.message ?: unknownErrorMessage),
                    Toast.LENGTH_SHORT,
                ).show()
                editFlow.onCropFailed()
            }
        }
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
        try {
            // The mask comes back at target size (matching the cropped image fed
            // into InpaintScreen). For SDXL aspect-pad mode we re-encode after
            // padding to currentWidth x currentHeight so it lines up with the
            // padded image upload.
            val needsPad = maskBmp.width != currentWidth || maskBmp.height != currentHeight
            val payload = if (needsPad) {
                bitmapToBase64Png(padBitmapToCanvas(maskBmp, currentWidth, currentHeight))
            } else {
                maskBase64
            }
            val maskFile = File(context.filesDir, "mask.txt")
            maskFile.writeText(payload)

            withContext(Dispatchers.Main) {
                editFlow.markBaseImageEncoded()
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    saveFailedMessage.format(e.message ?: unknownErrorMessage),
                    Toast.LENGTH_SHORT,
                ).show()
                editFlow.onInpaintFailed()
            }
        }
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
                selected.map { uri ->
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val maxPixels = 1024L * 1024L
                        val pixels = info.size.width.toLong() * info.size.height
                        if (pixels > maxPixels) {
                            val scale = sqrt(maxPixels.toDouble() / pixels)
                            decoder.setTargetSize(
                                (info.size.width * scale).roundToInt().coerceAtLeast(1),
                                (info.size.height * scale).roundToInt().coerceAtLeast(1),
                            )
                        }
                    }
                    EditReferenceSelection(
                        uri = uri,
                        bitmap = bitmap,
                        // Reference conditioning is VAE-encoded rather than
                        // pasted back pixel-for-pixel, so high-quality JPEG
                        // keeps the payloads small without visible cost.
                        base64 = bitmapToBase64Jpeg(bitmap, 95),
                    )
                }
            }
            editFlow.appendReferences(decoded)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                saveFailedMessage.format(e.message ?: unknownErrorMessage),
                Toast.LENGTH_SHORT,
            ).show()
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
        val ready = try {
            editFlow.beginReplacingWithImg2img()
            val aspectTarget = computeAspectTargetSize(usesFixedCanvas, aspectRatio)
            val targetW = aspectTarget?.first ?: currentWidth
            val targetH = aspectTarget?.second ?: currentHeight

            // 1) Center-crop+scale the source to (targetW, targetH).
            // 2) If aspect padding is in effect, pad up to (currentWidth, currentHeight).
            val resized = withContext(Dispatchers.Default) {
                val srcRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
                val dstRatio = targetW.toFloat() / targetH.toFloat()
                val centerCropped = if (kotlin.math.abs(srcRatio - dstRatio) < 1e-3f) {
                    bitmap
                } else {
                    val (cropW, cropH) = if (srcRatio > dstRatio) {
                        Pair((bitmap.height * dstRatio).toInt(), bitmap.height)
                    } else {
                        Pair(bitmap.width, (bitmap.width / dstRatio).toInt())
                    }
                    val cx = (bitmap.width - cropW) / 2
                    val cy = (bitmap.height - cropH) / 2
                    Bitmap.createBitmap(bitmap, cx, cy, cropW, cropH)
                }
                val scaled =
                    if (centerCropped.width != targetW || centerCropped.height != targetH) {
                        centerCropped.scale(targetW, targetH)
                    } else {
                        centerCropped.copy(Bitmap.Config.ARGB_8888, false)
                    }
                scaled
            }

            val displayBitmap = resized
            val uploadBitmap =
                if (resized.width != currentWidth || resized.height != currentHeight) {
                    padBitmapToCanvas(resized, currentWidth, currentHeight)
                } else {
                    resized
                }

            val base64String = withContext(Dispatchers.IO) {
                bitmapToBase64Png(uploadBitmap)
            }

            withContext(Dispatchers.IO) {
                File(context.filesDir, "tmp.txt").writeText(base64String)
            }

            editFlow.onImg2imgImageReady(
                uri = Uri.fromFile(File(context.filesDir, "tmp.txt")),
                bitmap = displayBitmap,
                rect = AndroidRect(0, 0, displayBitmap.width, displayBitmap.height),
            )
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Toast.makeText(
                context,
                img2imgFailedMessage.format(e.message ?: unknownErrorMessage),
                Toast.LENGTH_SHORT,
            ).show()
            editFlow.onImg2imgFailed()
            false
        }

        if (ready) {
            try {
                pagerState.animateScrollToPage(0)
            } catch (_: kotlinx.coroutines.CancellationException) {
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
    val previousDrawing = editFlow.state.drawingOverlayBitmap
    val combinedDrawing = withContext(Dispatchers.Default) {
        mergeDrawingLayers(previousDrawing, drawing)
    }
    withContext(Dispatchers.IO) {
        // Match the upload canvas used by cropping and by the inpaint mask.
        val upload = padBitmapToCanvas(sketchedBitmap, currentWidth, currentHeight)
        val payload = bitmapToBase64Png(upload)
        File(context.filesDir, "tmp.txt").writeText(payload)
        if (upload !== sketchedBitmap) upload.recycle()
    }
    editFlow.onDrawingSaved(sketchedBitmap = sketchedBitmap, drawingLayer = combinedDrawing)
}
