package io.github.xororz.localdream.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadTransferPartsHfAuthTest {
    @Test
    fun hfTokenIsOnlyAttachedToTrustedHttpsHostsAndSubdomains() {
        val token = "hf_test"
        assertTrue(DownloadTransferHelpers.shouldAttachHfToken("https://huggingface.co/org/a.bin", token))
        assertTrue(DownloadTransferHelpers.shouldAttachHfToken("https://cdn-lfs.huggingface.co/file", token))
        assertTrue(DownloadTransferHelpers.shouldAttachHfToken("https://hf.co/a.bin", token))
        assertTrue(DownloadTransferHelpers.shouldAttachHfToken("https://cdn.hf.co/a.bin", token))
        assertTrue(DownloadTransferHelpers.shouldAttachHfToken("https://hf-mirror.com/org/a.bin", token))
        assertTrue(DownloadTransferHelpers.shouldAttachHfToken("https://sub.hf-mirror.com/a.bin", token))
        assertTrue(DownloadTransferHelpers.shouldAttachHfToken("HTTPS://HuggingFace.CO/org/a.bin", token))
        assertTrue(DownloadTransferHelpers.shouldAttachHfToken("https://huggingface.co:443/org/a.bin", token))

        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("http://huggingface.co/org/a.bin", token))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("ftp://hf.co/a.bin", token))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("https://evil-huggingface.co/a.bin", token))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("https://huggingface.co.evil.com/a.bin", token))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("https://hf-mirror.com.evil.com/a.bin", token))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("https://huggingface.co@evil.com/a.bin", token))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("https://evil.com/?u=https://huggingface.co/a.bin", token))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("/relative/huggingface.co/a.bin", token))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("https://exa mple.com/a.bin", token))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("https://huggingface.co/a.bin", null))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("https://huggingface.co/a.bin", ""))
        assertFalse(DownloadTransferHelpers.shouldAttachHfToken("https://huggingface.co/a.bin", "   "))
    }
}
