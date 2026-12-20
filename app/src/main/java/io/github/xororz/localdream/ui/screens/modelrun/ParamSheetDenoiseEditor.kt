package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import io.github.xororz.localdream.R

/**
 * Denoise quick editor: decimal draft in 0..1 with two fraction digits, both
 * for typed values and for slider-driven formatting.
 */
@Composable
internal fun ParamSheetDenoiseEditor(denoiseStrength: Float, onDenoiseStrengthChange: (Float) -> Unit) {
    val spec = ParamSheetRules.denoise
    var text by remember { mutableStateOf(paramSheetFormatValue(spec, denoiseStrength)) }
    val error = if (paramSheetErrorVisible(spec, text)) {
        stringResource(
            R.string.param_edit_invalid_hint,
            spec.hintMin,
            spec.hintMax,
        )
    } else {
        null
    }
    ParamSheetNumericEditor(
        title = stringResource(R.string.param_edit_denoise_title),
        valueText = text,
        onValueTextChange = { raw ->
            val applied = paramSheetApplyTextInput(spec, raw)
            text = applied.text
            applied.validValue?.let(onDenoiseStrengthChange)
        },
        sliderValue = paramSheetSliderValue(spec, text, denoiseStrength),
        onSliderChange = { value ->
            text = paramSheetSliderText(spec, value)
            onDenoiseStrengthChange(paramSheetSliderApplyValue(spec, value))
        },
        range = spec.range,
        sliderSteps = spec.sliderSteps,
        errorHint = error,
        keyboardType = KeyboardType.Decimal,
    )
}
