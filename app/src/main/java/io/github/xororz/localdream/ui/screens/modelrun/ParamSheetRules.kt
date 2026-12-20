package io.github.xororz.localdream.ui.screens.modelrun

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Numeric editor configuration for one quick-edit parameter. Integer fields use
 * [maxDecimals] == 0, which selects whole-number parsing, rounding and slider
 * stepping; decimal fields format with [displayDecimals] fraction digits.
 * [maxLength] caps the digit count of integer drafts only (decimal typing is
 * bounded by [maxDecimals] instead).
 */
internal data class ParamSheetNumericSpec(
    val min: Float,
    val max: Float,
    val sliderSteps: Int,
    val displayDecimals: Int,
    val maxDecimals: Int,
    val maxLength: Int,
) {
    val isInteger: Boolean get() = maxDecimals == 0
    val range: ClosedFloatingPointRange<Float> get() = min..max
    val hintMin: String get() = min.toInt().toString()
    val hintMax: String get() = max.toInt().toString()
}

/** Result of filtering a raw text-field edit: the clean draft plus an applicable value when valid. */
internal data class ParamSheetTextApply(
    val text: String,
    val validValue: Float?,
)

/** Slider ranges, step counts and input rules for the quick-edit sheet fields. */
internal object ParamSheetRules {
    val steps = ParamSheetNumericSpec(
        min = PARAM_STEPS_MIN.toFloat(),
        max = PARAM_STEPS_MAX.toFloat(),
        sliderSteps = PARAM_STEPS_MAX - PARAM_STEPS_MIN - 1,
        displayDecimals = 0,
        maxDecimals = 0,
        maxLength = 2,
    )
    val cfg = ParamSheetNumericSpec(
        min = PARAM_CFG_MIN,
        max = PARAM_CFG_MAX,
        sliderSteps = 57,
        displayDecimals = 1,
        maxDecimals = 2,
        maxLength = 0,
    )
    val batch = ParamSheetNumericSpec(
        min = PARAM_BATCH_MIN.toFloat(),
        max = PARAM_BATCH_MAX.toFloat(),
        sliderSteps = PARAM_BATCH_MAX - PARAM_BATCH_MIN - 1,
        displayDecimals = 0,
        maxDecimals = 0,
        maxLength = 2,
    )
    val denoise = ParamSheetNumericSpec(
        min = PARAM_DENOISE_MIN,
        max = PARAM_DENOISE_MAX,
        sliderSteps = 99,
        displayDecimals = 2,
        maxDecimals = 2,
        maxLength = 0,
    )
}

/** Formats an applied value exactly like the sheet's draft text: whole numbers or fixed decimals. */
internal fun paramSheetFormatValue(spec: ParamSheetNumericSpec, value: Float): String = if (spec.isInteger) {
    value.roundToInt().toString()
} else {
    String.format(Locale.US, "%.${spec.displayDecimals}f", value)
}

/** Filters raw typing into a legal draft: integer digits are capped, decimals limited. */
internal fun paramSheetSanitizeInput(spec: ParamSheetNumericSpec, raw: String): String = if (spec.isInteger) {
    sanitizeIntegerInput(raw, maxLength = spec.maxLength)
} else {
    sanitizeDecimalInput(raw, maxDecimals = spec.maxDecimals)
}

/** Returns the draft as an applicable value, or null while it is blank or outside the field range. */
internal fun paramSheetParse(spec: ParamSheetNumericSpec, text: String): Float? = if (spec.isInteger) {
    parseIntInRange(text, spec.min.toInt(), spec.max.toInt())?.toFloat()
} else {
    parseFloatInRange(text, spec.min, spec.max)
}

/** The invalid-value hint shows only for a non-empty draft that does not parse in range. */
internal fun paramSheetErrorVisible(spec: ParamSheetNumericSpec, text: String): Boolean = text.isNotEmpty() && paramSheetParse(spec, text) == null

/** Parses a raw edit and maps it to the sanitized draft plus the value to apply, if any. */
internal fun paramSheetApplyTextInput(spec: ParamSheetNumericSpec, raw: String): ParamSheetTextApply {
    val clean = paramSheetSanitizeInput(spec, raw)
    return ParamSheetTextApply(text = clean, validValue = paramSheetParse(spec, clean))
}

/** The slider sits on the parsed draft when valid, otherwise on the last committed value. */
internal fun paramSheetSliderValue(spec: ParamSheetNumericSpec, text: String, fallback: Float): Float = paramSheetParse(spec, text) ?: fallback

/** Maps a slider position to the value applied to the prompt page: integers snap to whole numbers. */
internal fun paramSheetSliderApplyValue(spec: ParamSheetNumericSpec, value: Float): Float = if (spec.isInteger) value.roundToInt().toFloat() else value

/** Maps a slider position to the draft text shown after snapping. */
internal fun paramSheetSliderText(spec: ParamSheetNumericSpec, value: Float): String = paramSheetFormatValue(spec, paramSheetSliderApplyValue(spec, value))

/** Long.MAX_VALUE has 19 digits; longer digit strings cannot round-trip through toLongOrNull. */
internal const val PARAM_SHEET_SEED_MAX_LENGTH = 19

/** Filters seed typing to digits capped at 19 characters. */
internal fun paramSheetSeedText(raw: String): String = sanitizeIntegerInput(raw, maxLength = PARAM_SHEET_SEED_MAX_LENGTH)

/** A non-empty seed outside Long range is flagged invalid while staying in the draft. */
internal fun paramSheetSeedTooLarge(text: String): Boolean = text.isNotEmpty() && text.toLongOrNull() == null

/** Only an empty (random) or Long-parseable seed is committed to the prompt page. */
internal fun paramSheetSeedShouldCommit(text: String): Boolean = !paramSheetSeedTooLarge(text)
