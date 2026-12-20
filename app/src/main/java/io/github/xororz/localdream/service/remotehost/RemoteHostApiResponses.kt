package io.github.xororz.localdream.service.remotehost

import io.github.xororz.localdream.remote.RemoteHostServer
import org.json.JSONObject

internal object RemoteHostApiResponses {
    const val ERROR_BACKEND_START_REJECTED = "backend start rejected"

    fun okBody(): JSONObject = JSONObject().put("ok", true)

    fun stopIgnoredBody(): JSONObject = JSONObject().put("ok", true).put("ignored", true)

    fun errorBody(message: String): JSONObject = JSONObject().put("error", message)

    fun response(code: Int, body: JSONObject): RemoteHostServer.Response = RemoteHostServer.Response(code, body)

    fun okResponse(): RemoteHostServer.Response = response(200, okBody())

    fun errorResponse(code: Int, message: String): RemoteHostServer.Response = response(code, errorBody(message))
}
