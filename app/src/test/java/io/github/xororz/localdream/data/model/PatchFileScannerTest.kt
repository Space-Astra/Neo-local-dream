package io.github.xororz.localdream.data.model

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PatchFileScannerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun parseResolutionRecognizesSquareAndRectangularPatches() {
        assertEquals(Resolution(512, 512), PatchFileScanner.parseResolution("512.patch"))
        assertEquals(Resolution(768, 1344), PatchFileScanner.parseResolution("768x1344.patch"))
        assertEquals(Resolution(1024, 1024), PatchFileScanner.parseResolution("1024x1024.patch"))
    }

    @Test
    fun parseResolutionRejectsMalformedAndNonPositiveNames() {
        val invalid = listOf(
            "0.patch",
            "0x512.patch",
            "512x0.patch",
            "-512.patch",
            "512X512.patch",
            "512.png",
            "patch",
            "512x512.patch.bak",
            "x512.patch",
            "512x.patch",
        )
        invalid.forEach { name ->
            assertNull(name, PatchFileScanner.parseResolution(name))
        }
        assertNull(PatchFileScanner.parseResolution("999999999999999999999.patch"))
        assertNull(PatchFileScanner.parseResolution("512x999999999999999999999.patch"))
    }

    @Test
    fun resolutionReportsSquareAndFormatsDimensions() {
        val square = Resolution(512, 512)
        assertTrue(square.isSquare)
        assertEquals("512×512", square.toString())

        val rectangular = Resolution(768, 1344)
        assertFalse(rectangular.isSquare)
        assertEquals("768×1344", rectangular.toString())
    }

    @Test
    fun scanIgnoresNonPatchesAndDirectoriesAndSortsByArea() {
        val modelDir = tmp.newFolder("model")
        File(modelDir, "1024.patch").writeText("")
        File(modelDir, "512x768.patch").writeText("")
        File(modelDir, "512.patch").writeText("")
        File(modelDir, "512x512.patch").writeText("")
        File(modelDir, "768x1344.patch").writeText("")
        File(modelDir, "0.patch").writeText("")
        File(modelDir, "note.txt").writeText("")
        File(modelDir, "256.patch").mkdirs()

        assertEquals(
            listOf(
                Resolution(512, 512),
                Resolution(512, 768),
                Resolution(768, 1344),
                Resolution(1024, 1024),
            ),
            PatchFileScanner.scan(modelDir),
        )
    }

    @Test
    fun scanReturnsEmptyForMissingOrNonDirectoryPath() {
        assertTrue(PatchFileScanner.scan(File(tmp.root, "missing")).isEmpty())
        assertTrue(PatchFileScanner.scan(tmp.newFile("model.bin")).isEmpty())
        assertTrue(PatchFileScanner.scan(tmp.newFolder("empty")).isEmpty())
    }
}
