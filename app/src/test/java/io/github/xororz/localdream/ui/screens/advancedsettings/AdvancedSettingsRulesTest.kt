package io.github.xororz.localdream.ui.screens.advancedsettings

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvancedSettingsRulesTest {
    @Test
    fun parseSchedulerSelection_splitsKarrasFlagAndSupport() {
        val dpmKarras = parseSchedulerSelection("dpm_karras")
        assertEquals("dpm", dpmKarras.baseId)
        assertTrue(dpmKarras.karras)
        assertTrue(dpmKarras.karrasSupported)
        assertTrue(dpmKarras.karrasEnabled)

        val lcmKarras = parseSchedulerSelection("lcm_karras")
        assertEquals("lcm", lcmKarras.baseId)
        assertTrue(lcmKarras.karras)
        assertFalse(lcmKarras.karrasSupported)
        assertFalse(lcmKarras.karrasEnabled)

        val euler = parseSchedulerSelection("euler_a")
        assertEquals("euler_a", euler.baseId)
        assertFalse(euler.karras)
        assertTrue(euler.karrasSupported)
        assertFalse(euler.karrasEnabled)

        val unknown = parseSchedulerSelection("custom")
        assertEquals("custom", unknown.baseId)
        assertFalse(unknown.karras)
        assertTrue(unknown.karrasSupported)
        assertFalse(unknown.karrasEnabled)
    }

    @Test
    fun schedulerSelection_withKarrasAddsAndRemovesSuffix() {
        val plain = parseSchedulerSelection("dpm")
        assertEquals("dpm_karras", plain.withKarras(true))
        assertEquals("dpm", plain.withKarras(false))

        val karras = parseSchedulerSelection("dpm_karras")
        assertEquals("dpm_karras", karras.withKarras(true))
        assertEquals("dpm", karras.withKarras(false))
    }

    @Test
    fun schedulerSelection_withBaseKeepsKarrasExceptForLcm() {
        val karras = parseSchedulerSelection("dpm_karras")
        assertEquals("euler_a_karras", karras.withBase("euler_a"))
        assertEquals("lcm", karras.withBase("lcm"))

        val plain = parseSchedulerSelection("dpm")
        assertEquals("dpm_sde", plain.withBase("dpm_sde"))

        // Preserve the original raw-flag behavior for an inconsistent lcm_karras id.
        assertEquals("dpm_karras", parseSchedulerSelection("lcm_karras").withBase("dpm"))
    }

    @Test
    fun schedulerBaseOptions_matchDialogOrderAndLabels() {
        assertEquals(
            listOf(
                "dpm" to "DPM++ 2M",
                "dpm_sde" to "DPM++ 2M SDE",
                "euler_a" to "Euler A",
                "euler" to "Euler",
                "lcm" to "LCM",
            ),
            SCHEDULER_BASE_OPTIONS,
        )
    }

    @Test
    fun aspectRatioPresets_matchLegacyChoices() {
        assertEquals(listOf("1:1", "3:4", "4:3"), ASPECT_RATIO_PRESETS)
    }

    @Test
    fun isCustomAspectRatio_detectsOnlyNonPresets() {
        assertFalse(isCustomAspectRatio("1:1"))
        assertFalse(isCustomAspectRatio("3:4"))
        assertFalse(isCustomAspectRatio("4:3"))
        assertTrue(isCustomAspectRatio("16:9"))
        assertTrue(isCustomAspectRatio("1:1 "))
        assertTrue(isCustomAspectRatio(""))
        assertFalse(isCustomAspectRatio("16:9", presets = listOf("16:9")))
    }

    @Test
    fun shouldShowAspectRatioSection_onlyForSdxlImg2img() {
        assertTrue(shouldShowAspectRatioSection(isSdxl = true, useImg2img = true))
        assertFalse(shouldShowAspectRatioSection(isSdxl = true, useImg2img = false))
        assertFalse(shouldShowAspectRatioSection(isSdxl = false, useImg2img = true))
        assertFalse(shouldShowAspectRatioSection(isSdxl = false, useImg2img = false))
    }

    @Test
    fun shouldShowResolutionSection_requiresNonCpuBaseWithAvailableChoices() {
        assertTrue(
            shouldShowResolutionSection(
                runOnCpu = false,
                isSdxl = false,
                isDit = false,
                availableResolutionCount = 2,
            ),
        )
        assertFalse(
            shouldShowResolutionSection(
                runOnCpu = false,
                isSdxl = false,
                isDit = false,
                availableResolutionCount = 0,
            ),
        )
        assertFalse(
            shouldShowResolutionSection(
                runOnCpu = true,
                isSdxl = false,
                isDit = false,
                availableResolutionCount = 2,
            ),
        )
        assertFalse(
            shouldShowResolutionSection(
                runOnCpu = false,
                isSdxl = true,
                isDit = false,
                availableResolutionCount = 2,
            ),
        )
        assertFalse(
            shouldShowResolutionSection(
                runOnCpu = false,
                isSdxl = false,
                isDit = true,
                availableResolutionCount = 2,
            ),
        )
    }

    @Test
    fun shouldShowCpuImageSizeSection_onlyForNonSdxlCpu() {
        assertTrue(shouldShowCpuImageSizeSection(runOnCpu = true, isSdxl = false))
        assertFalse(shouldShowCpuImageSizeSection(runOnCpu = true, isSdxl = true))
        assertFalse(shouldShowCpuImageSizeSection(runOnCpu = false, isSdxl = false))
        assertFalse(shouldShowCpuImageSizeSection(runOnCpu = false, isSdxl = true))
    }

    @Test
    fun connectedButtonPosition_mapsLeadingMiddleTrailing() {
        assertEquals(ConnectedButtonPosition.LEADING, connectedButtonPosition(0, 4))
        assertEquals(ConnectedButtonPosition.MIDDLE, connectedButtonPosition(1, 4))
        assertEquals(ConnectedButtonPosition.MIDDLE, connectedButtonPosition(3, 4))
        assertEquals(ConnectedButtonPosition.TRAILING, connectedButtonPosition(4, 4))
    }

    @Test
    fun connectedButtonPosition_handlesSingleAndTwoButtonGroups() {
        assertEquals(ConnectedButtonPosition.LEADING, connectedButtonPosition(0, 0))
        assertEquals(ConnectedButtonPosition.LEADING, connectedButtonPosition(0, 1))
        assertEquals(ConnectedButtonPosition.TRAILING, connectedButtonPosition(1, 1))
    }

    @Test
    fun aspectRatioPresetPosition_keepsLastPresetMiddleForCustomTail() {
        assertEquals(ConnectedButtonPosition.LEADING, aspectRatioPresetPosition(0))
        assertEquals(ConnectedButtonPosition.MIDDLE, aspectRatioPresetPosition(1))
        assertEquals(ConnectedButtonPosition.MIDDLE, aspectRatioPresetPosition(2))
    }

    @Test
    fun sliderSpecs_matchLegacyRangesAndSteps() {
        assertSlider(DIT_SIZE_SLIDER, min = 512f, max = 2048f, steps = 23)
        assertSlider(STEPS_SLIDER, min = 1f, max = 50f, steps = 48)
        assertSlider(CFG_SLIDER, min = 1f, max = 30f, steps = 57)
        assertSlider(CPU_IMAGE_SIZE_SLIDER, min = 128f, max = 512f, steps = 5)
        assertSlider(BATCH_COUNT_SLIDER, min = 1f, max = 10f, steps = 8)
        assertSlider(DENOISE_SLIDER, min = 0f, max = 1f, steps = 99)
    }

    @Test
    fun stepsSummaryValue_roundsToNearestInteger() {
        assertEquals(1, stepsSummaryValue(1.4f))
        assertEquals(2, stepsSummaryValue(1.5f))
        assertEquals(13, stepsSummaryValue(12.6f))
        assertEquals(50, stepsSummaryValue(50f))
    }

    @Test
    fun formattedSummaries_keepLegacyPrefixesAndPrecision() {
        val previousLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals("CFG Scale: 1.0", formatCfgScale(1f))
            assertEquals("CFG Scale: 7.5", formatCfgScale(7.5f))
            assertEquals("[img2img]Denoise Strength: 0.00", formatDenoiseStrength(0f))
            assertEquals("[img2img]Denoise Strength: 0.46", formatDenoiseStrength(0.456f))
        } finally {
            Locale.setDefault(previousLocale)
        }
    }

    @Test
    fun hasClearableSeed_matchesOriginalNonEmptyPolicy() {
        assertFalse(hasClearableSeed(""))
        assertTrue(hasClearableSeed("0"))
        assertTrue(hasClearableSeed(" "))
    }

    private fun assertSlider(
        spec: AdvancedSliderSpec,
        min: Float,
        max: Float,
        steps: Int,
    ) {
        assertEquals(min, spec.range.start)
        assertEquals(max, spec.range.endInclusive)
        assertEquals(steps, spec.steps)
    }
}
