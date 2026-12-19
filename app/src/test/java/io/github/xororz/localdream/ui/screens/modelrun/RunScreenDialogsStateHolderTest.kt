package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.ui.screens.GenerationParameters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunScreenDialogsStateHolderTest {
    private fun holder() = RunScreenDialogsStateHolder("model-a")

    private fun params(prompt: String = "a cat") = GenerationParameters(
        steps = 20,
        cfg = 7f,
        seed = 42L,
        prompt = prompt,
        negativePrompt = "blurry",
        generationTime = null,
        width = 512,
        height = 512,
        runOnCpu = false,
    )

    @Test
    fun initialState_scopesHistoryFilterToModelAndClosesAllPanels() {
        val state = holder().state

        assertEquals(setOf("model-a"), state.historyFilter.modelIds)
        assertFalse(state.showHistoryFilterSheet)
        assertFalse(state.showAdvancedSettings)
        assertFalse(state.showCustomAspectRatioDialog)
        assertFalse(state.showOpenClWarningDialog)
        assertFalse(state.showResetConfirmDialog)
        assertFalse(state.showResolutionChangeDialog)
        assertNull(state.quickEditField)
        assertNull(state.pendingResolution)
        assertNull(state.reproduceParams)
        assertFalse(state.isReproduceDialogVisible)
        assertTrue(state.availableResolutions.isEmpty())
    }

    @Test
    fun historyFilterSheet_updatesFilterWhileOpenAndClosesOnApply() {
        val holder = holder()
        val inlineFilter = HistoryFilter(
            modelIds = setOf("model-b"),
            promptSubstring = "cat",
            descending = false,
        )
        val appliedFilter = HistoryFilter(
            modelIds = setOf("model-b"),
            promptSubstring = "sky",
            descending = true,
        )

        holder.openHistoryFilter()
        assertTrue(holder.state.showHistoryFilterSheet)

        holder.updateHistoryFilter(inlineFilter)
        assertEquals(inlineFilter, holder.state.historyFilter)
        assertTrue(holder.state.showHistoryFilterSheet)

        holder.applyHistoryFilter(appliedFilter)
        assertEquals(appliedFilter, holder.state.historyFilter)
        assertFalse(holder.state.showHistoryFilterSheet)
    }

    @Test
    fun historyFilterSheet_dismissKeepsCurrentFilter() {
        val holder = holder()
        val filter = HistoryFilter(modelIds = setOf("model-a"), promptSubstring = "sky")

        holder.updateHistoryFilter(filter)
        holder.openHistoryFilter()
        holder.dismissHistoryFilter()

        assertFalse(holder.state.showHistoryFilterSheet)
        assertEquals(filter, holder.state.historyFilter)
    }

    @Test
    fun parameterChipClick_sizeOpensAdvancedDialogAndOtherFieldsOpenQuickEdit() {
        val holder = holder()

        holder.onParameterChipClick(QuickParameterField.STEPS)
        assertEquals(QuickParameterField.STEPS, holder.state.quickEditField)
        assertFalse(holder.state.showAdvancedSettings)

        holder.dismissQuickEdit()
        assertNull(holder.state.quickEditField)

        holder.onParameterChipClick(QuickParameterField.CFG)
        assertEquals(QuickParameterField.CFG, holder.state.quickEditField)

        holder.dismissQuickEdit()
        holder.onParameterChipClick(QuickParameterField.SIZE)
        assertNull(holder.state.quickEditField)
        assertTrue(holder.state.showAdvancedSettings)
    }

    @Test
    fun advancedSettings_opensAndDismissesThroughHolder() {
        val holder = holder()

        holder.openAdvancedSettings()
        assertTrue(holder.state.showAdvancedSettings)

        holder.dismissAdvancedSettings()
        assertFalse(holder.state.showAdvancedSettings)
    }

    @Test
    fun customAspectRatioDialog_isIgnoredWhileRunningAndOpensWhenIdle() {
        val holder = holder()

        assertFalse(holder.requestCustomAspectRatio(isRunning = true))
        assertFalse(holder.state.showCustomAspectRatioDialog)

        assertTrue(holder.requestCustomAspectRatio(isRunning = false))
        assertTrue(holder.state.showCustomAspectRatioDialog)

        holder.dismissCustomAspectRatio()
        assertFalse(holder.state.showCustomAspectRatioDialog)
    }

    @Test
    fun openClWarning_confirmsOnlyWhileVisibleAndDismissHides() {
        val holder = holder()

        assertFalse(holder.confirmOpenClWarning())
        assertFalse(holder.state.showOpenClWarningDialog)

        holder.openOpenClWarning()
        assertTrue(holder.state.showOpenClWarningDialog)
        assertTrue(holder.confirmOpenClWarning())
        assertFalse(holder.state.showOpenClWarningDialog)
        assertFalse(holder.confirmOpenClWarning())

        holder.openOpenClWarning()
        holder.dismissOpenClWarning()
        assertFalse(holder.state.showOpenClWarningDialog)
        assertFalse(holder.confirmOpenClWarning())
    }

    @Test
    fun resetConfirm_requestsConfirmsAndDismisses() {
        val holder = holder()

        holder.requestReset()
        assertTrue(holder.state.showResetConfirmDialog)
        holder.dismissReset()
        assertFalse(holder.state.showResetConfirmDialog)

        holder.requestReset()
        holder.confirmReset()
        assertFalse(holder.state.showResetConfirmDialog)
    }

    @Test
    fun shouldRequestResolutionChange_requiresIdleAndDifferentCanvas() {
        val changed = Resolution(768, 512)

        assertFalse(
            shouldRequestResolutionChange(
                isRunning = true,
                currentWidth = 512,
                currentHeight = 512,
                resolution = changed,
            ),
        )
        assertFalse(
            shouldRequestResolutionChange(
                isRunning = false,
                currentWidth = 768,
                currentHeight = 512,
                resolution = Resolution(768, 512),
            ),
        )
        assertTrue(
            shouldRequestResolutionChange(
                isRunning = false,
                currentWidth = 512,
                currentHeight = 512,
                resolution = changed,
            ),
        )
        assertTrue(
            shouldRequestResolutionChange(
                isRunning = false,
                currentWidth = 512,
                currentHeight = 512,
                resolution = Resolution(512, 768),
            ),
        )
    }

    @Test
    fun resolutionChangesAspectRatio_matchesOriginalToleranceAndFallbacks() {
        assertFalse(resolutionChangesAspectRatio(512, 512, Resolution(1024, 1024)))
        assertFalse(resolutionChangesAspectRatio(1000, 1000, Resolution(1001, 1000)))
        assertTrue(resolutionChangesAspectRatio(512, 512, Resolution(768, 512)))
        assertTrue(resolutionChangesAspectRatio(100, 100, Resolution(102, 100)))

        // Zero-height fallbacks follow the original 1f default ratio.
        assertFalse(resolutionChangesAspectRatio(512, 0, Resolution(512, 0)))
        assertTrue(resolutionChangesAspectRatio(512, 0, Resolution(768, 512)))
        assertTrue(resolutionChangesAspectRatio(512, 256, Resolution(512, 0)))
    }

    @Test
    fun requestResolutionChange_guardsInputAndStoresPendingResolution() {
        val holder = holder()
        val resolution = Resolution(768, 512)

        assertFalse(
            holder.requestResolutionChange(
                isRunning = true,
                currentWidth = 512,
                currentHeight = 512,
                resolution = resolution,
            ),
        )
        assertFalse(holder.state.showResolutionChangeDialog)
        assertNull(holder.state.pendingResolution)

        assertFalse(
            holder.requestResolutionChange(
                isRunning = false,
                currentWidth = 512,
                currentHeight = 512,
                resolution = Resolution(512, 512),
            ),
        )
        assertFalse(holder.state.showResolutionChangeDialog)

        assertTrue(
            holder.requestResolutionChange(
                isRunning = false,
                currentWidth = 512,
                currentHeight = 512,
                resolution = resolution,
            ),
        )
        assertTrue(holder.state.showResolutionChangeDialog)
        assertEquals(resolution, holder.state.pendingResolution)
    }

    @Test
    fun confirmResolutionChange_returnsPendingAndClosesAdvancedSheet() {
        val holder = holder()
        val resolution = Resolution(768, 512)

        holder.openAdvancedSettings()
        holder.requestResolutionChange(
            isRunning = false,
            currentWidth = 512,
            currentHeight = 512,
            resolution = resolution,
        )

        assertEquals(resolution, holder.confirmResolutionChange())
        assertFalse(holder.state.showResolutionChangeDialog)
        assertNull(holder.state.pendingResolution)
        assertFalse(holder.state.showAdvancedSettings)
        assertNull(holder.confirmResolutionChange())
    }

    @Test
    fun dismissResolutionChange_keepsAdvancedSettingsOpen() {
        val holder = holder()
        val resolution = Resolution(768, 512)

        holder.openAdvancedSettings()
        holder.requestResolutionChange(
            isRunning = false,
            currentWidth = 512,
            currentHeight = 512,
            resolution = resolution,
        )
        holder.dismissResolutionChange()

        assertFalse(holder.state.showResolutionChangeDialog)
        assertNull(holder.state.pendingResolution)
        assertTrue(holder.state.showAdvancedSettings)
    }

    @Test
    fun availableResolutions_loadReplacesList() {
        val holder = holder()
        val first = listOf(Resolution(512, 512), Resolution(768, 512))
        val second = listOf(Resolution(1024, 1024))

        holder.onAvailableResolutionsLoaded(first)
        assertEquals(first, holder.state.availableResolutions)

        holder.onAvailableResolutionsLoaded(second)
        assertEquals(second, holder.state.availableResolutions)
    }

    @Test
    fun reproduceDialog_requestsReplacesAndDismissesRecordedParams() {
        val holder = holder()
        val first = params("first prompt")
        val second = params("second prompt")

        holder.requestReproduce(first)
        assertEquals(first, holder.state.reproduceParams)
        assertTrue(holder.state.isReproduceDialogVisible)

        holder.requestReproduce(second)
        assertEquals(second, holder.state.reproduceParams)
        assertTrue(holder.state.isReproduceDialogVisible)

        holder.dismissReproduce()
        assertNull(holder.state.reproduceParams)
        assertFalse(holder.state.isReproduceDialogVisible)
    }
}
