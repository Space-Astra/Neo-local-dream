package io.github.xororz.localdream.ui.screens.upscale

import io.github.xororz.localdream.data.DownloadProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class UpscalerDialogPartsLogicTest {
    @Test
    fun cardStatus_downloadingWinsRegardlessOfDownloadOrSelectionState() {
        assertEquals(
            UpscalerDialogCardStatus.DOWNLOADING,
            upscalerDialogCardStatus(
                isDownloading = true,
                isDownloaded = false,
                isSelected = false,
            ),
        )
        assertEquals(
            UpscalerDialogCardStatus.DOWNLOADING,
            upscalerDialogCardStatus(
                isDownloading = true,
                isDownloaded = true,
                isSelected = true,
            ),
        )
    }

    @Test
    fun cardStatus_notDownloadedShowsDownloadEvenWhenSelected() {
        assertEquals(
            UpscalerDialogCardStatus.DOWNLOAD,
            upscalerDialogCardStatus(
                isDownloading = false,
                isDownloaded = false,
                isSelected = true,
            ),
        )
    }

    @Test
    fun cardStatus_downloadedSelectedShowsCheckMark() {
        assertEquals(
            UpscalerDialogCardStatus.SELECTED,
            upscalerDialogCardStatus(
                isDownloading = false,
                isDownloaded = true,
                isSelected = true,
            ),
        )
    }

    @Test
    fun cardStatus_downloadedUnselectedHasNoIndicator() {
        assertEquals(
            UpscalerDialogCardStatus.NONE,
            upscalerDialogCardStatus(
                isDownloading = false,
                isDownloaded = true,
                isSelected = false,
            ),
        )
    }

    @Test
    fun cardProgress_matchingUpscalerReceivesSharedProgress() {
        val progress = DownloadProgress(progress = 0.4f, downloadedBytes = 40L, totalBytes = 100L)
        assertSame(
            progress,
            upscalerDialogCardProgress(
                upscalerId = "upscaler_anime",
                downloadingUpscalerId = "upscaler_anime",
                downloadProgress = progress,
            ),
        )
    }

    @Test
    fun cardProgress_otherUpscalerDoesNotReceiveProgress() {
        val progress = DownloadProgress(progress = 0.4f, downloadedBytes = 40L, totalBytes = 100L)
        assertNull(
            upscalerDialogCardProgress(
                upscalerId = "upscaler_other",
                downloadingUpscalerId = "upscaler_anime",
                downloadProgress = progress,
            ),
        )
    }

    @Test
    fun cardProgress_nullDownloadingIdNeverMatches() {
        val progress = DownloadProgress(progress = 0.4f, downloadedBytes = 40L, totalBytes = 100L)
        assertNull(
            upscalerDialogCardProgress(
                upscalerId = "upscaler_anime",
                downloadingUpscalerId = null,
                downloadProgress = progress,
            ),
        )
    }

    @Test
    fun cardProgress_extractingWithoutDeterminateProgressStaysNull() {
        assertNull(
            upscalerDialogCardProgress(
                upscalerId = "upscaler_anime",
                downloadingUpscalerId = "upscaler_anime",
                downloadProgress = null,
            ),
        )
    }

    @Test
    fun scaleSlot_threeOptionsMapsLeadingMiddleTrailing() {
        assertEquals(UpscalerDialogScaleSlot.LEADING, upscalerDialogScaleSlot(index = 0, count = 3))
        assertEquals(UpscalerDialogScaleSlot.MIDDLE, upscalerDialogScaleSlot(index = 1, count = 3))
        assertEquals(UpscalerDialogScaleSlot.TRAILING, upscalerDialogScaleSlot(index = 2, count = 3))
    }

    @Test
    fun scaleSlot_twoOptionsUsesLeadingAndTrailing() {
        assertEquals(UpscalerDialogScaleSlot.LEADING, upscalerDialogScaleSlot(index = 0, count = 2))
        assertEquals(UpscalerDialogScaleSlot.TRAILING, upscalerDialogScaleSlot(index = 1, count = 2))
    }

    @Test
    fun scaleSlot_singleOptionKeepsLeadingShape() {
        assertEquals(UpscalerDialogScaleSlot.LEADING, upscalerDialogScaleSlot(index = 0, count = 1))
    }

    @Test
    fun scaleSlot_widerGroupsKeepOnlyFirstAndLastAsEdges() {
        assertEquals(UpscalerDialogScaleSlot.LEADING, upscalerDialogScaleSlot(index = 0, count = 4))
        assertEquals(UpscalerDialogScaleSlot.MIDDLE, upscalerDialogScaleSlot(index = 1, count = 4))
        assertEquals(UpscalerDialogScaleSlot.MIDDLE, upscalerDialogScaleSlot(index = 2, count = 4))
        assertEquals(UpscalerDialogScaleSlot.TRAILING, upscalerDialogScaleSlot(index = 3, count = 4))
    }
}
