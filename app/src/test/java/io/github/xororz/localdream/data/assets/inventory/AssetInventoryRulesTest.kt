package io.github.xororz.localdream.data.assets.inventory

import io.github.xororz.localdream.data.assets.ModelFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetInventoryRulesTest {
    private data class NamedItem(val id: String, val name: String)

    private data class ModifiedItem(val id: String, val modified: Long)

    @Test
    fun modelFlagsOverrideDirectoryMarkersForFamily() {
        assertEquals(
            ModelFamily.DIT,
            AssetInventoryRules.resolveModelFamily(
                modelIsDit = true,
                modelIsAnima = true,
                modelIsSdxl = true,
                hasDitMarker = false,
                hasAnimaMarker = true,
                hasSdxlMarker = true,
            ),
        )
        assertEquals(
            ModelFamily.ANIMA,
            AssetInventoryRules.resolveModelFamily(
                modelIsDit = false,
                modelIsAnima = true,
                modelIsSdxl = true,
                hasDitMarker = true,
                hasAnimaMarker = false,
                hasSdxlMarker = false,
            ),
        )
        assertEquals(
            ModelFamily.SDXL,
            AssetInventoryRules.resolveModelFamily(
                modelIsDit = false,
                modelIsAnima = false,
                modelIsSdxl = true,
                hasDitMarker = true,
                hasAnimaMarker = true,
                hasSdxlMarker = false,
            ),
        )
    }

    @Test
    fun directoryMarkersResolveFamilyWhenModelFlagsAreAbsent() {
        assertEquals(
            ModelFamily.DIT,
            AssetInventoryRules.resolveModelFamily(
                modelIsDit = false,
                modelIsAnima = false,
                modelIsSdxl = false,
                hasDitMarker = true,
                hasAnimaMarker = true,
                hasSdxlMarker = true,
            ),
        )
        assertEquals(
            ModelFamily.ANIMA,
            AssetInventoryRules.resolveModelFamily(
                modelIsDit = false,
                modelIsAnima = false,
                modelIsSdxl = false,
                hasDitMarker = false,
                hasAnimaMarker = true,
                hasSdxlMarker = true,
            ),
        )
        assertEquals(
            ModelFamily.SDXL,
            AssetInventoryRules.resolveModelFamily(
                modelIsDit = false,
                modelIsAnima = false,
                modelIsSdxl = false,
                hasDitMarker = false,
                hasAnimaMarker = false,
                hasSdxlMarker = true,
            ),
        )
        assertEquals(
            ModelFamily.SD15,
            AssetInventoryRules.resolveModelFamily(
                modelIsDit = false,
                modelIsAnima = false,
                modelIsSdxl = false,
                hasDitMarker = false,
                hasAnimaMarker = false,
                hasSdxlMarker = false,
            ),
        )
    }

    @Test
    fun backendLabelFollowsModelFlagsThenCpuAndFileSignals() {
        assertEquals(
            "DiT · INT4",
            AssetInventoryRules.resolveBackendLabel(
                modelIsDit = true,
                modelIsAnima = true,
                modelIsSdxl = true,
                modelRunsOnCpu = true,
                hasConvrotDit = true,
                hasUnetMnn = true,
            ),
        )
        assertEquals(
            "DiT · NPU",
            AssetInventoryRules.resolveBackendLabel(
                modelIsDit = true,
                modelIsAnima = false,
                modelIsSdxl = false,
                modelRunsOnCpu = true,
                hasConvrotDit = false,
                hasUnetMnn = true,
            ),
        )
        assertEquals(
            "Anima · NPU",
            AssetInventoryRules.resolveBackendLabel(
                modelIsDit = false,
                modelIsAnima = true,
                modelIsSdxl = true,
                modelRunsOnCpu = true,
                hasConvrotDit = true,
                hasUnetMnn = true,
            ),
        )
        assertEquals(
            "SDXL · MNN",
            AssetInventoryRules.resolveBackendLabel(
                modelIsDit = false,
                modelIsAnima = false,
                modelIsSdxl = true,
                modelRunsOnCpu = true,
                hasConvrotDit = true,
                hasUnetMnn = true,
            ),
        )
        assertEquals(
            "SDXL · NPU",
            AssetInventoryRules.resolveBackendLabel(
                modelIsDit = false,
                modelIsAnima = false,
                modelIsSdxl = true,
                modelRunsOnCpu = false,
                hasConvrotDit = true,
                hasUnetMnn = true,
            ),
        )
        assertEquals(
            "CPU / GPU",
            AssetInventoryRules.resolveBackendLabel(
                modelIsDit = false,
                modelIsAnima = false,
                modelIsSdxl = false,
                modelRunsOnCpu = true,
                hasConvrotDit = true,
                hasUnetMnn = true,
            ),
        )
        assertEquals(
            "MNN",
            AssetInventoryRules.resolveBackendLabel(
                modelIsDit = false,
                modelIsAnima = false,
                modelIsSdxl = false,
                modelRunsOnCpu = false,
                hasConvrotDit = true,
                hasUnetMnn = true,
            ),
        )
        assertEquals(
            "NPU",
            AssetInventoryRules.resolveBackendLabel(
                modelIsDit = false,
                modelIsAnima = false,
                modelIsSdxl = false,
                modelRunsOnCpu = false,
                hasConvrotDit = true,
                hasUnetMnn = false,
            ),
        )
    }

    @Test
    fun upscalerDirectoryMatchesKnownIdsPrefixOrMarkerFiles() {
        assertTrue(
            AssetInventoryRules.isUpscalerDirectory(
                id = "custom-x",
                knownUpscalerIds = setOf("custom-x"),
                hasUpscalerFile = false,
                hasUpscalerMnnFile = false,
            ),
        )
        assertTrue(
            AssetInventoryRules.isUpscalerDirectory(
                id = "upscaler_custom_x",
                knownUpscalerIds = emptySet(),
                hasUpscalerFile = false,
                hasUpscalerMnnFile = false,
            ),
        )
        assertTrue(
            AssetInventoryRules.isUpscalerDirectory(
                id = "my-model",
                knownUpscalerIds = emptySet(),
                hasUpscalerFile = true,
                hasUpscalerMnnFile = false,
            ),
        )
        assertTrue(
            AssetInventoryRules.isUpscalerDirectory(
                id = "my-model",
                knownUpscalerIds = emptySet(),
                hasUpscalerFile = false,
                hasUpscalerMnnFile = true,
            ),
        )
        assertFalse(
            AssetInventoryRules.isUpscalerDirectory(
                id = "my-model",
                knownUpscalerIds = setOf("other"),
                hasUpscalerFile = false,
                hasUpscalerMnnFile = false,
            ),
        )
    }

    @Test
    fun safetensorsFilterChecksCaseInsensitiveExtensionAndFileFlag() {
        assertTrue(AssetInventoryRules.isSafetensorsFile("model.safetensors", isFile = true))
        assertTrue(AssetInventoryRules.isSafetensorsFile("MODEL.SAFETENSORS", isFile = true))
        assertTrue(AssetInventoryRules.isSafetensorsFile(".safetensors", isFile = true))
        assertFalse(AssetInventoryRules.isSafetensorsFile("model.safetensors", isFile = false))
        assertFalse(AssetInventoryRules.isSafetensorsFile("model.ckpt", isFile = true))
        assertFalse(AssetInventoryRules.isSafetensorsFile("model.safetensors.tmp", isFile = true))
        assertFalse(AssetInventoryRules.isSafetensorsFile("safetensors", isFile = true))
    }

    @Test
    fun tempFileFilterMatchesOnlyUpscaledTempFiles() {
        assertTrue(AssetInventoryRules.isUpscaledTempFile("upscaled_temp_123.png", isFile = true))
        assertFalse(AssetInventoryRules.isUpscaledTempFile("upscaled_temp_123.png", isFile = false))
        assertFalse(AssetInventoryRules.isUpscaledTempFile("my_upscaled_temp_123.png", isFile = true))
        assertFalse(AssetInventoryRules.isUpscaledTempFile("upscaled_result.png", isFile = true))
    }

    @Test
    fun sortEmbeddingsUsesLowercaseNameAndKeepsTiesStable() {
        val input = listOf(
            NamedItem("first-zeta", "zeta"),
            NamedItem("first-alpha", "Alpha"),
            NamedItem("second-alpha", "alpha"),
            NamedItem("last-beta", "beta"),
        )
        val sorted = AssetInventoryRules.sortEmbeddings(input) { it.name }
        assertEquals(
            listOf("first-alpha", "second-alpha", "last-beta", "first-zeta"),
            sorted.map { it.id },
        )
        assertEquals(
            listOf("first-zeta", "first-alpha", "second-alpha", "last-beta"),
            input.map { it.id },
        )
    }

    @Test
    fun sortLorasOrdersNewestFirstAndKeepsTiesStable() {
        val input = listOf(
            ModifiedItem("old", 10L),
            ModifiedItem("new-first", 30L),
            ModifiedItem("mid", 20L),
            ModifiedItem("new-second", 30L),
        )
        val sorted = AssetInventoryRules.sortLorasByNewest(input) { it.modified }
        assertEquals(
            listOf("new-first", "new-second", "mid", "old"),
            sorted.map { it.id },
        )
        assertEquals(
            listOf("old", "new-first", "mid", "new-second"),
            input.map { it.id },
        )
    }

    @Test
    fun weightsBytesSubtractsCacheAndClampsAtZero() {
        assertEquals(800L, AssetInventoryRules.weightsBytes(fullBytes = 1000L, cacheBytes = 200L))
        assertEquals(0L, AssetInventoryRules.weightsBytes(fullBytes = 100L, cacheBytes = 100L))
        assertEquals(0L, AssetInventoryRules.weightsBytes(fullBytes = 100L, cacheBytes = 200L))
        assertEquals(0L, AssetInventoryRules.weightsBytes(fullBytes = 0L, cacheBytes = 0L))
    }

    @Test
    fun totalManagedBytesAppliesDedupClampAndSumsEveryBucket() {
        assertEquals(
            1005L,
            AssetInventoryRules.totalManagedBytes(
                modelsBytes = 1000L,
                savedByDedupBytes = 250L,
                modelCacheBytes = 100L,
                upscalersBytes = 50L,
                historyBytes = 40L,
                embeddingsBytes = 30L,
                lorasBytes = 20L,
                tagDictBytes = 10L,
                appCacheBytes = 5L,
            ),
        )
        assertEquals(
            7L,
            AssetInventoryRules.totalManagedBytes(
                modelsBytes = 1L,
                savedByDedupBytes = 100L,
                modelCacheBytes = 2L,
                upscalersBytes = 0L,
                historyBytes = 0L,
                embeddingsBytes = 0L,
                lorasBytes = 0L,
                tagDictBytes = 0L,
                appCacheBytes = 5L,
            ),
        )
        assertEquals(
            1305L,
            AssetInventoryRules.totalManagedBytes(
                modelsBytes = 1000L,
                savedByDedupBytes = 250L,
                modelCacheBytes = 100L,
                upscalersBytes = 50L,
                historyBytes = 40L,
                embeddingsBytes = 30L,
                lorasBytes = 20L,
                tagDictBytes = 10L,
                appCacheBytes = 5L,
                cleanableTempBytes = 300L,
            ),
        )
        assertEquals(
            0L,
            AssetInventoryRules.totalManagedBytes(
                modelsBytes = 0L,
                savedByDedupBytes = 0L,
                modelCacheBytes = 0L,
                upscalersBytes = 0L,
                historyBytes = 0L,
                embeddingsBytes = 0L,
                lorasBytes = 0L,
                tagDictBytes = 0L,
                appCacheBytes = 0L,
                cleanableTempBytes = -50L,
            ),
        )
    }

    @Test
    fun totalCleanableBytesSumsTempModelCacheAndAppCache() {
        assertEquals(345L, AssetInventoryRules.totalCleanableBytes(300L, 40L, 5L))
        assertEquals(0L, AssetInventoryRules.totalCleanableBytes(0L, 0L, 0L))
    }
}
