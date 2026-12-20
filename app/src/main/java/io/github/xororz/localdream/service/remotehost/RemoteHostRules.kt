package io.github.xororz.localdream.service.remotehost

import io.github.xororz.localdream.data.DitResolution
import io.github.xororz.localdream.remote.RemoteProtocol
import org.json.JSONObject

internal enum class RemoteHostAction {
    Start,
    Stop,
}

internal object RemoteHostIntentRules {
    fun parseAction(action: String?, stopAction: String): RemoteHostAction = if (action == stopAction) RemoteHostAction.Stop else RemoteHostAction.Start
}

internal data class RemoteHostSelectRequest(
    val modelId: String,
    val width: Int,
    val height: Int,
)

internal data class RemoteHostSelectableModel(
    val backendType: String,
    val isDit: Boolean,
)

internal data class RemoteHostBackendStart(
    val modelId: String,
    val backendType: String,
    val width: Int,
    val height: Int,
)

internal sealed interface RemoteHostSelectDecision {
    data class Start(val request: RemoteHostBackendStart) : RemoteHostSelectDecision
    data class Error(val status: Int, val message: String) : RemoteHostSelectDecision
}

internal object RemoteHostSelectRules {
    const val DEFAULT_WIDTH = 512
    const val DEFAULT_HEIGHT = 512
    const val ERROR_MODEL_NOT_FOUND = "model not found"

    fun parseRequest(body: JSONObject): RemoteHostSelectRequest = RemoteHostSelectRequest(
        modelId = body.optString("model_id"),
        width = body.optInt("width", DEFAULT_WIDTH),
        height = body.optInt("height", DEFAULT_HEIGHT),
    )

    fun isUpscaler(modelId: String): Boolean = modelId == RemoteProtocol.UPSCALER_MODEL_ID

    fun ditResolutionError(isDit: Boolean, width: Int, height: Int): String? {
        if (!isDit) return null
        if (DitResolution.isSupported(width) && DitResolution.isSupported(height)) return null
        return "DiT resolution must be ${DitResolution.MIN_SIZE}..${DitResolution.MAX_SIZE} in " +
            "${DitResolution.SIZE_STEP}-pixel steps"
    }

    fun resolve(
        request: RemoteHostSelectRequest,
        upscalerBackendType: String,
        findDownloadedModel: (String) -> RemoteHostSelectableModel?,
    ): RemoteHostSelectDecision {
        if (isUpscaler(request.modelId)) {
            return RemoteHostSelectDecision.Start(
                RemoteHostBackendStart(
                    modelId = request.modelId,
                    backendType = upscalerBackendType,
                    width = request.width,
                    height = request.height,
                ),
            )
        }
        val model = findDownloadedModel(request.modelId)
            ?: return RemoteHostSelectDecision.Error(404, ERROR_MODEL_NOT_FOUND)
        ditResolutionError(model.isDit, request.width, request.height)?.let { error ->
            return RemoteHostSelectDecision.Error(400, error)
        }
        return RemoteHostSelectDecision.Start(
            RemoteHostBackendStart(
                modelId = request.modelId,
                backendType = model.backendType,
                width = request.width,
                height = request.height,
            ),
        )
    }
}

internal enum class RemoteHostStopDecision {
    Stop,
    Ignore,
}

internal object RemoteHostStopRules {
    fun parseTargetModelId(body: JSONObject): String? = body.optString("model_id").takeIf { it.isNotEmpty() }

    fun decide(targetModelId: String?, lastSelectedModelId: String?): RemoteHostStopDecision = if (targetModelId != null && targetModelId != lastSelectedModelId) {
        RemoteHostStopDecision.Ignore
    } else {
        RemoteHostStopDecision.Stop
    }
}
