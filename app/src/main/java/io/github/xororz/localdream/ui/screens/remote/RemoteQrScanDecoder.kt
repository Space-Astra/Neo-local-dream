package io.github.xororz.localdream.ui.screens.remote

import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

/**
 * Decodes one QR code from a CameraX YUV_420_888 analysis frame using the
 * luminance (Y) plane only. Kept free of Compose/Context so the frame-to-text
 * path is small and the parser can be unit-tested separately.
 */
internal class RemoteQrScanDecoder {
    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true,
                DecodeHintType.CHARACTER_SET to "UTF-8",
            ),
        )
    }

    /** Returns the QR text in [image], or null when no QR code is visible. */
    fun decode(image: ImageProxy): String? {
        val plane = image.planes.firstOrNull() ?: return null
        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0) return null
        val luminance = extractLuminance(plane.buffer, plane.rowStride, width, height) ?: return null
        val source = PlanarYUVLuminanceSource(luminance, width, height, 0, 0, width, height, false)
        return try {
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
        } catch (_: Exception) {
            null
        } finally {
            reader.reset()
        }
    }

    private fun extractLuminance(
        buffer: java.nio.ByteBuffer,
        rowStride: Int,
        width: Int,
        height: Int,
    ): ByteArray? {
        buffer.rewind()
        val packed = ByteArray(width * height)
        if (rowStride == width) {
            if (buffer.remaining() < packed.size) return null
            buffer.get(packed)
            return packed
        }
        if (rowStride < width) return null
        val row = ByteArray(width)
        for (y in 0 until height) {
            val offset = y * rowStride
            if (offset + width > buffer.limit()) return null
            buffer.position(offset)
            buffer.get(row, 0, width)
            System.arraycopy(row, 0, packed, y * width, width)
        }
        return packed
    }
}
