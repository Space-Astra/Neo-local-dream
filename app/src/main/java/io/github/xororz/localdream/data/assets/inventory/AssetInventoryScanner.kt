package io.github.xororz.localdream.data.assets.inventory

import android.content.Context
import io.github.xororz.localdream.LocalDreamApplication
import io.github.xororz.localdream.data.DitEngine
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.PatchScanner
import io.github.xororz.localdream.data.UpscalerModel
import io.github.xororz.localdream.data.assets.AssetFileEntry
import io.github.xororz.localdream.data.assets.AssetInventorySnapshot
import io.github.xororz.localdream.data.assets.EmbeddingAssetItem
import io.github.xororz.localdream.data.assets.LoraAssetItem
import io.github.xororz.localdream.data.assets.ModelAssetItem
import io.github.xororz.localdream.data.assets.ModelFamily
import io.github.xororz.localdream.data.assets.SafetensorsHeaderSniffer
import io.github.xororz.localdream.data.assets.StorageOverview
import io.github.xororz.localdream.data.assets.UpscalerAssetItem
import io.github.xororz.localdream.data.storage.SharedComponentStore
import io.github.xororz.localdream.utils.TempCleaner
import java.io.File

internal class AssetInventoryScanner(private val context: Context) {
    fun listModelFiles(modelId: String): Pair<List<AssetFileEntry>, Long> {
        val modelDir = File(Model.getModelsDir(context), modelId)
        if (!modelDir.isDirectory) return emptyList<AssetFileEntry>() to 0L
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
        return files to cacheBytes
    }

    suspend fun buildSnapshot(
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
            val isUpscalerDir = AssetInventoryRules.isUpscalerDirectory(
                id = id,
                knownUpscalerIds = upscalerIds,
                hasUpscalerFile = File(dir, Model.UPSCALER_FILE_NAME).isFile,
                hasUpscalerMnnFile = File(dir, Model.UPSCALER_MNN_FILE_NAME).isFile,
            )
            if (isUpscalerDir) {
                totalUpscalersBytes += directorySize(dir)
                return@forEach
            }
            val children = dir.listFiles().orEmpty()
            if (children.isEmpty()) return@forEach

            val cacheDir = File(dir, "cache")
            val cacheBytes = if (cacheDir.isDirectory) directorySize(cacheDir) else 0L
            val fullBytes = directorySize(dir)
            val weightsBytes = AssetInventoryRules.weightsBytes(fullBytes, cacheBytes)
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
        val embeddingFiles = if (embeddingsDir.isDirectory) {
            embeddingsDir.listFiles().orEmpty()
                .filter { AssetInventoryRules.isSafetensorsFile(it.name, it.isFile) }
        } else {
            emptyList()
        }
        val embeddingAssets = AssetInventoryRules.sortEmbeddings(embeddingFiles) { it.name }
            .map { file ->
                EmbeddingAssetItem(
                    file = file,
                    triggerWord = file.nameWithoutExtension,
                    sizeBytes = file.length(),
                    arch = SafetensorsHeaderSniffer.sniffEmbeddingArch(file),
                )
            }
        val embeddingsBytes = embeddingAssets.sumOf { it.sizeBytes }

        val lorasDir = ModelStorage.lorasDir(context)
        val loraFiles = if (lorasDir.isDirectory) {
            lorasDir.listFiles().orEmpty()
                .filter { AssetInventoryRules.isSafetensorsFile(it.name, it.isFile) }
        } else {
            emptyList()
        }
        val loraAssets = AssetInventoryRules.sortLorasByNewest(loraFiles) { it.lastModified() }
            .map { file ->
                LoraAssetItem(
                    file = file,
                    displayName = file.nameWithoutExtension,
                    sizeBytes = file.length(),
                    lastModified = file.lastModified(),
                )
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

    fun clearAppImageCache(): Long {
        var total = 0L
        val coilDir = File(context.cacheDir, LocalDreamApplication.IMAGE_CACHE_DIR)
        if (coilDir.exists()) {
            val bytes = directorySize(coilDir)
            if (coilDir.deleteRecursively()) total += bytes
        }
        context.cacheDir.listFiles { file ->
            AssetInventoryRules.isUpscaledTempFile(file.name, file.isFile)
        }?.forEach { file ->
            val len = file.length()
            if (file.delete()) total += len
        }
        return total
    }

    private fun computeAppImageCacheBytes(): Long {
        var bytes = directorySize(File(context.cacheDir, LocalDreamApplication.IMAGE_CACHE_DIR))
        context.cacheDir.listFiles { file ->
            AssetInventoryRules.isUpscaledTempFile(file.name, file.isFile)
        }?.forEach { bytes += it.length() }
        return bytes
    }

    private fun resolveFamily(model: Model?, dir: File): ModelFamily {
        val hasDitMarker = File(dir, "ZIMAGE").isFile || File(dir, "KLEIN").isFile ||
            File(dir, "QWEN_IMAGE_2_1").isFile || File(dir, "KREA_2_TURBO").isFile
        return AssetInventoryRules.resolveModelFamily(
            modelIsDit = model?.isDit == true,
            modelIsAnima = model?.isAnima == true,
            modelIsSdxl = model?.isSdxl == true,
            hasDitMarker = hasDitMarker,
            hasAnimaMarker = File(dir, "ANIMA").isFile,
            hasSdxlMarker = File(dir, "SDXL").isFile,
        )
    }

    private fun resolveBackendLabel(model: Model?, dir: File): String = AssetInventoryRules.resolveBackendLabel(
        modelIsDit = model?.isDit == true,
        modelIsAnima = model?.isAnima == true,
        modelIsSdxl = model?.isSdxl == true,
        modelRunsOnCpu = model?.runOnCpu == true,
        hasConvrotDit = File(dir, DitEngine.CONVROT_DIT).isFile,
        hasUnetMnn = File(dir, "unet.mnn").isFile,
    )

    companion object {
        fun directorySize(dir: File): Long {
            if (!dir.exists()) return 0L
            if (dir.isFile) return dir.length()
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
    }
}
