package io.github.xororz.localdream.ui.screens.settings

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.ui.screens.DataBackupDialog

@Composable
internal fun SettingsDialogHost(
    showBackupDialog: Boolean,
    onDismissBackup: () -> Unit,
    installedModelIds: () -> Set<String>,
    showCleanTempDialog: Boolean,
    tempScanBytes: Long,
    onDismissCleanTemp: () -> Unit,
    onConfirmCleanTemp: () -> Unit,
    showHelpDialog: Boolean,
    onDismissHelp: () -> Unit,
) {
    if (showBackupDialog) {
        DataBackupDialog(
            installedModelIds = installedModelIds(),
            onDismiss = onDismissBackup,
        )
    }

    if (showCleanTempDialog) {
        AlertDialog(
            onDismissRequest = onDismissCleanTemp,
            title = { Text(stringResource(R.string.clean_temp_files)) },
            text = {
                Text(
                    stringResource(
                        R.string.clean_temp_confirm,
                        AssetInventoryRepository.formatBytes(tempScanBytes),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmCleanTemp,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCleanTemp) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = onDismissHelp,
            title = { Text(stringResource(R.string.about_app)) },
            text = { Text(stringResource(R.string.must_read)) },
            confirmButton = {
                TextButton(onClick = onDismissHelp) {
                    Text(stringResource(R.string.got_it))
                }
            },
        )
    }
}
