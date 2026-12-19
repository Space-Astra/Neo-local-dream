package io.github.xororz.localdream.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.IBinder
import android.util.Log
import io.github.xororz.localdream.R
import io.github.xororz.localdream.service.background.DirectoryGenerationTextFiles
import io.github.xororz.localdream.service.background.GenerationAttachmentLoader
import io.github.xororz.localdream.service.background.GenerationAttachments
import io.github.xororz.localdream.service.background.GenerationFailureAction
import io.github.xororz.localdream.service.background.GenerationImageDecoder
import io.github.xororz.localdream.service.background.GenerationIntentAction
import io.github.xororz.localdream.service.background.GenerationIntentParser
import io.github.xororz.localdream.service.background.GenerationNotificationHelper
import io.github.xororz.localdream.service.background.GenerationPayload
import io.github.xororz.localdream.service.background.GenerationRequest
import io.github.xororz.localdream.service.background.GenerationRunRules
import io.github.xororz.localdream.service.background.GenerationStreamEvent
import io.github.xororz.localdream.service.background.GenerationStreamParser
import io.github.xororz.localdream.service.background.IntentGenerationReader
import io.github.xororz.localdream.utils.Http
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class BackgroundGenerationService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private val notifications by lazy {
        GenerationNotificationHelper(this, CHANNEL_ID, NOTIFICATION_ID)
    }
    private val attachmentLoader by lazy {
        GenerationAttachmentLoader(
            files = DirectoryGenerationTextFiles(applicationContext.filesDir),
            onError = { message, error -> Log.e("GenerationService", message, error) },
            onWarning = { message -> Log.w("GenerationService", message) },
        )
    }

    // In-flight /generate call; cancelled by ACTION_STOP. Cancelling closes the
    // socket, which the backend detects at the next progress event and aborts
    // the generation instead of computing a result nobody will read.
    @Volatile
    private var activeCall: okhttp3.Call? = null

    @Volatile
    private var cancelRequested = false

    companion object {
        private const val CHANNEL_ID = "image_generation_channel"
        private const val NOTIFICATION_ID = 1
        const val ACTION_STOP = "stop_generation"
        const val LOCAL_BACKEND_HOST = "localhost:8081"

        // Shared across generations; the long timeouts cover a single SDXL
        // request that can stream for many minutes.
        private val generationClient: OkHttpClient by lazy {
            Http.client.newBuilder()
                .connectTimeout(3600, TimeUnit.SECONDS)
                .readTimeout(3600, TimeUnit.SECONDS)
                .writeTimeout(3600, TimeUnit.SECONDS)
                .callTimeout(3600, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
        }

        private val _generationState = MutableStateFlow<GenerationState>(GenerationState.Idle)
        val generationState: StateFlow<GenerationState> = _generationState

        private val _bitmapConsumed = MutableStateFlow(false)

        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning

        fun resetState() {
            _generationState.value = GenerationState.Idle
            _bitmapConsumed.value = false
        }

        fun clearCompleteState() {
            if (_generationState.value is GenerationState.Complete) {
                _generationState.value = GenerationState.Idle
            }
        }

        fun markBitmapConsumed() {
            _bitmapConsumed.value = true
        }

        /** Interrupts the in-flight generation (if any) and stops the service. */
        fun stop(context: Context) {
            context.startService(
                Intent(context, BackgroundGenerationService::class.java)
                    .setAction(ACTION_STOP),
            )
        }
    }

    sealed class GenerationState {
        object Idle : GenerationState()
        data class Progress(val progress: Float, val intermediateImage: Bitmap? = null) : GenerationState()

        data class Complete(val bitmap: Bitmap, val seed: Long?) : GenerationState()
        data class Error(val message: String) : GenerationState()
    }

    private fun updateState(newState: GenerationState) {
        _generationState.value = newState
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("GenerationService", "service created")
        _isServiceRunning.value = true
        notifications.createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("GenerationService", "service execute: ${intent?.extras}")

        startForeground(NOTIFICATION_ID, notifications.createNotification(0f))

        if (GenerationIntentParser.parseAction(intent?.action, ACTION_STOP) == GenerationIntentAction.STOP) {
            Log.d("GenerationService", "generation interrupted by user")
            cancelRequested = true
            activeCall?.cancel()
            updateState(GenerationState.Idle)
            stopSelf()
            return START_NOT_STICKY
        }

        val reader = IntentGenerationReader(intent)
        val prompt = reader.getStringExtra("prompt")
        Log.d("GenerationService", "prompt: $prompt")

        if (prompt == null) {
            Log.e("GenerationService", "empty prompt")
            stopSelf()
            return START_NOT_STICKY
        }

        val request = GenerationIntentParser.parseRequest(prompt, reader, LOCAL_BACKEND_HOST)
        val attachments = attachmentLoader.load(request)
        Log.d("GenerationService", "params: steps=${request.steps}, cfg=${request.cfg}, seed=${request.seed}")

        if (_generationState.value is GenerationState.Complete) {
            updateState(GenerationState.Idle)
        }
        _bitmapConsumed.value = false
        cancelRequested = false

        serviceScope.launch {
            Log.d("GenerationService", "start generation")
            runGeneration(request, attachments)
        }

        return START_NOT_STICKY
    }

    private suspend fun runGeneration(
        request: GenerationRequest,
        attachments: GenerationAttachments,
    ) = withContext(Dispatchers.IO) {
        // Set once the complete event is fully handled; a socket teardown
        // racing the service shutdown after that point is not an error.
        var completed = false
        try {
            updateState(GenerationState.Progress(0f))

            val preferences =
                applicationContext.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            val showProcess = preferences.getBoolean("show_diffusion_process", false)
            val showStride = preferences.getInt("show_diffusion_stride", 1)
            val payload = GenerationPayload.build(
                request = request,
                showDiffusionProcess = showProcess,
                showDiffusionStride = showStride,
                attachments = attachments,
            )
            val jsonObject = JSONObject()
            payload.forEach { (key, value) -> jsonObject.put(key, value) }

            val httpRequest = Request.Builder()
                .url("http://${request.backendHost}/generate")
                .post(jsonObject.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .build()

            val call = generationClient.newCall(httpRequest)
            activeCall = call
            val imageDecoder = GenerationImageDecoder()
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException(
                        this@BackgroundGenerationService.getString(
                            R.string.error_request_failed,
                            response.code.toString(),
                        ),
                    )
                }

                response.body?.let { responseBody ->
                    Log.d("BgGenService", "Reading streaming response")
                    val reader = BufferedReader(InputStreamReader(responseBody.byteStream()))

                    // Read line by line for efficiency
                    readLoop@ while (isActive) {
                        val line = reader.readLine() ?: break

                        when (val event = GenerationStreamParser.parseLine(line)) {
                            GenerationStreamEvent.Ignore -> Unit

                            GenerationStreamEvent.Done -> break@readLoop

                            is GenerationStreamEvent.Progress -> {
                                val bitmap = imageDecoder.decodePreview(
                                    event.image,
                                    event.format,
                                    request.effectiveWidth,
                                    request.effectiveHeight,
                                )
                                updateState(GenerationState.Progress(event.progress, bitmap))
                                notifications.updateNotification(event.progress)
                            }

                            is GenerationStreamEvent.Complete -> {
                                val bitmap = imageDecoder.decodeComplete(event)
                                updateState(
                                    GenerationState.Complete(
                                        bitmap,
                                        event.seed,
                                    ),
                                )

                                Log.d(
                                    "BgGenService",
                                    "Generation completed, waiting for UI to consume bitmap",
                                )

                                // Wait for UI to consume the bitmap with timeout
                                val waitStartTime = System.currentTimeMillis()
                                val consumed = withTimeoutOrNull(5000L) {
                                    _bitmapConsumed.first { it }
                                }
                                if (consumed == null) {
                                    Log.w(
                                        "BgGenService",
                                        "Timeout waiting for bitmap consumption",
                                    )
                                }

                                val waitTime = System.currentTimeMillis() - waitStartTime
                                Log.d(
                                    "BgGenService",
                                    "Bitmap consumed, stopping service. Wait time: ${waitTime}ms",
                                )
                                completed = true
                                stopSelf()
                                // The stream carries nothing after complete; leaving
                                // the loop here avoids a blocked readLine() racing the
                                // service shutdown (stopSelf -> onDestroy cancels the
                                // call, which would surface as "Socket closed").
                                break@readLoop
                            }

                            is GenerationStreamEvent.Error -> {
                                Log.e(
                                    "BgGenService",
                                    "Received error message: ${event.message}",
                                )
                                throw IOException(event.message)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            when (GenerationRunRules.classifyFailure(completed, cancelRequested)) {
                GenerationFailureAction.IGNORE_POST_COMPLETION -> {
                    // Result already delivered; a teardown exception from the
                    // closing socket must not overwrite the Complete state.
                    Log.d("GenerationService", "post-completion teardown: ${e.message}")
                }

                GenerationFailureAction.RESET_TO_IDLE -> {
                    // User interrupted: the cancelled call throws on its blocked
                    // read; this is the expected exit, not an error.
                    Log.d("GenerationService", "generation cancelled")
                    updateState(GenerationState.Idle)
                }

                GenerationFailureAction.REPORT_ERROR -> {
                    Log.e("GenerationService", "generation error", e)
                    updateState(
                        GenerationState.Error(
                            GenerationRunRules.errorMessage(
                                e.message,
                                this@BackgroundGenerationService.getString(R.string.unknown_error),
                            ),
                        ),
                    )
                }
            }
            stopSelf()
        } finally {
            activeCall = null
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTimeout(startId: Int) {
        super.onTimeout(startId)
        handleTimeout(0)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        super.onTimeout(startId, fgsType)
        handleTimeout(fgsType)
    }

    private fun handleTimeout(fgsType: Int) {
        Log.e("GenerationService", "Foreground service timeout (fgsType=$fgsType)")
        updateState(GenerationState.Error("Service timeout"))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        activeCall?.cancel()
        serviceScope.cancel()

        if (_generationState.value is GenerationState.Error) {
            resetState()
        }

        _isServiceRunning.value = false
        Log.d("GenerationService", "service destroyed, isServiceRunning set to false")
    }
}
