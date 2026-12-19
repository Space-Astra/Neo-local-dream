package io.github.xororz.localdream.ui.screens

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import io.github.xororz.localdream.data.DitEngine
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.storage.SharedBlobRecord
import io.github.xororz.localdream.data.storage.SharedComponentStore
import io.github.xororz.localdream.ui.screens.customdit.CustomDitDialogContent
import io.github.xororz.localdream.ui.screens.customdit.CustomDitDialogFrame
import io.github.xororz.localdream.ui.screens.customdit.CustomDitDialogStateHolder
import io.github.xororz.localdream.ui.screens.customdit.CustomDitModelRules
import io.github.xororz.localdream.ui.screens.customdit.CustomDitSlotBinding
import io.github.xororz.localdream.ui.screens.customdit.DownloadModelConfirmDialogContent
import io.github.xororz.localdream.ui.screens.customdit.rememberCustomDitLocalUriPicker
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class DitSlotSource {
    data class LocalUri(val uri: Uri, val displayName: String) : DitSlotSource()
    data class SharedBlob(val record: SharedBlobRecord) : DitSlotSource()
}

data class CustomDitAssemblyRequest(
    val modelName: String,
    val ditKind: String,
    val ditWeight: DitSlotSource,
    val llm: DitSlotSource,
    val llmVision: DitSlotSource?,
    val vae: DitSlotSource,
    val tokenizer: DitSlotSource,
)

internal object CustomDitAssemblyHelper {
    val SUPPORTED_DIT_KINDS = listOf("zimage", "klein", "qwen21", "krea2turbo")

    fun requiresVisionProjector(ditKind: String): Boolean = ditKind == "qwen21" || ditKind == "krea2turbo"

    fun resolveDitWeightFileName(originalFileName: String): String {
        val lower = originalFileName.lowercase()
        return when {
            lower.endsWith(".gguf") -> "dit.gguf"
            lower.contains("convrot") || lower.contains("w4a4") || lower.contains("int4") -> DitEngine.CONVROT_DIT
            else -> "dit.safetensors"
        }
    }
}

@Composable
internal fun DownloadModelConfirmDialog(
    model: Model,
    isAnotherDownloadActive: Boolean,
    onConfirm: (variantKey: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    DownloadModelConfirmDialogContent(
        model = model,
        isAnotherDownloadActive = isAnotherDownloadActive,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun CustomDitModelDialog(
    context: Context,
    existingIds: Set<String>,
    onDismiss: () -> Unit,
    onAssemble: (CustomDitAssemblyRequest) -> Unit,
) {
    val state = remember { CustomDitDialogStateHolder() }

    LaunchedEffect(Unit) {
        val blobs = withContext(Dispatchers.IO) {
            SharedComponentStore.getInstance(context).listAvailableBlobs()
        }
        state.updateSharedBlobs(blobs)
    }

    val nameError = CustomDitModelRules.resolveNameError(
        modelName = state.modelName,
        existingIds = existingIds,
        isReservedId = { id ->
            ModelRepository.isReservedModelId(id, ModelStorage.ignoresCase(context))
        },
    )
    val canAssemble = CustomDitModelRules.canAssemble(
        modelName = state.modelName,
        nameError = nameError,
        hasDitWeight = state.ditSlot != null,
        hasLlm = state.llmSlot != null,
        hasVae = state.vaeSlot != null,
        hasTokenizer = state.tokenizerSlot != null,
        needsVision = state.needsVision,
        hasVision = state.visionSlot != null,
    )

    val pickDitLocal = rememberCustomDitLocalUriPicker(context, state::selectDitLocal)
    val pickLlmLocal = rememberCustomDitLocalUriPicker(context, state::selectLlmLocal)
    val pickVisionLocal = rememberCustomDitLocalUriPicker(context, state::selectVisionLocal)
    val pickVaeLocal = rememberCustomDitLocalUriPicker(context, state::selectVaeLocal)
    val pickTokenizerLocal = rememberCustomDitLocalUriPicker(context, state::selectTokenizerLocal)

    CustomDitDialogFrame(
        canAssemble = canAssemble,
        onConfirm = {
            val request = state.buildAssemblyRequest()
            if (request != null) onAssemble(request)
        },
        onDismiss = onDismiss,
    ) {
        CustomDitDialogContent(
            modelName = state.modelName,
            onModelNameChange = state::updateModelName,
            nameError = nameError,
            ditKind = state.ditKind,
            onDitKindSelect = state::selectDitKind,
            ditSlot = CustomDitSlotBinding(
                source = state.ditSlot,
                onPickLocal = pickDitLocal,
                onPickShared = state::selectDitShared,
            ),
            llmSlot = CustomDitSlotBinding(
                source = state.llmSlot,
                onPickLocal = pickLlmLocal,
                onPickShared = state::selectLlmShared,
            ),
            visionSlot = CustomDitSlotBinding(
                source = state.visionSlot,
                onPickLocal = pickVisionLocal,
                onPickShared = state::selectVisionShared,
            ),
            vaeSlot = CustomDitSlotBinding(
                source = state.vaeSlot,
                onPickLocal = pickVaeLocal,
                onPickShared = state::selectVaeShared,
            ),
            tokenizerSlot = CustomDitSlotBinding(
                source = state.tokenizerSlot,
                onPickLocal = pickTokenizerLocal,
                onPickShared = state::selectTokenizerShared,
            ),
            sharedBlobs = state.sharedBlobs,
            needsVision = state.needsVision,
        )
    }
}

internal suspend fun assembleCustomDitModel(
    context: Context,
    request: CustomDitAssemblyRequest,
    onProgress: (String) -> Unit,
): Result<Unit> = withContext(Dispatchers.IO) {
    val modelId = request.modelName
    val modelDir = File(Model.getModelsDir(context), modelId)
    val sharedStore = SharedComponentStore.getInstance(context)
    runCatching {
        require(!modelDir.exists()) { "Model directory already exists: $modelId" }
        modelDir.mkdirs()

        val ditFileName = when (val src = request.ditWeight) {
            is DitSlotSource.LocalUri -> CustomDitAssemblyHelper.resolveDitWeightFileName(src.displayName)
            is DitSlotSource.SharedBlob -> CustomDitAssemblyHelper.resolveDitWeightFileName(src.record.fileName)
        }
        val slots = CustomDitModelRules.buildAssemblySlots(
            ditWeightFileName = ditFileName,
            ditWeight = request.ditWeight,
            llm = request.llm,
            llmVision = request.llmVision,
            vae = request.vae,
            tokenizer = request.tokenizer,
        )

        for ((targetName, source) in slots) {
            withContext(Dispatchers.Main) { onProgress(targetName) }
            val dest = File(modelDir, targetName)
            when (source) {
                is DitSlotSource.SharedBlob -> {
                    val res = sharedStore.materializeIntoModel(
                        sharedKey = source.record.sharedKey,
                        modelId = modelId,
                        targetFile = dest,
                    )
                    if (res == null) {
                        throw IOException("Shared component missing: ${source.record.sharedKey}")
                    }
                }

                is DitSlotSource.LocalUri -> {
                    context.contentResolver.openInputStream(source.uri)?.use { input ->
                        dest.outputStream().buffered(64 * 1024).use { output ->
                            input.copyTo(output, bufferSize = 64 * 1024)
                        }
                    } ?: throw IOException("Cannot open selected file: ${source.displayName}")
                    if (dest.length() <= 0L) {
                        throw IOException("Selected file is empty: ${source.displayName}")
                    }
                }
            }
        }

        val marker = Model.markerFileName(request.ditKind)
        require(marker.isNotEmpty()) { "Unsupported DiT kind: ${request.ditKind}" }
        File(modelDir, marker).createNewFile()
        Unit
    }.onFailure {
        sharedStore.releaseModelRefs(modelId)
        modelDir.deleteRecursively()
    }
}
