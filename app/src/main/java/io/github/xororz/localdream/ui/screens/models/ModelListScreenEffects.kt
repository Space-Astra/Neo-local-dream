package io.github.xororz.localdream.ui.screens.models

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.service.ModelDownloadService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Collects [ModelDownloadService.downloadState] into [downloadSession] and
 * surfaces one-shot error messages through the snackbar.
 *
 * Collected with LaunchedEffect(Unit) (not keyed on the state) so a service
 * transition cannot cancel an in-flight handler: with LaunchedEffect(state)
 * the Success snackbar was dismissed early when the service reset to Idle two
 * seconds later.
 */
@Composable
internal fun ModelListDownloadServiceEffect(
    downloadSession: ModelDownloadSessionStateHolder,
    modelRepository: ModelRepository,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
) {
    val msgDownloadDone = stringResource(R.string.download_done)

    LaunchedEffect(Unit) {
        ModelDownloadService.downloadState.collect { state ->
            downloadSession.onServiceState(
                serviceState = state,
                models = modelRepository.models,
                onSuccess = { modelId ->
                    modelRepository.refreshModelState(modelId)
                    // Fire-and-forget so the snackbar's display time does not
                    // block this collector from seeing further states.
                    scope.launch { snackbarHostState.showSnackbar(msgDownloadDone) }
                },
            )
        }
    }

    val downloadError = downloadSession.state.errorMessage
    LaunchedEffect(downloadError) {
        downloadError?.let { message ->
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = message,
                    duration = SnackbarDuration.Short,
                )
                downloadSession.clearError(message)
            }
        }
    }
}
