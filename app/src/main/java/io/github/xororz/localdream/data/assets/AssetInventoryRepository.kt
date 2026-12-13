package io.github.xororz.localdream.data.assets

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.LocalDreamApplication
import io.github.xororz.localdream.data.DitEngine
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.PatchScanner
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.data.UpscalerModel
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.data.storage.SharedComponentStore
import io.github.xororz.localdream.utils.TempCleaner
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class ModelFamily {
    DIT,
    ANIMA,
    SDXL,
    SD15,
}

@Immutable
data class StorageOverview(
    val location: ModelStorage.Location = ModelStorage.Location.INTERNAL,
    val freeBytes: Long = 0L,
    val totalVolumeBytes: Long = 0L,
    val modelsBytes: Long = 0L,
    val modelCacheBytes: Long = 0L,
    val upscalersBytes: Long = 0L,
    val historyBytes: Long = 0L,
    val embeddingsBytes: Long = 0L,
    val lorasBytes: Long = 0L,
    val tagDictBytes: Long = 0L,
    val appCacheBytes: Long = 0L,
    val cleanableTempBytes: Long = 0L,
    val sharedBlobsBytes: Long = 0L,
    val savedByDedupBytes: Long = 0L,
) {
    val totalManagedBytes: Long
        get() = (
            modelsBytes - savedByDedupBytes
            ).coerceAtLeast(0L) + modelCacheBytes + upscalersBytes + historyBytes +
            embeddingsBytes + lorasBytes + tagDictBytes + appCacheBytes

    val totalCleanableBytes: Long
        get() = cleanableTempBytes + modelCacheBytes + appCacheBytes
}

@Immutable
data class ModelAssetItem(
    val id: String,
    val displayName: String,
    val family: ModelFamily,
    val backendLabel: String,
    val isCustom: Boolean,
    val isHealthy: Boolean,
    val weightsBytes: Long,
    val cacheBytes: Long,
    val fileCount: Int,
    val patchResolutions: List<Resolution>,
    val hasConfigJson: Boolean,
    val model: Model?,
) {
    val totalBytes: Long get() = weightsBytes + cacheBytes
}

@Immutable
data class UpscalerAssetItem(
    val upscaler: UpscalerModel,
    val sizeBytes: Long,
    val backendLabel: String,
)

@Immutable
data class EmbeddingAssetItem(
    val file: File,
    val triggerWord: String,
    val sizeBytes: Long,
    val arch: EmbeddingArch,
)

@Immutable
data class LoraAssetItem(
    val file: File,
    val displayName: String,
    val sizeBytes: Long,
    val lastModified: Long,
)

@Immutable
data class AssetFileEntry(
    val file: File,
    val name: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
)

@Immutable
data class AssetInventorySnapshot(
    val isLoaded: Boolean = false,
    val scannedAtMillis: Long = 0L,
    val overview: StorageOverview = StorageOverview(),
    val models: List<ModelAssetItem> = emptyList(),
    val upscalers: List<UpscalerAssetItem> = emptyList(),
    val embeddings: List<EmbeddingAssetItem> = emptyList(),
    val loras: List<LoraAssetItem> = emptyList(),
)

/**
 * Single source of truth for on-device AI asset telemetry and management.
 * All filesystem traversal runs strictly on [Dispatchers.IO] and publishes
 * immutable snapshots via [snapshot] so Compose never reads disk sizes inline.
 */
class AssetInventoryRepository private constructor(private val context: Context) {
    private val scanMutex = Mutex()
    private val _snapshot = MutableStateFlow(AssetInventorySnapshot())
    val snapshot: StateFlow<AssetInventorySnapshot> = _snapshot.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    suspend fun ensureLoaded() {
        if (_snapshot.value.isLoaded) return
        refresh()
    }

    suspend fun refresh() {
        scanMutex.withLock {
            _isScanning.value = true
            try {
                val modelRepo = ModelRepository.getInstance(context)
                val upscalerRepo = UpscalerRepository.getInstance(context)
                modelRepo.refreshAllModels()
                upscalerRepo.refreshAll()
                val next = withContext(Dispatchers.IO) {
                    buildSnapshot(modelRepo.models, upscalerRepo.upscalers)
                }
                _snapshot.value = next
            } finally {
                _isScanning.value = false
            }
        }
    }

    suspend fun listModelFiles(modelId: String): Pair<List<AssetFileEntry>, Long> = withContext(Dispatchers.IO) {
        val modelDir = File(Model.getModelsDir(context), modelId)
        if (!modelDir.isDirectory) return@withContext emptyList<AssetFileEntry>() to 0L
        val entries = modelDir.listFiles().orEmpty()
        val cacheDir = entries.firstOrNull { it.isDirectory && it.name == "cache" }
        val cacheBytes = cacheDir?.let { directorySize(it) } ?: 0L
        val files = entries
            .filter { it.isFile }
            .sortedByDescending { it.length() }
            .map { file ->
                AssetFileEntry(
                    file = file,
                    name = file.name,
                    sizeBytes = file.length(),
                    isDirectory = false,
                )
            }
        files to cacheBytes
    }

    suspend fun deleteModelFile(file: File): Boolean = withContext(Dispatchers.IO) {
        val deleted = file.delete()
        if (deleted) refresh()
        deleted
    }

    suspend fun deleteModel(model: ModelAssetItem, keepHistory: Boolean): Boolean {
        val deleted = if (model.model != null) {
            model.model.deleteModel(context, keepHistory = keepHistory)
        } else {
            withContext(Dispatchers.IO) {
                val ok = File(Model.getModelsDir(context), model.id).deleteRecursively()
                SharedComponentStore.getInstance(context).releaseModelRefs(model.id)
                ok
            }
        }
        if (deleted) refresh()
        return deleted
    }

    suspend fun clearModelCache(modelId: String): Long {
        val freed = withContext(Dispatchers.IO) {
            val cacheDir = File(File(Model.getModelsDir(context), modelId), "cache")
            if (!cacheDir.exists()) return@withContext 0L
            val bytes = directorySize(cacheDir)
            if (cacheDir.deleteRecursively()) bytes else 0L
        }
        if (freed > 0L) refresh()
        return freed
    }

    suspend fun clearAllModelCaches(): Long {
        val freed = withContext(Dispatchers.IO) {
            var total = 0L
            val modelsDir = Model.getModelsDir(context)
            modelsDir.listFiles()?.forEach { modelDir ->
                if (!modelDir.isDirectory) return@forEach
                val cacheDir = File(modelDir, "cache")
                if (cacheDir.isDirectory) {
                    val bytes = directorySize(cacheDir)
                    if (cacheDir.deleteRecursively()) total += bytes
                }
            }
            total
        }
        if (freed > 0L) refresh()
        return freed
    }

    suspend fun clearAppImageCache(): Long {
        val freed = withContext(Dispatchers.IO) {
            var total = 0L
            val coilDir = File(context.cacheDir, LocalDreamApplication.IMAGE_CACHE_DIR)
            if (coilDir.exists()) {
                val bytes = directorySize(coilDir)
                if (coilDir.deleteRecursively()) total += bytes
            }
            context.cacheDir.listFiles { file ->
                file.isFile && file.name.startsWith("upscaled_temp_")
            }?.forEach { file ->
                val len = file.length()
                if (file.delete()) total += len
            }
            total
        }
        if (freed > 0L) refresh()
        return freed
    }

    suspend fun cleanTempFiles(): Long {
        val freed = TempCleaner.clean(context)
        refresh()
        return freed
    }

    suspend fun importEmbedding(uri: Uri): Result<File> = withContext(Dispatchers.IO) {
        val res = runCatching {
            val dir = ModelStorage.embeddingsDir(context).apply { mkdirs() }
            val fileName = resolveDisplayName(uri) ?: "embedding_${System.currentTimeMillis()}.safetensors"
            require(fileName.endsWith(".safetensors", ignoreCase = true)) {
                "Only .safetensors files are supported"
            }
            val safeName = sanitizeFileName(fileName)
            val target = File(dir, safeName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Cannot open selected file")
            target
        }
        if (res.isSuccess) refresh()
        res
    }

    suspend fun deleteEmbedding(file: File): Boolean = withContext(Dispatchers.IO) {
        val deleted = file.delete()
        if (deleted) refresh()
        deleted
    }

    suspend fun importLora(uri: Uri): Result<File> = withContext(Dispatchers.IO) {
        val res = runCatching {
            val dir = ModelStorage.lorasDir(context).apply { mkdirs() }
            val fileName = resolveDisplayName(uri) ?: "lora_${System.currentTimeMillis()}.safetensors"
            require(fileName.endsWith(".safetensors", ignoreCase = true)) {
                "Only .safetensors LoRA files are supported"
            }
            val safeName = sanitizeFileName(fileName)
            var target = File(dir, safeName)
            if (target.exists()) {
                val stem = safeName.substringBeforeLast('.')
                var idx = 2
                while (target.exists()) {
                    target = File(dir, "${stem}_$idx.safetensors")
                    idx++
                }
            }
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Cannot open selected LoRA file")
            target
        }
        if (res.isSuccess) refresh()
        res
    }

    suspend fun deleteLora(file: File): Boolean = withContext(Dispatchers.IO) {
        val deleted = file.delete()
        if (deleted) refresh()
        deleted
    }

    suspend fun importCustomUpscaler(uri: Uri): Result<UpscalerModel> {
        val res = UpscalerRepository.getInstance(context).importCustomUpscaler(uri)
        if (res.isSuccess) refresh()
        return res
    }

    suspend fun deleteUpscaler(upscalerId: String): Boolean {
        val deleted = UpscalerRepository.getInstance(context).deleteUpscaler(upscalerId)
        if (deleted) refresh()
        return deleted
    }

    private suspend fun buildSnapshot(
        allModels: List<Model>,
        allUpscalers: List<UpscalerModel>,
    ): AssetInventorySnapshot {
        val rootDir = ModelStorage.root(context)
        val modelsDir = Model.getModelsDir(context)
        val location = ModelStorage.location(context)

        val modelsById = allModels.associateBy { it.id }
        val upscalerIds = allUpscalers.map { it.id }.toSet()

        val modelAssets = mutableListOf<ModelAssetItem>()
        var totalModelWeightsBytes = 0L
        var totalModelCacheBytes = 0L
        var totalUpscalersBytes = 0L

        modelsDir.listFiles()?.forEach { dir ->
            if (!dir.isDirectory) return@forEach
            val id = dir.name
            val isUpscalerDir = id in upscalerIds ||
                id.startsWith("upscaler") ||
                File(dir, Model.UPSCALER_FILE_NAME).isFile ||
                File(dir, Model.UPSCALER_MNN_FILE_NAME).isFile
            if (isUpscalerDir) {
                totalUpscalersBytes += directorySize(dir)
                return@forEach
            }
            val children = dir.listFiles().orEmpty()
            if (children.isEmpty()) return@forEach

            val cacheDir = File(dir, "cache")
            val cacheBytes = if (cacheDir.isDirectory) directorySize(cacheDir) else 0L
            val fullBytes = directorySize(dir)
            val weightsBytes = (fullBytes - cacheBytes).coerceAtLeast(0L)
            totalModelWeightsBytes += weightsBytes
            totalModelCacheBytes += cacheBytes

            val model = modelsById[id]
            val family = resolveFamily(model, dir)
            val backendLabel = resolveBackendLabel(model, dir)
            val isHealthy = model?.isDownloaded ?: TempCleaner.isRecognizedModelEntry(dir)
            val patches = PatchScanner.scanAvailableResolutions(context, id)
            val hasConfig = File(dir, "config.json").isFile
            val fileCount = children.count { it.isFile }

            modelAssets += ModelAssetItem(
                id = id,
                displayName = model?.name ?: id,
                family = family,
                backendLabel = backendLabel,
                isCustom = model?.isCustom ?: !ModelRepository.isReservedModelId(id),
                isHealthy = isHealthy,
                weightsBytes = weightsBytes,
                cacheBytes = cacheBytes,
                fileCount = fileCount,
                patchResolutions = patches,
                hasConfigJson = hasConfig,
                model = model,
            )
        }
        modelAssets.sortByDescending { it.totalBytes }

        val upscalerAssets = allUpscalers.map { up ->
            val dir = File(modelsDir, up.id)
            val size = if (dir.isDirectory) directorySize(dir) else 0L
            UpscalerAssetItem(
                upscaler = up,
                sizeBytes = size,
                backendLabel = if (up.isMnn) "MNN" else "QNN",
            )
        }

        val embeddingsDir = ModelStorage.embeddingsDir(context)
        val embeddingAssets = if (embeddingsDir.isDirectory) {
            embeddingsDir.listFiles()
                ?.filter { it.isFile && it.extension.equals("safetensors", ignoreCase = true) }
                ?.sortedBy { it.name.lowercase(Locale.ROOT) }
                ?.map { file ->
                    EmbeddingAssetItem(
                        file = file,
                        triggerWord = file.nameWithoutExtension,
                        sizeBytes = file.length(),
                        arch = SafetensorsHeaderSniffer.sniffEmbeddingArch(file),
                    )
                }.orEmpty()
        } else {
            emptyList()
        }
        val embeddingsBytes = embeddingAssets.sumOf { it.sizeBytes }

        val lorasDir = ModelStorage.lorasDir(context)
        val loraAssets = if (lorasDir.isDirectory) {
            lorasDir.listFiles()
                ?.filter { it.isFile && it.extension.equals("safetensors", ignoreCase = true) }
                ?.sortedByDescending { it.lastModified() }
                ?.map { file ->
                    LoraAssetItem(
                        file = file,
                        displayName = file.nameWithoutExtension,
                        sizeBytes = file.length(),
                        lastModified = file.lastModified(),
                    )
                }.orEmpty()
        } else {
            emptyList()
        }
        val lorasBytes = loraAssets.sumOf { it.sizeBytes }

        val historyBytes = directorySize(File(context.filesDir, "history"))
        val tagDictBytes = directorySize(File(context.filesDir, "tagcomplete"))
        val appCacheBytes = computeAppImageCacheBytes()
        val cleanableTempBytes = TempCleaner.scan(context)
        val sharedStats = SharedComponentStore.getInstance(context).storageStats()

        val probeDir = if (rootDir.exists()) rootDir else context.filesDir
        val freeBytes = runCatching { probeDir.usableSpace }.getOrDefault(0L)
        val totalVolumeBytes = runCatching { probeDir.totalSpace }.getOrDefault(0L)

        return AssetInventorySnapshot(
            isLoaded = true,
            scannedAtMillis = System.currentTimeMillis(),
            overview = StorageOverview(
                location = location,
                freeBytes = freeBytes,
                totalVolumeBytes = totalVolumeBytes,
                modelsBytes = totalModelWeightsBytes,
                modelCacheBytes = totalModelCacheBytes,
                upscalersBytes = totalUpscalersBytes,
                historyBytes = historyBytes,
                embeddingsBytes = embeddingsBytes,
                lorasBytes = lorasBytes,
                tagDictBytes = tagDictBytes,
                appCacheBytes = appCacheBytes,
                cleanableTempBytes = cleanableTempBytes,
                sharedBlobsBytes = sharedStats.physicalBytes,
                savedByDedupBytes = sharedStats.estimatedSavedBytes,
            ),
            models = modelAssets,
            upscalers = upscalerAssets,
            embeddings = embeddingAssets,
            loras = loraAssets,
        )
    }

    private fun computeAppImageCacheBytes(): Long {
        var bytes = directorySize(File(context.cacheDir, LocalDreamApplication.IMAGE_CACHE_DIR))
        context.cacheDir.listFiles { file ->
            file.isFile && file.name.startsWith("upscaled_temp_")
        }?.forEach { bytes += it.length() }
        return bytes
    }

    private fun resolveDisplayName(uri: Uri): String? = context.contentResolver
        .query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        } ?: uri.lastPathSegment?.substringAfterLast('/')

    private fun resolveFamily(model: Model?, dir: File): ModelFamily = when {
        model?.isDit == true -> ModelFamily.DIT

        model?.isAnima == true -> ModelFamily.ANIMA

        model?.isSdxl == true -> ModelFamily.SDXL

        File(dir, "ZIMAGE").isFile || File(dir, "KLEIN").isFile ||
            File(dir, "QWEN_IMAGE_2_1").isFile || File(dir, "KREA_2_TURBO").isFile -> ModelFamily.DIT

        File(dir, "ANIMA").isFile -> ModelFamily.ANIMA

        File(dir, "SDXL").isFile -> ModelFamily.SDXL

        else -> ModelFamily.SD15
    }

    private fun resolveBackendLabel(model: Model?, dir: File): String = when {
        model?.isDit == true -> if (File(dir, DitEngine.CONVROT_DIT).isFile) "DiT · INT4" else "DiT · NPU"
        model?.isAnima == true -> "Anima · NPU"
        model?.isSdxl == true -> if (model.runOnCpu) "SDXL · MNN" else "SDXL · NPU"
        model?.runOnCpu == true -> "CPU / GPU"
        File(dir, "unet.mnn").isFile -> "MNN"
        else -> "NPU"
    }

    companion object {
        internal fun directorySize(dir: File): Long {
            if (!dir.exists()) return 0L
            if (dir.isFile) return dir.length()
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }

        internal fun sanitizeFileName(raw: String): String {
            val base = raw.substringAfterLast('/').substringAfterLast('\\')
            return base.replace(Regex("""[^\w.\- ()]"""), "_").ifBlank { "asset.safetensors" }
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val units = arrayOf("B", "KB", "MB", "GB", "TB")
            var value = bytes.toDouble()
            var unitIndex = 0
            while (value >= 1024.0 && unitIndex < units.lastIndex) {
                value /= 1024.0
                unitIndex++
            }
            return if (unitIndex == 0) {
                "$bytes B"
            } else {
                String.format(Locale.US, "%.1f %s", value, units[unitIndex])
            }
        }

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: AssetInventoryRepository? = null

        fun getInstance(context: Context): AssetInventoryRepository = instance ?: synchronized(this) {
            instance ?: AssetInventoryRepository(context.applicationContext).also { instance = it }
        }
    }
}
