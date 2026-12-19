package io.github.xororz.localdream.utils.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageExportRulesTest {
    @Test
    fun resolveImageSaveEncoding_usesPngForTransparentOrSmallImages() {
        val transparentLarge = resolveImageSaveEncoding(hasAlpha = true, width = 4096, height = 2160)
        assertEquals(
            ImageSaveEncoding(usePng = true, extension = "png", mimeType = "image/png", quality = 100),
            transparentLarge,
        )
        assertTrue(transparentLarge.usePng)

        assertEquals(
            ImageSaveEncoding(usePng = true, extension = "png", mimeType = "image/png", quality = 100),
            resolveImageSaveEncoding(hasAlpha = false, width = 1024, height = 1024),
        )
    }

    @Test
    fun resolveImageSaveEncoding_usesJpegOnlyForOpaqueLargeImages() {
        val landscape = resolveImageSaveEncoding(hasAlpha = false, width = 1025, height = 512)
        assertEquals(
            ImageSaveEncoding(usePng = false, extension = "jpg", mimeType = "image/jpeg", quality = 95),
            landscape,
        )
        assertFalse(landscape.usePng)
        assertEquals(
            landscape,
            resolveImageSaveEncoding(hasAlpha = false, width = 512, height = 1025),
        )
        assertEquals(
            "png",
            resolveImageSaveEncoding(hasAlpha = true, width = 2048, height = 2048).extension,
        )
    }

    @Test
    fun resolveImageFileExportInfo_normalizesExtensionAndMapsMimeType() {
        assertEquals(ImageFileExportInfo("png", "image/png"), resolveImageFileExportInfo(""))
        assertEquals(ImageFileExportInfo("png", "image/png"), resolveImageFileExportInfo("PnG"))
        assertEquals(ImageFileExportInfo("jpg", "image/jpeg"), resolveImageFileExportInfo("JPG"))
        assertEquals(ImageFileExportInfo("jpeg", "image/jpeg"), resolveImageFileExportInfo("jpeg"))
        assertEquals(ImageFileExportInfo("webp", "image/webp"), resolveImageFileExportInfo("WebP"))
    }

    @Test
    fun resolveImageFileExportInfo_keepsUnknownExtensionWithGenericMimeType() {
        assertEquals(ImageFileExportInfo("heic", "image/*"), resolveImageFileExportInfo("Heic"))
        assertEquals(ImageFileExportInfo("gif", "image/*"), resolveImageFileExportInfo("gif"))
    }

    @Test
    fun formatImageSaveFilename_embedsTimestampSequenceAndExtension() {
        assertEquals(
            "generated_image_1700000000123_0.png",
            formatImageSaveFilename(timestampMs = 1700000000123L, sequence = 0L, extension = "png"),
        )
        assertEquals(
            "generated_image_42_17.jpg",
            formatImageSaveFilename(timestampMs = 42L, sequence = 17L, extension = "jpg"),
        )
    }
}
