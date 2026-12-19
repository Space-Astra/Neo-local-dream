package io.github.xororz.localdream.data.model

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpscalerFilesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun resolvePrefersNonEmptyBinThenNonEmptyMnn() {
        val modelsDir = tmp.newFolder("models")
        val id = "upscaler_anime"
        val dir = File(modelsDir, id).apply { mkdirs() }
        assertNull(UpscalerFiles.resolve(modelsDir, id))

        val bin = File(dir, "upscaler.bin")
        val mnn = File(dir, "upscaler.mnn")
        mnn.writeText("mnn")
        assertEquals(mnn, UpscalerFiles.resolve(modelsDir, id))

        bin.writeText("")
        assertEquals(mnn, UpscalerFiles.resolve(modelsDir, id))

        bin.writeText("bin")
        assertEquals(bin, UpscalerFiles.resolve(modelsDir, id))

        bin.writeText("")
        mnn.writeText("")
        assertNull(UpscalerFiles.resolve(modelsDir, id))
    }

    @Test
    fun targetFileNameForAcceptsMnnAndBinIgnoringCase() {
        assertEquals("upscaler.mnn", UpscalerFiles.targetFileNameFor("custom.mnn"))
        assertEquals("upscaler.mnn", UpscalerFiles.targetFileNameFor("CUSTOM.MNN"))
        assertEquals("upscaler.bin", UpscalerFiles.targetFileNameFor("weights.bin"))
        assertEquals("upscaler.bin", UpscalerFiles.targetFileNameFor("weights.BIN"))
    }

    @Test
    fun targetFileNameForRejectsUnsupportedExtensions() {
        listOf("weights.safetensors", "weights", "weights.mnn.bak", "").forEach { name ->
            val error = assertThrows(IllegalArgumentException::class.java) {
                UpscalerFiles.targetFileNameFor(name)
            }
            assertEquals("Only .mnn or .bin upscaler files are supported", error.message)
        }
    }

    @Test
    fun customStemSanitizesUnsupportedCharactersAndTrimsUnderscores() {
        assertEquals("My_Upscaler__v2", UpscalerFiles.customStem("My Upscaler (v2).mnn", "fallback"))
        assertEquals("already_clean", UpscalerFiles.customStem("already_clean.bin", "fallback"))
        assertEquals("upscaler_noext", UpscalerFiles.customStem("upscaler_noext", "fallback"))
        assertEquals("fallback", UpscalerFiles.customStem("中文名.mnn", "fallback"))
        assertEquals("fallback", UpscalerFiles.customStem(".mnn", "fallback"))
    }

    @Test
    fun uniqueCustomIdAppendsIncreasingSuffixesForExistingDirectories() {
        val modelsDir = tmp.newFolder("models")
        assertEquals("upscaler_custom_my_model", UpscalerFiles.uniqueCustomId(modelsDir, "my_model"))

        File(modelsDir, "upscaler_custom_my_model").mkdirs()
        assertEquals("upscaler_custom_my_model_2", UpscalerFiles.uniqueCustomId(modelsDir, "my_model"))

        File(modelsDir, "upscaler_custom_my_model_2").writeText("")
        assertEquals("upscaler_custom_my_model_3", UpscalerFiles.uniqueCustomId(modelsDir, "my_model"))
    }

    @Test
    fun customDisplayNameStripsPrefixAndFallsBackToFullId() {
        assertEquals("anime", UpscalerFiles.customDisplayName("upscaler_custom_anime"))
        assertEquals("my_model_2", UpscalerFiles.customDisplayName("upscaler_custom_my_model_2"))
        assertEquals("upscaler_anime", UpscalerFiles.customDisplayName("upscaler_anime"))
        assertEquals("upscaler_custom_", UpscalerFiles.customDisplayName("upscaler_custom_"))
    }

    @Test
    fun backendTagRecognizesMnnCaseInsensitively() {
        assertEquals("MNN (CPU/GPU)", UpscalerFiles.backendTag("upscaler.mnn"))
        assertEquals("MNN (CPU/GPU)", UpscalerFiles.backendTag("UPSCALER.MNN"))
        assertEquals("QNN (NPU)", UpscalerFiles.backendTag("upscaler.bin"))
        assertEquals("QNN (NPU)", UpscalerFiles.backendTag("weights"))
    }
}
