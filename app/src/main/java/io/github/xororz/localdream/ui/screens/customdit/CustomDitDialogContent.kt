package io.github.xororz.localdream.ui.screens.customdit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.storage.SharedBlobRecord
import io.github.xororz.localdream.ui.screens.CustomDitAssemblyHelper
import io.github.xororz.localdream.ui.screens.DitSlotSource

/** Source plus picker callbacks for one DiT component slot row. */
internal data class CustomDitSlotBinding(
    val source: DitSlotSource?,
    val onPickLocal: () -> Unit,
    val onPickShared: (SharedBlobRecord) -> Unit,
)

/** Hint, name field, architecture chips and component slots of the custom DiT dialog. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomDitDialogContent(
    modelName: String,
    onModelNameChange: (String) -> Unit,
    nameError: CustomDitNameError?,
    ditKind: String,
    onDitKindSelect: (String) -> Unit,
    ditSlot: CustomDitSlotBinding,
    llmSlot: CustomDitSlotBinding,
    visionSlot: CustomDitSlotBinding,
    vaeSlot: CustomDitSlotBinding,
    tokenizerSlot: CustomDitSlotBinding,
    sharedBlobs: List<SharedBlobRecord>,
    needsVision: Boolean,
) {
    val nameErrorText = when (nameError) {
        CustomDitNameError.RESERVED -> stringResource(R.string.custom_model_id_reserved)
        CustomDitNameError.DUPLICATE -> stringResource(R.string.rename_name_exists)
        null -> null
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.custom_dit_dialog_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = modelName,
            onValueChange = onModelNameChange,
            label = { Text(stringResource(R.string.rename_model_label)) },
            singleLine = true,
            isError = nameErrorText != null,
            supportingText = nameErrorText?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = stringResource(R.string.custom_dit_arch_label),
            style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CustomDitAssemblyHelper.SUPPORTED_DIT_KINDS.forEach { kind ->
                FilterChip(
                    selected = ditKind == kind,
                    onClick = { onDitKindSelect(kind) },
                    label = { Text(kind.uppercase()) },
                )
            }
        }

        DitComponentSlotRow(
            title = stringResource(R.string.custom_dit_slot_dit),
            source = ditSlot.source,
            matchingShared = emptyList(),
            onPickLocal = ditSlot.onPickLocal,
            onPickShared = ditSlot.onPickShared,
        )
        DitComponentSlotRow(
            title = stringResource(R.string.custom_dit_slot_llm),
            source = llmSlot.source,
            matchingShared = CustomDitModelRules.matchingSharedBlobs(
                sharedBlobs,
                CustomDitModelRules.LLM_SHARED_FILE,
            ),
            onPickLocal = llmSlot.onPickLocal,
            onPickShared = llmSlot.onPickShared,
        )
        if (needsVision) {
            DitComponentSlotRow(
                title = stringResource(R.string.custom_dit_slot_vision),
                source = visionSlot.source,
                matchingShared = CustomDitModelRules.matchingSharedBlobs(
                    sharedBlobs,
                    CustomDitModelRules.VISION_SHARED_FILE,
                ),
                onPickLocal = visionSlot.onPickLocal,
                onPickShared = visionSlot.onPickShared,
            )
        }
        DitComponentSlotRow(
            title = stringResource(R.string.custom_dit_slot_vae),
            source = vaeSlot.source,
            matchingShared = CustomDitModelRules.matchingSharedBlobs(
                sharedBlobs,
                CustomDitModelRules.VAE_SHARED_FILE,
            ),
            onPickLocal = vaeSlot.onPickLocal,
            onPickShared = vaeSlot.onPickShared,
        )
        DitComponentSlotRow(
            title = stringResource(R.string.custom_dit_slot_tokenizer),
            source = tokenizerSlot.source,
            matchingShared = CustomDitModelRules.matchingSharedBlobs(
                sharedBlobs,
                CustomDitModelRules.TOKENIZER_SHARED_FILE,
            ),
            onPickLocal = tokenizerSlot.onPickLocal,
            onPickShared = tokenizerSlot.onPickShared,
        )
    }
}
