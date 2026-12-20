package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RunBodyPromptSectionsLogicTest {
    @Test
    fun resolvePromptEditEntryMode_hiddenWheneverImg2imgIsDisabled() {
        assertEquals(
            PromptEditEntryMode.HIDDEN,
            resolvePromptEditEntryMode(useImg2img = false, supportsReferenceEditing = false),
        )
        assertEquals(
            PromptEditEntryMode.HIDDEN,
            resolvePromptEditEntryMode(useImg2img = false, supportsReferenceEditing = true),
        )
    }

    @Test
    fun resolvePromptEditEntryMode_plainImg2imgPicksBaseImageDirectly() {
        assertEquals(
            PromptEditEntryMode.BASE_IMAGE_PICKER,
            resolvePromptEditEntryMode(useImg2img = true, supportsReferenceEditing = false),
        )
    }

    @Test
    fun resolvePromptEditEntryMode_nativeEditOpensReferenceMenu() {
        assertEquals(
            PromptEditEntryMode.REFERENCE_MENU,
            resolvePromptEditEntryMode(useImg2img = true, supportsReferenceEditing = true),
        )
    }

    @Test
    fun derivePromptCountUiState_hidesCounterForEmptyText() {
        val state = derivePromptCountUiState(text = "", count = 0, max = 77)

        assertFalse(state.showCount)
        assertEquals("0/77", state.countLabel)
    }

    @Test
    fun derivePromptCountUiState_showsFormattedCountForNonEmptyText() {
        val state = derivePromptCountUiState(text = "1girl, solo", count = 12, max = 77)

        assertTrue(state.showCount)
        assertEquals("12/77", state.countLabel)
    }

    @Test
    fun derivePromptCountUiState_treatsWhitespaceAsContent() {
        val state = derivePromptCountUiState(text = " ", count = 2, max = 77)

        assertTrue(state.showCount)
        assertEquals("2/77", state.countLabel)
    }

    @Test
    fun derivePromptCountUiState_rendersInfinityWhenMaxIsZero() {
        val state = derivePromptCountUiState(text = "tag", count = 5, max = 0)

        assertTrue(state.showCount)
        assertEquals("5/∞", state.countLabel)
    }

    private fun deriveButtonState(
        serviceProgress: Boolean = false,
        isRunning: Boolean = false,
        isUpscaling: Boolean = false,
        isUltrafixPreparing: Boolean = false,
        backendReady: Boolean = true,
        isCheckingBackend: Boolean = false,
        hasPendingImage: Boolean = false,
        imageEncodeDone: Boolean = false,
    ): PromptGenerateButtonUiState = derivePromptGenerateButtonUiState(
        serviceProgress = serviceProgress,
        isRunning = isRunning,
        isUpscaling = isUpscaling,
        isUltrafixPreparing = isUltrafixPreparing,
        backendReady = backendReady,
        isCheckingBackend = isCheckingBackend,
        hasPendingImage = hasPendingImage,
        imageEncodeDone = imageEncodeDone,
    )

    @Test
    fun derivePromptGenerateButtonUiState_readyBackendEnablesIdleButton() {
        val state = deriveButtonState()

        assertTrue(state.enabled)
        assertFalse(state.loading)
    }

    @Test
    fun derivePromptGenerateButtonUiState_eachExclusiveActivityDisablesButton() {
        assertFalse(deriveButtonState(serviceProgress = true).enabled)
        assertFalse(deriveButtonState(isRunning = true).enabled)
        assertFalse(deriveButtonState(isUpscaling = true).enabled)
        assertFalse(deriveButtonState(isUltrafixPreparing = true).enabled)
    }

    @Test
    fun derivePromptGenerateButtonUiState_requiresReadyBackendOutsideCheck() {
        assertFalse(deriveButtonState(backendReady = false).enabled)
        assertFalse(deriveButtonState(isCheckingBackend = true).enabled)
    }

    @Test
    fun derivePromptGenerateButtonUiState_pendingImageMustFinishEncoding() {
        assertFalse(deriveButtonState(hasPendingImage = true, imageEncodeDone = false).enabled)
        assertTrue(deriveButtonState(hasPendingImage = true, imageEncodeDone = true).enabled)
        assertTrue(deriveButtonState(hasPendingImage = false, imageEncodeDone = false).enabled)
    }

    @Test
    fun derivePromptGenerateButtonUiState_spinnerFollowsServiceProgressOrUpscale() {
        assertTrue(deriveButtonState(serviceProgress = true).loading)
        assertTrue(deriveButtonState(serviceProgress = true, isUpscaling = true).loading)
        assertTrue(deriveButtonState(isUpscaling = true).loading)
        assertFalse(deriveButtonState(isRunning = true).loading)
        assertFalse(deriveButtonState(isUltrafixPreparing = true).loading)
    }

    @Test
    fun promptSummarySteps_roundsToNearestInteger() {
        assertEquals(20, promptSummarySteps(20.4f))
        assertEquals(21, promptSummarySteps(20.5f))
        assertEquals(28, promptSummarySteps(28.0f))
        assertEquals(31, promptSummarySteps(30.6f))
    }
}
