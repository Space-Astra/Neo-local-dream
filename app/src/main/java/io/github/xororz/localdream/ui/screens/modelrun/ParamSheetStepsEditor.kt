package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R

/**
 * Steps quick editor: the draft text stays in sync with both the text field
 * and the slider, applying every valid edit immediately.
 */
@Composable
internal fun ParamSheetStepsEditor(steps: Float, onStepsChange: (Float) -> Unit) {
    val spec = ParamSheetRules.steps
    var text by remember { mutableStateOf(paramSheetFormatValue(spec, steps)) }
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
        title = stringResource(R.string.param_edit_steps_title),
        valueText = text,
        onValueTextChange = { raw ->
            val applied = paramSheetApplyTextInput(spec, raw)
            text = applied.text
            applied.validValue?.let(onStepsChange)
        },
        sliderValue = paramSheetSliderValue(spec, text, steps),
        onSliderChange = { value ->
            text = paramSheetSliderText(spec, value)
            onStepsChange(paramSheetSliderApplyValue(spec, value))
        },
        range = spec.range,
        sliderSteps = spec.sliderSteps,
        errorHint = error,
    )
}
