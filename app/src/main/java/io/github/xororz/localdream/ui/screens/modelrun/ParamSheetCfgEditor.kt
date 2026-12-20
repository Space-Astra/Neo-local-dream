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
 * CFG quick editor: accepts up to two decimal digits while the slider and
 * committed value format to one decimal, matching the parameter chip.
 */
@Composable
internal fun ParamSheetCfgEditor(cfg: Float, onCfgChange: (Float) -> Unit) {
    val spec = ParamSheetRules.cfg
    var text by remember { mutableStateOf(paramSheetFormatValue(spec, cfg)) }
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
        title = stringResource(R.string.param_edit_cfg_title),
        valueText = text,
        onValueTextChange = { raw ->
            val applied = paramSheetApplyTextInput(spec, raw)
            text = applied.text
            applied.validValue?.let(onCfgChange)
        },
        sliderValue = paramSheetSliderValue(spec, text, cfg),
        onSliderChange = { value ->
            text = paramSheetSliderText(spec, value)
            onCfgChange(paramSheetSliderApplyValue(spec, value))
        },
        range = spec.range,
        sliderSteps = spec.sliderSteps,
        errorHint = error,
        keyboardType = KeyboardType.Decimal,
    )
}
