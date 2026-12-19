package io.github.xororz.localdream.data

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.data.catalog.CatalogComponent
import io.github.xororz.localdream.data.catalog.CatalogModelEntry
import io.github.xororz.localdream.data.catalog.CatalogVariant
import io.github.xororz.localdream.data.model.DeviceSoc
import io.github.xororz.localdream.data.model.ModelPackageRules
import io.github.xororz.localdream.data.model.PatchFileScanner
import io.github.xororz.localdream.data.model.SocRules
import io.github.xororz.localdream.data.model.UpscalerFiles
import io.github.xororz.localdream.data.storage.SharedComponentStore
import io.github.xororz.localdream.service.ModelDownloadService
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

typealias Resolution = io.github.xororz.localdream.data.model.Resolution
typealias DownloadProgress = io.github.xororz.localdream.data.model.DownloadProgress
typealias UpscalerModel = io.github.xororz.localdream.data.model.UpscalerModel
typealias UpscalerRepository = io.github.xororz.localdream.data.model.UpscalerRepository
typealias ModelRepository = io.github.xororz.localdream.data.model.ModelRepository

object PatchScanner {
    fun scanAvailableResolutions(context: Context, modelId: String): List<Resolution> = PatchFileScanner.scan(File(Model.getModelsDir(context), modelId))
}

val chipsetModelSuffixes: Map<String, String> = SocRules.chipsetModelSuffixes

sealed class DownloadResult {
    data object Success : DownloadResult()
    data class Error(val message: String) : DownloadResult()
    data class Progress(val progress: DownloadProgress) : DownloadResult()
}

sealed class RenameResult {
    data object Success : RenameResult()

    // Caller decides messaging; BlankName/Reserved/Exists are recoverable input
    // errors, Io means the on-disk move failed.
    enum class Reason { BlankName, Reserved, Exists, Io }
    data class Error(val reason: Reason) : RenameResult()
}

@Immutable
data class Model(
    val id: String,
    val name: String,
    val description: String,
    val baseUrl: String,
    val fileUri: String = "",
    val generationSize: Int = 512,
    val approximateSize: String = "1GB",
    val isDownloaded: Boolean = false,
    // Defaults written in code for this model; only the fields it cares about.
    val codeDefaults: ModelConfig = ModelConfig(),
    // Defaults read from config.json in the model directory, if present.
    val configDefaults: ModelConfig = ModelConfig(),
    val runOnCpu: Boolean = false,
    val isCustom: Boolean = false,
    val isSdxl: Boolean = false,
    val isAnima: Boolean = false,
    // DiT packages run by libdit_engine.so: "zimage", "klein", "qwen21" or "krea2turbo".
    val ditKind: String = "",
    // Files that make up a package downloaded file-by-file rather than as one
    // zip, as "<path under baseUrl>|<name on disk>" pairs. Used by the DiT
    // packages: they are too large to unpack from an archive on device, and
    // their parts are pulled straight from the repositories that publish them
    // instead of being rehosted.
    val packageFiles: List<String> = emptyList(),
    val packageComponents: List<CatalogComponent> = emptyList(),
    val availableVariants: Map<String, CatalogVariant> = emptyMap(),
    val selectedVariantKey: String = CatalogModelEntry.VARIANT_DEFAULT,
    val fileSha256: String? = null,
    val isFromRemoteCatalog: Boolean = false,
) {
    val isDit: Boolean get() = ditKind.isNotEmpty()

    // Per-field priority: code defaults > config.json > global defaults.
    val defaults: GenerationDefaults
        get() = codeDefaults.withFallback(configDefaults).resolve()

    // SDXL and Anima both render on a fixed 1024 canvas and reach non-1:1
    // outputs via aspect-ratio inpaint padding; the run screen treats them
    // alike for default size and aspect-ratio handling (ultrafix stays
    // SDXL-only). SD1.5 NPU/CPU use their own sizes / resolution patches.
    val usesFixedCanvas: Boolean
        get() = isSdxl || isAnima

    // These DiT models use RoPE, so the run screen uses
    // independent width/height controls instead of a fixed canvas plus padding.
    val supportsFreeResolution: Boolean
        get() = isDit

    // Backend --type value; each type implies the full model file layout.
    val backendType: String
        get() = when {
            isDit -> ditKind
            isAnima -> "anima"
            isSdxl -> if (runOnCpu) "sdxlmnn" else "sdxl"
            runOnCpu -> "sd15cpu"
            else -> "sd15npu"
        }

    fun startDownload(context: Context, variantOverrideKey: String? = null) {
        val activeVariant = if (!variantOverrideKey.isNullOrBlank()) {
            availableVariants[variantOverrideKey]
        } else {
            null
        }
        val effectiveComponents = activeVariant?.files ?: packageComponents
        val effectivePackageFiles = activeVariant?.files?.map { it.toLegacyPackagePair() } ?: packageFiles

        // A multi-file package carries its sources in packageFiles instead.
        if (isCustom || (fileUri.isEmpty() && effectivePackageFiles.isEmpty())) return

        val intent = Intent(context, ModelDownloadService::class.java).apply {
            action = ModelDownloadService.ACTION_START_DOWNLOAD
            putExtra(ModelDownloadService.EXTRA_MODEL_ID, id)
            putExtra(ModelDownloadService.EXTRA_MODEL_NAME, name)
            if (effectivePackageFiles.isNotEmpty()) {
                putExtra(ModelDownloadService.EXTRA_FILE_URL, baseUrl.removeSuffix("/"))
                putExtra(
                    ModelDownloadService.EXTRA_MODEL_TYPE,
                    ModelDownloadService.TYPE_MULTI_FILE,
                )
                putStringArrayListExtra(
                    ModelDownloadService.EXTRA_FILE_NAMES,
                    ArrayList(effectivePackageFiles),
                )
                // Written only after every file lands, so a partial download
                // is never picked up as an installed model.
                putExtra(ModelDownloadService.EXTRA_MARKER_FILE, markerFileName(ditKind))
                if (effectiveComponents.isNotEmpty()) {
                    putStringArrayListExtra(
                        ModelDownloadService.EXTRA_SHARED_KEYS,
                        ArrayList(effectiveComponents.map { it.sharedKey.orEmpty() }),
                    )
                    putStringArrayListExtra(
                        ModelDownloadService.EXTRA_FILE_SHA256S,
                        ArrayList(effectiveComponents.map { it.sha256.orEmpty() }),
                    )
                }
            } else {
                putExtra(
                    ModelDownloadService.EXTRA_FILE_URL,
                    "${baseUrl.removeSuffix("/")}/$fileUri",
                )
                putExtra(ModelDownloadService.EXTRA_IS_ZIP, fileUri.endsWith(".zip"))
                putExtra(ModelDownloadService.EXTRA_MODEL_TYPE, ModelDownloadService.TYPE_SD)
                if (!fileSha256.isNullOrBlank()) {
                    putExtra(ModelDownloadService.EXTRA_EXPECTED_SHA256, fileSha256)
                }
            }
        }

        context.startForegroundService(intent)
    }

    suspend fun deleteModel(context: Context, keepHistory: Boolean = true): Boolean = withContext(Dispatchers.IO) {
        try {
            val modelDir = File(getModelsDir(context), id)
            val generationPreferences = GenerationPreferences(context)

            if (!keepHistory) {
                HistoryManager(context).clearHistoryForModel(id)
            }
            generationPreferences.clearPreferencesForModel(id)
            PinnedModels.unpin(context, listOf(id))

            if (modelDir.exists() && modelDir.isDirectory) {
                val deleted = modelDir.deleteRecursively()
                SharedComponentStore.getInstance(context).releaseModelRefs(id)
                Log.d("Model", "Delete model $id: $deleted")
                deleted
            } else {
                SharedComponentStore.getInstance(context).releaseModelRefs(id)
                Log.d("Model", "Model does not exist: $id")
                false
            }
        } catch (e: Exception) {
            Log.e("Model", "error: ${e.message}")
            false
        }
    }

    // Rename a custom model, migrating every artifact keyed by its id: the
    // model directory, history (files + DB rows), per-model preferences and the
    // pinned list. The model directory is moved first because scanCustomModels()
    // keys off it; if that move fails nothing else is touched.
    suspend fun rename(context: Context, newName: String): RenameResult = withContext(Dispatchers.IO) {
        val newId = newName.replace(" ", "")
        when {
            newId.isEmpty() -> return@withContext RenameResult.Error(RenameResult.Reason.BlankName)

            newId == id -> return@withContext RenameResult.Success

            ModelRepository.isReservedModelId(newId, ModelStorage.ignoresCase(context)) ->
                return@withContext RenameResult.Error(RenameResult.Reason.Reserved)
        }

        val modelsDir = getModelsDir(context)
        val oldDir = File(modelsDir, id)
        val newDir = File(modelsDir, newId)
        if (!oldDir.exists()) return@withContext RenameResult.Error(RenameResult.Reason.Io)
        if (newDir.exists()) return@withContext RenameResult.Error(RenameResult.Reason.Exists)

        if (!oldDir.renameTo(newDir)) {
            return@withContext RenameResult.Error(RenameResult.Reason.Io)
        }

        // The directory move is the commit point: the model is now usable under
        // its new id. Migrate the remaining artifacts best-effort. A rare failure
        // here degrades gracefully (saved params/history may not carry over) but
        // must not be reported as a failed rename, since the model HAS been
        // renamed. Cancellation must still propagate.
        try {
            HistoryManager(context).renameModel(id, newId)
            GenerationPreferences(context).migratePreferencesForModel(id, newId)
            PinnedModels.rename(context, id, newId)
            SharedComponentStore.getInstance(context).renameModelRef(id, newId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Model", "rename post-move migration partly failed: ${e.message}")
        }
        RenameResult.Success
    }

    companion object {
        fun isDeviceSupported(): Boolean {
            val soc = DeviceSoc.current()
            return SocRules.chipsetSuffix(soc) != null
        }

        fun isQualcommDevice(): Boolean = SocRules.isQualcommSoc(DeviceSoc.current())

        fun getChipsetSuffix(soc: String): String? = SocRules.chipsetSuffix(soc)

        fun getModelsDir(context: Context): File = ModelStorage.modelsDir(context)

        fun isModelDownloaded(context: Context, modelId: String, isCustom: Boolean = false): Boolean = ModelPackageRules.isModelDownloaded(File(getModelsDir(context), modelId), isCustom)

        fun isDitPackageDownloaded(
            context: Context,
            modelId: String,
            ditKind: String,
            packageFiles: List<String>,
            availableVariants: Map<String, CatalogVariant> = emptyMap(),
        ): Boolean = ModelPackageRules.isDitPackageDownloaded(
            modelDir = File(getModelsDir(context), modelId),
            ditKind = ditKind,
            packageFiles = packageFiles,
            variantPackageFiles = availableVariants.values.map { variant ->
                variant.files.map { it.toLegacyPackagePair() }
            },
        )

        fun markerFileName(ditKind: String): String = ModelPackageRules.markerFileName(ditKind)

        // Upscalers store a single raw weight file (QNN .bin or MNN .mnn);
        // existence must match what performUpscale() actually loads, not just a
        // non-empty directory.
        const val UPSCALER_FILE_NAME = UpscalerFiles.BIN_FILE_NAME
        const val UPSCALER_MNN_FILE_NAME = UpscalerFiles.MNN_FILE_NAME
        const val CUSTOM_UPSCALER_ID_PREFIX = UpscalerFiles.CUSTOM_ID_PREFIX

        fun resolveUpscalerFile(context: Context, upscalerId: String): File? = UpscalerFiles.resolve(getModelsDir(context), upscalerId)

        fun isUpscalerDownloaded(context: Context, upscalerId: String): Boolean = resolveUpscalerFile(context, upscalerId) != null
    }
}
