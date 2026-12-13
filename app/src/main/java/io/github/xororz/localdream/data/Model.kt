package io.github.xororz.localdream.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.catalog.CatalogComponent
import io.github.xororz.localdream.data.catalog.CatalogModelEntry
import io.github.xororz.localdream.data.catalog.CatalogUpscalerEntry
import io.github.xororz.localdream.data.catalog.CatalogVariant
import io.github.xororz.localdream.data.catalog.ModelCatalogParser
import io.github.xororz.localdream.data.catalog.ModelCatalogRepository
import io.github.xororz.localdream.data.catalog.SocGate
import io.github.xororz.localdream.data.storage.SharedComponentStore
import io.github.xororz.localdream.service.ModelDownloadService
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Immutable
data class Resolution(val width: Int, val height: Int) {
    val isSquare: Boolean get() = width == height

    override fun toString(): String = if (isSquare) {
        "$width×$width"
    } else {
        "$width×$height"
    }
}

object PatchScanner {
    private val squarePatchPattern = Regex("""^(\d+)\.patch$""")
    private val rectangularPatchPattern = Regex("""^(\d+)x(\d+)\.patch$""")

    fun scanAvailableResolutions(context: Context, modelId: String): List<Resolution> {
        val modelDir = File(Model.getModelsDir(context), modelId)
        if (!modelDir.exists() || !modelDir.isDirectory) {
            return emptyList()
        }

        val resolutions = mutableListOf<Resolution>()

        modelDir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach

            squarePatchPattern.matchEntire(file.name)?.let { match ->
                val size = match.groupValues[1].toIntOrNull()
                if (size != null && size > 0) {
                    resolutions.add(Resolution(size, size))
                }
            }

            rectangularPatchPattern.matchEntire(file.name)?.let { match ->
                val width = match.groupValues[1].toIntOrNull()
                val height = match.groupValues[2].toIntOrNull()
                if (width != null && height != null && width > 0 && height > 0) {
                    resolutions.add(Resolution(width, height))
                }
            }
        }

        return resolutions.distinct().sortedBy { it.width * it.height }
    }
}

private fun getDeviceSoc(): String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    Build.SOC_MODEL
} else {
    "CPU"
}

@Immutable
data class DownloadProgress(val progress: Float, val downloadedBytes: Long, val totalBytes: Long)

val chipsetModelSuffixes = mapOf(
    "SM8475" to "8gen1",
    "SM8450" to "8gen1",
    "SM8550" to "8gen2",
    "SM8550P" to "8gen2",
    "QCS8550" to "8gen2",
    "QCM8550" to "8gen2",
    "SM8650" to "8gen2",
    "SM8650P" to "8gen2",
    "SM8750" to "8gen2",
    "SM8750P" to "8gen2",
    "SM8850" to "8gen2",
    "SM8850P" to "8gen2",
    "SM8735" to "8gen2",
    "SM8845" to "8gen2",
    "SM8950" to "8gen2",
    "SM8975" to "8gen2",
)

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
            val soc = getDeviceSoc()
            return getChipsetSuffix(soc) != null
        }

        fun isQualcommDevice(): Boolean {
            val soc = getDeviceSoc().uppercase()
            val prefixes = listOf(
                "SM", "QCS", "QCM", "CQ", "IPQ", "SXR", "AIC", "SSG",
                "SC", "SA", "SDM", "MSM", "QRB", "X1E", "X1P",
            )
            return prefixes.any { soc.startsWith(it) }
        }

        fun getChipsetSuffix(soc: String): String? {
            if (soc in chipsetModelSuffixes) {
                return chipsetModelSuffixes[soc]
            }
            if (soc.startsWith("SM")) {
                return "min"
            }
            return null
        }

        fun getModelsDir(context: Context): File = ModelStorage.modelsDir(context)

        fun isModelDownloaded(context: Context, modelId: String, isCustom: Boolean = false): Boolean {
            if (isCustom) {
                return true
            }

            val modelDir = File(getModelsDir(context), modelId)
            if (!modelDir.exists() || !modelDir.isDirectory) {
                return false
            }

            val files = modelDir.listFiles()
            return files != null && files.isNotEmpty()
        }

        fun isDitPackageDownloaded(
            context: Context,
            modelId: String,
            ditKind: String,
            packageFiles: List<String>,
            availableVariants: Map<String, CatalogVariant> = emptyMap(),
        ): Boolean {
            val modelDir = File(getModelsDir(context), modelId)
            val marker = markerFileName(ditKind)
            if (marker.isEmpty() || !File(modelDir, marker).isFile) return false
            if (allPackageFilesPresent(modelDir, packageFiles)) return true
            return availableVariants.values.any { variant ->
                allPackageFilesPresent(modelDir, variant.files.map { it.toLegacyPackagePair() })
            }
        }

        private fun allPackageFilesPresent(modelDir: File, packageFiles: List<String>): Boolean {
            if (packageFiles.isEmpty()) return false
            return packageFiles.all { entry ->
                val remote = entry.substringBefore('|')
                val local = entry.substringAfter('|', remote.substringAfterLast('/'))
                File(modelDir, local).let { it.isFile && it.length() > 0L }
            }
        }

        fun markerFileName(ditKind: String): String = when (ditKind) {
            "zimage" -> "ZIMAGE"
            "klein" -> "KLEIN"
            "qwen21" -> "QWEN_IMAGE_2_1"
            "krea2turbo" -> "KREA_2_TURBO"
            else -> ""
        }

        // Upscalers store a single raw weight file (QNN .bin or MNN .mnn);
        // existence must match what performUpscale() actually loads, not just a
        // non-empty directory.
        const val UPSCALER_FILE_NAME = "upscaler.bin"
        const val UPSCALER_MNN_FILE_NAME = "upscaler.mnn"
        const val CUSTOM_UPSCALER_ID_PREFIX = "upscaler_custom_"

        fun resolveUpscalerFile(context: Context, upscalerId: String): File? {
            val dir = File(getModelsDir(context), upscalerId)
            val bin = File(dir, UPSCALER_FILE_NAME)
            if (bin.isFile && bin.length() > 0L) return bin
            val mnn = File(dir, UPSCALER_MNN_FILE_NAME)
            if (mnn.isFile && mnn.length() > 0L) return mnn
            return null
        }

        fun isUpscalerDownloaded(context: Context, upscalerId: String): Boolean = resolveUpscalerFile(context, upscalerId) != null
    }
}

@Immutable
data class UpscalerModel(
    val id: String,
    val name: String,
    val description: String,
    val baseUrl: String,
    val fileUri: String,
    val isDownloaded: Boolean = false,
    val isCustom: Boolean = false,
    val fileName: String = Model.UPSCALER_FILE_NAME,
    val sha256: String? = null,
    val isFromRemoteCatalog: Boolean = false,
) {
    val isMnn: Boolean get() = fileName.endsWith(".mnn", ignoreCase = true)

    fun startDownload(context: Context) {
        if (isCustom || fileUri.isEmpty()) return
        val intent = Intent(context, ModelDownloadService::class.java).apply {
            action = ModelDownloadService.ACTION_START_DOWNLOAD
            putExtra(ModelDownloadService.EXTRA_MODEL_ID, id)
            putExtra(ModelDownloadService.EXTRA_MODEL_NAME, name)
            putExtra(ModelDownloadService.EXTRA_FILE_URL, "${baseUrl.removeSuffix("/")}/$fileUri")
            putExtra(ModelDownloadService.EXTRA_IS_ZIP, false)
            putExtra(ModelDownloadService.EXTRA_MODEL_TYPE, ModelDownloadService.TYPE_UPSCALER)
            putExtra(ModelDownloadService.EXTRA_TARGET_FILE_NAME, fileName)
            if (!sha256.isNullOrBlank()) {
                putExtra(ModelDownloadService.EXTRA_EXPECTED_SHA256, sha256)
            }
        }

        context.startForegroundService(intent)
    }
}

class UpscalerRepository private constructor(private val context: Context) {
    private val generationPreferences = GenerationPreferences(context)
    private val catalogRepository = ModelCatalogRepository.getInstance(context)
    private val refreshMutex = Mutex()

    var upscalers by mutableStateOf<List<UpscalerModel>>(emptyList())
        private set

    private var isLoaded = false

    suspend fun ensureLoaded() {
        if (isLoaded) return
        refreshMutex.withLock {
            if (isLoaded) return
            val baseUrl = generationPreferences.getBaseUrl()
            upscalers = withContext(Dispatchers.IO) { initializeUpscalers(baseUrl) }
            isLoaded = true
        }
    }

    private fun initializeUpscalers(baseUrl: String): List<UpscalerModel> {
        val soc = getDeviceSoc()
        val suffix = Model.getChipsetSuffix(soc) ?: "min"
        val catalog = catalogRepository.loadMergedCatalogBlocking()
        val catalogIds = catalog.upscalers.map { it.id }.toSet()
        dynamicCatalogUpscalerIds = catalogIds

        val builtIns = catalog.upscalers.map { entry ->
            toUpscalerModel(entry, baseUrl, suffix)
        }
        return builtIns + scanCustomUpscalers(catalogIds + BUILT_IN_UPSCALER_IDS)
    }

    private fun toUpscalerModel(
        entry: CatalogUpscalerEntry,
        baseUrl: String,
        suffix: String,
    ): UpscalerModel {
        val expandedUri = ModelCatalogParser.expandChipsetPlaceholder(entry.fileUri, suffix)
        val weightFile = Model.resolveUpscalerFile(context, entry.id)
        return UpscalerModel(
            id = entry.id,
            name = catalogRepository.resolveStringResource(entry.nameResKey, entry.name),
            description = catalogRepository.resolveStringResource(entry.descriptionResKey, entry.description),
            baseUrl = baseUrl,
            fileUri = expandedUri,
            isDownloaded = weightFile != null,
            fileName = weightFile?.name ?: entry.fileName,
            sha256 = entry.sha256,
            isFromRemoteCatalog = entry.isFromRemote,
        )
    }

    private fun scanCustomUpscalers(reservedUpscalerIds: Set<String>): List<UpscalerModel> {
        val modelsDir = Model.getModelsDir(context)
        if (!modelsDir.isDirectory) return emptyList()
        val result = mutableListOf<UpscalerModel>()
        modelsDir.listFiles()?.forEach { dir ->
            if (!dir.isDirectory) return@forEach
            val id = dir.name
            if (id in reservedUpscalerIds) return@forEach
            val weightFile = Model.resolveUpscalerFile(context, id) ?: return@forEach
            val displayName = id.removePrefix(Model.CUSTOM_UPSCALER_ID_PREFIX).ifBlank { id }
            val backendTag = if (weightFile.name.endsWith(".mnn", ignoreCase = true)) {
                "MNN (CPU/GPU)"
            } else {
                "QNN (NPU)"
            }
            result += UpscalerModel(
                id = id,
                name = displayName,
                description = backendTag,
                baseUrl = "",
                fileUri = "",
                isDownloaded = true,
                isCustom = true,
                fileName = weightFile.name,
            )
        }
        return result.sortedBy { it.name.lowercase() }
    }

    // Re-read the base URL and rebuild the upscaler list so a base-URL change
    // in settings takes effect without an app restart. Mirrors
    // ModelRepository.refreshAllModels(); the singleton otherwise caches the
    // URL captured at first ensureLoaded().
    suspend fun refreshBaseUrl() {
        refreshAll()
    }

    suspend fun refreshAll() {
        refreshMutex.withLock {
            val baseUrl = generationPreferences.getBaseUrl()
            upscalers = withContext(Dispatchers.IO) { initializeUpscalers(baseUrl) }
            isLoaded = true
        }
    }

    suspend fun importCustomUpscaler(uri: Uri): Result<UpscalerModel> = withContext(Dispatchers.IO) {
        runCatching {
            val rawName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "custom_upscaler.mnn"

            val lower = rawName.lowercase()
            val targetFileName = when {
                lower.endsWith(".mnn") -> Model.UPSCALER_MNN_FILE_NAME
                lower.endsWith(".bin") -> Model.UPSCALER_FILE_NAME
                else -> throw IllegalArgumentException("Only .mnn or .bin upscaler files are supported")
            }

            val stem = rawName.substringBeforeLast('.')
                .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
                .trim('_')
                .ifBlank { "upscaler_${System.currentTimeMillis()}" }
            val modelsDir = Model.getModelsDir(context)
            var candidateId = Model.CUSTOM_UPSCALER_ID_PREFIX + stem
            var suffixIndex = 2
            while (File(modelsDir, candidateId).exists()) {
                candidateId = "${Model.CUSTOM_UPSCALER_ID_PREFIX}${stem}_$suffixIndex"
                suffixIndex++
            }

            val targetDir = File(modelsDir, candidateId).apply { mkdirs() }
            val targetFile = File(targetDir, targetFileName)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    targetFile.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Cannot open selected upscaler file")
                if (targetFile.length() <= 0L) {
                    throw IllegalStateException("Selected upscaler file is empty")
                }
            } catch (e: Exception) {
                targetDir.deleteRecursively()
                throw e
            }

            refreshAll()
            upscalers.first { it.id == candidateId }
        }
    }

    suspend fun deleteUpscaler(upscalerId: String): Boolean = withContext(Dispatchers.IO) {
        val dir = File(Model.getModelsDir(context), upscalerId)
        val deleted = !dir.exists() || dir.deleteRecursively()
        if (deleted) {
            refreshAll()
        }
        deleted
    }

    suspend fun refreshUpscalerState(upscalerId: String) {
        refreshMutex.withLock {
            val current = upscalers
            upscalers = withContext(Dispatchers.IO) {
                current.map { upscaler ->
                    if (upscaler.id == upscalerId) {
                        val weightFile = Model.resolveUpscalerFile(context, upscaler.id)
                        upscaler.copy(
                            isDownloaded = weightFile != null,
                            fileName = weightFile?.name ?: upscaler.fileName,
                        )
                    } else {
                        upscaler
                    }
                }
            }
        }
    }

    companion object {
        val BUILT_IN_UPSCALER_IDS = setOf("upscaler_anime", "upscaler_realistic")

        @Volatile
        private var dynamicCatalogUpscalerIds: Set<String> = emptySet()

        fun allReservedUpscalerIds(): Set<String> = BUILT_IN_UPSCALER_IDS + dynamicCatalogUpscalerIds

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: UpscalerRepository? = null

        fun getInstance(context: Context): UpscalerRepository = instance ?: synchronized(this) {
            instance ?: UpscalerRepository(context.applicationContext).also { instance = it }
        }
    }
}

class ModelRepository private constructor(private val context: Context) {
    private val generationPreferences = GenerationPreferences(context)
    private val catalogRepository = ModelCatalogRepository.getInstance(context)
    private val refreshMutex = Mutex()

    // Read by catalog model builders during a scan; refreshed from
    // preferences at the start of every refresh, always under refreshMutex.
    private var baseUrl = "https://huggingface.co/"
    private var variantOverrides: Map<String, String> = emptyMap()

    var models by mutableStateOf<List<Model>>(emptyList())
        private set

    // False until the first disk scan completes; lets the UI tell "still
    // loading" apart from "genuinely no models".
    var isLoaded by mutableStateOf(false)
        private set

    suspend fun ensureLoaded() {
        if (isLoaded) return
        refreshAllModels()
    }

    private fun scanCustomModels(): List<Model> {
        val modelsDir = Model.getModelsDir(context)
        val customModels = mutableListOf<Model>()

        if (modelsDir.exists() && modelsDir.isDirectory) {
            modelsDir.listFiles()?.forEach { dir ->
                if (!dir.isDirectory) return@forEach

                val modelId = dir.name
                if (isReservedModelId(modelId)) {
                    Log.w(
                        "ModelRepository",
                        "skip custom model '$modelId': id conflicts with a built-in model",
                    )
                    return@forEach
                }

                val finishedFile = File(dir, "finished")
                val npuCustomFile = File(dir, "npucustom")
                val sdxlFile = File(dir, "SDXL")
                val animaFile = File(dir, "ANIMA")
                val zImageFile = File(dir, "ZIMAGE")
                val kleinFile = File(dir, "KLEIN")
                val qwenImage21File = File(dir, "QWEN_IMAGE_2_1")
                val krea2TurboFile = File(dir, "KREA_2_TURBO")

                when {
                    zImageFile.exists() && DitEngine.isSupportedDevice() ->
                        customModels.add(createCustomModel(dir, isNpu = true, ditKind = "zimage"))

                    kleinFile.exists() && DitEngine.isSupportedDevice() ->
                        customModels.add(createCustomModel(dir, isNpu = true, ditKind = "klein"))

                    qwenImage21File.exists() && DitEngine.isSupportedDevice() ->
                        customModels.add(createCustomModel(dir, isNpu = true, ditKind = "qwen21"))

                    krea2TurboFile.exists() && DitEngine.isSupportedDevice() ->
                        customModels.add(createCustomModel(dir, isNpu = true, ditKind = "krea2turbo"))

                    animaFile.exists() ->
                        customModels.add(createCustomModel(dir, isNpu = true, isAnima = true))

                    sdxlFile.exists() ->
                        customModels.add(createCustomModel(dir, isNpu = !File(dir, "unet.mnn").exists(), isSdxl = true))

                    finishedFile.exists() ->
                        customModels.add(createCustomModel(dir, isNpu = false))

                    npuCustomFile.exists() ->
                        customModels.add(createCustomModel(dir, isNpu = true))
                }
            }
        }

        return customModels.sortedBy { it.name.lowercase() }
    }

    private fun createCustomModel(
        modelDir: File,
        isNpu: Boolean = false,
        isSdxl: Boolean = false,
        isAnima: Boolean = false,
        ditKind: String = "",
    ): Model {
        val modelId = modelDir.name
        // Imported models have no code-level defaults: config.json (if
        // bundled in the zip) wins, the generic placeholder prompts below
        // only fill what it leaves unset.
        val placeholders = ModelConfig(
            prompt = "masterpiece, best quality, a cat sat on a mat,",
            negativePrompt = "lowres, bad anatomy, bad hands, missing fingers, extra fingers, bad arms, missing legs, missing arms, poorly drawn face, bad face, fused face, cloned face, three crus, fused feet, fused thigh, extra crus, ugly fingers, horn, huge eyes, worst face, 2girl, long fingers, disconnected limbs,",
        )
        val config = ModelConfig.read(modelDir) ?: ModelConfig()

        return Model(
            id = modelId,
            name = modelId,
            description = context.getString(R.string.custom_model),
            baseUrl = "",
            generationSize = if (isSdxl || isAnima) 1024 else 512,
            approximateSize = "Custom",
            isDownloaded = true,
            configDefaults = config.withFallback(placeholders),
            runOnCpu = !isNpu,
            isCustom = true,
            isSdxl = isSdxl,
            isAnima = isAnima,
            ditKind = ditKind,
        )
    }

    private fun initializeModels(): List<Model> {
        val catalog = catalogRepository.loadMergedCatalogBlocking()
        dynamicCatalogModelIds = catalog.models.map { it.id }.toSet()

        val customModels = scanCustomModels()
        val soc = getDeviceSoc()
        val chipsetSuffix = Model.getChipsetSuffix(soc) ?: "min"
        val preferConvRot = DitEngine.usesConvRotWeights()

        val predefinedModels = catalog.models
            .filter { passesSocGate(it.socGate, soc) }
            .map { entry ->
                toModel(
                    entry = entry,
                    chipsetSuffix = chipsetSuffix,
                    preferConvRot = preferConvRot,
                    variantOverrideKey = variantOverrides[entry.id],
                )
            }

        return customModels + predefinedModels.map { applyConfigDefaults(it) }
    }

    private fun passesSocGate(gate: SocGate, soc: String): Boolean = when (gate) {
        SocGate.NONE -> true
        SocGate.DIT_8550 -> DitEngine.isSupportedDevice()
        SocGate.SDXL_8650 -> isSdxlCapableSoc(soc)
        SocGate.QUALCOMM_NPU -> Model.isQualcommDevice()
    }

    private fun toModel(
        entry: CatalogModelEntry,
        chipsetSuffix: String,
        preferConvRot: Boolean,
        variantOverrideKey: String?,
    ): Model {
        if (entry.legacyCleanupFiles.isNotEmpty()) {
            val modelDir = File(Model.getModelsDir(context), entry.id)
            if (modelDir.isDirectory) {
                entry.legacyCleanupFiles.forEach { fileName ->
                    if (ModelCatalogParser.isValidLocalFileName(fileName)) {
                        File(modelDir, fileName).delete()
                    }
                }
            }
        }

        val resolvedVariant = entry.resolveVariant(
            preferConvRot = preferConvRot,
            overrideKey = variantOverrideKey,
        )
        val packageComponents = resolvedVariant?.files.orEmpty()
        val packageFiles = packageComponents.map { it.toLegacyPackagePair() }
        val expandedFileUri = if (entry.fileUri.isNotEmpty()) {
            ModelCatalogParser.expandChipsetPlaceholder(entry.fileUri, chipsetSuffix)
        } else {
            ""
        }

        val isDownloaded = if (entry.isDit) {
            Model.isDitPackageDownloaded(
                context = context,
                modelId = entry.id,
                ditKind = entry.ditKind,
                packageFiles = packageFiles,
                availableVariants = entry.variants,
            )
        } else {
            Model.isModelDownloaded(context, entry.id, isCustom = false)
        }

        return Model(
            id = entry.id,
            name = entry.name,
            description = catalogRepository.resolveStringResource(
                entry.descriptionResKey,
                entry.description,
            ),
            baseUrl = baseUrl,
            fileUri = expandedFileUri,
            generationSize = entry.generationSize,
            approximateSize = resolvedVariant?.approximateSize ?: entry.approximateSize,
            isDownloaded = isDownloaded,
            codeDefaults = entry.defaults,
            runOnCpu = entry.runOnCpu,
            isCustom = false,
            isSdxl = entry.isSdxl,
            isAnima = entry.isAnima,
            ditKind = entry.ditKind,
            packageFiles = packageFiles,
            packageComponents = packageComponents,
            availableVariants = entry.variants,
            selectedVariantKey = resolvedVariant?.key ?: CatalogModelEntry.VARIANT_DEFAULT,
            fileSha256 = entry.fileSha256,
            isFromRemoteCatalog = entry.isFromRemote,
        )
    }

    // Load config.json shipped inside the model's downloaded files, keeping
    // any values already merged into configDefaults (e.g. the custom model
    // placeholders) as fallback.
    private fun applyConfigDefaults(model: Model): Model {
        val config = ModelConfig.read(File(Model.getModelsDir(context), model.id)) ?: return model
        return model.copy(configDefaults = config.withFallback(model.configDefaults))
    }

    private fun isSdxlCapableSoc(soc: String): Boolean = soc in setOf("SM8750", "SM8750P", "SM8850", "SM8850P", "SM8845", "SM8950", "SM8975", "SM8650")

    suspend fun refreshModelState(modelId: String) {
        refreshMutex.withLock {
            val current = models
            models = withContext(Dispatchers.IO) {
                current.map { model ->
                    if (model.id == modelId) {
                        val isDownloaded = if (model.isDit) {
                            Model.isDitPackageDownloaded(
                                context,
                                modelId,
                                model.ditKind,
                                model.packageFiles,
                                model.availableVariants,
                            )
                        } else {
                            Model.isModelDownloaded(context, modelId, model.isCustom)
                        }
                        applyConfigDefaults(
                            model.copy(isDownloaded = isDownloaded),
                        )
                    } else {
                        model
                    }
                }
            }
        }
    }

    suspend fun refreshAllModels() {
        refreshMutex.withLock {
            baseUrl = generationPreferences.getBaseUrl()
            variantOverrides = generationPreferences.getAllModelVariantOverrides()
            models = withContext(Dispatchers.IO) { initializeModels() }
            isLoaded = true
        }
    }

    companion object {
        // Static baseline IDs reserved by built-in models (safe to query even
        // before Android Context loads model_catalog.json, e.g. in unit tests).
        // Augmented dynamically by catalog entries once ModelCatalogRepository loads.
        private val RESERVED_MODEL_IDS = setOf(
            // Anima (NPU)
            "anima_base_v1_turbo", "anima_novaanime_v3_turbo", "anima_cyberrealistic_v3_turbo",
            // SDXL (NPU)
            "illustrious_v16", "illustrious_v16_dmd2", "illustrious_v17_dmd2", "animagine_v4",
            "cyber_realistic_v10", "cyber_realistic_v10_dmd2",
            // SD 1.5 NPU
            "anythingv5", "qteamix", "cuteyukimix", "absolutereality", "chilloutmix",
            // SD 1.5 CPU
            "anythingv5cpu", "qteamixcpu", "cuteyukimixcpu",
            "absoluterealitycpu", "chilloutmixcpu",
            // DiT
            "z_image_turbo", "flux2_klein_4b", "flux2_klein_9b", "qwen_image_2_1",
            "flux3_image_klein", "qwen_image_2_1_turbo", "krea_2_turbo",
            "flux2_klein_base_4b", "flux2_klein_base_9b",
        )

        @Volatile
        private var dynamicCatalogModelIds: Set<String> = emptySet()

        private fun allReservedIds(): Set<String> = RESERVED_MODEL_IDS + dynamicCatalogModelIds

        // Case-sensitive like app storage (ext4). Pass ignoreCase where the
        // models live on storage that ignores case (ModelStorage.ignoresCase):
        // there "AnythingV5" is the built-in "anythingv5" folder.
        fun isReservedModelId(id: String, ignoreCase: Boolean = false): Boolean {
            val all = allReservedIds()
            return if (ignoreCase) {
                all.any { it.equals(id, ignoreCase = true) }
            } else {
                id in all
            }
        }

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: ModelRepository? = null

        fun getInstance(context: Context): ModelRepository = instance ?: synchronized(this) {
            instance ?: ModelRepository(context.applicationContext).also { instance = it }
        }
    }
}
