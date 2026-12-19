package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.remote.RemoteApiClient
import io.github.xororz.localdream.service.BackgroundGenerationService.GenerationState
import io.github.xororz.localdream.ui.screens.ModelRunConfirmDialog

/**
 * Installs the run screen's generation-lifecycle effects with explicit
 * parameters: remote catalog restore, progress clock, initial backend start,
 * health polling (initial + after restart), service state consumption and
 * teardown on lifecycle destroy/dispose. Rendering stays in the screen.
 */
@Composable
internal fun RunGenerationEffectsHost(
    generationFlow: RunGenerationStateHolder,
    generationState: RunGenerationState,
    coordinator: RunGenerationCoordinator,
    serviceState: GenerationState,
    backendRestartTrigger: Int,
    hasInitialized: Boolean,
    supportsReferenceEditing: Boolean,
    runOnCpu: Boolean,
    showAdvancedSettings: Boolean,
    remoteClient: RemoteApiClient?,
    model: Model?,
    backendFailedMessage: String,
    remoteSelectFailedMessage: String,
) {
    LaunchedEffect(Unit) {
        coordinator.restoreRemoteCatalogIfNeeded()
    }

    LaunchedEffect(generationState.isRunning) {
        if (generationState.isRunning) {
            coordinator.runProgressClock()
        } else {
            generationFlow.resetProgressClock()
        }
    }

    LaunchedEffect(hasInitialized) {
        if (hasInitialized) {
            coordinator.startBackendForInitializedModel(
                remoteClient = remoteClient,
                model = model,
                remoteSelectFailedMessage = remoteSelectFailedMessage,
            )
        }
    }

    LaunchedEffect(Unit) {
        // Remote mode starts its health check only after /select has been sent
        // (the initialized effect); polling in parallel could see the host
        // still Ready on a previous model and race the switch.
        if (!coordinator.isRemoteMode) {
            coordinator.awaitBackendReady(remoteClient, backendFailedMessage)
        }
    }

    LaunchedEffect(backendRestartTrigger) {
        if (backendRestartTrigger > 0) {
            coordinator.awaitBackendReadyAfterRestart(remoteClient, backendFailedMessage)
        }
    }

    LaunchedEffect(serviceState) {
        coordinator.handleServiceState(
            serviceState = serviceState,
            supportsReferenceEditing = supportsReferenceEditing,
            runOnCpu = runOnCpu,
            showAdvancedSettings = showAdvancedSettings,
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_DESTROY -> coordinator.cleanup()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            coordinator.cleanup()
        }
    }
}

/** Confirmation dialog shown when back/stop is pressed during a running generation. */
@Composable
internal fun RunGenerationInterruptDialogHost(
    visible: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    ModelRunConfirmDialog(
        title = stringResource(R.string.interrupt_generation),
        text = stringResource(R.string.interrupt_generation_hint),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
