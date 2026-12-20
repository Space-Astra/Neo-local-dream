package io.github.xororz.localdream.ui.screens.remote

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HostQrCodeTest {
    @Test
    fun hostQrPayload_appendsControlPortAndTrimsWhitespace() {
        assertEquals("192.168.1.20:8808", hostQrPayload(" 192.168.1.20 "))
        assertEquals("10.0.0.5:9000", hostQrPayload("10.0.0.5", port = 9000))
    }

    @Test
    fun hostQrPayloads_preservesAddressOrderAndSkipsNothing() {
        val payloads = hostQrPayloads(listOf("192.168.1.20", "10.8.0.2"), port = 8808)
        assertEquals(listOf("192.168.1.20:8808", "10.8.0.2:8808"), payloads)
        assertTrue(hostQrPayloads(emptyList()).isEmpty())
    }

    @Test
    fun encodeQrMatrix_returnsSquareMatrixForHostPayload() {
        val matrix = encodeQrMatrix("192.168.1.20:8808", size = 256)
        assertNotNull(matrix)
        requireNotNull(matrix)
        assertEquals(256, matrix.width)
        assertEquals(256, matrix.height)
        val darkModuleCount = (0 until matrix.height).sumOf { y ->
            (0 until matrix.width).count { x -> matrix[x, y] }
        }
        assertTrue("Expected a non-trivial QR pattern", darkModuleCount > 256)
    }

    @Test
    fun encodeQrMatrix_rejectsBlankInputAndNonPositiveSize() {
        assertNull(encodeQrMatrix("   ", size = 256))
        assertNull(encodeQrMatrix("192.168.1.20:8808", size = 0))
    }

    @Test
    fun encodeQrMatrix_roundTripsThroughZxingQrReader() {
        val payload = hostQrPayload("192.168.1.20")
        val matrix = requireNotNull(encodeQrMatrix(payload, size = 512))
        val pixels = IntArray(matrix.width * matrix.height) { index ->
            val x = index % matrix.width
            val y = index / matrix.width
            if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        val source = RGBLuminanceSource(matrix.width, matrix.height, pixels)
        val decoded = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
        assertEquals(payload, decoded)
        assertEquals(payload, parseRemoteQrPayload(decoded))
    }
}
