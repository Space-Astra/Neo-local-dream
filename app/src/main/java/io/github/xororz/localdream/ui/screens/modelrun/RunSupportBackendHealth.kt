package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.remote.RemoteApiClient
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.ui.screens.TokenizeResult
import io.github.xororz.localdream.utils.Http
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

private val tokenizeClient: OkHttpClient by lazy {
    Http.client.newBuilder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()
}

private val healthClient: OkHttpClient by lazy {
    Http.client.newBuilder()
        .connectTimeout(100, TimeUnit.MILLISECONDS)
        .build()
}

/** Asks the backend at [backendHost] to tokenize [text]; null on any transport or parse failure. */
internal suspend fun requestPromptTokenization(
    text: String,
    backendHost: String,
): TokenizeResult? = withContext(Dispatchers.IO) {
    try {
        val body = JSONObject().apply { put("prompt", text) }
            .toString()
            .toRequestBody("application/json".toMediaTypeOrNull())
        val request = Request.Builder()
            .url("http://$backendHost/tokenize")
            .post(body)
            .build()
        tokenizeClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val payload = response.body?.string() ?: return@withContext null
            val json = JSONObject(payload)
            TokenizeResult(
                count = json.optInt("count", 0),
                maxLength = json.optInt("max_length", 77),
                overflowOffset = json.optInt("overflow_offset", -1),
            )
        }
    } catch (_: Exception) {
        null
    }
}

/**
 * Polls the local backend until it is healthy and serving [expectedModelId],
 * an error is ours, or the 60s window expires.
 */
internal suspend fun awaitBackendHealth(
    backendState: StateFlow<BackendService.BackendState>,
    servingModelId: StateFlow<String?>,
    expectedModelId: String,
    onHealthy: () -> Unit,
    onUnhealthy: () -> Unit,
) = withContext(Dispatchers.IO) {
    try {
        val startTime = System.currentTimeMillis()
        val timeoutDuration = 60000
        // Poll fast while the backend is likely just starting, then back off:
        // model loading takes seconds to minutes, so hammering every 100 ms
        // for the whole window is pointless.
        var pollDelayMs = 100L
        var ownErrorStreak = 0

        while (currentCoroutineContext().isActive) {
            val state = backendState.value
            val ownError = state is BackendService.BackendState.Error &&
                localBackendErrorAppliesToModel(state.modelId, expectedModelId)

            if (ownError) {
                // Require it to persist across a poll interval before failing: a
                // stale error from a previous run is superseded within ms by the
                // start this screen just issued (Starting/Running) and won't
                // survive to the next iteration; a genuine failure does.
                ownErrorStreak++
                if (ownErrorStreak >= 2) {
                    withContext(Dispatchers.Main) {
                        onUnhealthy()
                    }
                    break
                }
            } else {
                ownErrorStreak = 0

                if (System.currentTimeMillis() - startTime > timeoutDuration) {
                    withContext(Dispatchers.Main) {
                        onUnhealthy()
                    }
                    break
                }

                try {
                    val request = Request.Builder()
                        .url("http://localhost:8081/health")
                        .get()
                        .build()

                    val healthy = healthClient.newCall(request).execute().use { it.isSuccessful }
                    // A 200 only proves *some* backend answers on 8081. During a
                    // model switch (and the stop grace window) the previous model
                    // can still be alive, so also require the service to report it
                    // is serving the model this screen wants before declaring ready.
                    if (healthy && servingModelId.value == expectedModelId) {
                        withContext(Dispatchers.Main) {
                            onHealthy()
                        }
                        break
                    }
                } catch (e: Exception) {
                    // Backend not up yet; retry after the current delay.
                }
            }

            delay(pollDelayMs)
            pollDelayMs = nextBackendPollDelay(pollDelayMs, 500L)
        }
    } catch (e: Exception) {
        withContext(Dispatchers.Main) {
            onUnhealthy()
        }
    }
}

/**
 * Remote counterpart of [awaitBackendHealth]: waits until the host device's
 * backend is serving [expectedModelId] at exactly [expectedWidth] x
 * [expectedHeight] and its generation port answers /health. The resolution
 * match matters: the host may still be serving the same model at an older
 * resolution when the check starts (the /select that switches it races this
 * poll), and declaring Ready then would send generations to the wrong patch.
 */
internal suspend fun awaitRemoteBackendHealth(
    client: RemoteApiClient,
    expectedModelId: String,
    expectedWidth: Int,
    expectedHeight: Int,
    onHealthy: () -> Unit,
    onUnhealthy: () -> Unit,
) = withContext(Dispatchers.IO) {
    val startTime = System.currentTimeMillis()
    val timeoutDuration = 120_000L
    var pollDelayMs = 300L

    while (currentCoroutineContext().isActive) {
        if (System.currentTimeMillis() - startTime > timeoutDuration) {
            withContext(Dispatchers.Main) { onUnhealthy() }
            break
        }

        val status = client.fetchStatus()
        if (status != null) {
            if (remoteBackendErrorAppliesToModel(status.state, status.errorModelId, expectedModelId)) {
                withContext(Dispatchers.Main) { onUnhealthy() }
                break
            }
            val statusReady = isRemoteBackendStatusReady(
                servingModelId = status.servingModelId,
                state = status.state,
                width = status.width,
                height = status.height,
                expectedModelId = expectedModelId,
                expectedWidth = expectedWidth,
                expectedHeight = expectedHeight,
            )
            // Only probe the generation port once model/state/resolution match,
            // preserving the original short-circuit ordering.
            if (statusReady && client.checkGenerationHealth()) {
                withContext(Dispatchers.Main) { onHealthy() }
                break
            }
        }

        delay(pollDelayMs)
        pollDelayMs = nextBackendPollDelay(pollDelayMs, 1000L)
    }
}
