package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

/** Compact entry that opens the full advanced-settings dialog from the prompt header. */
@Composable
internal fun RunBodyPromptSectionsAdvancedEntry(
    onOpenAdvancedSettings: () -> Unit,
) {
    TextButton(
        onClick = onOpenAdvancedSettings,
        contentPadding = PaddingValues(
            horizontal = 8.dp,
            vertical = 8.dp,
        ),
    ) {
        Text(
            stringResource(R.string.advanced_settings),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(end = 4.dp),
        )
        Icon(
            Icons.Default.Settings,
            contentDescription = stringResource(R.string.settings),
            modifier = Modifier.size(20.dp),
        )
    }
}
