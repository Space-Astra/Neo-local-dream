package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.screens.advancedsettings.SCHEDULER_BASE_OPTIONS
import io.github.xororz.localdream.ui.screens.advancedsettings.connectedButtonPosition
import io.github.xororz.localdream.ui.screens.advancedsettings.connectedButtonShapes
import io.github.xororz.localdream.ui.screens.advancedsettings.parseSchedulerSelection

/**
 * Scheduler quick editor: a Karras switch (unavailable for LCM) above the
 * horizontally connected base-scheduler buttons. Selection parsing, Karras
 * preservation and label order reuse the advanced-settings scheduler rules so
 * both editors can never drift apart.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ParamSheetSchedulerEditor(scheduler: String, onSchedulerChange: (String) -> Unit) {
    val selection = parseSchedulerSelection(scheduler)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.param_edit_scheduler_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.scheduler),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                "Karras",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .alpha(if (selection.karrasSupported) 1f else 0.4f),
            )
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                Switch(
                    checked = selection.karrasEnabled,
                    enabled = selection.karrasSupported,
                    onCheckedChange = { enable ->
                        onSchedulerChange(selection.withKarras(enable))
                    },
                    modifier = Modifier.scale(0.8f),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            SCHEDULER_BASE_OPTIONS.forEachIndexed { index, (id, label) ->
                ToggleButton(
                    checked = selection.baseId == id,
                    onCheckedChange = { checked ->
                        if (checked) {
                            onSchedulerChange(selection.withBase(id))
                        }
                    },
                    shapes = connectedButtonShapes(
                        connectedButtonPosition(index, SCHEDULER_BASE_OPTIONS.lastIndex),
                    ),
                ) {
                    Text(label)
                }
            }
        }
    }
}
