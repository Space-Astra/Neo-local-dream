package io.github.xororz.localdream.data.assets

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SafetensorsHeaderSnifferTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun writeFakeSafetensors(name: String, headerJson: String): File {
        val headerBytes = headerJson.toByteArray(Charsets.UTF_8)
        val lenBytes = ByteBuffer.allocate(8)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putLong(headerBytes.size.toLong())
            .array()
        return tempFolder.newFile(name).apply {
            writeBytes(lenBytes + headerBytes + byteArrayOf(0, 1, 2, 3))
        }
    }

    @Test
    fun identifiesSd15EmbeddingBy768DimShape() {
        val file = writeFakeSafetensors(
            "easynegative.safetensors",
            """{"emb_params":{"dtype":"F16","shape":[8,768],"data_offsets":[0,4]}}""",
        )
        assertEquals(EmbeddingArch.SD15, SafetensorsHeaderSniffer.sniffEmbeddingArch(file))
    }

    @Test
    fun identifiesSdxlEmbeddingByClipLAndClipGKeys() {
        val file = writeFakeSafetensors(
            "sdxl_style.safetensors",
            """{"clip_l":{"dtype":"F16","shape":[4,768]},"clip_g":{"dtype":"F16","shape":[4,1280]}}""",
        )
        assertEquals(EmbeddingArch.SDXL, SafetensorsHeaderSniffer.sniffEmbeddingArch(file))
    }

    @Test
    fun identifiesSdxlEmbeddingBy1280DimShapeAlone() {
        val file = writeFakeSafetensors(
            "sdxl_single.safetensors",
            """{"tensor":{"dtype":"F16","shape":[2,1280]}}""",
        )
        assertEquals(EmbeddingArch.SDXL, SafetensorsHeaderSniffer.sniffEmbeddingArch(file))
    }

    @Test
    fun returnsUnknownOnCorruptOrOversizedHeader() {
        val corrupt = tempFolder.newFile("bad.safetensors").apply {
            writeBytes(byteArrayOf(0x7F, 0x7F, 0x7F, 0x7F, 0x7F, 0x7F, 0x7F, 0x7F, 1, 2))
        }
        assertEquals(EmbeddingArch.UNKNOWN, SafetensorsHeaderSniffer.sniffEmbeddingArch(corrupt))
    }

    @Test
    fun formatsBytesAndSanitizesAssetFileNames() {
        assertEquals("0 B", AssetInventoryRepository.formatBytes(0L))
        assertEquals("512 B", AssetInventoryRepository.formatBytes(512L))
        assertEquals("1.5 KB", AssetInventoryRepository.formatBytes(1536L))
        assertEquals("2.0 GB", AssetInventoryRepository.formatBytes(2L * 1024L * 1024L * 1024L))
        assertEquals("my_lora.safetensors", AssetInventoryRepository.sanitizeFileName("../dir/my_lora.safetensors"))
    }
}
