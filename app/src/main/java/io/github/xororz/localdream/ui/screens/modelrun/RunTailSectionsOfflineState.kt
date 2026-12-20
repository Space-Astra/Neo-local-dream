package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R

/**
 * Explicit fallback state shown over the scaffold when no catalog model can be
 * rendered because the remote host is unreachable (or no longer offers the
 * selected model). The scaffold content padding keeps it clear of the top bar.
 */
@Composable
internal fun RunTailSectionsOfflineState(paddingValues: PaddingValues) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.remote_banner_offline),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
