package io.github.xororz.localdream.service.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadRequestFactoryTest {
    @Test
    fun trustedHfRequestCarriesBearerTokenAndRangeHeaderWhenPartialExists() {
        val url = "https://huggingface.co/org/repo/resolve/main/model.bin"
        val headers = resolveDownloadRequestHeaders(url, hfToken = "hf_abc", existingBytes = 1024L)
        assertEquals(
            listOf("Authorization" to "Bearer hf_abc", "Range" to "bytes=1024-"),
            headers,
        )

        val request = buildDownloadRequest(url, hfToken = "hf_abc", existingBytes = 1024L)
        assertEquals("GET", request.method)
        assertEquals("Bearer hf_abc", request.header("Authorization"))
        assertEquals("bytes=1024-", request.header("Range"))
    }

    @Test
    fun freshRequestOmitsRangeAndUntrustedOrBlankTokenOmitsAuthorization() {
        val trusted = "https://hf-mirror.com/org/repo/model.bin"
        val freshHeaders = resolveDownloadRequestHeaders(trusted, hfToken = "hf_abc", existingBytes = 0L)
        assertEquals(listOf("Authorization" to "Bearer hf_abc"), freshHeaders)
        assertNull(buildDownloadRequest(trusted, hfToken = "hf_abc", existingBytes = 0L).header("Range"))

        val untrustedHeaders = resolveDownloadRequestHeaders(
            "http://huggingface.co/org/repo/model.bin",
            hfToken = "hf_abc",
            existingBytes = 512L,
        )
        assertEquals(listOf("Range" to "bytes=512-"), untrustedHeaders)

        val blankTokenHeaders = resolveDownloadRequestHeaders(trusted, hfToken = "  ", existingBytes = 0L)
        assertTrue(blankTokenHeaders.isEmpty())
        val blankTokenRequest = buildDownloadRequest(trusted, hfToken = null, existingBytes = 0L)
        assertNull(blankTokenRequest.header("Authorization"))
        assertNull(blankTokenRequest.header("Range"))
    }
}
