package io.github.xororz.localdream.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DownloadTransferHelpersTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun rangeResponseEvaluationCovers206And200And416Cases() {
        assertEquals("bytes=1024-", DownloadTransferHelpers.buildRangeHeader(1024L))
        assertNull(DownloadTransferHelpers.buildRangeHeader(0L))

        val partialOk = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 206,
            existingBytes = 1000L,
            contentLength = 500L,
            contentRangeHeader = "bytes 1000-1499/1500",
        )
        assertEquals(RangeDecision.AppendFrom(1000L, 1500L), partialOk)

        val partialOffsetMismatch = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 206,
            existingBytes = 1000L,
            contentLength = 500L,
            contentRangeHeader = "bytes 0-499/1500",
        )
        assertEquals(RangeDecision.ResetAndRetry, partialOffsetMismatch)

        val fallback200 = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 200,
            existingBytes = 1000L,
            contentLength = 1500L,
            contentRangeHeader = null,
        )
        assertEquals(RangeDecision.OverwriteFromZero(1500L), fallback200)

        val complete416 = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 416,
            existingBytes = 1500L,
            contentLength = 0L,
            contentRangeHeader = "bytes */1500",
        )
        assertEquals(RangeDecision.AlreadyComplete(1500L), complete416)

        val overshot416 = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 416,
            existingBytes = 2000L,
            contentLength = 0L,
            contentRangeHeader = "bytes */1500",
        )
        assertEquals(RangeDecision.ResetAndRetry, overshot416)

        val serverError = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 503,
            existingBytes = 0L,
            contentLength = 0L,
            contentRangeHeader = null,
        )
        assertEquals(RangeDecision.HttpError(503), serverError)
    }

    @Test
    fun emaSpeedAndEtaEstimatorSmoothsSpeedSamples() {
        val estimator = EmaSpeedEstimator(alpha = 0.5, minSampleMs = 250L)
        estimator.reset(initialBytes = 0L, nowMs = 0L)

        // 1 MB in 1 second -> 1,000,000 B/s
        val s1 = estimator.sample(currentBytes = 1_000_000L, nowMs = 1_000L)
        assertEquals(1_000_000L, s1)

        // Next second: 3 MB -> instant 3,000,000 B/s, EMA(0.5) -> 2,000,000 B/s
        val s2 = estimator.sample(currentBytes = 4_000_000L, nowMs = 2_000L)
        assertEquals(2_000_000L, s2)

        // Remaining 6 MB at 2 MB/s -> ETA = 3s
        assertEquals(3L, estimator.estimateEtaSeconds(downloadedBytes = 4_000_000L, totalBytes = 10_000_000L))
        assertEquals("00:03", DownloadTransferHelpers.formatEta(3L))
        assertEquals("1:01:05", DownloadTransferHelpers.formatEta(3665L))
    }

    @Test
    fun hfTokenIsOnlyAttachedToTrustedHttpsHosts() {
        assertTrue(DownloadTransferHelpers.shouldAttachHfToken("https://huggingface.co/org/repo/resolve/main/a.bin", "hf_abc"))
        assertTrue(DownloadTransferHelpers.shouldAttachHfToken("https://cdn-lfs.huggingface.co/file", "hf_abc"))
        assertTrue(DownloadTransferHelpers.shouldAttachHfToken("https://hf-mirror.com/org/repo/a.bin", "hf_abc"))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("http://huggingface.co/org/repo/a.bin", "hf_abc"))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("https://evil-huggingface.co/a.bin", "hf_abc"))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("https://huggingface.co/a.bin", ""))
    }

    @Test
    fun streamingSha256VerifiesValidAndRejectsTamperedFiles() {
        val file = tempFolder.newFile("weights.bin")
        file.writeText("neo-local-dream-sha-test")
        val digest = DownloadTransferHelpers.computeFileSha256(file)
        assertEquals(64, digest.length)
        assertTrue(DownloadTransferHelpers.verifyFileSha256(file, digest.uppercase()))
        assertTrue(DownloadTransferHelpers.verifyFileSha256(file, null))
        assertFalse(DownloadTransferHelpers.verifyFileSha256(file, "f".repeat(64)))
    }

    @Test
    fun orderedQueueEnforcesSingleActiveAndSupportsPauseResumeRetryCancel() {
        val reducer = DownloadQueueReducer()
        val specA = DownloadTaskSpec("m1", "Model 1", "https://example/1", true, ModelDownloadService.TYPE_SD)
        val specB = DownloadTaskSpec("m2", "Model 2", "https://example/2", true, ModelDownloadService.TYPE_SD)

        reducer.enqueue(specA)
        reducer.enqueue(specB)
        // Duplicate enqueue is ignored cleanly.
        reducer.enqueue(specA)
        assertEquals(2, reducer.snapshot().queuedItems.size)

        val firstActive = reducer.promoteNextIfIdle()
        assertEquals("m1", firstActive?.spec?.modelId)
        assertNull(reducer.promoteNextIfIdle())
        assertEquals(1, reducer.snapshot().queuedItems.size)

        reducer.updateActive(progress = 0.4f, downloadedBytes = 400L, totalBytes = 1000L)
        assertTrue(reducer.pause("m1"))
        assertNull(reducer.snapshot().activeItem)
        assertEquals(1, reducer.snapshot().pausedItems.size)
        assertEquals(400L, reducer.snapshot().pausedItems.single().downloadedBytes)

        // Second task can now run while first stays paused.
        val secondActive = reducer.promoteNextIfIdle()
        assertEquals("m2", secondActive?.spec?.modelId)

        reducer.markFailed("m2", "Network timeout")
        assertEquals(1, reducer.snapshot().failedItems.size)

        // Resume paused task and retry failed task.
        assertTrue(reducer.resume("m1"))
        assertTrue(reducer.resume("m2"))
        assertEquals(listOf("m1", "m2"), reducer.snapshot().queuedItems.map { it.spec.modelId })

        val (canceledSpec, wasActive) = reducer.cancel("m2")
        assertEquals("m2", canceledSpec?.modelId)
        assertFalse(wasActive)
        assertEquals(listOf("m1"), reducer.snapshot().queuedItems.map { it.spec.modelId })
    }
}
