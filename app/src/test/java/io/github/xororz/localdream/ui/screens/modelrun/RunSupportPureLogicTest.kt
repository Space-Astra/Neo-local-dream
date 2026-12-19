package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.remote.RemoteProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunSupportPureLogicTest {
    @Test
    fun aspectTargetSize_returnsNullWhenNotFixedCanvas() {
        assertNull(aspectTargetSize(usesFixedCanvas = false, aspectRatio = "16:9"))
    }

    @Test
    fun aspectTargetSize_returnsNullForOneToOneAndMalformedRatios() {
        assertNull(aspectTargetSize(usesFixedCanvas = true, aspectRatio = "1:1"))
        assertNull(aspectTargetSize(usesFixedCanvas = true, aspectRatio = "1024:1024"))
        assertNull(aspectTargetSize(usesFixedCanvas = true, aspectRatio = "not-a-ratio"))
        assertNull(aspectTargetSize(usesFixedCanvas = true, aspectRatio = "16:9:4"))
        assertNull(aspectTargetSize(usesFixedCanvas = true, aspectRatio = "16:x"))
        assertNull(aspectTargetSize(usesFixedCanvas = true, aspectRatio = ""))
        assertNull(aspectTargetSize(usesFixedCanvas = true, aspectRatio = "0:9"))
        assertNull(aspectTargetSize(usesFixedCanvas = true, aspectRatio = "16:-9"))
    }

    @Test
    fun aspectTargetSize_landscapeForcesLongestSideAndAlignsShortSideDownToMultipleOf8() {
        assertEquals(Pair(1024, 576), aspectTargetSize(usesFixedCanvas = true, aspectRatio = "16:9"))
        assertEquals(Pair(1024, 680), aspectTargetSize(usesFixedCanvas = true, aspectRatio = "3:2"))
    }

    @Test
    fun aspectTargetSize_portraitSwapsWidthAndHeight() {
        assertEquals(Pair(576, 1024), aspectTargetSize(usesFixedCanvas = true, aspectRatio = "9:16"))
        assertEquals(Pair(680, 1024), aspectTargetSize(usesFixedCanvas = true, aspectRatio = "2:3"))
    }

    @Test
    fun aspectTargetSize_honorsCanvasMaxAndClampsShortSideToAtLeast8() {
        assertEquals(Pair(512, 288), aspectTargetSize(usesFixedCanvas = true, aspectRatio = "16:9", canvasMax = 512))
        assertEquals(Pair(512, 8), aspectTargetSize(usesFixedCanvas = true, aspectRatio = "1000:1", canvasMax = 512))
        assertEquals(Pair(8, 512), aspectTargetSize(usesFixedCanvas = true, aspectRatio = "1:1000", canvasMax = 512))
    }

    @Test
    fun aspectRatioFromSize_reducesByGreatestCommonDivisor() {
        assertEquals("16:9", aspectRatioFromSize(1024, 576))
        assertEquals("3:4", aspectRatioFromSize(768, 1024))
        assertEquals("1:1", aspectRatioFromSize(512, 512))
        assertEquals("2:1", aspectRatioFromSize(2000, 1000))
    }

    @Test
    fun aspectRatioFromSize_fallsBackToOneToOneForNonPositiveSides() {
        assertEquals("1:1", aspectRatioFromSize(0, 512))
        assertEquals("1:1", aspectRatioFromSize(512, 0))
        assertEquals("1:1", aspectRatioFromSize(-16, 512))
        assertEquals("1:1", aspectRatioFromSize(512, -9))
    }

    @Test
    fun resolveDefaultGenerationSize_prefersDitThenFixedCanvasThenCpu() {
        assertEquals(1024, resolveDefaultGenerationSize(usesFixedCanvas = false, runOnCpu = true, isDit = true))
        assertEquals(1024, resolveDefaultGenerationSize(usesFixedCanvas = true, runOnCpu = true, isDit = false))
        assertEquals(256, resolveDefaultGenerationSize(usesFixedCanvas = false, runOnCpu = true, isDit = false))
        assertEquals(512, resolveDefaultGenerationSize(usesFixedCanvas = false, runOnCpu = false, isDit = false))
        assertEquals(1024, resolveDefaultGenerationSize(usesFixedCanvas = false, runOnCpu = false, isDit = true))
    }

    @Test
    fun denoiseStrengthForTargetSteps_returnsZeroWhenTotalStepsIsNonPositive() {
        assertEquals(0f, denoiseStrengthForTargetSteps(denoiseSteps = 5, totalSteps = 0), 0f)
        assertEquals(0f, denoiseStrengthForTargetSteps(denoiseSteps = 5, totalSteps = -10), 0f)
    }

    @Test
    fun denoiseStrengthForTargetSteps_targetsMidpointOfRequestedSteps() {
        assertEquals(0.475f, denoiseStrengthForTargetSteps(denoiseSteps = 10, totalSteps = 20), 0.0001f)
        assertEquals(0.35f, denoiseStrengthForTargetSteps(denoiseSteps = 4, totalSteps = 10), 0.0001f)
    }

    @Test
    fun denoiseStrengthForTargetSteps_clampsStepsAndResultToUnitRange() {
        assertEquals(0f, denoiseStrengthForTargetSteps(denoiseSteps = 0, totalSteps = 20), 0.0001f)
        assertEquals(0f, denoiseStrengthForTargetSteps(denoiseSteps = -3, totalSteps = 20), 0.0001f)
        assertEquals(0.975f, denoiseStrengthForTargetSteps(denoiseSteps = 20, totalSteps = 20), 0.0001f)
        assertEquals(0.975f, denoiseStrengthForTargetSteps(denoiseSteps = 99, totalSteps = 20), 0.0001f)
    }

    @Test
    fun localBackendErrorAppliesToModel_onlyMatchesModelAgnosticOrExpectedModel() {
        assertTrue(localBackendErrorAppliesToModel(errorModelId = null, expectedModelId = "sdxl"))
        assertTrue(localBackendErrorAppliesToModel(errorModelId = "sdxl", expectedModelId = "sdxl"))
        assertFalse(localBackendErrorAppliesToModel(errorModelId = "other", expectedModelId = "sdxl"))
    }

    @Test
    fun remoteBackendErrorAppliesToModel_requiresErrorStateAndMatchingModel() {
        assertTrue(
            remoteBackendErrorAppliesToModel(
                state = RemoteProtocol.STATE_ERROR,
                errorModelId = null,
                expectedModelId = "sdxl",
            ),
        )
        assertTrue(
            remoteBackendErrorAppliesToModel(
                state = RemoteProtocol.STATE_ERROR,
                errorModelId = "sdxl",
                expectedModelId = "sdxl",
            ),
        )
        assertFalse(
            remoteBackendErrorAppliesToModel(
                state = RemoteProtocol.STATE_ERROR,
                errorModelId = "other",
                expectedModelId = "sdxl",
            ),
        )
        assertFalse(
            remoteBackendErrorAppliesToModel(
                state = RemoteProtocol.STATE_RUNNING,
                errorModelId = null,
                expectedModelId = "sdxl",
            ),
        )
        assertFalse(
            remoteBackendErrorAppliesToModel(
                state = RemoteProtocol.STATE_IDLE,
                errorModelId = "sdxl",
                expectedModelId = "sdxl",
            ),
        )
        assertFalse(
            remoteBackendErrorAppliesToModel(
                state = RemoteProtocol.STATE_STARTING,
                errorModelId = null,
                expectedModelId = "sdxl",
            ),
        )
    }

    @Test
    fun isRemoteBackendStatusReady_requiresExpectedModelRunningStateAndResolution() {
        assertTrue(
            isRemoteBackendStatusReady(
                servingModelId = "sdxl",
                state = RemoteProtocol.STATE_RUNNING,
                width = 1024,
                height = 768,
                expectedModelId = "sdxl",
                expectedWidth = 1024,
                expectedHeight = 768,
            ),
        )
    }

    @Test
    fun isRemoteBackendStatusReady_rejectsModelStateOrResolutionMismatch() {
        fun ready(
            servingModelId: String? = "sdxl",
            state: String = RemoteProtocol.STATE_RUNNING,
            width: Int? = 1024,
            height: Int? = 768,
        ): Boolean = isRemoteBackendStatusReady(
            servingModelId = servingModelId,
            state = state,
            width = width,
            height = height,
            expectedModelId = "sdxl",
            expectedWidth = 1024,
            expectedHeight = 768,
        )

        assertTrue(ready())
        assertFalse(ready(servingModelId = null))
        assertFalse(ready(servingModelId = "other"))
        assertFalse(ready(state = RemoteProtocol.STATE_STARTING))
        assertFalse(ready(state = RemoteProtocol.STATE_ERROR))
        assertFalse(ready(state = RemoteProtocol.STATE_IDLE))
        assertFalse(ready(width = 768))
        assertFalse(ready(width = null))
        assertFalse(ready(height = 1024))
        assertFalse(ready(height = null))
    }

    @Test
    fun nextBackendPollDelay_doublesAndCapsAtLimit() {
        assertEquals(200L, nextBackendPollDelay(currentDelayMs = 100L, maxDelayMs = 500L))
        assertEquals(400L, nextBackendPollDelay(currentDelayMs = 200L, maxDelayMs = 500L))
        assertEquals(500L, nextBackendPollDelay(currentDelayMs = 400L, maxDelayMs = 500L))
        assertEquals(500L, nextBackendPollDelay(currentDelayMs = 500L, maxDelayMs = 500L))
        assertEquals(600L, nextBackendPollDelay(currentDelayMs = 300L, maxDelayMs = 1000L))
        assertEquals(1000L, nextBackendPollDelay(currentDelayMs = 600L, maxDelayMs = 1000L))
    }
}
