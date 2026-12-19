package io.github.xororz.localdream.ui.screens.customdit

import io.github.xororz.localdream.data.storage.SharedBlobRecord
import io.github.xororz.localdream.ui.screens.DitSlotSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomDitDialogStateHolderTest {
    private fun blob(sharedKey: String, fileName: String): SharedBlobRecord = SharedBlobRecord(
        sharedKey = sharedKey,
        fileName = fileName,
        sizeBytes = 2048L,
        sourceRemote = "https://example.invalid/model",
    )

    private val ditBlob = blob("dit-a", "dit.gguf")
    private val llmBlob = blob("llm-a", "llm.gguf")
    private val visionBlob = blob("vision-a", "llm_vision.gguf")
    private val vaeBlob = blob("vae-a", "vae.safetensors")
    private val tokenBlob = blob("tok-a", "tokenizer.json")

    private fun CustomDitDialogStateHolder.fillBaseSlots() {
        selectDitShared(ditBlob)
        selectLlmShared(llmBlob)
        selectVaeShared(vaeBlob)
        selectTokenizerShared(tokenBlob)
    }

    @Test
    fun defaultsMatchDialogInitialState() {
        val holder = CustomDitDialogStateHolder()

        assertEquals("", holder.modelName)
        assertEquals("zimage", holder.ditKind)
        assertFalse(holder.needsVision)
        assertNull(holder.ditSlot)
        assertNull(holder.llmSlot)
        assertNull(holder.visionSlot)
        assertNull(holder.vaeSlot)
        assertNull(holder.tokenizerSlot)
        assertTrue(holder.sharedBlobs.isEmpty())
    }

    @Test
    fun updateModelNameStoresEnteredTextVerbatim() {
        val holder = CustomDitDialogStateHolder()

        holder.updateModelName("my model")

        assertEquals("my model", holder.modelName)
    }

    @Test
    fun selectDitKind_acceptsSupportedKindsAndTracksVisionRequirement() {
        val holder = CustomDitDialogStateHolder()

        holder.selectDitKind("klein")
        assertEquals("klein", holder.ditKind)
        assertFalse(holder.needsVision)

        holder.selectDitKind("qwen21")
        assertEquals("qwen21", holder.ditKind)
        assertTrue(holder.needsVision)

        holder.selectDitKind("krea2turbo")
        assertEquals("krea2turbo", holder.ditKind)
        assertTrue(holder.needsVision)

        holder.selectDitKind("unsupported")
        assertEquals("krea2turbo", holder.ditKind)

        holder.selectDitKind("zimage")
        assertEquals("zimage", holder.ditKind)
        assertFalse(holder.needsVision)
    }

    @Test
    fun updateSharedBlobsReplacesTheAvailableList() {
        val holder = CustomDitDialogStateHolder()
        val blobs = listOf(llmBlob, visionBlob)

        holder.updateSharedBlobs(blobs)

        assertEquals(blobs, holder.sharedBlobs)
    }

    @Test
    fun sharedSlotSelectionsAreIndependentAndReplaceable() {
        val holder = CustomDitDialogStateHolder()

        holder.selectDitShared(ditBlob)
        holder.selectLlmShared(llmBlob)
        holder.selectVisionShared(visionBlob)
        holder.selectVaeShared(vaeBlob)
        holder.selectTokenizerShared(tokenBlob)

        assertEquals(DitSlotSource.SharedBlob(ditBlob), holder.ditSlot)
        assertEquals(DitSlotSource.SharedBlob(llmBlob), holder.llmSlot)
        assertEquals(DitSlotSource.SharedBlob(visionBlob), holder.visionSlot)
        assertEquals(DitSlotSource.SharedBlob(vaeBlob), holder.vaeSlot)
        assertEquals(DitSlotSource.SharedBlob(tokenBlob), holder.tokenizerSlot)

        val replacement = blob("vae-b", "vae.safetensors")
        holder.selectVaeShared(replacement)

        assertEquals(DitSlotSource.SharedBlob(replacement), holder.vaeSlot)
        assertEquals(DitSlotSource.SharedBlob(ditBlob), holder.ditSlot)
        assertEquals(DitSlotSource.SharedBlob(tokenBlob), holder.tokenizerSlot)
    }

    @Test
    fun buildAssemblyRequest_isNullUntilNameAndBaseSlotsArePresent() {
        val holder = CustomDitDialogStateHolder()
        assertNull(holder.buildAssemblyRequest())

        holder.fillBaseSlots()
        assertNull(holder.buildAssemblyRequest())

        holder.updateModelName("   ")
        assertNull(holder.buildAssemblyRequest())

        holder.updateModelName("my model")
        assertEquals("mymodel", holder.buildAssemblyRequest()?.modelName)
    }

    @Test
    fun buildAssemblyRequest_requiresEachBaseSlot() {
        val holders = listOf(
            CustomDitDialogStateHolder().apply {
                updateModelName("model")
                selectLlmShared(llmBlob)
                selectVaeShared(vaeBlob)
                selectTokenizerShared(tokenBlob)
            },
            CustomDitDialogStateHolder().apply {
                updateModelName("model")
                selectDitShared(ditBlob)
                selectVaeShared(vaeBlob)
                selectTokenizerShared(tokenBlob)
            },
            CustomDitDialogStateHolder().apply {
                updateModelName("model")
                selectDitShared(ditBlob)
                selectLlmShared(llmBlob)
                selectTokenizerShared(tokenBlob)
            },
            CustomDitDialogStateHolder().apply {
                updateModelName("model")
                selectDitShared(ditBlob)
                selectLlmShared(llmBlob)
                selectVaeShared(vaeBlob)
            },
        )

        holders.forEach { holder -> assertNull(holder.buildAssemblyRequest()) }
    }

    @Test
    fun buildAssemblyRequest_omitsVisionForNonVisionKind() {
        val holder = CustomDitDialogStateHolder()
        holder.updateModelName("my model")
        holder.selectDitKind("klein")
        holder.fillBaseSlots()
        holder.selectVisionShared(visionBlob)

        val request = holder.buildAssemblyRequest()

        assertEquals("mymodel", request?.modelName)
        assertEquals("klein", request?.ditKind)
        assertEquals(DitSlotSource.SharedBlob(ditBlob), request?.ditWeight)
        assertEquals(DitSlotSource.SharedBlob(llmBlob), request?.llm)
        assertNull(request?.llmVision)
        assertEquals(DitSlotSource.SharedBlob(vaeBlob), request?.vae)
        assertEquals(DitSlotSource.SharedBlob(tokenBlob), request?.tokenizer)
    }

    @Test
    fun buildAssemblyRequest_requiresAndIncludesVisionForVisionKinds() {
        for (kind in listOf("qwen21", "krea2turbo")) {
            val holder = CustomDitDialogStateHolder()
            holder.updateModelName("vision model")
            holder.selectDitKind(kind)
            holder.fillBaseSlots()

            assertNull(holder.buildAssemblyRequest())

            holder.selectVisionShared(visionBlob)
            val request = holder.buildAssemblyRequest()

            assertEquals("visionmodel", request?.modelName)
            assertEquals(kind, request?.ditKind)
            assertEquals(DitSlotSource.SharedBlob(visionBlob), request?.llmVision)
            assertEquals(DitSlotSource.SharedBlob(ditBlob), request?.ditWeight)
        }
    }
}
