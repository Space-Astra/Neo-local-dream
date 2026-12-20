package io.github.xororz.localdream.ui.screens.upscale

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

/** Cancel/confirm action row rendered in the dialog's confirmButton slot. */
@Composable
fun UpscalerDialogPartsActions(
    confirmEnabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.cancel))
        }
        Button(
            onClick = onConfirm,
            enabled = confirmEnabled,
        ) {
            Text(stringResource(R.string.confirm))
        }
    }
}
