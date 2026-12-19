package io.github.xororz.localdream.service.download

import io.github.xororz.localdream.service.RangeDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadTransferRulesTest {
    @Test
    fun planDownloadResponsePreservesRangeDecisionsAndResetRetryPolicy() {
        assertEquals(
            DownloadResponsePlan.AlreadyComplete(1500L),
            planDownloadResponse(RangeDecision.AlreadyComplete(1500L), allowResetRetry = true, httpCode = 416),
        )
        assertEquals(
            DownloadResponsePlan.RetryFromZero,
            planDownloadResponse(RangeDecision.ResetAndRetry, allowResetRetry = true, httpCode = 206),
        )
        assertEquals(
            DownloadResponsePlan.RejectReset(416),
            planDownloadResponse(RangeDecision.ResetAndRetry, allowResetRetry = false, httpCode = 416),
        )
        assertEquals(
            DownloadResponsePlan.HttpError(503),
            planDownloadResponse(RangeDecision.HttpError(503), allowResetRetry = true, httpCode = 503),
        )
        assertEquals(
            DownloadResponsePlan.Stream(append = true, startOffset = 1000L, expectedFinalBytes = 1500L),
            planDownloadResponse(
                RangeDecision.AppendFrom(offset = 1000L, expectedFinalBytes = 1500L),
                allowResetRetry = true,
                httpCode = 206,
            ),
        )
        assertEquals(
            DownloadResponsePlan.Stream(append = false, startOffset = 0L, expectedFinalBytes = 1500L),
            planDownloadResponse(
                RangeDecision.OverwriteFromZero(expectedFinalBytes = 1500L),
                allowResetRetry = true,
                httpCode = 200,
            ),
        )
    }

    @Test
    fun progressReductionUsesPackageTotalAndFourHundredMillisecondCadence() {
        assertEquals(500L, resolveReportedTotalBytes(packageTotal = 500L, finalFileBytes = 120L))
        assertEquals(120L, resolveReportedTotalBytes(packageTotal = 0L, finalFileBytes = 120L))
        assertEquals(-1L, resolveReportedTotalBytes(packageTotal = -1L, finalFileBytes = -1L))

        assertFalse(
            shouldReportDownloadProgress(
                nowMs = 10_399L,
                lastUiUpdateMs = 10_000L,
                downloadedFileBytes = 50L,
                finalFileBytes = 100L,
            ),
        )
        assertTrue(
            shouldReportDownloadProgress(
                nowMs = 10_400L,
                lastUiUpdateMs = 10_000L,
                downloadedFileBytes = 50L,
                finalFileBytes = 100L,
            ),
        )
        assertTrue(
            shouldReportDownloadProgress(
                nowMs = 10_001L,
                lastUiUpdateMs = 10_000L,
                downloadedFileBytes = 100L,
                finalFileBytes = 100L,
            ),
        )
        assertFalse(
            shouldReportDownloadProgress(
                nowMs = 10_001L,
                lastUiUpdateMs = 10_000L,
                downloadedFileBytes = 0L,
                finalFileBytes = 0L,
            ),
        )

        assertTrue(isPartialDownloadComplete(finalFileBytes = 100L, downloadedFileBytes = 100L))
        assertFalse(isPartialDownloadComplete(finalFileBytes = 100L, downloadedFileBytes = 99L))
        assertTrue(isPartialDownloadComplete(finalFileBytes = 0L, downloadedFileBytes = 0L))
        assertTrue(isPartialDownloadComplete(finalFileBytes = -1L, downloadedFileBytes = 42L))
    }

    @Test
    fun packageAccountingRulesMatchExactSizeAndKnownLengthSemantics() {
        assertEquals(100L, resolveCompletedBytes(expectedBytes = 100L, actualBytes = 80L))
        assertEquals(80L, resolveCompletedBytes(expectedBytes = 0L, actualBytes = 80L))
        assertEquals(80L, resolveCompletedBytes(expectedBytes = -1L, actualBytes = 80L))

        assertTrue(isPackageFileAlreadyComplete(isFile = true, actualBytes = 100L, expectedBytes = 100L))
        assertFalse(isPackageFileAlreadyComplete(isFile = false, actualBytes = 100L, expectedBytes = 100L))
        assertFalse(isPackageFileAlreadyComplete(isFile = true, actualBytes = 100L, expectedBytes = 0L))
        assertFalse(isPackageFileAlreadyComplete(isFile = true, actualBytes = 100L, expectedBytes = -1L))
        assertFalse(isPackageFileAlreadyComplete(isFile = true, actualBytes = 99L, expectedBytes = 100L))

        assertEquals(125L, resolvePackageTotalBytes(listOf(100L, -1L, 0L, 25L)))
        assertEquals(0L, resolvePackageTotalBytes(emptyList()))
    }

    @Test
    fun namingRulesPreserveLegacyPartExtractPackageAndUpscalerNames() {
        assertEquals("qwen3-vl.part", resolveSinglePartFileName("qwen3-vl"))
        assertEquals("qwen3-vl_extract", resolveExtractTempDirName("qwen3-vl"))
        assertEquals("llm/weights.bin.part", resolvePackagePartFileName("llm/weights.bin"))

        assertEquals(
            "diffusion_mnn.mnn",
            resolveUpscalerStorageFileName(
                targetFileName = "diffusion_mnn.mnn",
                mnnFileName = "diffusion_mnn.mnn",
                defaultFileName = "real_esrgan_x4plus.bin",
            ),
        )
        assertEquals(
            "real_esrgan_x4plus.bin",
            resolveUpscalerStorageFileName(
                targetFileName = "anything-else.bin",
                mnnFileName = "diffusion_mnn.mnn",
                defaultFileName = "real_esrgan_x4plus.bin",
            ),
        )
        assertEquals(
            "real_esrgan_x4plus.bin",
            resolveUpscalerStorageFileName(
                targetFileName = null,
                mnnFileName = "diffusion_mnn.mnn",
                defaultFileName = "real_esrgan_x4plus.bin",
            ),
        )
    }

    @Test
    fun zipEntryFilterUsesBasenameHiddenAndMacMetadataRules() {
        assertEquals("weights.bin", resolveZipEntryFileName("dir/nested/weights.bin"))
        assertEquals("weights.bin", resolveZipEntryFileName("weights.bin"))
        assertEquals("weights.bin", resolveZipEntryFileName("__MACOSX/weights.bin"))
        assertNull(resolveZipEntryFileName("dir/.hidden"))
        assertNull(resolveZipEntryFileName("__MACOSX/._weights.bin"))
        assertNull(resolveZipEntryFileName("__MACOSX"))
        assertNull(resolveZipEntryFileName("dir/"))
    }

    @Test
    fun siblingComponentCandidateRequiresOtherDirectoryMatchingFileAndSize() {
        assertTrue(
            isAdoptableSiblingCandidate(
                directoryName = "sibling-model",
                targetModelId = "target-model",
                isDirectory = true,
                fileIsFile = true,
                fileSize = 512L,
                expectedSize = 512L,
            ),
        )
        assertFalse(
            isAdoptableSiblingCandidate(
                directoryName = "target-model",
                targetModelId = "target-model",
                isDirectory = true,
                fileIsFile = true,
                fileSize = 512L,
                expectedSize = 512L,
            ),
        )
        assertFalse(
            isAdoptableSiblingCandidate(
                directoryName = "sibling-model",
                targetModelId = "target-model",
                isDirectory = false,
                fileIsFile = true,
                fileSize = 512L,
                expectedSize = 512L,
            ),
        )
        assertFalse(
            isAdoptableSiblingCandidate(
                directoryName = "sibling-model",
                targetModelId = "target-model",
                isDirectory = true,
                fileIsFile = false,
                fileSize = 512L,
                expectedSize = 512L,
            ),
        )
        assertFalse(
            isAdoptableSiblingCandidate(
                directoryName = "sibling-model",
                targetModelId = "target-model",
                isDirectory = true,
                fileIsFile = true,
                fileSize = 511L,
                expectedSize = 512L,
            ),
        )
    }
}
