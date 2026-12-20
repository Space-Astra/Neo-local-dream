package io.github.xororz.localdream.service.remotehost

import io.github.xororz.localdream.remote.RemoteCatalog
import io.github.xororz.localdream.remote.RemoteHostInfo
import io.github.xororz.localdream.remote.RemoteHostServer
import io.github.xororz.localdream.remote.RemoteProtocol
import org.json.JSONObject

/**
 * Coordinates the host control API without touching Android services directly.
 * Catalog, backend state and service launch are injected so the routing,
 * selection state and response envelopes stay JVM-testable.
 */
internal class RemoteHostApiHandler(
    private val versionName: () -> String,
    private val deviceName: () -> String,
    private val loadCatalog: () -> RemoteCatalog,
    private val findDownloadedModel: (String) -> RemoteHostSelectableModel?,
    private val startBackend: (RemoteHostBackendStart) -> Unit,
    private val stopBackend: () -> Unit,
    private val readBackendSnapshot: () -> RemoteHostBackendSnapshot,
    private val upscalerBackendType: String,
    private val logInfo: (String) -> Unit,
    private val logError: (String, Exception) -> Unit,
) : RemoteHostServer.Handler {
    // Model id of the most recent /select. /stop requests carry the id they
    // intend to stop; a late-arriving stop for a superseded selection is
    // ignored instead of killing the newly selected model. Handlers run on a
    // single server worker thread, so this needs no further synchronization.
    @Volatile
    private var lastSelectedModelId: String? = null

    override fun info(): JSONObject = RemoteHostInfo(
        protocol = RemoteProtocol.PROTOCOL_VERSION,
        version = versionName(),
        deviceName = deviceName(),
    ).toJson()

    override fun models(): JSONObject = loadCatalog().toJson()

    override fun select(body: JSONObject): RemoteHostServer.Response {
        val request = RemoteHostSelectRules.parseRequest(body)
        val decision = RemoteHostSelectRules.resolve(
            request = request,
            upscalerBackendType = upscalerBackendType,
            findDownloadedModel = findDownloadedModel,
        )
        return when (decision) {
            is RemoteHostSelectDecision.Error -> RemoteHostApiResponses.errorResponse(
                decision.status,
                decision.message,
            )

            is RemoteHostSelectDecision.Start -> {
                try {
                    startBackend(decision.request)
                    lastSelectedModelId = decision.request.modelId
                    RemoteHostApiResponses.okResponse()
                } catch (e: Exception) {
                    logError("failed to start backend for remote select", e)
                    RemoteHostApiResponses.errorResponse(
                        500,
                        RemoteHostApiResponses.ERROR_BACKEND_START_REJECTED,
                    )
                }
            }
        }
    }

    override fun status(): JSONObject = RemoteHostStatusRules.toStatus(readBackendSnapshot()).toJson()

    override fun stop(body: JSONObject): JSONObject {
        // Only honor a stop that targets the current selection: a delayed
        // stop from a screen the controller already left must not kill the
        // model it selected next. An id-less stop is legacy/unconditional.
        val targetModelId = RemoteHostStopRules.parseTargetModelId(body)
        if (RemoteHostStopRules.decide(targetModelId, lastSelectedModelId) == RemoteHostStopDecision.Ignore) {
            logInfo("ignore stale stop for $targetModelId (now $lastSelectedModelId)")
            return RemoteHostApiResponses.stopIgnoredBody()
        }
        lastSelectedModelId = null
        try {
            stopBackend()
        } catch (e: Exception) {
            logError("failed to stop backend for remote stop", e)
        }
        return RemoteHostApiResponses.okBody()
    }
}
