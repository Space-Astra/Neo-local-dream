package io.github.xororz.localdream.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

@Composable
internal fun MaintenanceSection(
    onOpenBackup: () -> Unit,
    onCleanTemp: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingNavCard(
            icon = Icons.Default.SettingsBackupRestore,
            label = stringResource(R.string.backup_restore),
            onClick = onOpenBackup,
            modifier = Modifier.fillMaxWidth(),
        )
        SettingNavCard(
            icon = Icons.Default.CleaningServices,
            label = stringResource(R.string.clean_temp_files),
            onClick = onCleanTemp,
            modifier = Modifier.fillMaxWidth(),
        )
        SettingNavCard(
            icon = Icons.AutoMirrored.Filled.Help,
            label = stringResource(R.string.help),
            onClick = onOpenHelp,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
