package io.github.xororz.localdream.service.backend

import io.github.xororz.localdream.data.DitResolution

internal data class BackendConfig(
    val modelId: String,
    val backendType: String,
    val width: Int,
    val height: Int,
    val listenOnAll: Boolean,
)

internal object BackendConfigRules {
    const val UPSCALER_BACKEND_TYPE = "upscaler"
    private val DIT_BACKEND_TYPES = setOf("zimage", "klein", "qwen21", "krea2turbo")

    fun isDitBackend(backendType: String): Boolean = backendType in DIT_BACKEND_TYPES

    fun snapDimension(backendType: String, requested: Int): Int = if (isDitBackend(backendType)) DitResolution.snap(requested) else requested

    fun create(
        modelId: String,
        backendType: String,
        requestedWidth: Int,
        requestedHeight: Int,
        listenOnAll: Boolean,
    ): BackendConfig = BackendConfig(
        modelId = modelId,
        backendType = backendType,
        width = snapDimension(backendType, requestedWidth),
        height = snapDimension(backendType, requestedHeight),
        listenOnAll = listenOnAll,
    )
}
