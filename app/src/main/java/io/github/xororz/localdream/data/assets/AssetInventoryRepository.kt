package io.github.xororz.localdream.data.assets

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.data.UpscalerModel
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.data.assets.inventory.AssetInventoryFormatting
import io.github.xororz.localdream.data.assets.inventory.AssetInventoryRules
import io.github.xororz.localdream.data.assets.inventory.AssetInventoryScanner
import io.github.xororz.localdream.data.storage.SharedComponentStore
import io.github.xororz.localdream.utils.TempCleaner
import java.io.File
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
        get() = AssetInventoryRules.totalManagedBytes(
            modelsBytes = modelsBytes,
            savedByDedupBytes = savedByDedupBytes,
            modelCacheBytes = modelCacheBytes,
            upscalersBytes = upscalersBytes,
            historyBytes = historyBytes,
            embeddingsBytes = embeddingsBytes,
            lorasBytes = lorasBytes,
            tagDictBytes = tagDictBytes,
            appCacheBytes = appCacheBytes,
            cleanableTempBytes = cleanableTempBytes,
        )

    val totalCleanableBytes: Long
        get() = AssetInventoryRules.totalCleanableBytes(
            cleanableTempBytes = cleanableTempBytes,
            modelCacheBytes = modelCacheBytes,
            appCacheBytes = appCacheBytes,
        )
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
    private val scanner = AssetInventoryScanner(context)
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
                    scanner.buildSnapshot(modelRepo.models, upscalerRepo.upscalers)
                }
                _snapshot.value = next
            } finally {
                _isScanning.value = false
            }
        }
    }

    suspend fun listModelFiles(modelId: String): Pair<List<AssetFileEntry>, Long> = withContext(Dispatchers.IO) {
        scanner.listModelFiles(modelId)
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
        val freed = withContext(Dispatchers.IO) { scanner.clearAppImageCache() }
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

    private fun resolveDisplayName(uri: Uri): String? = context.contentResolver
        .query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        } ?: uri.lastPathSegment?.substringAfterLast('/')

    companion object {
        internal fun directorySize(dir: File): Long = AssetInventoryScanner.directorySize(dir)

        internal fun sanitizeFileName(raw: String): String = AssetInventoryFormatting.sanitizeFileName(raw)

        fun formatBytes(bytes: Long): String = AssetInventoryFormatting.formatBytes(bytes)

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: AssetInventoryRepository? = null

        fun getInstance(context: Context): AssetInventoryRepository = instance ?: synchronized(this) {
            instance ?: AssetInventoryRepository(context.applicationContext).also { instance = it }
        }
    }
}
