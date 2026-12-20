package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Inline slider + direct numeric input editor opened from a parameter chip.
 * Every valid edit is applied immediately so the prompt page stays the single
 * source of truth; closing the sheet only dismisses the editor. Each field's
 * controls live in its own `ParamSheet*Editor` composable and share the pure
 * draft/stepping rules in [ParamSheetRules].
 */
@OptIn(ExperimentalMaterial3Api::class)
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
                QuickParameterField.STEPS -> ParamSheetStepsEditor(steps, onStepsChange)
                QuickParameterField.CFG -> ParamSheetCfgEditor(cfg, onCfgChange)
                QuickParameterField.BATCH -> ParamSheetBatchEditor(batchCounts, onBatchCountsChange)
                QuickParameterField.DENOISE -> ParamSheetDenoiseEditor(denoiseStrength, onDenoiseStrengthChange)
                QuickParameterField.SEED -> ParamSheetSeedEditor(seed, returnedSeed, onSeedChange)
                QuickParameterField.SCHEDULER -> ParamSheetSchedulerEditor(scheduler, onSchedulerChange)
                QuickParameterField.SIZE -> Unit
            }
            ParamSheetDoneButton(onDismiss = onDismiss)
        }
    }
}
