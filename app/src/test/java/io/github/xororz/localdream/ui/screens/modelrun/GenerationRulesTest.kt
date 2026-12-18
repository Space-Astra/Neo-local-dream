package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationRulesTest {
    private fun canGenerate(
        serviceProgress: Boolean = false,
        isRunning: Boolean = false,
        isUpscaling: Boolean = false,
        isUltrafixPreparing: Boolean = false,
        backendReady: Boolean = true,
        isCheckingBackend: Boolean = false,
        hasPendingImage: Boolean = false,
        imageEncodeDone: Boolean = false,
    ) = canStartGeneration(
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
    fun canStart_idleReadyWithoutImageIsEnabled() {
        assertTrue(canGenerate())
    }

    @Test
    fun canStart_requiresBackendReadyAndNotChecking() {
        assertFalse(canGenerate(backendReady = false))
        assertFalse(canGenerate(isCheckingBackend = true))
        // Non-blocking load gate: still blocked while warming up even if the
        // old isRunning flag is false.
        assertFalse(canGenerate(backendReady = false, isCheckingBackend = true))
    }

    @Test
    fun canStart_blocksWhileGenerationOrPreparationIsActive() {
        assertFalse(canGenerate(serviceProgress = true))
        assertFalse(canGenerate(isRunning = true))
        assertFalse(canGenerate(isUpscaling = true))
        assertFalse(canGenerate(isUltrafixPreparing = true))
    }

    @Test
    fun canStart_requiresEncodedImageOnlyWhenOneIsPending() {
        assertFalse(canGenerate(hasPendingImage = true, imageEncodeDone = false))
        assertTrue(canGenerate(hasPendingImage = true, imageEncodeDone = true))
        // A stale encode-done flag without a pending image does not block.
        assertTrue(canGenerate(hasPendingImage = false, imageEncodeDone = false))
    }

    @Test
    fun ultrafixTileSize_usesLargerSideWith512Floor() {
        assertEquals(512, ultrafixTileSize(256, 384))
        assertEquals(512, ultrafixTileSize(512, 512))
        assertEquals(768, ultrafixTileSize(768, 512))
        assertEquals(1024, ultrafixTileSize(1024, 1024))
        assertEquals(1536, ultrafixTileSize(768, 1536))
    }

    @Test
    fun fitsUltrafixWindow_requiresLongSideAbove1024AndShortSideAtLeastTile() {
        assertTrue(fitsUltrafixWindow(1025, 512, 512))
        assertTrue(fitsUltrafixWindow(512, 1025, 512))
        assertFalse(fitsUltrafixWindow(1024, 1024, 512))
        assertFalse(fitsUltrafixWindow(2048, 511, 512))
        assertTrue(fitsUltrafixWindow(2048, 768, 768))
        assertFalse(fitsUltrafixWindow(2048, 767, 768))
    }
}
