package io.github.xororz.localdream.ui.screens.customdit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.storage.SharedBlobRecord
import io.github.xororz.localdream.ui.screens.CustomDitAssemblyHelper
import io.github.xororz.localdream.ui.screens.CustomDitAssemblyRequest
import io.github.xororz.localdream.ui.screens.DitSlotSource

/** Compose state for the custom DiT assembly dialog's name, kind and slots. */
class CustomDitDialogStateHolder {
    var modelName by mutableStateOf("")
        private set
    var ditKind by mutableStateOf(CustomDitModelRules.DEFAULT_DIT_KIND)
        private set
    var ditSlot by mutableStateOf<DitSlotSource?>(null)
        private set
    var llmSlot by mutableStateOf<DitSlotSource?>(null)
        private set
    var visionSlot by mutableStateOf<DitSlotSource?>(null)
        private set
    var vaeSlot by mutableStateOf<DitSlotSource?>(null)
        private set
    var tokenizerSlot by mutableStateOf<DitSlotSource?>(null)
        private set
    var sharedBlobs by mutableStateOf<List<SharedBlobRecord>>(emptyList())
        private set

    val needsVision: Boolean
        get() = CustomDitAssemblyHelper.requiresVisionProjector(ditKind)

    fun updateModelName(value: String) {
        modelName = value
    }

    fun selectDitKind(kind: String) {
        if (kind in CustomDitAssemblyHelper.SUPPORTED_DIT_KINDS) ditKind = kind
    }

    fun selectDitLocal(source: DitSlotSource.LocalUri) {
        ditSlot = source
    }

    fun selectDitShared(blob: SharedBlobRecord) {
        ditSlot = DitSlotSource.SharedBlob(blob)
    }

    fun selectLlmLocal(source: DitSlotSource.LocalUri) {
        llmSlot = source
    }

    fun selectLlmShared(blob: SharedBlobRecord) {
        llmSlot = DitSlotSource.SharedBlob(blob)
    }

    fun selectVisionLocal(source: DitSlotSource.LocalUri) {
        visionSlot = source
    }

    fun selectVisionShared(blob: SharedBlobRecord) {
        visionSlot = DitSlotSource.SharedBlob(blob)
    }

    fun selectVaeLocal(source: DitSlotSource.LocalUri) {
        vaeSlot = source
    }

    fun selectVaeShared(blob: SharedBlobRecord) {
        vaeSlot = DitSlotSource.SharedBlob(blob)
    }

    fun selectTokenizerLocal(source: DitSlotSource.LocalUri) {
        tokenizerSlot = source
    }

    fun selectTokenizerShared(blob: SharedBlobRecord) {
        tokenizerSlot = DitSlotSource.SharedBlob(blob)
    }

    fun updateSharedBlobs(blobs: List<SharedBlobRecord>) {
        sharedBlobs = blobs
    }

    /** Builds the request from the current slots; null until every required slot is chosen. */
    fun buildAssemblyRequest(): CustomDitAssemblyRequest? {
        val modelId = CustomDitModelRules.deriveModelId(modelName)
        if (modelId.isEmpty()) return null
        val ditWeight = ditSlot ?: return null
        val llm = llmSlot ?: return null
        val vae = vaeSlot ?: return null
        val tokenizer = tokenizerSlot ?: return null
        val vision = if (needsVision) visionSlot ?: return null else null
        return CustomDitAssemblyRequest(
            modelName = modelId,
            ditKind = ditKind,
            ditWeight = ditWeight,
            llm = llm,
            llmVision = vision,
            vae = vae,
            tokenizer = tokenizer,
        )
    }
}
