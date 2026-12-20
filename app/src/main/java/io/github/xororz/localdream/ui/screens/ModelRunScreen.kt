package io.github.xororz.localdream.ui.screens

import android.annotation.SuppressLint
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import io.github.xororz.localdream.navigation.popBackStackIfResumed
import io.github.xororz.localdream.ui.screens.modelrun.GalleryRunAction
import io.github.xororz.localdream.ui.screens.modelrun.RunRootContent
import io.github.xororz.localdream.ui.screens.modelrun.rememberRunRootState

/**
 * Public entry point of the generation workbench. All state creation lives in
 * `RunRootRemember*`, the explicit-parameter hosts in `RunRoot*Host`, and the
 * screen-level callbacks in `RunRootActions`; this composable only keeps the
 * public signature, defaults and navigation exit wiring stable.
 */
@SuppressLint("DefaultLocale")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ModelRunScreen(
    modelId: String,
    navController: NavController,
    modifier: Modifier = Modifier,
    isRemote: Boolean = false,
    initialAction: String = GalleryRunAction.NONE.wire,
    initialHistoryId: Long = -1L,
) {
    val state = rememberRunRootState(
        modelId = modelId,
        isRemote = isRemote,
    )
    RunRootContent(
        state = state,
        initialAction = initialAction,
        initialHistoryId = initialHistoryId,
        onExit = { navController.popBackStackIfResumed() },
    )
}
