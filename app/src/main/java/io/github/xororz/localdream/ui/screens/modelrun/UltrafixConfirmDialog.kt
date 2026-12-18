package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationDefaults
import kotlin.math.roundToInt

/**
 * UltraFix parameter confirmation dialog: independent steps / denoise-step
 * controls, the quality-denoise toggle and a read-only preview of the prompts
 * that will actually run. All state is passed in explicitly; persistence and
 * clamping stay with [GenerationParameterStateHolder].
 */
@Composable
internal fun UltrafixConfirmDialog(
    sourceWidth: Int,
    sourceHeight: Int,
    canvasSize: Int,
    ultrafixSteps: Float,
    ultrafixDenoiseSteps: Int,
    ultrafixQualityDenoise: Boolean,
    promptText: String,
    negativePromptText: String,
    onStepsChange: (Float) -> Unit,
    onDenoiseStepsChange: (Int) -> Unit,
    onQualityDenoiseChange: (Boolean) -> Unit,
    onRestoreDefaults: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ultrafix)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.ultrafix_confirm_hint))
                Text(
                    stringResource(
                        R.string.ultrafix_source_info,
                        sourceWidth,
                        sourceHeight,
                        canvasSize,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    stringResource(R.string.ultrafix_longpress_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Independent UltraFix steps (1..20). Lowering steps also
                // tightens the denoise-step cap below.
                val denoiseStepsMax =
                    minOf(GenerationDefaults.ULTRAFIX_DENOISE_STEPS_MAX, ultrafixSteps.roundToInt())
                Text(
                    stringResource(R.string.steps, ultrafixSteps.roundToInt()),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Slider(
                    value = ultrafixSteps,
                    onValueChange = onStepsChange,
                    valueRange = GenerationDefaults.ULTRAFIX_STEPS_MIN..GenerationDefaults.ULTRAFIX_STEPS_MAX,
                    steps = 18,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Independent UltraFix denoise steps (0..min(10, steps)):
                // how many of the total steps actually denoise.
                Text(
                    stringResource(R.string.ultrafix_denoise_steps_label, ultrafixDenoiseSteps),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Slider(
                    value = ultrafixDenoiseSteps.toFloat(),
                    onValueChange = { onDenoiseStepsChange(it.roundToInt()) },
                    valueRange = 0f..denoiseStepsMax.toFloat(),
                    steps = (denoiseStepsMax - 1).coerceAtLeast(0),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Quality-denoise toggle: run UltraFix on neutral quality
                // tags instead of the prompt-page prompt. On by default.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(
                            R.string.ultrafix_quality_denoise_desc,
                            GenerationDefaults.ULTRAFIX_QUALITY_PROMPT,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = ultrafixQualityDenoise,
                        onCheckedChange = onQualityDenoiseChange,
                    )
                }

                TextButton(
                    onClick = onRestoreDefaults,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.ultrafix_restore_defaults))
                }

                Text(
                    stringResource(R.string.ultrafix_other_params_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // The prompts are only a reminder of what will run; show a
                // truncated preview instead of the full text. With the toggle
                // on, UltraFix runs on the quality tags, so preview those
                // instead of the prompt-page text.
                fun preview(text: String) = if (text.length > 80) text.take(80) + "..." else text
                val ultrafixPreviewPrompt =
                    if (ultrafixQualityDenoise) {
                        GenerationDefaults.ULTRAFIX_QUALITY_PROMPT
                    } else {
                        promptText
                    }
                if (ultrafixPreviewPrompt.isNotBlank()) {
                    Text(
                        stringResource(R.string.image_prompt),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        preview(ultrafixPreviewPrompt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (negativePromptText.isNotBlank()) {
                    Text(
                        stringResource(R.string.negative_prompt),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        preview(negativePromptText),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
