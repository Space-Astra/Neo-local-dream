package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.Model

/**
 * Pure model capability flags used to wire the run screen. Resolved once per
 * composition from the active model so hosts never repeat nullable `Model`
 * checks or stringly-typed DiT kind comparisons.
 */
internal data class RunRootModelTraits(
    val usesFixedCanvas: Boolean = false,
    val runOnCpu: Boolean = false,
    val isDit: Boolean = false,
    val isSdxl: Boolean = false,
    val supportsReferenceEditing: Boolean = false,
)

/** Native edit references are only supported by the Klein and Qwen 2.1 DiT models. */
internal fun supportsRunRootReferenceEditing(ditKind: String?): Boolean = ditKind == "klein" || ditKind == "qwen21"

/** Resolves the capability flags of the active model; a missing model supports nothing. */
internal fun runRootModelTraitsOf(model: Model?): RunRootModelTraits = RunRootModelTraits(
    usesFixedCanvas = model?.usesFixedCanvas == true,
    runOnCpu = model?.runOnCpu == true,
    isDit = model?.isDit == true,
    isSdxl = model?.isSdxl == true,
    supportsReferenceEditing = supportsRunRootReferenceEditing(model?.ditKind),
)

/**
 * Picks the active model from the matching catalog: remote mode must only
 * resolve host models, local mode only installed device models.
 */
internal fun resolveRunRootModel(
    modelId: String,
    isRemote: Boolean,
    localModels: List<Model>,
    remoteModels: List<Model>,
): Model? = if (isRemote) {
    remoteModels.firstOrNull { it.id == modelId }
} else {
    localModels.firstOrNull { it.id == modelId }
}

/** Remote mode talks to the host's generation endpoint; local mode keeps the loopback host. */
internal fun resolveRunRootBackendHost(remoteGenerationHost: String?, localHost: String): String = remoteGenerationHost ?: localHost

/** Canvas and tile sizes consumed by the UltraFix dialogs and window-fit check. */
internal data class RunRootUltrafixGeometry(
    val canvasSize: Int,
    val tileSize: Int,
)

/** The confirmation dialog shows the long side; the tile size keeps the shared 512 px floor. */
internal fun resolveRunRootUltrafixGeometry(currentWidth: Int, currentHeight: Int): RunRootUltrafixGeometry = RunRootUltrafixGeometry(
    canvasSize = maxOf(currentWidth, currentHeight),
    tileSize = ultrafixTileSize(currentWidth, currentHeight),
)

/** History-detail actions stay enabled only while generation and result actions are idle. */
internal fun isRunRootHistoryDetailIdle(isRunning: Boolean, resultActionsIdle: Boolean): Boolean = !isRunning && resultActionsIdle

/**
 * Connected-device upscaling lists the host's installed upscalers instead of
 * the local repository's. The provider is lazy so local mode never evaluates
 * the remote catalog mapping.
 */
internal fun <T> runRootRemoteUpscalersOverride(isRemote: Boolean, remoteUpscalers: () -> List<T>): List<T>? = if (isRemote) remoteUpscalers() else null

/** Only connected-device upscales send the host's weight path; local runs pass null. */
internal fun runRootRemoteUpscalerPath(
    isRemote: Boolean,
    remoteUpscalerPaths: Map<String, String>,
    upscalerId: String,
): String? = if (isRemote) remoteUpscalerPaths[upscalerId] else null
