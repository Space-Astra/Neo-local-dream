package io.github.xororz.localdream.ui.screens.customdit

import io.github.xororz.localdream.data.storage.SharedBlobRecord
import io.github.xororz.localdream.ui.screens.DitSlotSource

/** Validation issue shown under the custom DiT model name field. */
enum class CustomDitNameError {
    RESERVED,
    DUPLICATE,
}

/**
 * Pure helpers backing the custom DiT assembly dialog. Kept Android-free so
 * name derivation, validation, slot matching and the assembly step plan stay
 * unit-testable on the JVM.
 */
object CustomDitModelRules {
    const val DEFAULT_DIT_KIND: String = "zimage"

    const val LLM_SHARED_FILE: String = "llm.gguf"
    const val VISION_SHARED_FILE: String = "llm_vision.gguf"
    const val VAE_SHARED_FILE: String = "vae.safetensors"
    const val TOKENIZER_SHARED_FILE: String = "tokenizer.json"

    /** Strips spaces from the entered name, matching the model directory id. */
    fun deriveModelId(modelName: String): String = modelName.replace(" ", "")

    /** Reserved ids take precedence over duplicate ids; empty ids have no error. */
    fun resolveNameError(
        modelName: String,
        existingIds: Set<String>,
        isReservedId: (String) -> Boolean,
    ): CustomDitNameError? {
        val derivedId = deriveModelId(modelName)
        if (derivedId.isEmpty()) return null
        return when {
            isReservedId(derivedId) -> CustomDitNameError.RESERVED
            derivedId in existingIds -> CustomDitNameError.DUPLICATE
            else -> null
        }
    }

    /** Confirm is enabled only with a free non-empty name and every required slot. */
    fun canAssemble(
        modelName: String,
        nameError: CustomDitNameError?,
        hasDitWeight: Boolean,
        hasLlm: Boolean,
        hasVae: Boolean,
        hasTokenizer: Boolean,
        needsVision: Boolean,
        hasVision: Boolean,
    ): Boolean = deriveModelId(modelName).isNotEmpty() &&
        nameError == null &&
        hasDitWeight &&
        hasLlm &&
        hasVae &&
        hasTokenizer &&
        (!needsVision || hasVision)

    /** Shared blobs reusable for a slot are matched by their canonical file name. */
    fun matchingSharedBlobs(
        sharedBlobs: List<SharedBlobRecord>,
        expectedFileName: String,
    ): List<SharedBlobRecord> = sharedBlobs.filter { it.fileName == expectedFileName }

    /** True when [source] already reuses the shared blob identified by [sharedKey]. */
    fun isSharedBlobSelected(source: DitSlotSource?, sharedKey: String): Boolean = (source as? DitSlotSource.SharedBlob)?.record?.sharedKey == sharedKey

    /**
     * Ordered target-file steps for assembly: DiT weight, LLM, optional vision
     * projector, VAE, tokenizer. Generic so the plan can be tested without Uri.
     */
    fun <T> buildAssemblySlots(
        ditWeightFileName: String,
        ditWeight: T,
        llm: T,
        llmVision: T?,
        vae: T,
        tokenizer: T,
    ): List<Pair<String, T>> = buildList {
        add(ditWeightFileName to ditWeight)
        add(LLM_SHARED_FILE to llm)
        llmVision?.let { add(VISION_SHARED_FILE to it) }
        add(VAE_SHARED_FILE to vae)
        add(TOKENIZER_SHARED_FILE to tokenizer)
    }
}
