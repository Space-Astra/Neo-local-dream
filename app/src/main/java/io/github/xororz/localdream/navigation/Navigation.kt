package io.github.xororz.localdream.navigation

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.screens.modelrun.GalleryRunAction

// Ignores pops while a pop transition is already running (current entry not RESUMED),
// so rapid back-button taps cannot pop the start destination and blank the NavHost.
fun NavController.popBackStackIfResumed(): Boolean {
    if (currentBackStackEntry?.lifecycle?.currentState != Lifecycle.State.RESUMED) {
        return false
    }
    return popBackStack()
}

sealed class Screen(val route: String) {
    object ModelList : Screen("model_list")
    object ModelRun : Screen("model_run/{modelId}?remote={remote}&action={action}&historyId={historyId}") {
        fun createRoute(
            modelId: String,
            remote: Boolean = false,
            action: String = GalleryRunAction.NONE.wire,
            historyId: Long = -1L,
        ) = "model_run/$modelId?remote=$remote&action=$action&historyId=$historyId"
    }

    object Upscale : Screen("upscale?imagePath={imagePath}") {
        /** [imagePath] preloads a local image (e.g. straight from the gallery). */
        fun createRoute(imagePath: String? = null): String = if (imagePath.isNullOrBlank()) {
            "upscale"
        } else {
            "upscale?imagePath=${Uri.encode(imagePath)}"
        }
    }

    object History : Screen("history")

    object Assets : Screen("assets")

    object Settings : Screen("settings")

    object RemoteLink : Screen("remote_link")
}

enum class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    MODELS(
        route = Screen.ModelList.route,
        labelRes = R.string.nav_models,
        selectedIcon = Icons.Filled.Memory,
        unselectedIcon = Icons.Outlined.Memory,
    ),
    GALLERY(
        route = Screen.History.route,
        labelRes = R.string.nav_gallery,
        selectedIcon = Icons.Filled.PhotoLibrary,
        unselectedIcon = Icons.Outlined.PhotoLibrary,
    ),
    ASSETS(
        route = Screen.Assets.route,
        labelRes = R.string.nav_assets,
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
    ),
    TOOLS(
        route = Screen.Settings.route,
        labelRes = R.string.nav_tools,
        selectedIcon = Icons.Filled.Build,
        unselectedIcon = Icons.Outlined.Build,
    ),
    ;

    companion object {
        val routes: Set<String> = entries.mapTo(mutableSetOf()) { it.route }
    }
}
