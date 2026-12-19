package io.github.xororz.localdream.ui.screens.customdit

import io.github.xororz.localdream.data.storage.SharedBlobRecord
import io.github.xororz.localdream.ui.screens.DitSlotSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomDitModelRulesTest {
    private fun blob(sharedKey: String, fileName: String): SharedBlobRecord = SharedBlobRecord(
        sharedKey = sharedKey,
        fileName = fileName,
        sizeBytes = 1024L,
        sourceRemote = "https://example.invalid/model",
    )

    @Test
    fun deriveModelId_stripsAllSpaces() {
        assertEquals("mymodel", CustomDitModelRules.deriveModelId("my model"))
        assertEquals("ab", CustomDitModelRules.deriveModelId("  a b "))
        assertEquals("", CustomDitModelRules.deriveModelId(""))
        assertEquals("", CustomDitModelRules.deriveModelId("   "))
        assertEquals("model_v1", CustomDitModelRules.deriveModelId("model_v1"))
    }

    @Test
    fun resolveNameError_returnsNullForEmptyDerivedIdWithoutCheckingReserved() {
        var reservedChecked = false
        val error = CustomDitModelRules.resolveNameError(
            modelName = "   ",
            existingIds = setOf(""),
            isReservedId = {
                reservedChecked = true
                true
            },
        )
        assertNull(error)
        assertFalse(reservedChecked)
    }

    @Test
    fun resolveNameError_prefersReservedOverDuplicate() {
        assertEquals(
            CustomDitNameError.RESERVED,
            CustomDitModelRules.resolveNameError(
                modelName = "anything v5",
                existingIds = setOf("anythingv5"),
                isReservedId = { it == "anythingv5" },
            ),
        )
        assertEquals(
            CustomDitNameError.DUPLICATE,
            CustomDitModelRules.resolveNameError(
                modelName = "my model",
                existingIds = setOf("mymodel"),
                isReservedId = { false },
            ),
        )
        assertNull(
            CustomDitModelRules.resolveNameError(
                modelName = "fresh model",
                existingIds = setOf("mymodel"),
                isReservedId = { false },
            ),
        )
    }

    @Test
    fun resolveNameError_matchesDerivedIdAgainstExistingIds() {
        val error = CustomDitModelRules.resolveNameError(
            modelName = "my model",
            existingIds = setOf("mymodel"),
            isReservedId = { false },
        )
        assertEquals(CustomDitNameError.DUPLICATE, error)
    }

    @Test
    fun canAssemble_requiresNameAndAllBaseSlots() {
        fun assemble(
            modelName: String = "my model",
            nameError: CustomDitNameError? = null,
            hasDitWeight: Boolean = true,
            hasLlm: Boolean = true,
            hasVae: Boolean = true,
            hasTokenizer: Boolean = true,
            needsVision: Boolean = false,
            hasVision: Boolean = false,
        ): Boolean = CustomDitModelRules.canAssemble(
            modelName = modelName,
            nameError = nameError,
            hasDitWeight = hasDitWeight,
            hasLlm = hasLlm,
            hasVae = hasVae,
            hasTokenizer = hasTokenizer,
            needsVision = needsVision,
            hasVision = hasVision,
        )

        assertTrue(assemble())
        assertFalse(assemble(modelName = ""))
        assertFalse(assemble(modelName = "   "))
        assertFalse(assemble(nameError = CustomDitNameError.RESERVED))
        assertFalse(assemble(nameError = CustomDitNameError.DUPLICATE))
        assertFalse(assemble(hasDitWeight = false))
        assertFalse(assemble(hasLlm = false))
        assertFalse(assemble(hasVae = false))
        assertFalse(assemble(hasTokenizer = false))
    }

    @Test
    fun canAssemble_requiresVisionOnlyForVisionKinds() {
        fun assemble(needsVision: Boolean, hasVision: Boolean): Boolean = CustomDitModelRules.canAssemble(
            modelName = "my_model",
            nameError = null,
            hasDitWeight = true,
            hasLlm = true,
            hasVae = true,
            hasTokenizer = true,
            needsVision = needsVision,
            hasVision = hasVision,
        )

        assertTrue(assemble(needsVision = false, hasVision = false))
        assertTrue(assemble(needsVision = true, hasVision = true))
        assertFalse(assemble(needsVision = true, hasVision = false))
    }

    @Test
    fun matchingSharedBlobs_filtersByExactCanonicalFileName() {
        val blobs = listOf(
            blob("llm-a", "llm.gguf"),
            blob("vision-a", "llm_vision.gguf"),
            blob("llm-b", "llm.gguf"),
            blob("vae-a", "vae.safetensors"),
            blob("tokenizer-a", "tokenizer.json"),
            blob("other", "llm.gguf.bak"),
        )

        assertEquals(
            listOf("llm-a", "llm-b"),
            CustomDitModelRules.matchingSharedBlobs(blobs, "llm.gguf").map { it.sharedKey },
        )
        assertEquals(
            listOf("vision-a"),
            CustomDitModelRules.matchingSharedBlobs(blobs, "llm_vision.gguf").map { it.sharedKey },
        )
        assertEquals(
            listOf("vae-a"),
            CustomDitModelRules.matchingSharedBlobs(blobs, "vae.safetensors").map { it.sharedKey },
        )
        assertEquals(
            listOf("tokenizer-a"),
            CustomDitModelRules.matchingSharedBlobs(blobs, "tokenizer.json").map { it.sharedKey },
        )
        assertTrue(CustomDitModelRules.matchingSharedBlobs(blobs, "missing.bin").isEmpty())
    }

    @Test
    fun isSharedBlobSelected_comparesSharedKeyOfSharedSourcesOnly() {
        val record = blob("llm-a", "llm.gguf")
        val source: DitSlotSource = DitSlotSource.SharedBlob(record)

        assertFalse(CustomDitModelRules.isSharedBlobSelected(null, "llm-a"))
        assertTrue(CustomDitModelRules.isSharedBlobSelected(source, "llm-a"))
        assertFalse(CustomDitModelRules.isSharedBlobSelected(source, "llm-b"))
    }

    @Test
    fun buildAssemblySlots_ordersBaseSlotsWithoutVision() {
        val slots = CustomDitModelRules.buildAssemblySlots(
            ditWeightFileName = "dit.gguf",
            ditWeight = "dit-src",
            llm = "llm-src",
            llmVision = null,
            vae = "vae-src",
            tokenizer = "tok-src",
        )

        assertEquals(
            listOf(
                "dit.gguf" to "dit-src",
                "llm.gguf" to "llm-src",
                "vae.safetensors" to "vae-src",
                "tokenizer.json" to "tok-src",
            ),
            slots,
        )
    }

    @Test
    fun buildAssemblySlots_insertsVisionProjectorBetweenLlmAndVae() {
        val slots = CustomDitModelRules.buildAssemblySlots(
            ditWeightFileName = "dit.safetensors",
            ditWeight = "dit-src",
            llm = "llm-src",
            llmVision = "vision-src",
            vae = "vae-src",
            tokenizer = "tok-src",
        )

        assertEquals(
            listOf(
                "dit.safetensors" to "dit-src",
                "llm.gguf" to "llm-src",
                "llm_vision.gguf" to "vision-src",
                "vae.safetensors" to "vae-src",
                "tokenizer.json" to "tok-src",
            ),
            slots,
        )
    }
}
