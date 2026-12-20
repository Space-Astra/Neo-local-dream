package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R

/**
 * Batch-count quick editor: integer draft, slider values rounded to whole
 * batches, and only in-range counts applied to the prompt page.
 */
@Composable
internal fun ParamSheetBatchEditor(batchCounts: Int, onBatchCountsChange: (Int) -> Unit) {
    val spec = ParamSheetRules.batch
    var text by remember { mutableStateOf(paramSheetFormatValue(spec, batchCounts.toFloat())) }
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
        title = stringResource(R.string.param_edit_batch_title),
        valueText = text,
        onValueTextChange = { raw ->
            val applied = paramSheetApplyTextInput(spec, raw)
            text = applied.text
            applied.validValue?.let { onBatchCountsChange(it.toInt()) }
        },
        sliderValue = paramSheetSliderValue(spec, text, batchCounts.toFloat()),
        onSliderChange = { value ->
            text = paramSheetSliderText(spec, value)
            onBatchCountsChange(paramSheetSliderApplyValue(spec, value).toInt())
        },
        range = spec.range,
        sliderSteps = spec.sliderSteps,
        errorHint = error,
    )
}
