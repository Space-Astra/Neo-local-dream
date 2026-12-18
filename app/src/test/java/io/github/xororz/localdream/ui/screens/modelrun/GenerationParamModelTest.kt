package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.db.GenerationPresetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GenerationParamModelTest {
    @Test
    fun formatSchedulerName_mapsKnownBasesAndKarrasSuffix() {
        assertEquals("DPM++ 2M", formatSchedulerName("dpm"))
        assertEquals("DPM++ 2M Karras", formatSchedulerName("dpm_karras"))
        assertEquals("DPM++ 2M SDE", formatSchedulerName("dpm_sde"))
        assertEquals("DPM++ 2M SDE Karras", formatSchedulerName("dpm_sde_karras"))
        assertEquals("Euler A", formatSchedulerName("euler_a"))
        assertEquals("Euler A Karras", formatSchedulerName("euler_a_karras"))
        assertEquals("Euler", formatSchedulerName("euler"))
        assertEquals("LCM", formatSchedulerName("lcm"))
        assertEquals("LCM Karras", formatSchedulerName("lcm_karras"))
        assertEquals("custom", formatSchedulerName("custom"))
    }

    @Test
    fun sanitizeIntegerInput_stripsNonDigitsAndCapsLength() {
        assertEquals("123", sanitizeIntegerInput("a1b2c3"))
        assertEquals("1234", sanitizeIntegerInput("1234", maxLength = 4))
        assertEquals("", sanitizeIntegerInput(""))
        assertEquals("42", sanitizeIntegerInput(" 4 . 2 "))
    }

    @Test
    fun sanitizeDecimalInput_keepsOneSeparatorAndLimitsFraction() {
        assertEquals("12.34", sanitizeDecimalInput("12.345", maxDecimals = 2))
        assertEquals("0.5", sanitizeDecimalInput(".5", maxDecimals = 2))
        assertEquals("0.5", sanitizeDecimalInput(",5", maxDecimals = 2))
        assertEquals("7.25", sanitizeDecimalInput("7.2.5", maxDecimals = 2))
        assertEquals("7.25", sanitizeDecimalInput("7,25", maxDecimals = 2))
        assertEquals("7.25", sanitizeDecimalInput("7.2x5", maxDecimals = 2))
        assertEquals("7.2", sanitizeDecimalInput("7.2", maxDecimals = 1))
        assertEquals("", sanitizeDecimalInput("abc", maxDecimals = 2))
        assertEquals("0.", sanitizeDecimalInput("0.", maxDecimals = 2))
        assertEquals("0.00", sanitizeDecimalInput("0.00", maxDecimals = 2))
    }

    @Test
    fun numericParsing_enforcesInclusiveRangeAndFiniteness() {
        assertEquals(1, parseIntInRange("1", 1, 50))
        assertEquals(50, parseIntInRange("50", 1, 50))
        assertNull(parseIntInRange("0", 1, 50))
        assertNull(parseIntInRange("51", 1, 50))
        assertNull(parseIntInRange("", 1, 50))
        assertNull(parseIntInRange("12.5", 1, 50))

        assertEquals(1f, parseFloatInRange("1", 1f, 30f))
        assertEquals(7.25f, parseFloatInRange("7.25", 1f, 30f))
        assertEquals(1f, parseFloatInRange("1", 0f, 1f))
        assertEquals(0f, parseFloatInRange("0", 0f, 1f))
        assertNull(parseFloatInRange("0.9", 1f, 30f))
        assertNull(parseFloatInRange("31", 1f, 30f))
        assertNull(parseFloatInRange("", 1f, 30f))
        assertNull(parseFloatInRange("NaN", 1f, 30f))
        assertNull(parseFloatInRange("Infinity", 0f, 1f))
    }

    @Test
    fun buildPresetApplication_leavesBlankFieldsUntouchedAndClampsRanges() {
        val preset = GenerationPresetEntity(
            id = 1,
            name = "Portrait",
            prompt = "a portrait",
            negativePrompt = "",
            steps = 99,
            cfg = 0.2f,
            seed = 123456789,
            scheduler = "euler_a_karras",
            denoiseStrength = 1.5f,
        )
        val applied = buildPresetApplication(preset)
        assertEquals("a portrait", applied.prompt)
        assertNull(applied.negativePrompt)
        assertEquals(50f, applied.steps)
        assertEquals(1f, applied.cfg)
        assertEquals("123456789", applied.seed)
        assertEquals("euler_a_karras", applied.scheduler)
        assertEquals(1f, applied.denoiseStrength)
    }

    @Test
    fun buildPresetApplication_emptyPresetChangesNothing() {
        val applied = buildPresetApplication(GenerationPresetEntity(name = "empty"))
        assertNull(applied.prompt)
        assertNull(applied.negativePrompt)
        assertNull(applied.steps)
        assertNull(applied.cfg)
        assertNull(applied.seed)
        assertNull(applied.scheduler)
        assertNull(applied.denoiseStrength)
    }

    @Test
    fun estimateRemainingMillis_extrapolatesFromElapsedAndProgress() {
        assertNull(estimateRemainingMillis(0L, 0.5f))
        assertNull(estimateRemainingMillis(10_000L, 0f))
        assertNull(estimateRemainingMillis(10_000L, 0.01f))
        assertEquals(10_000L, estimateRemainingMillis(10_000L, 0.5f))
        assertEquals(30_000L, estimateRemainingMillis(10_000L, 0.25f))
        assertEquals(0L, estimateRemainingMillis(10_000L, 0.999f))
        assertEquals(0L, estimateRemainingMillis(10_000L, 1f))
    }

    @Test
    fun formatShortDuration_formatsSecondsMinutesAndHours() {
        assertEquals("0s", formatShortDuration(0L))
        assertEquals("1s", formatShortDuration(1L))
        assertEquals("1s", formatShortDuration(800L))
        assertEquals("8s", formatShortDuration(7_500L))
        assertEquals("1m 05s", formatShortDuration(65_000L))
        assertEquals("59m 59s", formatShortDuration(3_599_000L))
        assertEquals("1h 01m", formatShortDuration(3_661_000L))
    }
}
