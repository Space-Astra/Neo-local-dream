package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.ui.screens.GenerationParameters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunTailSectionsLogicTest {
    private fun params(width: Int = 1024, height: Int = 1024): GenerationParameters = GenerationParameters(
        steps = 8,
        cfg = 1f,
        seed = 1L,
        prompt = "prompt",
        negativePrompt = "",
        generationTime = null,
        width = width,
        height = height,
        runOnCpu = false,
    )

    private fun eligibleUpscaleParams(): GenerationParameters = params(width = 1024, height = 1024)

    private fun eligibleUltrafixParams(): GenerationParameters = params(width = 1536, height = 1536)

    private fun resultState(
        isFilterFlavor: Boolean = true,
        isRunning: Boolean = false,
        resultActionsIdle: Boolean = true,
        runOnCpu: Boolean = false,
        isRemote: Boolean = false,
        remoteHasUpscalers: Boolean = true,
        useImg2img: Boolean = true,
        isSdxl: Boolean = true,
        cfg: Float = 1f,
        canvasWidth: Int = 1024,
        canvasHeight: Int = 1024,
        params: GenerationParameters? = eligibleUpscaleParams(),
        displayedHistoryId: Long? = 42L,
        displayedFavorite: Boolean? = true,
    ): RunTailResultSectionState = resolveRunTailResultSectionState(
        isFilterFlavor = isFilterFlavor,
        isRunning = isRunning,
        resultActionsIdle = resultActionsIdle,
        runOnCpu = runOnCpu,
        isRemote = isRemote,
        remoteHasUpscalers = remoteHasUpscalers,
        useImg2img = useImg2img,
        isSdxl = isSdxl,
        cfg = cfg,
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
        params = params,
        displayedHistoryId = displayedHistoryId,
        displayedFavorite = displayedFavorite,
    )

    @Test
    fun headerContent_usesModelNameAndDescription() {
        assertEquals(
            RunTailHeaderContent(title = "SDXL Lightning", description = "Fast 4-step SDXL"),
            resolveRunTailHeaderContent("SDXL Lightning", "Fast 4-step SDXL"),
        )
    }

    @Test
    fun headerContent_fallsBackWhenModelMissing() {
        assertEquals(
            RunTailHeaderContent(title = "Running Model", description = ""),
            resolveRunTailHeaderContent(modelName = null, modelDescription = null),
        )
    }

    @Test
    fun headerContent_preservesEmptyAndPartialValues() {
        assertEquals(RunTailHeaderContent("", ""), resolveRunTailHeaderContent("", ""))

        assertEquals(
            RunTailHeaderContent(title = "Running Model", description = "kept"),
            resolveRunTailHeaderContent(modelName = null, modelDescription = "kept"),
        )
        assertEquals(
            RunTailHeaderContent(title = "kept", description = ""),
            resolveRunTailHeaderContent(modelName = "kept", modelDescription = null),
        )
    }

    @Test
    fun tabLabels_followPromptResultHistoryPagerOrder() {
        assertEquals(
            listOf("Prompt", "Result", "History"),
            runTailTabLabels(
                promptLabel = "Prompt",
                resultLabel = "Result",
                historyLabel = "History",
            ),
        )
    }

    @Test
    fun tabLabels_keepAllThreeSlotsEvenWhenResourcesAreEmpty() {
        val labels = runTailTabLabels(promptLabel = "", resultLabel = "", historyLabel = "")

        assertEquals(3, labels.size)
        assertEquals(listOf("", "", ""), labels)
    }

    @Test
    fun navigationAction_runningRequestsInterrupt() {
        assertEquals(
            RunTailNavigationAction.REQUEST_INTERRUPT,
            resolveRunTailNavigationAction(isRunning = true),
        )
    }

    @Test
    fun navigationAction_idleExitsImmediately() {
        assertEquals(RunTailNavigationAction.EXIT, resolveRunTailNavigationAction(isRunning = false))
    }

    @Test
    fun resultState_reportButtonFollowsFilterFlavor() {
        assertTrue(resultState(isFilterFlavor = true).showReportButton)
        assertFalse(resultState(isFilterFlavor = false).showReportButton)
    }

    @Test
    fun resultState_actionEnablementRequiresIdleAndNoRunningGeneration() {
        for (isRunning in listOf(false, true)) {
            for (resultActionsIdle in listOf(false, true)) {
                val state = resultState(isRunning = isRunning, resultActionsIdle = resultActionsIdle)
                val expected = !isRunning && resultActionsIdle
                val label = "isRunning=$isRunning resultActionsIdle=$resultActionsIdle"
                assertEquals(label, expected, state.upscaleEnabled)
                assertEquals(label, expected, state.ultrafixEnabled)
                assertEquals(label, expected, state.ultrafixImportEnabled)
            }
        }
    }

    @Test
    fun resultState_visibilityIsIndependentOfEnablement() {
        val runningUpscaleCandidate = resultState(
            isRunning = true,
            params = eligibleUpscaleParams(),
        )
        assertTrue(runningUpscaleCandidate.showUpscaleButton)
        assertFalse(runningUpscaleCandidate.upscaleEnabled)
        assertFalse(runningUpscaleCandidate.ultrafixEnabled)
        assertFalse(runningUpscaleCandidate.ultrafixImportEnabled)

        val runningUltrafixCandidate = resultState(
            isRunning = true,
            params = eligibleUltrafixParams(),
        )
        assertTrue(runningUltrafixCandidate.showUltrafixButton)
        assertFalse(runningUltrafixCandidate.upscaleEnabled)
        assertFalse(runningUltrafixCandidate.ultrafixEnabled)
        assertFalse(runningUltrafixCandidate.ultrafixImportEnabled)

        val idleUltrafixCandidate = resultState(
            isRunning = false,
            params = eligibleUltrafixParams(),
        )
        assertFalse(idleUltrafixCandidate.showUpscaleButton)
        assertTrue(idleUltrafixCandidate.showUltrafixButton)
        assertTrue(idleUltrafixCandidate.upscaleEnabled)
        assertTrue(idleUltrafixCandidate.ultrafixEnabled)
        assertTrue(idleUltrafixCandidate.ultrafixImportEnabled)
    }

    @Test
    fun resultState_upscaleRequiresNpuRuntimeAndAvailableRemoteUpscaler() {
        assertFalse(resultState(runOnCpu = true).showUpscaleButton)
        assertFalse(
            resultState(isRemote = true, remoteHasUpscalers = false).showUpscaleButton,
        )
        assertTrue(
            resultState(isRemote = true, remoteHasUpscalers = true).showUpscaleButton,
        )
        assertTrue(
            resultState(isRemote = false, remoteHasUpscalers = false).showUpscaleButton,
        )
        assertFalse(resultState(params = null).showUpscaleButton)
    }

    @Test
    fun resultState_upscaleIsOfferedOnlyUpTo1024PixelsOnTheLongEdge() {
        assertTrue(resultState(params = params(width = 1024, height = 1024)).showUpscaleButton)
        assertTrue(resultState(params = params(width = 1024, height = 512)).showUpscaleButton)
        assertFalse(resultState(params = params(width = 1025, height = 512)).showUpscaleButton)
        assertFalse(resultState(params = params(width = 512, height = 1025)).showUpscaleButton)
    }

    @Test
    fun resultState_ultrafixRequiresImg2imgSdxlExactCfgOneAndParams() {
        val eligible = resultState(
            cfg = 1f,
            params = eligibleUltrafixParams(),
        )
        assertTrue(eligible.showUltrafixButton)

        assertFalse(
            resultState(useImg2img = false, params = eligibleUltrafixParams()).showUltrafixButton,
        )
        assertFalse(
            resultState(isSdxl = false, params = eligibleUltrafixParams()).showUltrafixButton,
        )
        assertFalse(
            resultState(cfg = 0.9f, params = eligibleUltrafixParams()).showUltrafixButton,
        )
        assertFalse(
            resultState(cfg = 1.1f, params = eligibleUltrafixParams()).showUltrafixButton,
        )
        assertFalse(resultState(params = null).showUltrafixButton)
    }

    @Test
    fun resultState_ultrafixUsesResultPixelsAgainstTheCanvasTileWindow() {
        assertTrue(
            resultState(
                params = params(width = 1536, height = 1024),
                canvasWidth = 1024,
                canvasHeight = 1024,
            ).showUltrafixButton,
        )
        assertTrue(
            resultState(
                params = params(width = 1024, height = 1280),
                canvasWidth = 1024,
                canvasHeight = 1024,
            ).showUltrafixButton,
        )
        // Not larger than 1024 on the long edge.
        assertFalse(
            resultState(
                params = params(width = 1024, height = 1024),
                canvasWidth = 1024,
                canvasHeight = 1024,
            ).showUltrafixButton,
        )
        // Fits the long edge, but the short edge (768) is below the 1024 tile.
        assertFalse(
            resultState(
                params = params(width = 1280, height = 768),
                canvasWidth = 1024,
                canvasHeight = 1024,
            ).showUltrafixButton,
        )
        // A 2048 canvas raises the tile floor to 2048, rejecting 1536x1536.
        assertFalse(
            resultState(
                params = params(width = 1536, height = 1536),
                canvasWidth = 2048,
                canvasHeight = 1024,
            ).showUltrafixButton,
        )
        assertTrue(
            resultState(
                params = params(width = 2048, height = 2048),
                canvasWidth = 2048,
                canvasHeight = 1024,
            ).showUltrafixButton,
        )
    }

    @Test
    fun resultState_favoriteFlagIsShownOnlyWhenResultHasHistoryRow() {
        val favorite = resultState(displayedHistoryId = 7L, displayedFavorite = true).isFavorite
        assertEquals(true, favorite)

        val notFavorite = resultState(displayedHistoryId = 7L, displayedFavorite = false).isFavorite
        assertEquals(false, notFavorite)

        assertNull(resultState(displayedHistoryId = 7L, displayedFavorite = null).isFavorite)
        assertNull(resultState(displayedHistoryId = null, displayedFavorite = true).isFavorite)
        assertNull(resultState(displayedHistoryId = null, displayedFavorite = false).isFavorite)
        assertNull(resultState(displayedHistoryId = null, displayedFavorite = null).isFavorite)
    }

    @Test
    fun favoriteToggle_flipsFavoriteTrueToFalse() {
        assertEquals(
            RunTailFavoriteToggle(historyId = 7L, favorite = false),
            resolveRunTailFavoriteToggle(displayedHistoryId = 7L, displayedFavorite = true),
        )
    }

    @Test
    fun favoriteToggle_flipsFavoriteFalseToTrue() {
        assertEquals(
            RunTailFavoriteToggle(historyId = 7L, favorite = true),
            resolveRunTailFavoriteToggle(displayedHistoryId = 7L, displayedFavorite = false),
        )
    }

    @Test
    fun favoriteToggle_keepsZeroHistoryIdAsARealRow() {
        assertEquals(
            RunTailFavoriteToggle(historyId = 0L, favorite = true),
            resolveRunTailFavoriteToggle(displayedHistoryId = 0L, displayedFavorite = false),
        )
    }

    @Test
    fun favoriteToggle_isNullWhenTheResultHasNoDisplayedHistoryRow() {
        assertNull(resolveRunTailFavoriteToggle(displayedHistoryId = null, displayedFavorite = true))
        assertNull(resolveRunTailFavoriteToggle(displayedHistoryId = null, displayedFavorite = false))
        assertNull(resolveRunTailFavoriteToggle(displayedHistoryId = null, displayedFavorite = null))
    }

    @Test
    fun favoriteToggle_isNullWhenTheDisplayedFavoriteFlagIsUnknown() {
        assertNull(resolveRunTailFavoriteToggle(displayedHistoryId = 7L, displayedFavorite = null))
        assertNull(resolveRunTailFavoriteToggle(displayedHistoryId = 0L, displayedFavorite = null))
    }
}
