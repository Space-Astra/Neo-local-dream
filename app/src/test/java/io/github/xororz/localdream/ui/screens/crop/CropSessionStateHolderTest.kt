package io.github.xororz.localdream.ui.screens.crop

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CropSessionStateHolderTest {
    private val frame = CropFrame(0f, 0f, 600f, 600f)

    private fun createHolder(
        encodeCrop: suspend (String, CropRectPx) -> CropEncodedImage<String> = { image, rect ->
            CropEncodedImage(
                image = "encoded:$image",
                base64Png = "png:${rect.left},${rect.top},${rect.width},${rect.height}",
            )
        },
    ): CropSessionStateHolder<String> = CropSessionStateHolder(
        scope = CoroutineScope(Dispatchers.Unconfined),
        encodeCrop = encodeCrop,
    )

    @Test
    fun initialState_waitsForDecodeWithIdentityViewAndNoError() {
        val state = createHolder().state

        assertNull(state.previewBitmap)
        assertTrue(state.isLoading)
        assertFalse(state.isProcessing)
        assertNull(state.errorMessage)
        assertEquals(0, state.viewportWidth)
        assertEquals(0, state.viewportHeight)
        assertEquals(1f, state.zoom, 0f)
        assertEquals(0f, state.panX, 0f)
        assertEquals(0f, state.panY, 0f)
    }

    @Test
    fun beginDecode_clearsErrorAndKeepsPreviewUntilNewOutcomeArrives() {
        val holder = createHolder()
        holder.onDecodeSuccess("first")
        holder.onDecodeFailed("old error")
        holder.onViewportSizeChanged(600, 600)
        holder.onTransformGesture(
            centroidX = 350f,
            centroidY = 310f,
            panChangeX = 12f,
            panChangeY = -8f,
            gestureZoom = 2f,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            frame = frame,
        )

        holder.beginDecode()

        val state = holder.state
        assertTrue(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals("first", state.previewBitmap)
        assertEquals(600, state.viewportWidth)
        assertEquals(600, state.viewportHeight)
        assertEquals(2f, state.zoom, 0.0001f)
        assertEquals(-38f, state.panX, 0.001f)
        assertEquals(-18f, state.panY, 0.001f)
    }

    @Test
    fun onDecodeSuccess_replacesPreviewResetsViewAndFinishesLoading() {
        val holder = createHolder()
        holder.onDecodeSuccess("first")
        holder.onDecodeFailed("decode failed")
        holder.onViewportSizeChanged(800, 600)
        holder.onTransformGesture(
            centroidX = 350f,
            centroidY = 310f,
            panChangeX = 12f,
            panChangeY = -8f,
            gestureZoom = 2f,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            frame = frame,
        )
        holder.beginDecode()

        holder.onDecodeSuccess("second")

        val state = holder.state
        assertEquals("second", state.previewBitmap)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(800, state.viewportWidth)
        assertEquals(600, state.viewportHeight)
        assertEquals(1f, state.zoom, 0f)
        assertEquals(0f, state.panX, 0f)
        assertEquals(0f, state.panY, 0f)
    }

    @Test
    fun onDecodeFailed_reportsErrorAndKeepsPreviousPreviewAndView() {
        val holder = createHolder()
        holder.onDecodeSuccess("first")
        holder.onViewportSizeChanged(800, 600)
        holder.onTransformGesture(
            centroidX = 350f,
            centroidY = 310f,
            panChangeX = 12f,
            panChangeY = -8f,
            gestureZoom = 2f,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            frame = frame,
        )
        holder.beginDecode()

        holder.onDecodeFailed("could not decode")

        val state = holder.state
        assertFalse(state.isLoading)
        assertEquals("could not decode", state.errorMessage)
        assertEquals("first", state.previewBitmap)
        assertEquals(800, state.viewportWidth)
        assertEquals(600, state.viewportHeight)
        assertEquals(2f, state.zoom, 0.0001f)
        assertEquals(-38f, state.panX, 0.001f)
        assertEquals(-18f, state.panY, 0.001f)
    }

    @Test
    fun onViewportSizeChanged_tracksMeasuredLayoutWithoutTouchingView() {
        val holder = createHolder()

        holder.onViewportSizeChanged(0, 500)
        assertEquals(0, holder.state.viewportWidth)
        assertEquals(500, holder.state.viewportHeight)

        holder.onViewportSizeChanged(1080, 1920)
        assertEquals(1080, holder.state.viewportWidth)
        assertEquals(1920, holder.state.viewportHeight)
        assertEquals(1f, holder.state.zoom, 0f)
        assertNull(holder.state.previewBitmap)
        assertTrue(holder.state.isLoading)
    }

    @Test
    fun onTransformGestureAndResetView_updateZoomAndPan() {
        val holder = createHolder()
        holder.onDecodeSuccess("source")

        holder.onTransformGesture(
            centroidX = 350f,
            centroidY = 310f,
            panChangeX = 12f,
            panChangeY = -8f,
            gestureZoom = 2f,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            frame = frame,
        )
        assertEquals(2f, holder.state.zoom, 0.0001f)
        assertEquals(-38f, holder.state.panX, 0.001f)
        assertEquals(-18f, holder.state.panY, 0.001f)
        assertEquals("source", holder.state.previewBitmap)

        holder.resetView()
        assertEquals(1f, holder.state.zoom, 0f)
        assertEquals(0f, holder.state.panX, 0f)
        assertEquals(0f, holder.state.panY, 0f)
    }

    @Test
    fun confirmCrop_requiresDecodedBitmapAndMeasuredFrame() {
        var encodeCalls = 0
        var completedCalls = 0
        val holder = createHolder { image, _ ->
            encodeCalls++
            CropEncodedImage(image = image, base64Png = "png")
        }
        val onComplete: (CropEncodedImage<String>, CropRectPx) -> Unit = { _, _ -> completedCalls++ }
        val formatError: (String?) -> String = { "failed:${it ?: "unknown"}" }

        holder.confirmCrop(frame, 1000, 800, 0.75f, onComplete, formatError)
        assertFalse(holder.state.isProcessing)
        assertEquals(0, encodeCalls)
        assertEquals(0, completedCalls)

        holder.onDecodeSuccess("source")
        holder.confirmCrop(null, 1000, 800, 0.75f, onComplete, formatError)
        assertFalse(holder.state.isProcessing)
        assertEquals(0, encodeCalls)
        assertEquals(0, completedCalls)
        assertNull(holder.state.errorMessage)
    }

    @Test
    fun confirmCrop_successComputesRectEncodesPngAndReportsExactRectangle() {
        var encodedInput: String? = null
        var encodedRect: CropRectPx? = null
        val holder = createHolder { image, rect ->
            encodedInput = image
            encodedRect = rect
            CropEncodedImage(image = "encoded-image", base64Png = "encoded-png")
        }
        holder.onDecodeSuccess("source")
        var result: CropEncodedImage<String>? = null
        var reportedRect: CropRectPx? = null
        var callbackCount = 0

        holder.confirmCrop(
            frame = frame,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            onCropComplete = { encoded, rect ->
                callbackCount++
                result = encoded
                reportedRect = rect
            },
            formatError = { "failed:${it ?: "unknown"}" },
        )

        val expectedRect = CropRectPx(left = 100, top = 0, width = 800, height = 800)
        assertEquals("source", encodedInput)
        assertEquals(expectedRect, encodedRect)
        assertEquals(
            CropEncodedImage(image = "encoded-image", base64Png = "encoded-png"),
            result,
        )
        assertEquals(expectedRect, reportedRect)
        assertEquals(1, callbackCount)
        assertFalse(holder.state.isProcessing)
        assertNull(holder.state.errorMessage)
        assertEquals("source", holder.state.previewBitmap)
    }

    @Test
    fun confirmCrop_usesCurrentZoomAndPanWhenComputingRect() {
        var encodedRect: CropRectPx? = null
        val holder = createHolder { image, rect ->
            encodedRect = rect
            CropEncodedImage(image = image, base64Png = "png")
        }
        holder.onDecodeSuccess("source")
        holder.onTransformGesture(
            centroidX = 300f,
            centroidY = 300f,
            panChangeX = 0f,
            panChangeY = 0f,
            gestureZoom = 2f,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            frame = frame,
        )
        var callbackRect: CropRectPx? = null

        holder.confirmCrop(
            frame = frame,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            onCropComplete = { _, rect -> callbackRect = rect },
            formatError = { it ?: "unknown" },
        )

        val expectedRect = CropRectPx(left = 300, top = 200, width = 400, height = 400)
        assertEquals(expectedRect, encodedRect)
        assertEquals(expectedRect, callbackRect)
        assertFalse(holder.state.isProcessing)
    }

    @Test
    fun confirmCrop_ignoresRepeatedConfirmWhileProcessing() {
        val gate = CompletableDeferred<Unit>()
        var encodeCalls = 0
        val holder = createHolder { image, rect ->
            encodeCalls++
            gate.await()
            CropEncodedImage(
                image = "encoded:$image",
                base64Png = "png:${rect.width}x${rect.height}",
            )
        }
        holder.onDecodeSuccess("source")
        var completed = 0
        var payload: String? = null
        val onComplete: (CropEncodedImage<String>, CropRectPx) -> Unit = { encoded, _ ->
            completed++
            payload = encoded.base64Png
        }
        val formatError: (String?) -> String = { "failed:${it ?: "unknown"}" }

        holder.confirmCrop(frame, 1000, 800, 0.75f, onComplete, formatError)
        assertTrue(holder.state.isProcessing)
        assertEquals(1, encodeCalls)

        holder.confirmCrop(frame, 1000, 800, 0.75f, onComplete, formatError)
        assertEquals(1, encodeCalls)
        assertEquals(0, completed)
        assertTrue(holder.state.isProcessing)

        gate.complete(Unit)

        assertEquals(1, completed)
        assertEquals("png:800x800", payload)
        assertFalse(holder.state.isProcessing)
        assertNull(holder.state.errorMessage)
    }

    @Test
    fun confirmCrop_encodingFailure_formatsErrorAndClearsProcessing() {
        val holder = createHolder { _, _ -> throw IllegalStateException("png failed") }
        holder.onDecodeSuccess("source")
        var completed = 0

        holder.confirmCrop(
            frame = frame,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            onCropComplete = { _, _ -> completed++ },
            formatError = { detail -> "crop error: ${detail ?: "unknown"}" },
        )

        assertEquals(0, completed)
        assertFalse(holder.state.isProcessing)
        assertEquals("crop error: png failed", holder.state.errorMessage)
        assertEquals("source", holder.state.previewBitmap)
    }

    @Test
    fun confirmCrop_failureWithoutMessage_passesNullForUnknownFallback() {
        val holder = createHolder { _, _ -> throw IllegalStateException() }
        holder.onDecodeSuccess("source")

        holder.confirmCrop(
            frame = frame,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            onCropComplete = { _, _ -> },
            formatError = { detail -> "crop error: ${detail ?: "unknown"}" },
        )

        assertFalse(holder.state.isProcessing)
        assertEquals("crop error: unknown", holder.state.errorMessage)
    }

    @Test
    fun confirmCrop_callbackFailure_isReportedAndClearsProcessing() {
        val holder = createHolder()
        holder.onDecodeSuccess("source")
        var completed = 0

        holder.confirmCrop(
            frame = frame,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            onCropComplete = { _, _ ->
                completed++
                throw IllegalArgumentException("callback failed")
            },
            formatError = { detail -> "crop error: ${detail ?: "unknown"}" },
        )

        assertEquals(1, completed)
        assertFalse(holder.state.isProcessing)
        assertEquals("crop error: callback failed", holder.state.errorMessage)
    }
}
