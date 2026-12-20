package io.github.xororz.localdream.service.remotehost

import io.github.xororz.localdream.remote.RemoteHostStatus
import io.github.xororz.localdream.remote.RemoteProtocol

internal enum class RemoteHostBackendPhase {
    Idle,
    Starting,
    Running,
    Error,
}

internal data class RemoteHostBackendSnapshot(
    val phase: RemoteHostBackendPhase,
    val servingModelId: String?,
    val message: String? = null,
    val errorModelId: String? = null,
    val width: Int? = null,
    val height: Int? = null,
)

internal object RemoteHostStatusRules {
    fun toStatus(snapshot: RemoteHostBackendSnapshot): RemoteHostStatus = when (snapshot.phase) {
        RemoteHostBackendPhase.Idle -> RemoteHostStatus(
            servingModelId = null,
            state = RemoteProtocol.STATE_IDLE,
            message = null,
            errorModelId = null,
            width = null,
            height = null,
        )

        RemoteHostBackendPhase.Starting -> RemoteHostStatus(
            servingModelId = snapshot.servingModelId,
            state = RemoteProtocol.STATE_STARTING,
            message = null,
            errorModelId = null,
            width = snapshot.width,
            height = snapshot.height,
        )

        RemoteHostBackendPhase.Running -> RemoteHostStatus(
            servingModelId = snapshot.servingModelId,
            state = RemoteProtocol.STATE_RUNNING,
            message = null,
            errorModelId = null,
            width = snapshot.width,
            height = snapshot.height,
        )

        RemoteHostBackendPhase.Error -> RemoteHostStatus(
            servingModelId = snapshot.servingModelId,
            state = RemoteProtocol.STATE_ERROR,
            message = snapshot.message,
            errorModelId = snapshot.errorModelId,
            width = snapshot.width,
            height = snapshot.height,
        )
    }
}
