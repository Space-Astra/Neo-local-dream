package io.github.xororz.localdream.ui.screens.draw

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R

@Composable
internal fun DrawRemainingColorPickerDialog(
    visible: Boolean,
    colorArgb: Int,
    onColorSelected: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    if (visible) {
        SimpleColorPickerDialog(
            initialColor = Color(colorArgb),
            onColorSelected = { pickedColor -> onColorSelected(pickedColor.toArgb()) },
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun DrawRemainingClearDialog(
    visible: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (visible) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(text = stringResource(R.string.draw_clear_title)) },
            text = { Text(text = stringResource(R.string.draw_clear_message)) },
            confirmButton = {
                TextButton(onClick = onConfirm) {
                    Text(stringResource(R.string.draw_clear_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
