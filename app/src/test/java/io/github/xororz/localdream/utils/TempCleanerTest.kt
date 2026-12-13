package io.github.xororz.localdream.utils

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TempCleanerTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun recognizesAllCustomModelMarkersIncludingDitAndAnima() {
        val modelsDir = tempFolder.newFolder("models")
        val markers = listOf(
            "finished",
            "npucustom",
            "SDXL",
            "ANIMA",
            "ZIMAGE",
            "KLEIN",
            "QWEN_IMAGE_2_1",
            "KREA_2_TURBO",
        )

        markers.forEachIndexed { index, marker ->
            val dir = File(modelsDir, "custom_model_$index").apply { mkdirs() }
            File(dir, marker).writeText("")
            assertTrue(
                "Expected marker '$marker' to protect custom model from cleanup",
                TempCleaner.isRecognizedModelEntry(dir),
            )
        }
    }

    @Test
    fun recognizesReservedBuiltInIdsAndUpscalers() {
        val modelsDir = tempFolder.newFolder("models_builtin")

        val builtInDir = File(modelsDir, "z_image_turbo").apply { mkdirs() }
        assertTrue(TempCleaner.isRecognizedModelEntry(builtInDir))

        val qnnUpscaler = File(modelsDir, "my_qnn_up").apply { mkdirs() }
        File(qnnUpscaler, "upscaler.bin").writeBytes(byteArrayOf(1))
        assertTrue(TempCleaner.isRecognizedModelEntry(qnnUpscaler))

        val mnnUpscaler = File(modelsDir, "my_mnn_up").apply { mkdirs() }
        File(mnnUpscaler, "upscaler.mnn").writeBytes(byteArrayOf(1))
        assertTrue(TempCleaner.isRecognizedModelEntry(mnnUpscaler))
    }

    @Test
    fun flagsStrayFilesAndMarkerlessDirectoriesForCleanup() {
        val modelsDir = tempFolder.newFolder("models_orphan")

        val strayFile = File(modelsDir, "stray.tmp").apply { writeText("junk") }
        assertFalse(TempCleaner.isRecognizedModelEntry(strayFile))

        val incompleteDir = File(modelsDir, "half_extracted_custom").apply { mkdirs() }
        File(incompleteDir, "unet.bin").writeBytes(byteArrayOf(1, 2, 3))
        assertFalse(TempCleaner.isRecognizedModelEntry(incompleteDir))
    }

    @Test
    fun ipcTempFilesIncludeDitReferencesBuffer() {
        assertTrue("dit_references.json" in TempCleaner.IPC_TEMP_FILES)
        assertTrue("tmp.txt" in TempCleaner.IPC_TEMP_FILES)
        assertTrue("mask.txt" in TempCleaner.IPC_TEMP_FILES)
        assertTrue("ultrafix.txt" in TempCleaner.IPC_TEMP_FILES)
    }
}
