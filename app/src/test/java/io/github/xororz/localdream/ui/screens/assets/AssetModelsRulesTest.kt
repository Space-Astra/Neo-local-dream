package io.github.xororz.localdream.ui.screens.assets

import io.github.xororz.localdream.data.Resolution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetModelsRulesTest {
    @Test
    fun modelAssetHealth_mapsHealthyFlagToBadgeState() {
        assertEquals(ModelAssetHealth.HEALTHY, modelAssetHealth(isHealthy = true))
        assertEquals(ModelAssetHealth.INCOMPLETE, modelAssetHealth(isHealthy = false))
    }

    @Test
    fun modelAssetSummary_joinsBackendLabelAndFormattedTotalBytes() {
        assertEquals("MNN · 1.5 KB", modelAssetSummary(backendLabel = "MNN", totalBytes = 1536L))
        assertEquals("CPU · 0 B", modelAssetSummary(backendLabel = "CPU", totalBytes = 0L))
        assertEquals(
            "QNN · 2.0 MB",
            modelAssetSummary(backendLabel = "QNN", totalBytes = 2L * 1024L * 1024L),
        )
    }

    @Test
    fun modelAssetHasCache_isTrueOnlyForPositiveCacheBytes() {
        assertTrue(modelAssetHasCache(cacheBytes = 1L))
        assertTrue(modelAssetHasCache(cacheBytes = 4096L))
        assertFalse(modelAssetHasCache(cacheBytes = 0L))
        assertFalse(modelAssetHasCache(cacheBytes = -1L))
    }

    @Test
    fun modelAssetPatchSummary_returnsNullWhenEmptyAndJoinsResolutions() {
        assertNull(modelAssetPatchSummary(emptyList()))
        assertEquals("512×512", modelAssetPatchSummary(listOf(Resolution(512, 512))))
        assertEquals(
            "1024×768, 512×512",
            modelAssetPatchSummary(listOf(Resolution(1024, 768), Resolution(512, 512))),
        )
    }

    @Test
    fun modelAssetDetailSubtitle_combinesIdAndBackendLabel() {
        assertEquals(
            "ID: sdxl-anime · QNN",
            modelAssetDetailSubtitle(id = "sdxl-anime", backendLabel = "QNN"),
        )
        assertEquals(
            "ID: custom · MNN",
            modelAssetDetailSubtitle(id = "custom", backendLabel = "MNN"),
        )
    }

    @Test
    fun modelCacheClearLabel_appendsFormattedCacheSize() {
        assertEquals(
            "Clear cache (1.5 KB)",
            modelCacheClearLabel(title = "Clear cache", cacheBytes = 1536L),
        )
        assertEquals(
            "Clear cache (0 B)",
            modelCacheClearLabel(title = "Clear cache", cacheBytes = 0L),
        )
    }
}
