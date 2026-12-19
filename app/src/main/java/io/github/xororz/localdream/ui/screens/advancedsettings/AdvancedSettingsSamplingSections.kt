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
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SchedulerSection(
    scheduler: String,
    onSchedulerChange: (String) -> Unit,
) {
    // Split scheduler id into base + Karras flag so the UI can offer one base
    // chip per family plus a single Karras switch, instead of listing every
    // combination.
    val selection = parseSchedulerSelection(scheduler)
    val baseId = selection.baseId
    val karrasSupported = selection.karrasSupported
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.scheduler),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                "Karras",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .alpha(if (karrasSupported) 1f else 0.4f),
            )
            CompositionLocalProvider(
                LocalMinimumInteractiveComponentSize provides Dp.Unspecified,
            ) {
                Switch(
                    checked = selection.karrasEnabled,
                    enabled = karrasSupported,
                    onCheckedChange = { enable ->
                        onSchedulerChange(selection.withKarras(enable))
                    },
                    modifier = Modifier.scale(0.8f),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(
                ButtonGroupDefaults.ConnectedSpaceBetween,
            ),
        ) {
            SCHEDULER_BASE_OPTIONS.forEachIndexed { index, (id, label) ->
                ToggleButton(
                    checked = baseId == id,
                    onCheckedChange = { checked ->
                        if (checked) {
                            onSchedulerChange(selection.withBase(id))
                        }
                    },
                    shapes = connectedButtonShapes(
                        connectedButtonPosition(index, SCHEDULER_BASE_OPTIONS.lastIndex),
                    ),
                ) {
                    Text(label)
                }
            }
        }
    }
}

@Composable
internal fun StepsSection(
    steps: Float,
    onStepsChange: (Float) -> Unit,
) {
    AdvancedSettingsSliderSection(
        label = stringResource(R.string.steps, stepsSummaryValue(steps)),
        value = steps,
        onValueChange = onStepsChange,
        spec = STEPS_SLIDER,
    )
}

@Composable
internal fun CfgSection(
    cfg: Float,
    onCfgChange: (Float) -> Unit,
) {
    AdvancedSettingsSliderSection(
        label = formatCfgScale(cfg),
        value = cfg,
        onValueChange = onCfgChange,
        spec = CFG_SLIDER,
    )
}

@Composable
internal fun BatchCountsSection(
    batchCounts: Int,
    onBatchCountsChange: (Float) -> Unit,
) {
    AdvancedSettingsSliderSection(
        label = stringResource(R.string.batch_count, batchCounts),
        value = batchCounts.toFloat(),
        onValueChange = onBatchCountsChange,
        spec = BATCH_COUNT_SLIDER,
    )
}

@Composable
internal fun DenoiseStrengthSection(
    denoiseStrength: Float,
    onDenoiseStrengthChange: (Float) -> Unit,
) {
    AdvancedSettingsSliderSection(
        label = formatDenoiseStrength(denoiseStrength),
        value = denoiseStrength,
        onValueChange = onDenoiseStrengthChange,
        spec = DENOISE_SLIDER,
    )
}
