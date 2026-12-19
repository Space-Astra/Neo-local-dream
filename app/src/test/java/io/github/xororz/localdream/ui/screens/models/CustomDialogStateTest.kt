package io.github.xororz.localdream.ui.screens.models

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomDialogStateTest {
    private data class FakeLoRA(val uri: String, val weight: Float = 1.0f)

    @Test
    fun isCustomModelIdReserved_stripsSpacesAndHonorsIgnoreCase() {
        assertTrue(isCustomModelIdReserved("anythingv5", ignoreCase = false))
        assertTrue(isCustomModelIdReserved("anything v5", ignoreCase = false))
        assertFalse(isCustomModelIdReserved("AnythingV5", ignoreCase = false))
        assertTrue(isCustomModelIdReserved("AnythingV5", ignoreCase = true))
        assertFalse(isCustomModelIdReserved("", ignoreCase = true))
        assertFalse(isCustomModelIdReserved("   ", ignoreCase = true))
        assertFalse(isCustomModelIdReserved("zz_custom_dialog_model", ignoreCase = true))
    }

    @Test
    fun canConfirmCustomModelImport_requiresNameFileAndFreeId() {
        assertTrue(
            canConfirmCustomModelImport(
                modelName = "my_model",
                hasSelectedFile = true,
                isIdReserved = false,
            ),
        )
        assertFalse(
            canConfirmCustomModelImport(
                modelName = "",
                hasSelectedFile = true,
                isIdReserved = false,
            ),
        )
        assertFalse(
            canConfirmCustomModelImport(
                modelName = "   ",
                hasSelectedFile = true,
                isIdReserved = false,
            ),
        )
        assertFalse(
            canConfirmCustomModelImport(
                modelName = "my_model",
                hasSelectedFile = false,
                isIdReserved = false,
            ),
        )
        assertFalse(
            canConfirmCustomModelImport(
                modelName = "my_model",
                hasSelectedFile = true,
                isIdReserved = true,
            ),
        )
    }

    @Test
    fun deriveCustomModelName_dropsLastExtensionOnly() {
        assertEquals("my_model", deriveCustomModelName("my_model.safetensors"))
        assertEquals("my.model", deriveCustomModelName("my.model.ckpt"))
        assertEquals("no_extension", deriveCustomModelName("no_extension"))
        assertEquals("", deriveCustomModelName(".bin"))
    }

    @Test
    fun deriveCustomNpuModelName_alsoDropsQnnSuffix() {
        assertEquals("qwen", deriveCustomNpuModelName("qwen_qnn_2_1.zip"))
        assertEquals("npu_model", deriveCustomNpuModelName("npu_model.bin"))
        assertEquals("my.model", deriveCustomNpuModelName("my.model_qnn.bin"))
        assertEquals("model.qnn", deriveCustomNpuModelName("model.qnn.zip"))
        assertEquals("model", deriveCustomNpuModelName("model_qnn"))
    }

    @Test
    fun cleanPickerFileName_handlesMissingAndPrimaryPaths() {
        assertEquals("Unknown file", cleanPickerFileName(null))
        assertEquals(
            "Download/model.safetensors",
            cleanPickerFileName("primary:Download/model.safetensors"),
        )
        assertEquals("msf:1234", cleanPickerFileName("msf:1234"))
        assertEquals("", cleanPickerFileName("primary:"))
        assertEquals("nested/primary:file", cleanPickerFileName("nested/primary:file"))
    }

    @Test
    fun appendLoRAIfAbsent_dedupesByUriAndKeepsInsertionOrder() {
        val initial = listOf(FakeLoRA("a"), FakeLoRA("b"))
        val appended = appendLoRAIfAbsent(initial, FakeLoRA("c")) { existing, candidate ->
            existing.uri == candidate.uri
        }
        assertEquals(listOf("a", "b", "c"), appended.map { it.uri })

        val duplicate = appendLoRAIfAbsent(appended, FakeLoRA("b", weight = 0.4f)) { existing, candidate ->
            existing.uri == candidate.uri
        }
        assertEquals(appended, duplicate)
        assertEquals(1.0f, duplicate.first { it.uri == "b" }.weight)
    }

    @Test
    fun removeLoRAAt_dropsOnlyMatchingIndex() {
        val items = listOf(FakeLoRA("a"), FakeLoRA("b"), FakeLoRA("c"))

        assertEquals(listOf("a", "c"), removeLoRAAt(items, 1).map { it.uri })
        assertEquals(items, removeLoRAAt(items, 3))
        assertEquals(items, removeLoRAAt(items, -1))
    }

    @Test
    fun updateLoRAWeightAt_updatesOnlyTargetIndex() {
        val items = listOf(FakeLoRA("a", 1.0f), FakeLoRA("b", 1.0f))

        val updated = updateLoRAWeightAt(items, 1, 0.35f) { item, weight ->
            item.copy(weight = weight)
        }
        assertEquals(1.0f, updated[0].weight)
        assertEquals(0.35f, updated[1].weight)
        assertEquals("a", updated[0].uri)
        assertEquals("b", updated[1].uri)

        val untouched = updateLoRAWeightAt(items, 5, 0.5f) { item, weight ->
            item.copy(weight = weight)
        }
        assertEquals(items, untouched)
        assertEquals(
            items,
            updateLoRAWeightAt(items, -1, 0.5f) { item, weight -> item.copy(weight = weight) },
        )
    }

    @Test
    fun sortLoraLibraryFiles_keepsOnlyFilesAndSortsCaseInsensitively() {
        val tempDir = Files.createTempDirectory("custom-dialog-state-test").toFile()
        try {
            File(tempDir, "zeta.safetensors").createNewFile()
            File(tempDir, "Alpha.SAFETENSORS").createNewFile()
            File(tempDir, "beta.safetensors").createNewFile()
            File(tempDir, "notes.txt").createNewFile()
            File(tempDir, "nested.safetensors").mkdirs()

            val sorted = sortLoraLibraryFiles(tempDir.listFiles()?.toList().orEmpty())

            assertEquals(
                listOf("Alpha.SAFETENSORS", "beta.safetensors", "zeta.safetensors"),
                sorted.map { it.name },
            )
            assertEquals(emptyList<File>(), sortLoraLibraryFiles(emptyList()))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
