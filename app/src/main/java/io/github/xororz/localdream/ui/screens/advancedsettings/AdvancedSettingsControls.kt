package io.github.xororz.localdream.ui.screens.advancedsettings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun connectedButtonShapes(position: ConnectedButtonPosition): ToggleButtonShapes = when (position) {
    ConnectedButtonPosition.LEADING -> ButtonGroupDefaults.connectedLeadingButtonShapes()
    ConnectedButtonPosition.MIDDLE -> ButtonGroupDefaults.connectedMiddleButtonShapes()
    ConnectedButtonPosition.TRAILING -> ButtonGroupDefaults.connectedTrailingButtonShapes()
}

@Composable
internal fun AdvancedSettingsSliderSection(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    spec: AdvancedSliderSpec,
    enabled: Boolean = true,
) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = spec.range,
            steps = spec.steps,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
