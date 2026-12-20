package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParamSheetRulesTest {
    @Test
    fun specs_matchLegacyRangesSliderStepsAndHintBounds() {
        val steps = ParamSheetRules.steps
        assertTrue(steps.isInteger)
        assertEquals(1f, steps.min)
        assertEquals(50f, steps.max)
        assertEquals(1f..50f, steps.range)
        assertEquals(48, steps.sliderSteps)
        assertEquals("1", steps.hintMin)
        assertEquals("50", steps.hintMax)

        val cfg = ParamSheetRules.cfg
        assertFalse(cfg.isInteger)
        assertEquals(1f, cfg.min)
        assertEquals(30f, cfg.max)
        assertEquals(1f..30f, cfg.range)
        assertEquals(57, cfg.sliderSteps)
        assertEquals(1, cfg.displayDecimals)
        assertEquals(2, cfg.maxDecimals)
        assertEquals("1", cfg.hintMin)
        assertEquals("30", cfg.hintMax)

        val batch = ParamSheetRules.batch
        assertTrue(batch.isInteger)
        assertEquals(1f..10f, batch.range)
        assertEquals(8, batch.sliderSteps)
        assertEquals("1", batch.hintMin)
        assertEquals("10", batch.hintMax)

        val denoise = ParamSheetRules.denoise
        assertFalse(denoise.isInteger)
        assertEquals(0f..1f, denoise.range)
        assertEquals(99, denoise.sliderSteps)
        assertEquals(2, denoise.displayDecimals)
        assertEquals("0", denoise.hintMin)
        assertEquals("1", denoise.hintMax)
    }

    @Test
    fun steps_acceptWholeNumbersInRangeAndCapDraftAtTwoDigits() {
        val spec = ParamSheetRules.steps
        assertEquals("20", paramSheetFormatValue(spec, 20f))
        assertEquals("20", paramSheetFormatValue(spec, 20.4f))
        assertEquals("21", paramSheetFormatValue(spec, 20.6f))

        val typed = paramSheetApplyTextInput(spec, "2a5")
        assertEquals("25", typed.text)
        assertEquals(25f, typed.validValue)

        // Two digits max: "123" is truncated to the valid "12" before parsing.
        val truncated = paramSheetApplyTextInput(spec, "123")
        assertEquals("12", truncated.text)
        assertEquals(12f, truncated.validValue)

        assertEquals(1f, paramSheetParse(spec, "1"))
        assertEquals(50f, paramSheetParse(spec, "50"))
        assertNull(paramSheetParse(spec, "0"))
        assertNull(paramSheetParse(spec, "51"))
        assertNull(paramSheetParse(spec, "12.5"))
    }

    @Test
    fun steps_invalidDraftKeepsTextButSuppressesApplyAndShowsHint() {
        val spec = ParamSheetRules.steps
        val tooLow = paramSheetApplyTextInput(spec, "0")
        assertEquals("0", tooLow.text)
        assertNull(tooLow.validValue)
        assertTrue(paramSheetErrorVisible(spec, tooLow.text))

        val tooHigh = paramSheetApplyTextInput(spec, "51")
        assertEquals("51", tooHigh.text)
        assertNull(tooHigh.validValue)
        assertTrue(paramSheetErrorVisible(spec, tooHigh.text))

        // Empty text is allowed while editing and never shows the invalid hint.
        val blank = paramSheetApplyTextInput(spec, "abc")
        assertEquals("", blank.text)
        assertNull(blank.validValue)
        assertFalse(paramSheetErrorVisible(spec, blank.text))
    }

    @Test
    fun steps_sliderSnapsToWholeNumbersAndUpdatesBothDraftAndValue() {
        val spec = ParamSheetRules.steps
        assertEquals(13f, paramSheetSliderApplyValue(spec, 12.6f))
        assertEquals("13", paramSheetSliderText(spec, 12.6f))
        assertEquals("12", paramSheetSliderText(spec, 12.4f))
        assertEquals(13f, paramSheetSliderValue(spec, "13", fallback = 20f))
        assertEquals(20f, paramSheetSliderValue(spec, "", fallback = 20f))
        assertEquals(20f, paramSheetSliderValue(spec, "99", fallback = 20f))
    }

    @Test
    fun cfg_formatsOneDecimalAndAcceptsTwoDecimalTypingWithinRange() {
        val spec = ParamSheetRules.cfg
        assertEquals("7.0", paramSheetFormatValue(spec, 7f))
        assertEquals("7.5", paramSheetFormatValue(spec, 7.5f))
        assertEquals("30.0", paramSheetFormatValue(spec, 30f))

        val typed = paramSheetApplyTextInput(spec, "7.256")
        assertEquals("7.25", typed.text)
        assertEquals(7.25f, typed.validValue)

        val comma = paramSheetApplyTextInput(spec, "7,25")
        assertEquals("7.25", comma.text)
        assertEquals(7.25f, comma.validValue)

        val leadingDot = paramSheetApplyTextInput(spec, ".5")
        assertEquals("0.5", leadingDot.text)
        assertNull(leadingDot.validValue)
        assertTrue(paramSheetErrorVisible(spec, leadingDot.text))

        assertEquals(1f, paramSheetParse(spec, "1"))
        assertEquals(30f, paramSheetParse(spec, "30"))
        assertNull(paramSheetParse(spec, "0.9"))
        assertNull(paramSheetParse(spec, "31"))
        assertNull(paramSheetParse(spec, "NaN"))
    }

    @Test
    fun cfg_sliderKeepsRawValueAndReformatsDraftToOneDecimal() {
        val spec = ParamSheetRules.cfg
        assertEquals(7.25f, paramSheetSliderApplyValue(spec, 7.25f))
        assertEquals("12.3", paramSheetSliderText(spec, 12.34f))
        assertEquals("12.4", paramSheetSliderText(spec, 12.39f))
        assertEquals(7.25f, paramSheetSliderValue(spec, "7.25", fallback = 3f))
        assertEquals(3f, paramSheetSliderValue(spec, "31", fallback = 3f))
    }

    @Test
    fun batch_usesIntegerParsingRoundingAndTwoDigitCap() {
        val spec = ParamSheetRules.batch
        assertEquals("4", paramSheetFormatValue(spec, 4f))

        val typed = paramSheetApplyTextInput(spec, "3x")
        assertEquals("3", typed.text)
        assertEquals(3f, typed.validValue)

        assertEquals(10f, paramSheetParse(spec, "10"))
        assertNull(paramSheetParse(spec, "11"))

        val tooHigh = paramSheetApplyTextInput(spec, "123")
        assertEquals("12", tooHigh.text)
        assertNull(tooHigh.validValue)
        assertTrue(paramSheetErrorVisible(spec, tooHigh.text))

        assertEquals(3f, paramSheetSliderApplyValue(spec, 2.6f))
        assertEquals("3", paramSheetSliderText(spec, 2.6f))
        assertEquals(4f, paramSheetSliderValue(spec, "4", fallback = 1f))
        assertEquals(1f, paramSheetSliderValue(spec, "0", fallback = 1f))
    }

    @Test
    fun denoise_formatsTwoDecimalsAndStaysWithinZeroToOne() {
        val spec = ParamSheetRules.denoise
        assertEquals("0.00", paramSheetFormatValue(spec, 0f))
        assertEquals("0.50", paramSheetFormatValue(spec, 0.5f))
        assertEquals("1.00", paramSheetFormatValue(spec, 1f))

        val zero = paramSheetApplyTextInput(spec, "0")
        assertEquals("0", zero.text)
        assertEquals(0f, zero.validValue)

        val one = paramSheetApplyTextInput(spec, "1")
        assertEquals("1", one.text)
        assertEquals(1f, one.validValue)

        val leadingDot = paramSheetApplyTextInput(spec, ",5")
        assertEquals("0.5", leadingDot.text)
        assertEquals(0.5f, leadingDot.validValue)

        val truncated = paramSheetApplyTextInput(spec, "0.123")
        assertEquals("0.12", truncated.text)
        assertEquals(0.12f, truncated.validValue)

        val tooHigh = paramSheetApplyTextInput(spec, "1.01")
        assertEquals("1.01", tooHigh.text)
        assertNull(tooHigh.validValue)
        assertTrue(paramSheetErrorVisible(spec, tooHigh.text))

        val blank = paramSheetApplyTextInput(spec, "abc")
        assertEquals("", blank.text)
        assertNull(blank.validValue)
        assertFalse(paramSheetErrorVisible(spec, blank.text))
    }

    @Test
    fun denoise_sliderKeepsFractionAndReformatsDraftToTwoDecimals() {
        val spec = ParamSheetRules.denoise
        assertEquals(0.37f, paramSheetSliderApplyValue(spec, 0.37f))
        assertEquals("0.37", paramSheetSliderText(spec, 0.37f))
        assertEquals("1.00", paramSheetSliderText(spec, 1f))
        assertEquals(0.37f, paramSheetSliderValue(spec, "0.37", fallback = 0f))
        assertEquals(0.25f, paramSheetSliderValue(spec, "1.5", fallback = 0.25f))
    }

    @Test
    fun seed_draftKeepsDigitsUpToNineteenCharacters() {
        assertEquals("123", paramSheetSeedText("a1b2c3"))
        assertEquals("", paramSheetSeedText("abc"))
        assertEquals(
            "1234567890123456789",
            paramSheetSeedText("123456789012345678901234"),
        )
        assertEquals(19, PARAM_SHEET_SEED_MAX_LENGTH)
    }

    @Test
    fun seed_overflowIsFlaggedAndNotCommittedWhileBlankAndValidCommit() {
        assertFalse(paramSheetSeedTooLarge(""))
        assertFalse(paramSheetSeedTooLarge("42"))
        assertFalse(paramSheetSeedTooLarge("9223372036854775807"))

        assertTrue(paramSheetSeedTooLarge("9223372036854775808"))
        assertTrue(paramSheetSeedTooLarge("12345678901234567890"))

        assertTrue(paramSheetSeedShouldCommit(""))
        assertTrue(paramSheetSeedShouldCommit("9223372036854775807"))
        assertFalse(paramSheetSeedShouldCommit("9223372036854775808"))
    }
}
