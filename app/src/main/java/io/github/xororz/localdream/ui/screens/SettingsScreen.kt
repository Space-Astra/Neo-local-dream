package io.github.xororz.localdream.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import io.github.xororz.localdream.ui.screens.settings.SettingsHomeScreen

/**
 * Standalone top-level Tools & Settings screen extracted from the legacy
 * ModelListScreen drawer overlay. Eliminates full-screen drawer recomposition
 * and surfaces Upscale, Device Link, Asset Center, Appearance, and Engine
 * controls directly.
 */
@Composable
fun SettingsScreen(
    navController: NavController,
    onNavigateToAssets: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsHomeScreen(
        navController = navController,
        onNavigateToAssets = onNavigateToAssets,
        modifier = modifier,
    )
}
