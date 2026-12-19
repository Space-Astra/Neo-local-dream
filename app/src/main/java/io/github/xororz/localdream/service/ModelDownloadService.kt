package io.github.xororz.localdream.service

import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.storage.SharedComponentStore
import io.github.xororz.localdream.service.downloadservice.DownloadIntentParser
import io.github.xororz.localdream.service.downloadservice.DownloadIntentReaderAdapter
import io.github.xororz.localdream.service.downloadservice.DownloadProgressPublisher
import io.github.xororz.localdream.service.downloadservice.DownloadServiceCommand
import io.github.xororz.localdream.service.downloadservice.DownloadServiceState
import io.github.xororz.localdream.service.downloadservice.shouldClearTerminalState
import io.github.xororz.localdream.service.downloadservice.shouldResetActiveStateToIdle
import io.github.xororz.localdream.service.downloadservice.toInitialDownloadingState
import io.github.xororz.localdream.utils.Http
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ModelDownloadService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var activeJob: Job? = null

    private val notificationHelper by lazy {
        DownloadNotificationHelper(
            context = this,
            notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager,
        )
    }

    private val preferences by lazy { GenerationPreferences(applicationContext) }

    private val downloadEngine by lazy {
        val client = Http.client.newBuilder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
        ModelDownloadEngine(
            context = applicationContext,
            client = client,
            sharedStore = SharedComponentStore.getInstance(applicationContext),
        )
    }

    private val progressSink: DownloadProgressSink = DownloadProgressPublisher(
        state = state,
        notifier = { modelName, progress, isExtracting, subText ->
            notificationHelper.notifyProgress(
                modelName = modelName,
                progress = progress,
                isExtracting = isExtracting,
                subText = subText,
            )
        },
    )

    companion object {
        private const val TAG = "ModelDownloadService"

        private val state = DownloadServiceState()
        val downloadState: StateFlow<DownloadState> = state.downloadState
        val queueState: StateFlow<DownloadQueueSnapshot> = state.queueState

        const val ACTION_START_DOWNLOAD = "action_start_download"
        const val ACTION_ENQUEUE_DOWNLOAD = "action_enqueue_download"
        const val ACTION_PAUSE_DOWNLOAD = "action_pause_download"
        const val ACTION_RESUME_DOWNLOAD = "action_resume_download"
        const val ACTION_RETRY_DOWNLOAD = "action_retry_download"
        const val ACTION_CANCEL_DOWNLOAD = "action_cancel_download"
        const val ACTION_DISMISS_FAILED = "action_dismiss_failed"

        const val EXTRA_MODEL_ID = "model_id"
        const val EXTRA_MODEL_NAME = "model_name"
        const val EXTRA_FILE_URL = "file_url"
        const val EXTRA_IS_ZIP = "is_zip"
        const val EXTRA_MODEL_TYPE = "model_type"
        const val TYPE_SD = "sd"
        const val TYPE_UPSCALER = "upscaler"
        const val TYPE_MULTI_FILE = "multi_file"

        const val EXTRA_FILE_NAMES = "file_names"
        const val EXTRA_MARKER_FILE = "marker_file"
        const val EXTRA_SHARED_KEYS = "shared_keys"
        const val EXTRA_FILE_SHA256S = "file_sha256s"
        const val EXTRA_EXPECTED_SHA256 = "expected_sha256"
        const val EXTRA_TARGET_FILE_NAME = "target_file_name"
    }

    sealed class DownloadState {
        object Idle : DownloadState()

        data class Downloading(
            val modelId: String,
            val progress: Float,
            val downloadedBytes: Long,
            val totalBytes: Long,
            val speedBytesPerSec: Long = 0L,
            val etaSeconds: Long = -1L,
        ) : DownloadState()

        data class Extracting(val modelId: String) : DownloadState()
        data class Success(val modelId: String) : DownloadState()
        data class Error(val modelId: String, val message: String) : DownloadState()
    }

    override fun onCreate() {
        super.onCreate()
        notificationHelper.createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val command = DownloadIntentParser.parse(intent?.let { DownloadIntentReaderAdapter(it) })
        when (command) {
            is DownloadServiceCommand.Start -> enqueueAndMaybeStart(command.spec)

            is DownloadServiceCommand.Pause -> pauseDownload(command.modelId)

            is DownloadServiceCommand.Resume -> resumeDownload(command.modelId)

            is DownloadServiceCommand.Cancel -> cancelDownload(command.modelId)

            is DownloadServiceCommand.DismissFailed -> {
                state.dismissFailed(command.modelId)
                stopIfIdle()
            }

            DownloadServiceCommand.NoOp -> Unit
        }
        return START_NOT_STICKY
    }

    private fun enqueueAndMaybeStart(spec: DownloadTaskSpec) {
        val started = ModelStorage.unlessMoving {
            state.enqueue(spec)
            launchNextQueuedLocked()
        }
        if (started == null) {
            state.setDownloadState(
                DownloadState.Error(
                    spec.modelId,
                    getString(R.string.model_storage_moving_blocked),
                ),
            )
        }
    }

    private fun pauseDownload(modelId: String?) {
        if (state.pause(modelId)) {
            activeJob?.cancel()
            activeJob = null
            launchNextQueuedLocked()
        }
    }

    private fun resumeDownload(modelId: String) {
        if (state.resume(modelId)) {
            launchNextQueuedLocked()
        }
    }

    private fun cancelDownload(modelId: String?) {
        val (removedSpec, wasActive) = state.cancel(modelId)
        if (wasActive) {
            activeJob?.cancel()
            activeJob = null
        }
        if (removedSpec != null) {
            serviceScope.launch {
                downloadEngine.discardPartialFiles(removedSpec)
            }
        }
        launchNextQueuedLocked()
    }

    private fun launchNextQueuedLocked() {
        val nextItem = state.promoteNextIfIdle()
        if (nextItem == null) {
            stopIfIdle()
            return
        }

        val spec = nextItem.spec
        startForeground(
            DownloadNotificationHelper.NOTIFICATION_ID,
            notificationHelper.buildProgressNotification(spec.modelName, nextItem.progress),
        )
        state.setDownloadState(nextItem.toInitialDownloadingState())

        activeJob = serviceScope.launch {
            runTask(spec)
        }
    }

    private suspend fun runTask(spec: DownloadTaskSpec) {
        try {
            val hfToken = preferences.getHfAccessToken().takeIf { it.isNotBlank() }
            downloadEngine.executeTask(spec, hfToken, progressSink)

            state.markCompleted(spec.modelId)
            state.setDownloadState(DownloadState.Success(spec.modelId))
            notificationHelper.notifyProgress(spec.modelName, 100f, success = true)

            delay(1200)
            advanceAfterTerminal(spec.modelId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Download failed for ${spec.modelId}", e)
            val message = e.message ?: getString(R.string.unknown_error)
            state.markFailed(spec.modelId, message)
            state.setDownloadState(DownloadState.Error(spec.modelId, message))
            notificationHelper.notifyProgress(spec.modelName, 0f, error = message)

            delay(1800)
            advanceAfterTerminal(spec.modelId)
        }
    }

    private suspend fun advanceAfterTerminal(finishedId: String) {
        if (state.hasQueuedWork()) {
            launchNextQueuedLocked()
        } else {
            withContext(Dispatchers.Main) {
                if (shouldClearTerminalState(state.currentDownloadState(), finishedId)) {
                    state.setDownloadState(DownloadState.Idle)
                }
                stopIfIdle()
            }
        }
    }

    private fun stopIfIdle() {
        if (!state.hasPendingWork()) {
            if (shouldResetActiveStateToIdle(state.currentDownloadState())) {
                state.setDownloadState(DownloadState.Idle)
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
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
        Log.e(TAG, "Foreground service timeout (fgsType=$fgsType)")
        pauseDownload(null)
        state.setDownloadState(DownloadState.Error("timeout", "Foreground service timeout"))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
