package io.github.xororz.localdream.service

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DownloadTransferPartsFileHashTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun sha256KnownVectorAndFilePresenceRules() {
        val file = tempFolder.newFile("abc.bin")
        file.writeText("abc")
        val digest = DownloadTransferHelpers.computeFileSha256(file)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", digest)
        assertTrue(
            DownloadTransferHelpers.verifyFileSha256(
                file = file,
                expectedSha256 = "  ${digest.uppercase()}  ",
            ),
        )
        assertTrue(DownloadTransferHelpers.verifyFileSha256(file, "   "))

        val missing = File(tempFolder.root, "missing.bin")
        assertTrue(DownloadTransferHelpers.verifyFileSha256(missing, null))
        assertFalse(DownloadTransferHelpers.verifyFileSha256(missing, digest))

        val directory = tempFolder.newFolder("folder.bin")
        assertFalse(DownloadTransferHelpers.verifyFileSha256(directory, digest))
    }
}
