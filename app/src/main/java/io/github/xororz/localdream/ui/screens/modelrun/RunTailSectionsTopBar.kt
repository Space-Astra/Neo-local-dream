package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import io.github.xororz.localdream.R

/**
 * Large collapsing top bar of the run screen: the model title/description
 * (hidden once collapsed past halfway; title/description horizontally scroll
 * instead of wrapping), the back arrow (interrupt confirmation while a
 * generation runs, exit otherwise) and the prompt/result/history tab row whose
 * highlight mirrors [shell]. Every input and action is passed explicitly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RunTailSectionsTopBar(
    shell: RunTailShellStateHolder,
    modelName: String?,
    modelDescription: String?,
    scrollBehavior: TopAppBarScrollBehavior,
    isRunning: Boolean,
    onRequestInterrupt: () -> Unit,
    onExit: () -> Unit,
    onSelectTab: (Int) -> Unit,
) {
    LargeTopAppBar(
        title = {
            // Hide title when collapsed
            if (shouldShowRunTailTitle(scrollBehavior.state.collapsedFraction)) {
                val header = resolveRunTailHeaderContent(modelName, modelDescription)
                Column {
                    Text(
                        text = header.title,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    )
                    Text(
                        text = header.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = {
                when (resolveRunTailNavigationAction(isRunning)) {
                    RunTailNavigationAction.REQUEST_INTERRUPT -> onRequestInterrupt()
                    RunTailNavigationAction.EXIT -> onExit()
                }
            }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            scrolledContainerColor = MaterialTheme.colorScheme.surface,
        ),
        scrollBehavior = scrollBehavior,
        actions = {
            val tabs = runTailTabLabels(
                promptLabel = stringResource(R.string.prompt_tab),
                resultLabel = stringResource(R.string.result_tab),
                historyLabel = stringResource(R.string.history_tab),
            )
            Row {
                tabs.forEachIndexed { index, label ->
                    val selected = shell.isTabSelected(index)
                    TextButton(
                        onClick = { onSelectTab(index) },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        ),
                    ) {
                        Text(label)
                    }
                }
            }
        },
    )
}
