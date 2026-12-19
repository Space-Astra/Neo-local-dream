package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.remote.RemoteApiClient
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.ui.screens.checkBackendHealth
import io.github.xororz.localdream.ui.screens.checkRemoteBackendHealth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Injectable backend orchestration for the run screen: remote catalog restore,
 * service start/restart intents and local/remote health polling. Readiness
 * transitions are applied to [generation], preserving the coordinator's
 * original call order.
 */
internal class RunGenStartBackendLauncher(
    private val context: Context,
    private val scope: CoroutineScope,
    private val isRemote: Boolean,
    private val modelId: String,
    private val parameters: GenerationParameterStateHolder,
    private val generation: RunGenerationStateHolder,
    private val remoteRepository: RemoteRepository,
) {
    /** Re-fetches the host catalog after process recreation before the model can resolve. */
    suspend fun restoreRemoteCatalogIfNeeded() {
        if (!isRemote) return
        // After process recreation the remote catalog is empty; re-fetch it
        // from the saved host so the model resolves again.
        remoteRepository.restore()
        if (remoteRepository.models.isEmpty()) {
            remoteRepository.refresh()
        }
        if (remoteRepository.models.none { it.id == modelId }) {
            // Host unreachable or the model is gone from it: drop the
            // loading overlay so the offline body below is visible.
            generation.onBackendCheckingChanged(false)
        }
    }

    /**
     * Declares the selected model to the backend once initial parameters are
     * loaded: remote mode selects the host backend and triggers health polling;
     * local mode starts BackendService with the resolved dimensions.
     */
    suspend fun startBackendForInitializedModel(
        remoteClient: RemoteApiClient?,
        model: Model?,
        remoteSelectFailedMessage: String,
    ) {
        val current = parameters.state
        if (isRemote) {
            // Ask the host to start (or keep serving) this model, and only
            // then kick off the health check (via the restart trigger):
            // polling in parallel could see the host still Ready on a
            // previous selection.
            val ok = remoteClient?.selectModel(modelId, current.width, current.height) ?: false
            if (ok) {
                generation.triggerBackendCheck()
            } else {
                generation.onRemoteSelectFailed(remoteSelectFailedMessage)
            }
        } else {
            // Always declare the target; BackendService reconciles idempotently
            // (reuses a live process for the same model, restarts otherwise).
            // Reading the shared backendState here to decide would race with the
            // previous screen's still-pending stop and could skip the start.
            val intent = buildBackendStartIntent(
                context = context,
                model = model,
                width = current.width,
                height = current.height,
                useOpenCl = current.useOpenCl,
            )
            context.startForegroundService(intent)
        }
    }

    /**
     * Polls /health and backend readiness for the current model/resolution:
     * remote uses the host's /status plus generation port; local reads the
     * shared BackendService state.
     */
    suspend fun awaitBackendReady(remoteClient: RemoteApiClient?, backendFailedMessage: String) {
        if (isRemote) {
            val client = remoteClient
            if (client == null) {
                generation.onBackendUnhealthy(backendFailedMessage)
                return
            }
            val current = parameters.state
            checkRemoteBackendHealth(
                client = client,
                expectedModelId = modelId,
                expectedWidth = current.width,
                expectedHeight = current.height,
                onHealthy = { generation.onBackendHealthy() },
                onUnhealthy = { generation.onBackendUnhealthy(backendFailedMessage) },
            )
        } else {
            checkBackendHealth(
                backendState = BackendService.backendState,
                servingModelId = BackendService.servingModelId,
                expectedModelId = modelId,
                onHealthy = { generation.onBackendHealthy() },
                onUnhealthy = { generation.onBackendUnhealthy(backendFailedMessage) },
            )
        }
    }

    /** Delayed health poll after a resolution switch to let the backend restart begin. */
    suspend fun awaitBackendReadyAfterRestart(remoteClient: RemoteApiClient?, backendFailedMessage: String) {
        delay(500)
        awaitBackendReady(remoteClient, backendFailedMessage)
    }

    /**
     * Restarts (or re-selects on the host) the backend after a resolution
     * change, clearing readiness so generation is gated until the new shape is
     * serving. Remote select failures surface the same error message as before.
     */
    fun restartBackendForResolution(
        resolution: Resolution,
        model: Model?,
        remoteClient: RemoteApiClient?,
        remoteSelectFailedMessage: String,
    ) {
        if (isRemote) {
            // The host's BackendService reconciles the new resolution into a
            // restart on its own. The health check only passes once the host
            // reports the new resolution, so triggering it alongside the
            // in-flight select is safe.
            generation.requestBackendRestart()
            scope.launch {
                val ok = remoteClient?.selectModel(modelId, resolution.width, resolution.height) ?: false
                if (!ok) {
                    generation.onRemoteSelectFailed(remoteSelectFailedMessage)
                }
            }
        } else {
            model?.let { m ->
                val serviceIntent = buildBackendRestartIntent(
                    context = context,
                    modelId = modelId,
                    model = m,
                    resolution = resolution,
                )
                context.startForegroundService(serviceIntent)
                generation.requestBackendRestart()
            }
        }
    }
}
