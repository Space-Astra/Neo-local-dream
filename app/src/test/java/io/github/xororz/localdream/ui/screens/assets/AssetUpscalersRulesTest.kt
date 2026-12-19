package io.github.xororz.localdream.ui.screens.assets

import io.github.xororz.localdream.data.UpscalerModel
import io.github.xororz.localdream.data.assets.UpscalerAssetItem
import io.github.xororz.localdream.service.ModelDownloadService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class AssetUpscalersRulesTest {
    private fun assetItem(
        id: String,
        sizeBytes: Long = 1234L,
        isDownloaded: Boolean = false,
        isCustom: Boolean = false,
    ) = UpscalerAssetItem(
        upscaler = UpscalerModel(
            id = id,
            name = "Upscaler $id",
            description = "desc",
            baseUrl = "",
            fileUri = "",
            isDownloaded = isDownloaded,
            isCustom = isCustom,
        ),
        sizeBytes = sizeBytes,
        backendLabel = "MNN",
    )

    @Test
    fun upscalerPrimaryAction_coversDownloadDeleteAndNone() {
        assertEquals(UpscalerPrimaryAction.DOWNLOAD, upscalerPrimaryAction(isDownloaded = false, isCustom = false))
        assertEquals(UpscalerPrimaryAction.NONE, upscalerPrimaryAction(isDownloaded = false, isCustom = true))
        assertEquals(UpscalerPrimaryAction.DELETE, upscalerPrimaryAction(isDownloaded = true, isCustom = false))
        assertEquals(UpscalerPrimaryAction.DELETE, upscalerPrimaryAction(isDownloaded = true, isCustom = true))
    }

    @Test
    fun upscalerActiveDownload_matchesOnlyDownloadingStateWithSameId() {
        val downloading = ModelDownloadService.DownloadState.Downloading(
            modelId = "anime",
            progress = 0.3f,
            downloadedBytes = 30L,
            totalBytes = 100L,
        )

        assertSame(downloading, upscalerActiveDownload(downloading, "anime"))
        assertNull(upscalerActiveDownload(downloading, "other"))
        assertNull(upscalerActiveDownload(ModelDownloadService.DownloadState.Extracting("anime"), "anime"))
        assertNull(upscalerActiveDownload(ModelDownloadService.DownloadState.Success("anime"), "anime"))
        assertNull(upscalerActiveDownload(ModelDownloadService.DownloadState.Error("anime", "boom"), "anime"))
        assertNull(upscalerActiveDownload(ModelDownloadService.DownloadState.Idle, "anime"))
    }

    @Test
    fun upscalerBadgeLabel_appendsCustomSuffixOnlyForCustomItems() {
        assertEquals("MNN · Custom", upscalerBadgeLabel(backendLabel = "MNN", isCustom = true, customLabel = "Custom"))
        assertEquals("MNN", upscalerBadgeLabel(backendLabel = "MNN", isCustom = false, customLabel = "Custom"))
    }

    @Test
    fun upscalerSizeLabel_showsFormattedBytesOrNotDownloadedHint() {
        assertEquals(
            "1.5 KB",
            upscalerSizeLabel(
                isDownloaded = true,
                sizeBytes = 1536L,
                notDownloadedLabel = "Not downloaded",
            ),
        )
        assertEquals(
            "0 B",
            upscalerSizeLabel(
                isDownloaded = true,
                sizeBytes = 0L,
                notDownloadedLabel = "Not downloaded",
            ),
        )
        assertEquals(
            "Not downloaded",
            upscalerSizeLabel(
                isDownloaded = false,
                sizeBytes = 1536L,
                notDownloadedLabel = "Not downloaded",
            ),
        )
        assertEquals(
            "Not downloaded",
            upscalerSizeLabel(
                isDownloaded = false,
                sizeBytes = 0L,
                notDownloadedLabel = "Not downloaded",
            ),
        )
    }
}
