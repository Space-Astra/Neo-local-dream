package io.github.xororz.localdream.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadTransferPartsRangeRulesTest {
    @Test
    fun rangeHeaderIsOnlyBuiltForPositiveOffsets() {
        assertEquals("bytes=1-", DownloadTransferHelpers.buildRangeHeader(1L))
        assertEquals("bytes=1048576-", DownloadTransferHelpers.buildRangeHeader(1_048_576L))
        assertNull(DownloadTransferHelpers.buildRangeHeader(0L))
        assertNull(DownloadTransferHelpers.buildRangeHeader(-1L))
    }

    @Test
    fun partialContentRangeAcceptsCaseWhitespaceAndStarTotal() {
        val trimmedCaseInsensitive = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 206,
            existingBytes = 1000L,
            contentLength = 500L,
            contentRangeHeader = "  BYTES 1000-1499/1500  ",
        )
        assertEquals(RangeDecision.AppendFrom(offset = 1000L, expectedFinalBytes = 1500L), trimmedCaseInsensitive)

        val starTotalWithContentLength = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 206,
            existingBytes = 1000L,
            contentLength = 500L,
            contentRangeHeader = "bytes 1000-1499/*",
        )
        assertEquals(RangeDecision.AppendFrom(offset = 1000L, expectedFinalBytes = 1500L), starTotalWithContentLength)

        val starTotalWithExpectedTotal = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 206,
            existingBytes = 1000L,
            contentLength = 0L,
            contentRangeHeader = "bytes 1000-1499/*",
            expectedTotalBytes = 2500L,
        )
        assertEquals(RangeDecision.AppendFrom(offset = 1000L, expectedFinalBytes = 2500L), starTotalWithExpectedTotal)

        val starTotalWithoutFallback = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 206,
            existingBytes = 1000L,
            contentLength = 0L,
            contentRangeHeader = "bytes 1000-1499/*",
        )
        assertEquals(RangeDecision.AppendFrom(offset = 1000L, expectedFinalBytes = -1L), starTotalWithoutFallback)

        val zeroStartPartialIsAppended = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 206,
            existingBytes = 0L,
            contentLength = 1500L,
            contentRangeHeader = "bytes 0-1499/1500",
        )
        assertEquals(RangeDecision.AppendFrom(offset = 0L, expectedFinalBytes = 1500L), zeroStartPartialIsAppended)
    }

    @Test
    fun partialContentRangeWithoutHeaderFallsBackToContentLengthOrExpectedTotal() {
        val appendWithContentLength = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 206,
            existingBytes = 1000L,
            contentLength = 500L,
            contentRangeHeader = null,
        )
        assertEquals(RangeDecision.AppendFrom(1000L, 1500L), appendWithContentLength)

        val appendWithExpectedTotal = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 206,
            existingBytes = 1000L,
            contentLength = 0L,
            contentRangeHeader = "not-a-content-range",
            expectedTotalBytes = 4000L,
        )
        assertEquals(RangeDecision.AppendFrom(1000L, 4000L), appendWithExpectedTotal)

        val overwriteFromZero = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 206,
            existingBytes = 0L,
            contentLength = 0L,
            contentRangeHeader = null,
        )
        assertEquals(RangeDecision.OverwriteFromZero(0L), overwriteFromZero)

        val mismatchedStartResets = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 206,
            existingBytes = 1000L,
            contentLength = 500L,
            contentRangeHeader = "bytes 999-1498/1500",
            expectedTotalBytes = 1500L,
        )
        assertEquals(RangeDecision.ResetAndRetry, mismatchedStartResets)
    }

    @Test
    fun range200AlwaysOverwritesAndOtherCodesSurfaceHttpErrors() {
        val ok = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 200,
            existingBytes = 1000L,
            contentLength = 1500L,
            contentRangeHeader = "bytes 1000-2499/2500",
        )
        assertEquals(RangeDecision.OverwriteFromZero(1500L), ok)

        val redirect = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 302,
            existingBytes = 1000L,
            contentLength = 0L,
            contentRangeHeader = null,
        )
        assertEquals(RangeDecision.HttpError(302), redirect)

        val serverError = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 503,
            existingBytes = 0L,
            contentLength = 0L,
            contentRangeHeader = "bytes */1500",
            expectedTotalBytes = 1500L,
        )
        assertEquals(RangeDecision.HttpError(503), serverError)
    }

    @Test
    fun range416RequiresExactKnownTotal() {
        val complete = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 416,
            existingBytes = 1500L,
            contentLength = 0L,
            contentRangeHeader = "  bytes */1500  ",
        )
        assertEquals(RangeDecision.AlreadyComplete(1500L), complete)

        val undershot = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 416,
            existingBytes = 1400L,
            contentLength = 0L,
            contentRangeHeader = "bytes */1500",
        )
        assertEquals(RangeDecision.ResetAndRetry, undershot)

        val totalFromExpected = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 416,
            existingBytes = 1500L,
            contentLength = 0L,
            contentRangeHeader = null,
            expectedTotalBytes = 1500L,
        )
        assertEquals(RangeDecision.AlreadyComplete(1500L), totalFromExpected)

        val zeroRangeTotalFallsBackToExpected = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 416,
            existingBytes = 1500L,
            contentLength = 0L,
            contentRangeHeader = "bytes */0",
            expectedTotalBytes = 1500L,
        )
        assertEquals(RangeDecision.AlreadyComplete(1500L), zeroRangeTotalFallsBackToExpected)

        val unknownTotal = DownloadTransferHelpers.evaluateRangeResponse(
            httpCode = 416,
            existingBytes = 0L,
            contentLength = 0L,
            contentRangeHeader = "bytes */0",
        )
        assertEquals(RangeDecision.ResetAndRetry, unknownTotal)
    }

    @Test
    fun facadeKeepsDefaultsAndNamedParametersForMigratedRules() {
        assertEquals(
            RangeDecision.AppendFrom(offset = 1000L, expectedFinalBytes = -1L),
            DownloadTransferHelpers.evaluateRangeResponse(
                httpCode = 206,
                existingBytes = 1000L,
                contentLength = 0L,
                contentRangeHeader = "bytes 1000-1499/*",
            ),
        )
        assertEquals(
            RangeDecision.AppendFrom(offset = 1000L, expectedFinalBytes = 1500L),
            DownloadTransferHelpers.evaluateRangeResponse(
                httpCode = 206,
                existingBytes = 1000L,
                contentLength = 0L,
                contentRangeHeader = "bytes 1000-1499/*",
                expectedTotalBytes = 1500L,
            ),
        )
        assertTrue(
            DownloadTransferHelpers.shouldAttachHfToken(
                url = "https://hf-mirror.com/org/repo/a.bin",
                token = "hf_test",
            ),
        )
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken(url = "http://hf-mirror.com/a.bin", token = "hf_test"))
        assertEquals("bytes=7-", DownloadTransferHelpers.buildRangeHeader(existingBytes = 7L))
        assertEquals("", DownloadTransferHelpers.formatEta(etaSeconds = -1L))
    }
}
