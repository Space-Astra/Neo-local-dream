package io.github.xororz.localdream.ui.screens.upscale

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.utils.UPSCALER_NATIVE_SCALE

// Selectable upscale ratios. The model runs natively at UPSCALER_NATIVE_SCALE;
// smaller ratios are produced by downscaling its result.
private val upscaleScaleOptions = listOf(2, 3, UPSCALER_NATIVE_SCALE)

/** Scale label, connected toggle-button group, and hint copy. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpscalerDialogPartsScaleSelector(
    selectedScale: Int,
    onSelectScale: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.upscale_scale_label),
            style = MaterialTheme.typography.titleSmall,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                ButtonGroupDefaults.ConnectedSpaceBetween,
            ),
        ) {
            upscaleScaleOptions.forEachIndexed { index, scale ->
                val shapes = when (upscalerDialogScaleSlot(index, upscaleScaleOptions.size)) {
                    UpscalerDialogScaleSlot.LEADING ->
                        ButtonGroupDefaults.connectedLeadingButtonShapes()

                    UpscalerDialogScaleSlot.TRAILING ->
                        ButtonGroupDefaults.connectedTrailingButtonShapes()

                    UpscalerDialogScaleSlot.MIDDLE ->
                        ButtonGroupDefaults.connectedMiddleButtonShapes()
                }
                ToggleButton(
                    checked = selectedScale == scale,
                    onCheckedChange = { checked -> if (checked) onSelectScale(scale) },
                    shapes = shapes,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.upscale_factor, scale))
                }
            }
        }
        Text(
            text = stringResource(R.string.upscale_scale_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
