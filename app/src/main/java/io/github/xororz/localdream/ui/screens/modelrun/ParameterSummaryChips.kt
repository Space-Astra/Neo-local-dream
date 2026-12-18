package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

/**
 * One-glance parameter strip on the prompt page. Every chip opens its editor
 * directly instead of forcing users into the full advanced-settings dialog.
 */
@Composable
internal fun ParameterSummaryChips(
    isFixedCanvas: Boolean,
    aspectRatio: String,
    width: Int,
    height: Int,
    steps: Int,
    cfg: Float,
    batchCounts: Int,
    denoiseStrength: Float,
    useImg2img: Boolean,
    seed: String,
    scheduler: String,
    enabled: Boolean,
    onChipClick: (QuickParameterField) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cfgText = remember(cfg) { formatCfgValue(cfg) }
    val denoiseText = remember(denoiseStrength) { formatDenoiseValue(denoiseStrength) }
    val sizeLabel = if (isFixedCanvas && aspectRatio != "1:1") {
        stringResource(R.string.param_size_aspect_short, width, height, aspectRatio)
    } else {
        stringResource(R.string.param_size_short, width, height)
    }
    val seedLabel = if (seed.isBlank()) {
        stringResource(R.string.param_seed_random)
    } else {
        stringResource(R.string.param_seed_value, seed)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ParameterChip(
            label = sizeLabel,
            icon = Icons.Default.AspectRatio,
            enabled = enabled,
            onClick = { onChipClick(QuickParameterField.SIZE) },
        )
        ParameterChip(
            label = stringResource(R.string.param_steps_short, steps),
            icon = Icons.Default.Tune,
            enabled = enabled,
            onClick = { onChipClick(QuickParameterField.STEPS) },
        )
        ParameterChip(
            label = stringResource(R.string.param_cfg_short, cfgText),
            icon = Icons.Default.Bolt,
            enabled = enabled,
            onClick = { onChipClick(QuickParameterField.CFG) },
        )
        ParameterChip(
            label = formatSchedulerName(scheduler),
            icon = Icons.Default.Timer,
            enabled = enabled,
            onClick = { onChipClick(QuickParameterField.SCHEDULER) },
        )
        if (useImg2img) {
            ParameterChip(
                label = stringResource(R.string.param_denoise_short, denoiseText),
                icon = Icons.Default.Opacity,
                enabled = enabled,
                onClick = { onChipClick(QuickParameterField.DENOISE) },
            )
        }
        ParameterChip(
            label = stringResource(R.string.param_batch_short, batchCounts),
            icon = Icons.Default.Layers,
            enabled = enabled,
            onClick = { onChipClick(QuickParameterField.BATCH) },
        )
        ParameterChip(
            label = seedLabel,
            icon = Icons.Default.Casino,
            enabled = enabled,
            onClick = { onChipClick(QuickParameterField.SEED) },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ParameterChip(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    AssistChip(
        onClick = onClick,
        enabled = enabled,
        label = {
            Text(
                text = label,
                maxLines = 1,
                style = MaterialTheme.typography.labelLarge,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(AssistChipDefaults.IconSize),
            )
        },
    )
}
