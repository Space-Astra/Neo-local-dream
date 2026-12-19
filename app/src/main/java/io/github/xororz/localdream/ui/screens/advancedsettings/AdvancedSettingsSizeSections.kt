package io.github.xororz.localdream.ui.screens.advancedsettings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.Resolution

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AspectRatioSection(
    aspectRatio: String,
    isRunning: Boolean,
    onAspectRatioSelected: (String) -> Unit,
    onCustomAspectRatioClick: () -> Unit,
) {
    val isCustom = isCustomAspectRatio(aspectRatio)
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.aspect_ratio),
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(
                ButtonGroupDefaults.ConnectedSpaceBetween,
            ),
        ) {
            ASPECT_RATIO_PRESETS.forEachIndexed { index, ratio ->
                ToggleButton(
                    checked = aspectRatio == ratio,
                    onCheckedChange = { checked ->
                        if (checked) onAspectRatioSelected(ratio)
                    },
                    shapes = connectedButtonShapes(aspectRatioPresetPosition(index)),
                    enabled = !isRunning,
                ) {
                    Text(ratio)
                }
            }
            ToggleButton(
                checked = isCustom,
                onCheckedChange = { onCustomAspectRatioClick() },
                shapes = connectedButtonShapes(ConnectedButtonPosition.TRAILING),
                enabled = !isRunning,
            ) {
                Text(
                    if (isCustom) {
                        aspectRatio
                    } else {
                        stringResource(R.string.aspect_ratio_custom)
                    },
                )
            }
        }
    }
}

@Composable
internal fun DitSizeSection(
    currentWidth: Int,
    currentHeight: Int,
    isRunning: Boolean,
    onDitWidthChange: (Float) -> Unit,
    onDitHeightChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.image_size, currentWidth, currentHeight),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            stringResource(R.string.width),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
            value = currentWidth.toFloat(),
            onValueChange = onDitWidthChange,
            valueRange = DIT_SIZE_SLIDER.range,
            steps = DIT_SIZE_SLIDER.steps,
            enabled = !isRunning,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(R.string.height),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
            value = currentHeight.toFloat(),
            onValueChange = onDitHeightChange,
            valueRange = DIT_SIZE_SLIDER.range,
            steps = DIT_SIZE_SLIDER.steps,
            enabled = !isRunning,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ResolutionSection(
    availableResolutions: List<Resolution>,
    currentWidth: Int,
    currentHeight: Int,
    isRunning: Boolean,
    onResolutionSelected: (Resolution) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.resolution),
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(
                ButtonGroupDefaults.ConnectedSpaceBetween,
            ),
        ) {
            availableResolutions.forEachIndexed { index, resolution ->
                ToggleButton(
                    checked = currentWidth == resolution.width &&
                        currentHeight == resolution.height,
                    onCheckedChange = { checked ->
                        if (checked) onResolutionSelected(resolution)
                    },
                    shapes = connectedButtonShapes(
                        connectedButtonPosition(index, availableResolutions.lastIndex),
                    ),
                    enabled = !isRunning,
                ) {
                    Text(resolution.toString())
                }
            }
        }
    }
}

@Composable
internal fun CpuImageSizeSection(
    currentWidth: Int,
    currentHeight: Int,
    onSizeChange: (Float) -> Unit,
) {
    AdvancedSettingsSliderSection(
        label = stringResource(
            R.string.image_size,
            currentWidth,
            currentHeight,
        ),
        value = currentWidth.toFloat(),
        onValueChange = onSizeChange,
        spec = CPU_IMAGE_SIZE_SLIDER,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RuntimeSection(
    useOpenCL: Boolean,
    onCpuSelected: () -> Unit,
    onGpuSelected: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(
            ButtonGroupDefaults.ConnectedSpaceBetween,
        ),
    ) {
        Text(
            "Runtime",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(end = 4.dp),
        )
        ToggleButton(
            checked = !useOpenCL,
            onCheckedChange = { checked ->
                if (checked) onCpuSelected()
            },
            shapes = connectedButtonShapes(ConnectedButtonPosition.LEADING),
            modifier = Modifier.weight(1f),
        ) {
            Text("CPU")
        }
        ToggleButton(
            checked = useOpenCL,
            onCheckedChange = { checked ->
                if (checked) onGpuSelected()
            },
            shapes = connectedButtonShapes(ConnectedButtonPosition.TRAILING),
            modifier = Modifier.weight(1f),
        ) {
            Text("GPU")
        }
    }
}
