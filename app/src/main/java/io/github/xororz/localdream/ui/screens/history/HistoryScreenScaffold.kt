package io.github.xororz.localdream.ui.screens.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll

/**
 * Scaffold shell for the global history screen. Owns the pinned scroll
 * behavior shared by the app bar and nested content, and applies the scaffold
 * insets before hosting [content].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistoryScreenScaffold(
    isTopLevel: Boolean,
    hasActiveFilters: Boolean,
    onBackClick: () -> Unit,
    onShowFilterSheet: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            HistoryTopBar(
                isTopLevel = isTopLevel,
                hasActiveFilters = hasActiveFilters,
                scrollBehavior = scrollBehavior,
                onBackClick = onBackClick,
                onShowFilterSheet = onShowFilterSheet,
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            content()
        }
    }
}
