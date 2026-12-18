package io.github.xororz.localdream.ui.screens.models

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.xororz.localdream.R

/**
 * Model-list app bar: normal mode shows the title and help action; selection
 * mode swaps in the selected count plus pin, rename (single custom model) and
 * delete actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModelListTopBar(
    isSelectionMode: Boolean,
    selectedCount: Int,
    allSelectedPinned: Boolean,
    canRename: Boolean,
    onExitSelection: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onShowHelp: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    LargeTopAppBar(
        title = {
            Column {
                Text(
                    text = "Local Dream✨",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isSelectionMode) {
                        pluralStringResource(
                            R.plurals.selected_items,
                            selectedCount,
                            selectedCount,
                        )
                    } else {
                        stringResource(R.string.available_models)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        navigationIcon = {
            if (isSelectionMode) {
                IconButton(onClick = onExitSelection) {
                    Icon(Icons.Default.Close, stringResource(R.string.cancel))
                }
            }
        },
        actions = {
            if (isSelectionMode) {
                if (selectedCount > 0) {
                    // Left to right: pin, rename (single custom only), delete.
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            imageVector = if (allSelectedPinned) {
                                Icons.Default.PushPin
                            } else {
                                Icons.Outlined.PushPin
                            },
                            contentDescription = stringResource(
                                if (allSelectedPinned) {
                                    R.string.unpin_from_top
                                } else {
                                    R.string.pin_to_top
                                },
                            ),
                        )
                    }

                    if (canRename) {
                        IconButton(onClick = onRename) {
                            Icon(Icons.Default.Edit, stringResource(R.string.rename))
                        }
                    }

                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, stringResource(R.string.delete))
                    }
                }
            } else {
                IconButton(onClick = onShowHelp) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Help,
                        contentDescription = stringResource(R.string.help),
                    )
                }
            }
        },
        scrollBehavior = scrollBehavior,
    )
}
