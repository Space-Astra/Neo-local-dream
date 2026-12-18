package io.github.xororz.localdream.ui.screens.models

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.service.ModelDownloadService

/**
 * Snapshot of the active download session shown by the model list. [progress]
 * is null while the model is preparing/extracting; [errorMessage] is a
 * one-shot snackbar message that stays until dismissed.
 */
@Immutable
data class ModelDownloadSessionState(
    val activeModelId: String? = null,
    val activeModelName: String? = null,
    val progress: Float? = null,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val errorMessage: String? = null,
) {
    val isActive: Boolean
        get() = activeModelId != null

    fun toBannerState(): ModelDownloadBannerState? {
        val modelId = activeModelId ?: return null
        return ModelDownloadBannerState(
            modelId = modelId,
            modelName = activeModelName ?: modelId,
            progress = progress,
            downloadedBytes = downloadedBytes,
            totalBytes = totalBytes,
        )
    }
}

/** Events fed into [reduceModelDownloadSession]; decoupled from the service type. */
sealed interface ModelDownloadEvent {
    /** Session becomes active without progress (local pre-start or archive extraction). */
    data class Activated(val modelId: String, val modelName: String) : ModelDownloadEvent

    data class Progress(
        val modelId: String,
        val modelName: String,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : ModelDownloadEvent

    data object Completed : ModelDownloadEvent

    data class Failed(val message: String) : ModelDownloadEvent

    data object Idle : ModelDownloadEvent

    /** Snackbar for [message] has been shown; ignore stale dismissals. */
    data class ErrorDismissed(val message: String) : ModelDownloadEvent
}

fun reduceModelDownloadSession(
    state: ModelDownloadSessionState,
    event: ModelDownloadEvent,
): ModelDownloadSessionState = when (event) {
    is ModelDownloadEvent.Activated -> state.copy(
        activeModelId = event.modelId,
        activeModelName = event.modelName,
        progress = null,
        downloadedBytes = 0L,
        totalBytes = 0L,
    )

    is ModelDownloadEvent.Progress -> state.copy(
        activeModelId = event.modelId,
        activeModelName = event.modelName,
        progress = event.progress,
        downloadedBytes = event.downloadedBytes,
        totalBytes = event.totalBytes,
    )

    ModelDownloadEvent.Completed -> state.clearedActive()

    is ModelDownloadEvent.Failed -> state.clearedActive().copy(errorMessage = event.message)

    ModelDownloadEvent.Idle -> if (state.isActive) state.clearedActive() else state

    is ModelDownloadEvent.ErrorDismissed -> if (state.errorMessage == event.message) {
        state.copy(errorMessage = null)
    } else {
        state
    }
}

private fun ModelDownloadSessionState.clearedActive(): ModelDownloadSessionState = copy(
    activeModelId = null,
    activeModelName = null,
    progress = null,
    downloadedBytes = 0L,
    totalBytes = 0L,
)

/**
 * Collects [ModelDownloadService.downloadState] transitions into UI state for
 * the model list's non-blocking download card. A success callback runs before
 * the card is dismissed so the refreshed model list is ready as it hides.
 */
class ModelDownloadSessionStateHolder {
    var state by mutableStateOf(ModelDownloadSessionState())
        private set

    /** Optimistic card update when the user confirms a download locally. */
    fun beginLocal(model: Model) {
        if (!state.isActive) {
            state = reduceModelDownloadSession(
                state,
                ModelDownloadEvent.Activated(model.id, model.name),
            )
        }
    }

    suspend fun onServiceState(
        serviceState: ModelDownloadService.DownloadState,
        models: List<Model>,
        onSuccess: suspend (String) -> Unit = {},
    ) {
        when (serviceState) {
            is ModelDownloadService.DownloadState.Downloading -> {
                val model = models.firstOrNull { it.id == serviceState.modelId } ?: return
                state = reduceModelDownloadSession(
                    state,
                    ModelDownloadEvent.Progress(
                        modelId = model.id,
                        modelName = model.name,
                        progress = serviceState.progress,
                        downloadedBytes = serviceState.downloadedBytes,
                        totalBytes = serviceState.totalBytes,
                    ),
                )
            }

            is ModelDownloadService.DownloadState.Extracting -> {
                val model = models.firstOrNull { it.id == serviceState.modelId } ?: return
                state = reduceModelDownloadSession(
                    state,
                    ModelDownloadEvent.Activated(model.id, model.name),
                )
            }

            is ModelDownloadService.DownloadState.Success -> {
                onSuccess(serviceState.modelId)
                state = reduceModelDownloadSession(state, ModelDownloadEvent.Completed)
            }

            is ModelDownloadService.DownloadState.Error -> {
                state = reduceModelDownloadSession(
                    state,
                    ModelDownloadEvent.Failed(serviceState.message),
                )
            }

            is ModelDownloadService.DownloadState.Idle -> {
                state = reduceModelDownloadSession(state, ModelDownloadEvent.Idle)
            }
        }
    }

    fun clearError(message: String) {
        state = reduceModelDownloadSession(state, ModelDownloadEvent.ErrorDismissed(message))
    }
}
