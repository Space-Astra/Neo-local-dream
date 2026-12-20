package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * Shared title + direct numeric input + slider layout for the quick-edit
 * sheet's numeric fields. Validation text is only rendered when [errorHint] is
 * non-null; the slider value is clamped into [range].
 */
@Composable
internal fun ParamSheetNumericEditor(
    title: String,
    valueText: String,
    onValueTextChange: (String) -> Unit,
    sliderValue: Float,
    onSliderChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    sliderSteps: Int,
    errorHint: String?,
    keyboardType: KeyboardType = KeyboardType.Number,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = valueText,
            onValueChange = onValueTextChange,
            singleLine = true,
            isError = errorHint != null,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            supportingText = if (errorHint != null) {
                { Text(errorHint) }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
        )
        Slider(
            value = sliderValue.coerceIn(range.start, range.endInclusive),
            onValueChange = onSliderChange,
            valueRange = range,
            steps = sliderSteps,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
