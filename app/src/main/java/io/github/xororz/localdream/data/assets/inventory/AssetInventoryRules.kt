package io.github.xororz.localdream.data.assets.inventory

import io.github.xororz.localdream.data.assets.ModelFamily
import java.util.Locale

internal object AssetInventoryRules {
    fun resolveModelFamily(
        modelIsDit: Boolean,
        modelIsAnima: Boolean,
        modelIsSdxl: Boolean,
        hasDitMarker: Boolean,
        hasAnimaMarker: Boolean,
        hasSdxlMarker: Boolean,
    ): ModelFamily = when {
        modelIsDit -> ModelFamily.DIT
        modelIsAnima -> ModelFamily.ANIMA
        modelIsSdxl -> ModelFamily.SDXL
        hasDitMarker -> ModelFamily.DIT
        hasAnimaMarker -> ModelFamily.ANIMA
        hasSdxlMarker -> ModelFamily.SDXL
        else -> ModelFamily.SD15
    }

    fun resolveBackendLabel(
        modelIsDit: Boolean,
        modelIsAnima: Boolean,
        modelIsSdxl: Boolean,
        modelRunsOnCpu: Boolean,
        hasConvrotDit: Boolean,
        hasUnetMnn: Boolean,
    ): String = when {
        modelIsDit -> if (hasConvrotDit) "DiT · INT4" else "DiT · NPU"
        modelIsAnima -> "Anima · NPU"
        modelIsSdxl -> if (modelRunsOnCpu) "SDXL · MNN" else "SDXL · NPU"
        modelRunsOnCpu -> "CPU / GPU"
        hasUnetMnn -> "MNN"
        else -> "NPU"
    }

    fun isUpscalerDirectory(
        id: String,
        knownUpscalerIds: Set<String>,
        hasUpscalerFile: Boolean,
        hasUpscalerMnnFile: Boolean,
    ): Boolean = id in knownUpscalerIds ||
        id.startsWith("upscaler") ||
        hasUpscalerFile ||
        hasUpscalerMnnFile

    fun isSafetensorsFile(name: String, isFile: Boolean): Boolean = isFile && name.substringAfterLast('.', "").equals("safetensors", ignoreCase = true)

    fun isUpscaledTempFile(name: String, isFile: Boolean): Boolean = isFile && name.startsWith("upscaled_temp_")

    fun <T> sortEmbeddings(items: List<T>, nameOf: (T) -> String): List<T> = items.sortedBy { nameOf(it).lowercase(Locale.ROOT) }

    fun <T> sortLorasByNewest(items: List<T>, lastModifiedOf: (T) -> Long): List<T> = items.sortedByDescending(lastModifiedOf)

    fun weightsBytes(fullBytes: Long, cacheBytes: Long): Long = (fullBytes - cacheBytes).coerceAtLeast(0L)

    fun totalManagedBytes(
        modelsBytes: Long,
        savedByDedupBytes: Long,
        modelCacheBytes: Long,
        upscalersBytes: Long,
        historyBytes: Long,
        embeddingsBytes: Long,
        lorasBytes: Long,
        tagDictBytes: Long,
        appCacheBytes: Long,
        cleanableTempBytes: Long = 0L,
    ): Long = (modelsBytes - savedByDedupBytes).coerceAtLeast(0L) +
        modelCacheBytes + upscalersBytes + historyBytes +
        embeddingsBytes + lorasBytes + tagDictBytes + appCacheBytes + cleanableTempBytes.coerceAtLeast(0L)

    fun totalCleanableBytes(
        cleanableTempBytes: Long,
        modelCacheBytes: Long,
        appCacheBytes: Long,
    ): Long = cleanableTempBytes + modelCacheBytes + appCacheBytes
}
