package io.github.xororz.localdream.ui.components.paramshare

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.utils.ParamShareField

@Composable
internal fun fieldLabel(field: ParamShareField): String = when (field) {
    ParamShareField.PROMPT -> stringResource(R.string.image_prompt)
    ParamShareField.NEGATIVE_PROMPT -> stringResource(R.string.negative_prompt)
    ParamShareField.STEPS -> stringResource(R.string.share_field_steps)
    ParamShareField.CFG -> stringResource(R.string.share_field_cfg)
    ParamShareField.SEED -> stringResource(R.string.share_field_seed)
    ParamShareField.SCHEDULER -> stringResource(R.string.scheduler)
    ParamShareField.DENOISE_STRENGTH -> stringResource(R.string.share_field_denoise)
    ParamShareField.MODE -> stringResource(R.string.share_field_mode)
}

@Composable
internal fun FieldRow(field: ParamShareField, checked: Boolean, preview: String?, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
        }
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                fieldLabel(field),
                style = MaterialTheme.typography.titleSmall,
            )
            preview?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
internal fun SwitchRow(title: String, hint: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
internal fun ParamShareDialogColumn(
    @StringRes hintRes: Int,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            stringResource(hintRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

@Composable
internal fun ParamShareFieldList(
    fields: List<ParamShareField>,
    selected: Set<ParamShareField>,
    previewFor: (ParamShareField) -> String?,
    onToggle: (ParamShareField) -> Unit,
) {
    fields.forEach { field ->
        FieldRow(
            field = field,
            checked = field in selected,
            preview = previewFor(field),
            onToggle = { onToggle(field) },
        )
    }
}

@Composable
internal fun SelectionConfirmRow(
    available: List<ParamShareField>,
    selected: Set<ParamShareField>,
    @StringRes confirmLabelRes: Int,
    onToggleAll: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val allSelected = areAllFieldsSelected(selected, available)
        TextButton(onClick = onToggleAll) {
            Text(
                stringResource(
                    if (allSelected) R.string.deselect_all else R.string.select_all,
                ),
            )
        }
        Row {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
            TextButton(
                onClick = onConfirm,
                enabled = selected.isNotEmpty(),
            ) {
                Text(stringResource(confirmLabelRes))
            }
        }
    }
}
