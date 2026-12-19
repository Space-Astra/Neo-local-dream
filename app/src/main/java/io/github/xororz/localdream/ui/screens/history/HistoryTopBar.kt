package io.github.xororz.localdream.ui.screens.history

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R

/**
 * Top app bar for global history: optional back navigation when hosted below
 * the top-level tabs, plus the filter sheet entry highlighted for active
 * filters.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistoryTopBar(
    isTopLevel: Boolean,
    hasActiveFilters: Boolean,
    scrollBehavior: TopAppBarScrollBehavior,
    onBackClick: () -> Unit,
    onShowFilterSheet: () -> Unit,
) {
    TopAppBar(
        title = { Text(stringResource(R.string.history_tab)) },
        navigationIcon = {
            if (!isTopLevel) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        stringResource(R.string.back),
                    )
                }
            }
        },
        actions = {
            IconButton(onClick = onShowFilterSheet) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = stringResource(R.string.history_view_filter),
                    tint = if (hasActiveFilters) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        LocalContentColor.current
                    },
                )
            }
        },
        scrollBehavior = scrollBehavior,
    )
}
