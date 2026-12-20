package io.github.xororz.localdream.ui.screens.models

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.RemoteRepository

/**
 * Runs the model-list home startup once: reveals first-launch help (asking
 * the caller to persist that it was shown), loads local models and restores
 * any saved remote device link.
 */
@Composable
internal fun ModelListHomeStartupEffect(
    homeState: ModelListHomeStateHolder,
    modelRepository: ModelRepository,
    remoteRepository: RemoteRepository,
    onFirstLaunchConsumed: () -> Unit,
) {
    LaunchedEffect(Unit) {
        if (homeState.consumeFirstLaunch()) {
            // Written here instead of inside remember: composition may be
            // discarded, effects only run once it is committed.
            onFirstLaunchConsumed()
        }
        modelRepository.ensureLoaded()
        // Re-establish a saved device link and pull a fresh catalog; on
        // failure the offline banner offers a retry.
        remoteRepository.restore()
        if (remoteRepository.isActive) {
            remoteRepository.refresh()
        }
    }
}
