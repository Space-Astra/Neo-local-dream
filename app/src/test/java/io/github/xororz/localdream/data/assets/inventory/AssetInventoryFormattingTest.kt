package io.github.xororz.localdream.data.assets.inventory

import org.junit.Assert.assertEquals
import org.junit.Test

class AssetInventoryFormattingTest {
    @Test
    fun formatBytesHandlesNonPositiveAndRawByteValues() {
        assertEquals("0 B", AssetInventoryFormatting.formatBytes(-1024L))
        assertEquals("0 B", AssetInventoryFormatting.formatBytes(0L))
        assertEquals("1 B", AssetInventoryFormatting.formatBytes(1L))
        assertEquals("1023 B", AssetInventoryFormatting.formatBytes(1023L))
    }

    @Test
    fun formatBytesUsesBinaryUnitsWithOneDecimal() {
        assertEquals("1.0 KB", AssetInventoryFormatting.formatBytes(1024L))
        assertEquals("1.5 KB", AssetInventoryFormatting.formatBytes(1536L))
        assertEquals("1.0 MB", AssetInventoryFormatting.formatBytes(1024L * 1024L))
        assertEquals("1.0 GB", AssetInventoryFormatting.formatBytes(1024L * 1024L * 1024L))
        assertEquals("1.5 TB", AssetInventoryFormatting.formatBytes(1536L * 1024L * 1024L * 1024L))
        assertEquals(
            "1024.0 KB",
            AssetInventoryFormatting.formatBytes(1024L * 1024L - 1L),
        )
    }

    @Test
    fun sanitizeFileNameStripsBothPathStylesAndUnsafeChars() {
        assertEquals(
            "my_lora.safetensors",
            AssetInventoryFormatting.sanitizeFileName("../dir/my_lora.safetensors"),
        )
        assertEquals(
            "style (v2)-a_b.safetensors",
            AssetInventoryFormatting.sanitizeFileName("C:\\Models\\style (v2)-a+b.safetensors"),
        )
        assertEquals(
            "My Model (v2.1)-final.safetensors",
            AssetInventoryFormatting.sanitizeFileName("My Model (v2.1)-final.safetensors"),
        )
    }

    @Test
    fun sanitizeFileNameFallsBackForBlankNames() {
        assertEquals("asset.safetensors", AssetInventoryFormatting.sanitizeFileName(""))
        assertEquals("asset.safetensors", AssetInventoryFormatting.sanitizeFileName("folder/"))
        assertEquals("asset.safetensors", AssetInventoryFormatting.sanitizeFileName("   "))
    }
}
