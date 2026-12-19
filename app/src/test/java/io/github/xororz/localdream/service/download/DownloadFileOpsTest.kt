package io.github.xororz.localdream.service.download

import io.github.xororz.localdream.service.DownloadTransferHelpers
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DownloadFileOpsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun verifyDownloadedFileInvokesCallbackOnlyForExpectedHashAndDeletesMismatch() {
        val file = tempFolder.newFile("weight.bin")
        file.writeText("neo-local-dream")
        val sha = DownloadTransferHelpers.computeFileSha256(file)
        var verifyingCalls = 0

        verifyDownloadedFileOrThrow(
            file = file,
            expectedSha256 = null,
            onVerifying = { verifyingCalls++ },
            mismatchMessage = { "should not be used" },
        )
        assertEquals(0, verifyingCalls)
        assertTrue(file.exists())

        verifyDownloadedFileOrThrow(
            file = file,
            expectedSha256 = "  ",
            onVerifying = { verifyingCalls++ },
            mismatchMessage = { "should not be used" },
        )
        assertEquals(0, verifyingCalls)
        assertTrue(file.exists())

        verifyDownloadedFileOrThrow(
            file = file,
            expectedSha256 = sha.uppercase(),
            onVerifying = { verifyingCalls++ },
            mismatchMessage = { "should not be used" },
        )
        assertEquals(1, verifyingCalls)
        assertTrue(file.exists())

        var thrown: IOException? = null
        try {
            verifyDownloadedFileOrThrow(
                file = file,
                expectedSha256 = "f".repeat(64),
                onVerifying = { verifyingCalls++ },
                mismatchMessage = { "sha mismatch" },
            )
        } catch (e: IOException) {
            thrown = e
        }
        assertEquals(2, verifyingCalls)
        assertEquals("sha mismatch", thrown?.message)
        assertFalse(file.exists())
    }

    @Test
    fun moveDownloadedFileReplacesTargetWhenRequestedAndRemovesSource() {
        val source = File(tempFolder.root, "part.tmp").apply { writeText("fresh") }
        val destination = File(tempFolder.root, "target.bin").apply { writeText("old") }

        moveDownloadedFile(source = source, destination = destination, deleteDestinationFirst = true)

        assertEquals("fresh", destination.readText())
        assertFalse(source.exists())
    }

    @Test
    fun extractZipEntriesKeepsRegularBasenamesAndSkipsHiddenEntries() {
        val zip = File(tempFolder.root, "weights.zip")
        ZipOutputStream(zip.outputStream()).use { zos ->
            zos.putNextEntry(ZipEntry("nested/weights.bin"))
            zos.write("usable".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry(".hidden"))
            zos.write("hidden".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("nested/._weights.bin"))
            zos.write("resource-fork".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("empty-dir/"))
            zos.closeEntry()
        }
        val dest = tempFolder.newFolder("extract")

        extractZipEntries(zip, dest)

        val files = dest.listFiles()?.map { it.name }?.sorted().orEmpty()
        assertEquals(listOf("weights.bin"), files)
        assertEquals("usable", File(dest, "weights.bin").readText())
    }
}
