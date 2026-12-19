package io.github.xororz.localdream.service.backend

internal data class BackendFlowParsedStartConfig(
    val config: BackendConfig?,
    val warning: String?,
)

internal object BackendFlowRules {
    const val EXTRA_MODEL_ID = "modelId"
    const val EXTRA_BACKEND_TYPE = "backendType"
    const val EXTRA_WIDTH = "width"
    const val EXTRA_HEIGHT = "height"
    const val DEFAULT_WIDTH = 512
    const val DEFAULT_HEIGHT = 512
    const val PREFS_NAME = "app_prefs"
    const val PREF_LISTEN_ON_ALL = "listen_on_all_addresses"

    fun parseStartConfig(
        modelId: String?,
        backendType: String?,
        requestedWidth: Int,
        requestedHeight: Int,
        listenOnAll: Boolean,
    ): BackendFlowParsedStartConfig {
        if (modelId == null || backendType == null) {
            return BackendFlowParsedStartConfig(config = null, warning = null)
        }
        val config = BackendConfigRules.create(
            modelId = modelId,
            backendType = backendType,
            requestedWidth = requestedWidth,
            requestedHeight = requestedHeight,
            listenOnAll = listenOnAll,
        )
        val warning = if (config.width != requestedWidth || config.height != requestedHeight) {
            "unsupported DiT resolution ${requestedWidth}x$requestedHeight; " +
                "using ${config.width}x${config.height}"
        } else {
            null
        }
        return BackendFlowParsedStartConfig(config = config, warning = warning)
    }
}
