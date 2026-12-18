package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import kotlin.math.roundToInt

/**
 * Inline slider + direct numeric input editor opened from a parameter chip.
 * Every valid edit is applied immediately so the prompt page stays the single
 * source of truth; closing the sheet only dismisses the editor.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ParameterQuickEditSheet(
    field: QuickParameterField,
    steps: Float,
    cfg: Float,
    batchCounts: Int,
    denoiseStrength: Float,
    seed: String,
    returnedSeed: Long?,
    scheduler: String,
    onStepsChange: (Float) -> Unit,
    onCfgChange: (Float) -> Unit,
    onBatchCountsChange: (Int) -> Unit,
    onDenoiseStrengthChange: (Float) -> Unit,
    onSeedChange: (String) -> Unit,
    onSchedulerChange: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (field) {
                QuickParameterField.STEPS -> StepsEditor(steps, onStepsChange)
                QuickParameterField.CFG -> CfgEditor(cfg, onCfgChange)
                QuickParameterField.BATCH -> BatchEditor(batchCounts, onBatchCountsChange)
                QuickParameterField.DENOISE -> DenoiseEditor(denoiseStrength, onDenoiseStrengthChange)
                QuickParameterField.SEED -> SeedEditor(seed, returnedSeed, onSeedChange)
                QuickParameterField.SCHEDULER -> SchedulerEditor(scheduler, onSchedulerChange)
                QuickParameterField.SIZE -> Unit
            }
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.param_edit_done))
            }
        }
    }
}

@Composable
private fun StepsEditor(steps: Float, onStepsChange: (Float) -> Unit) {
    var text by remember { mutableStateOf(steps.roundToInt().toString()) }
    val parsed = parseIntInRange(text, PARAM_STEPS_MIN, PARAM_STEPS_MAX)
    val error = if (text.isNotEmpty() && parsed == null) {
        stringResource(
            R.string.param_edit_invalid_hint,
            PARAM_STEPS_MIN.toString(),
            PARAM_STEPS_MAX.toString(),
        )
    } else {
        null
    }
    NumericParameterEditor(
        title = stringResource(R.string.param_edit_steps_title),
        valueText = text,
        onValueTextChange = { raw ->
            val clean = sanitizeIntegerInput(raw, maxLength = 2)
            text = clean
            parseIntInRange(clean, PARAM_STEPS_MIN, PARAM_STEPS_MAX)?.let {
                onStepsChange(it.toFloat())
            }
        },
        sliderValue = parsed?.toFloat() ?: steps,
        onSliderChange = { value ->
            val rounded = value.roundToInt()
            text = rounded.toString()
            onStepsChange(rounded.toFloat())
        },
        range = PARAM_STEPS_MIN.toFloat()..PARAM_STEPS_MAX.toFloat(),
        sliderSteps = PARAM_STEPS_MAX - PARAM_STEPS_MIN - 1,
        errorHint = error,
    )
}

@Composable
private fun CfgEditor(cfg: Float, onCfgChange: (Float) -> Unit) {
    var text by remember { mutableStateOf(formatCfgValue(cfg)) }
    val parsed = parseFloatInRange(text, PARAM_CFG_MIN, PARAM_CFG_MAX)
    val error = if (text.isNotEmpty() && parsed == null) {
        stringResource(
            R.string.param_edit_invalid_hint,
            PARAM_CFG_MIN.toInt().toString(),
            PARAM_CFG_MAX.toInt().toString(),
        )
    } else {
        null
    }
    NumericParameterEditor(
        title = stringResource(R.string.param_edit_cfg_title),
        valueText = text,
        onValueTextChange = { raw ->
            val clean = sanitizeDecimalInput(raw, maxDecimals = 2)
            text = clean
            parseFloatInRange(clean, PARAM_CFG_MIN, PARAM_CFG_MAX)?.let(onCfgChange)
        },
        sliderValue = parsed ?: cfg,
        onSliderChange = { value ->
            text = formatCfgValue(value)
            onCfgChange(value)
        },
        range = PARAM_CFG_MIN..PARAM_CFG_MAX,
        sliderSteps = 57,
        errorHint = error,
        keyboardType = KeyboardType.Decimal,
    )
}

@Composable
private fun BatchEditor(batchCounts: Int, onBatchCountsChange: (Int) -> Unit) {
    var text by remember { mutableStateOf(batchCounts.toString()) }
    val parsed = parseIntInRange(text, PARAM_BATCH_MIN, PARAM_BATCH_MAX)
    val error = if (text.isNotEmpty() && parsed == null) {
        stringResource(
            R.string.param_edit_invalid_hint,
            PARAM_BATCH_MIN.toString(),
            PARAM_BATCH_MAX.toString(),
        )
    } else {
        null
    }
    NumericParameterEditor(
        title = stringResource(R.string.param_edit_batch_title),
        valueText = text,
        onValueTextChange = { raw ->
            val clean = sanitizeIntegerInput(raw, maxLength = 2)
            text = clean
            parseIntInRange(clean, PARAM_BATCH_MIN, PARAM_BATCH_MAX)?.let(onBatchCountsChange)
        },
        sliderValue = (parsed ?: batchCounts).toFloat(),
        onSliderChange = { value ->
            val rounded = value.roundToInt()
            text = rounded.toString()
            onBatchCountsChange(rounded)
        },
        range = PARAM_BATCH_MIN.toFloat()..PARAM_BATCH_MAX.toFloat(),
        sliderSteps = PARAM_BATCH_MAX - PARAM_BATCH_MIN - 1,
        errorHint = error,
    )
}

@Composable
private fun DenoiseEditor(denoiseStrength: Float, onDenoiseStrengthChange: (Float) -> Unit) {
    var text by remember { mutableStateOf(formatDenoiseValue(denoiseStrength)) }
    val parsed = parseFloatInRange(text, PARAM_DENOISE_MIN, PARAM_DENOISE_MAX)
    val error = if (text.isNotEmpty() && parsed == null) {
        stringResource(
            R.string.param_edit_invalid_hint,
            PARAM_DENOISE_MIN.toInt().toString(),
            PARAM_DENOISE_MAX.toInt().toString(),
        )
    } else {
        null
    }
    NumericParameterEditor(
        title = stringResource(R.string.param_edit_denoise_title),
        valueText = text,
        onValueTextChange = { raw ->
            val clean = sanitizeDecimalInput(raw, maxDecimals = 2)
            text = clean
            parseFloatInRange(clean, PARAM_DENOISE_MIN, PARAM_DENOISE_MAX)?.let(onDenoiseStrengthChange)
        },
        sliderValue = parsed ?: denoiseStrength,
        onSliderChange = { value ->
            text = formatDenoiseValue(value)
            onDenoiseStrengthChange(value)
        },
        range = PARAM_DENOISE_MIN..PARAM_DENOISE_MAX,
        sliderSteps = 99,
        errorHint = error,
        keyboardType = KeyboardType.Decimal,
    )
}

@Composable
private fun SeedEditor(
    seed: String,
    returnedSeed: Long?,
    onSeedChange: (String) -> Unit,
) {
    var text by remember { mutableStateOf(seed) }
    val seedTooLarge = text.isNotEmpty() && text.toLongOrNull() == null
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.random_seed),
            style = MaterialTheme.typography.titleMedium,
        )
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                val clean = sanitizeIntegerInput(raw, maxLength = 19)
                text = clean
                if (clean.isEmpty() || clean.toLongOrNull() != null) {
                    onSeedChange(clean)
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = seedTooLarge,
            supportingText = {
                Text(
                    if (seedTooLarge) {
                        stringResource(R.string.param_edit_seed_invalid)
                    } else {
                        stringResource(R.string.param_edit_seed_hint)
                    },
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
        )
        if (returnedSeed != null) {
            FilledTonalButton(
                onClick = {
                    val value = returnedSeed.toString()
                    text = value
                    onSeedChange(value)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.use_last_seed, returnedSeed.toString()))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SchedulerEditor(scheduler: String, onSchedulerChange: (String) -> Unit) {
    val baseId = scheduler.removeSuffix("_karras")
    val karras = scheduler.endsWith("_karras")
    val karrasSupported = baseId != "lcm"
    val baseOptions = listOf(
        "dpm" to "DPM++ 2M",
        "dpm_sde" to "DPM++ 2M SDE",
        "euler_a" to "Euler A",
        "euler" to "Euler",
        "lcm" to "LCM",
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.param_edit_scheduler_title),
            style = MaterialTheme.typography.titleMedium,
        )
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
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                Switch(
                    checked = karras && karrasSupported,
                    enabled = karrasSupported,
                    onCheckedChange = { enable ->
                        onSchedulerChange(if (enable) "${baseId}_karras" else baseId)
                    },
                    modifier = Modifier.scale(0.8f),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            baseOptions.forEachIndexed { index, (id, label) ->
                val shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    baseOptions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                }
                ToggleButton(
                    checked = baseId == id,
                    onCheckedChange = { checked ->
                        if (checked) {
                            val nextKarras = karras && id != "lcm"
                            onSchedulerChange(if (nextKarras) "${id}_karras" else id)
                        }
                    },
                    shapes = shapes,
                ) {
                    Text(label)
                }
            }
        }
    }
}

@Composable
private fun NumericParameterEditor(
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
