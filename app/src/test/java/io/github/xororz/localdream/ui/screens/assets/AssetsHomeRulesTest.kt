package io.github.xororz.localdream.ui.screens.assets

import io.github.xororz.localdream.data.assets.ModelAssetItem
import io.github.xororz.localdream.data.assets.ModelFamily
import io.github.xororz.localdream.data.assets.StorageOverview
import io.github.xororz.localdream.service.ModelDownloadService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetsHomeRulesTest {
    @Test
    fun assetsHomeTabs_keepsDisplayOrder() {
        assertEquals(
            listOf(
                AssetsHomeTab.MODELS,
                AssetsHomeTab.DOWNLOADS,
                AssetsHomeTab.UPSCALERS,
                AssetsHomeTab.ADDONS,
                AssetsHomeTab.PRESETS,
                AssetsHomeTab.STORAGE,
            ),
            assetsHomeTabs,
        )
    }

    @Test
    fun assetsHomeTabAt_mapsKnownPagesAndFallsBackToStorage() {
        assetsHomeTabs.forEachIndexed { index, tab ->
            assertEquals(tab, assetsHomeTabAt(index))
        }
        assertEquals(AssetsHomeTab.STORAGE, assetsHomeTabAt(-1))
        assertEquals(AssetsHomeTab.STORAGE, assetsHomeTabAt(assetsHomeTabs.size))
        assertEquals(AssetsHomeTab.STORAGE, assetsHomeTabAt(99))
    }

    @Test
    fun assetsHomeShouldRefreshOnDownloadState_isTrueOnlyForSuccess() {
        val inactiveStates = listOf(
            ModelDownloadService.DownloadState.Idle,
            ModelDownloadService.DownloadState.Downloading(
                modelId = "sdxl",
                progress = 0.5f,
                downloadedBytes = 50L,
                totalBytes = 100L,
            ),
            ModelDownloadService.DownloadState.Extracting("sdxl"),
            ModelDownloadService.DownloadState.Error("sdxl", "boom"),
        )
        inactiveStates.forEach { state ->
            assertFalse(assetsHomeShouldRefreshOnDownloadState(state))
        }
        assertTrue(
            assetsHomeShouldRefreshOnDownloadState(
                ModelDownloadService.DownloadState.Success("sdxl"),
            ),
        )
    }

    @Test
    fun assetsHomeStorageSegments_aggregatesAddonsAndCachesInDisplayOrder() {
        val overview = StorageOverview(
            modelsBytes = 100L,
            upscalersBytes = 50L,
            historyBytes = 25L,
            embeddingsBytes = 10L,
            lorasBytes = 15L,
            tagDictBytes = 25L,
            modelCacheBytes = 20L,
            appCacheBytes = 10L,
            cleanableTempBytes = 20L,
        )

        val segments = assetsHomeStorageSegments(overview)

        assertEquals(
            listOf(
                AssetsHomeStorageSegmentKind.MODELS,
                AssetsHomeStorageSegmentKind.UPSCALERS,
                AssetsHomeStorageSegmentKind.HISTORY,
                AssetsHomeStorageSegmentKind.ADDONS,
                AssetsHomeStorageSegmentKind.CACHES,
            ),
            segments.map { it.kind },
        )
        assertEquals(listOf(100L, 50L, 25L, 50L, 50L), segments.map { it.bytes })
        val expectedFractions = listOf(
            100f / 275f,
            50f / 275f,
            25f / 275f,
            50f / 275f,
            50f / 275f,
        )
        segments.forEachIndexed { index, segment ->
            assertEquals(expectedFractions[index], segment.fraction, 0.000001f)
            assertTrue(segment.isVisible)
        }
    }

    @Test
    fun assetsHomeStorageSegments_matchManagedTotalAfterDedupAndIncludeCleanableTemp() {
        val overview = StorageOverview(
            modelsBytes = 1000L,
            savedByDedupBytes = 250L,
            upscalersBytes = 50L,
            historyBytes = 40L,
            embeddingsBytes = 30L,
            lorasBytes = 20L,
            tagDictBytes = 10L,
            modelCacheBytes = 100L,
            appCacheBytes = 5L,
            cleanableTempBytes = 300L,
        )

        val segments = assetsHomeStorageSegments(overview)

        assertEquals(
            listOf(
                AssetsHomeStorageSegmentKind.MODELS to 750L,
                AssetsHomeStorageSegmentKind.UPSCALERS to 50L,
                AssetsHomeStorageSegmentKind.HISTORY to 40L,
                AssetsHomeStorageSegmentKind.ADDONS to 60L,
                AssetsHomeStorageSegmentKind.CACHES to 405L,
            ),
            segments.map { it.kind to it.bytes },
        )
        assertEquals(1305L, overview.totalManagedBytes)
        assertEquals(overview.totalManagedBytes, segments.sumOf { it.bytes })
        assertEquals(1.0, segments.sumOf { it.fraction.toDouble() }, 0.00001)
    }

    @Test
    fun assetsHomeStorageSegments_zeroOverview_usesFiniteFractionsAndHidesSlices() {
        val segments = assetsHomeStorageSegments(StorageOverview())

        assertEquals(5, segments.size)
        assertTrue(segments.all { it.bytes == 0L })
        assertTrue(segments.all { it.fraction == 0f })
        assertTrue(segments.none { it.isVisible })
    }

    @Test
    fun assetsHomeStorageSegment_visibilityStartsAbovePointEightPercent() {
        assertFalse(
            AssetsHomeStorageSegment(
                kind = AssetsHomeStorageSegmentKind.MODELS,
                bytes = 8L,
                fraction = 0.008f,
            ).isVisible,
        )
        assertTrue(
            AssetsHomeStorageSegment(
                kind = AssetsHomeStorageSegmentKind.MODELS,
                bytes = 9L,
                fraction = 0.009f,
            ).isVisible,
        )
        assertFalse(
            AssetsHomeStorageSegment(
                kind = AssetsHomeStorageSegmentKind.MODELS,
                bytes = 0L,
                fraction = 0f,
            ).isVisible,
        )
        assertTrue(
            AssetsHomeStorageSegment(
                kind = AssetsHomeStorageSegmentKind.MODELS,
                bytes = 100L,
                fraction = 1f,
            ).isVisible,
        )
    }

    @Test
    fun assetsHomeCanQuickClean_requiresLoadedInventoryAndTempOrImageCache() {
        val tempOnly = StorageOverview(cleanableTempBytes = 1L)
        val imageCacheOnly = StorageOverview(appCacheBytes = 1L)
        val modelCacheOnly = StorageOverview(modelCacheBytes = 4096L)
        val both = StorageOverview(cleanableTempBytes = 1L, appCacheBytes = 2L)

        assertFalse(assetsHomeCanQuickClean(isLoaded = false, overview = both))
        assertFalse(assetsHomeCanQuickClean(isLoaded = true, overview = StorageOverview()))
        assertFalse(assetsHomeCanQuickClean(isLoaded = true, overview = modelCacheOnly))
        assertTrue(assetsHomeCanQuickClean(isLoaded = true, overview = tempOnly))
        assertTrue(assetsHomeCanQuickClean(isLoaded = true, overview = imageCacheOnly))
        assertTrue(assetsHomeCanQuickClean(isLoaded = true, overview = both))
    }

    @Test
    fun assetsHomeQuickCleanFeedback_sumsFreedBytesOrReportsNothingToClean() {
        assertEquals(
            AssetsHomeQuickCleanFeedback.Freed(30L),
            assetsHomeQuickCleanFeedback(freedTempBytes = 10L, freedImageBytes = 20L),
        )
        assertEquals(
            AssetsHomeQuickCleanFeedback.Freed(1L),
            assetsHomeQuickCleanFeedback(freedTempBytes = 0L, freedImageBytes = 1L),
        )
        assertEquals(
            AssetsHomeQuickCleanFeedback.Freed(1L),
            assetsHomeQuickCleanFeedback(freedTempBytes = 1L, freedImageBytes = 0L),
        )
        assertEquals(
            AssetsHomeQuickCleanFeedback.NothingToClean,
            assetsHomeQuickCleanFeedback(freedTempBytes = 0L, freedImageBytes = 0L),
        )
    }

    @Test
    fun assetsHomeInstalledModelIds_collectsDistinctIds() {
        assertEquals(
            setOf("alpha", "beta"),
            assetsHomeInstalledModelIds(
                listOf(modelAsset("alpha"), modelAsset("beta"), modelAsset("alpha")),
            ),
        )
        assertEquals(emptySet<String>(), assetsHomeInstalledModelIds(emptyList()))
    }

    private fun modelAsset(id: String) = ModelAssetItem(
        id = id,
        displayName = "Model $id",
        family = ModelFamily.SDXL,
        backendLabel = "MNN",
        isCustom = false,
        isHealthy = true,
        weightsBytes = 1024L,
        cacheBytes = 0L,
        fileCount = 1,
        patchResolutions = emptyList(),
        hasConfigJson = true,
        model = null,
    )
}
