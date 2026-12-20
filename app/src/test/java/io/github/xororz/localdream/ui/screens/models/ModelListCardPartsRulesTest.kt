package io.github.xororz.localdream.ui.screens.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelListCardPartsRulesTest {
    @Test
    fun resolveModelCardInteraction_browseModeBlocksNothingForDownloadedOrNot() {
        val downloadable = resolveModelCardInteraction(isDownloaded = false, isSelectionMode = false)
        val installed = resolveModelCardInteraction(isDownloaded = true, isSelectionMode = false)

        assertFalse(downloadable.isDisabledInSelection)
        assertTrue(downloadable.clickEnabled)
        assertFalse(downloadable.longClickEnabled)

        assertFalse(installed.isDisabledInSelection)
        assertTrue(installed.clickEnabled)
        assertTrue(installed.longClickEnabled)
    }

    @Test
    fun resolveModelCardInteraction_selectionModeDisablesOnlyNotDownloadedCards() {
        val downloadable = resolveModelCardInteraction(isDownloaded = false, isSelectionMode = true)
        val installed = resolveModelCardInteraction(isDownloaded = true, isSelectionMode = true)

        assertTrue(downloadable.isDisabledInSelection)
        assertFalse(downloadable.clickEnabled)
        assertFalse(downloadable.longClickEnabled)

        assertFalse(installed.isDisabledInSelection)
        assertTrue(installed.clickEnabled)
        // Long-press never enters/acts in selection mode, even on installed models.
        assertFalse(installed.longClickEnabled)
    }

    @Test
    fun resolveModelCardInteraction_coversEveryStateCombination() {
        val expected = mapOf(
            (false to false) to ModelCardInteraction(
                isDisabledInSelection = false,
                clickEnabled = true,
                longClickEnabled = false,
            ),
            (true to false) to ModelCardInteraction(
                isDisabledInSelection = false,
                clickEnabled = true,
                longClickEnabled = true,
            ),
            (false to true) to ModelCardInteraction(
                isDisabledInSelection = true,
                clickEnabled = false,
                longClickEnabled = false,
            ),
            (true to true) to ModelCardInteraction(
                isDisabledInSelection = false,
                clickEnabled = true,
                longClickEnabled = false,
            ),
        )

        for ((state, interaction) in expected) {
            val (isDownloaded, isSelectionMode) = state
            assertEquals(
                interaction,
                resolveModelCardInteraction(
                    isDownloaded = isDownloaded,
                    isSelectionMode = isSelectionMode,
                ),
            )
        }
    }

    @Test
    fun modelAcceleratorLabel_mapsBackendToCornerBadge() {
        assertEquals("CPU", modelAcceleratorLabel(runOnCpu = true))
        assertEquals("NPU", modelAcceleratorLabel(runOnCpu = false))
    }

    @Test
    fun modelResolutionLabel_usesFixedRangeForCpuAndSquareSizeForNpu() {
        assertEquals("128~512", modelResolutionLabel(runOnCpu = true, generationSize = 1024))
        assertEquals("512×512", modelResolutionLabel(runOnCpu = false, generationSize = 512))
        assertEquals("1024×1024", modelResolutionLabel(runOnCpu = false, generationSize = 1024))
    }

    @Test
    fun resolveModelListEmptyMessage_filterNoMatchWinsOverPage() {
        assertEquals(
            ModelListEmptyMessage.FILTER_NO_MATCH,
            resolveModelListEmptyMessage(filterActive = true, page = 0),
        )
        assertEquals(
            ModelListEmptyMessage.FILTER_NO_MATCH,
            resolveModelListEmptyMessage(filterActive = true, page = 1),
        )
        assertEquals(
            ModelListEmptyMessage.FILTER_NO_MATCH,
            resolveModelListEmptyMessage(filterActive = true, page = 2),
        )
    }

    @Test
    fun resolveModelListEmptyMessage_mapsEachPageAndFallsBackToDit() {
        assertEquals(
            ModelListEmptyMessage.NO_CPU_MODELS,
            resolveModelListEmptyMessage(filterActive = false, page = 0),
        )
        assertEquals(
            ModelListEmptyMessage.NO_NPU_MODELS,
            resolveModelListEmptyMessage(filterActive = false, page = 1),
        )
        assertEquals(
            ModelListEmptyMessage.NO_DIT_MODELS,
            resolveModelListEmptyMessage(filterActive = false, page = 2),
        )
        assertEquals(
            ModelListEmptyMessage.NO_DIT_MODELS,
            resolveModelListEmptyMessage(filterActive = false, page = 3),
        )
        assertEquals(
            ModelListEmptyMessage.NO_DIT_MODELS,
            resolveModelListEmptyMessage(filterActive = false, page = -1),
        )
    }
}
