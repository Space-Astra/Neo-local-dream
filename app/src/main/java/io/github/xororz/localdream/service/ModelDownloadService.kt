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
import io.github.xororz.localdream.utils.Http
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ModelDownloadService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val queueLock = Any()
    private val reducer = DownloadQueueReducer()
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

    private val progressSink = object : DownloadProgressSink {
        override fun onProgress(
            modelId: String,
            modelName: String,
            downloadedBytes: Long,
            totalBytes: Long,
            speedBytesPerSec: Long,
            etaSeconds: Long,
            reusedComponents: Int,
        ) {
            publishProgress(
                modelId = modelId,
                modelName = modelName,
                downloadedBytes = downloadedBytes,
                totalBytes = totalBytes,
                speedBytesPerSec = speedBytesPerSec,
                etaSeconds = etaSeconds,
                reusedComponents = reusedComponents,
            )
        }

        override fun onVerifying(modelName: String) {
            emitVerifying(modelName)
        }

        override fun onExtracting(modelId: String, modelName: String) {
            emitExtracting(modelId, modelName)
        }
    }

    companion object {
        private const val TAG = "ModelDownloadService"

        private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
        val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

        private val _queueState = MutableStateFlow(DownloadQueueSnapshot())
        val queueState: StateFlow<DownloadQueueSnapshot> = _queueState.asStateFlow()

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
        when (intent?.action) {
            ACTION_START_DOWNLOAD, ACTION_ENQUEUE_DOWNLOAD -> {
                val spec = parseSpecFromIntent(intent) ?: return START_NOT_STICKY
                enqueueAndMaybeStart(spec)
            }

            ACTION_PAUSE_DOWNLOAD -> {
                pauseDownload(intent.getStringExtra(EXTRA_MODEL_ID))
            }

            ACTION_RESUME_DOWNLOAD, ACTION_RETRY_DOWNLOAD -> {
                val targetId = intent.getStringExtra(EXTRA_MODEL_ID) ?: return START_NOT_STICKY
                resumeDownload(targetId)
            }

            ACTION_CANCEL_DOWNLOAD -> {
                cancelDownload(intent.getStringExtra(EXTRA_MODEL_ID))
            }

            ACTION_DISMISS_FAILED -> {
                val targetId = intent.getStringExtra(EXTRA_MODEL_ID) ?: return START_NOT_STICKY
                synchronized(queueLock) {
                    _queueState.value = reducer.dismissFailed(targetId)
                }
                stopIfIdle()
            }
        }
        return START_NOT_STICKY
    }

    private fun parseSpecFromIntent(intent: Intent): DownloadTaskSpec? {
        val modelId = intent.getStringExtra(EXTRA_MODEL_ID) ?: return null
        val modelName = intent.getStringExtra(EXTRA_MODEL_NAME) ?: modelId
        val fileUrl = intent.getStringExtra(EXTRA_FILE_URL) ?: return null
        val isZip = intent.getBooleanExtra(EXTRA_IS_ZIP, false)
        val modelType = intent.getStringExtra(EXTRA_MODEL_TYPE) ?: TYPE_SD
        val rawFileNames = intent.getStringArrayListExtra(EXTRA_FILE_NAMES).orEmpty()
        val sharedKeys = intent.getStringArrayListExtra(EXTRA_SHARED_KEYS).orEmpty()
        val fileShas = intent.getStringArrayListExtra(EXTRA_FILE_SHA256S).orEmpty()
        val markerFile = intent.getStringExtra(EXTRA_MARKER_FILE)
        val targetFileName = intent.getStringExtra(EXTRA_TARGET_FILE_NAME)
        val expectedSha256 = intent.getStringExtra(EXTRA_EXPECTED_SHA256)

        val entries = rawFileNames.mapIndexed { idx, entry ->
            val remote = entry.substringBefore('|')
            val local = entry.substringAfter('|', remote.substringAfterLast('/'))
            val sharedKey = sharedKeys.getOrNull(idx)?.takeIf { it.isNotBlank() }
            val sha = fileShas.getOrNull(idx)?.takeIf { it.isNotBlank() }
            DownloadFileEntry(remote = remote, local = local, sharedKey = sharedKey, sha256 = sha)
        }

        return DownloadTaskSpec(
            modelId = modelId,
            modelName = modelName,
            fileUrl = fileUrl,
            isZip = isZip,
            modelType = modelType,
            fileEntries = entries,
            markerFile = markerFile,
            targetFileName = targetFileName,
            expectedSha256 = expectedSha256,
        )
    }

    private fun enqueueAndMaybeStart(spec: DownloadTaskSpec) {
        val started = ModelStorage.unlessMoving {
            synchronized(queueLock) {
                _queueState.value = reducer.enqueue(spec)
            }
            launchNextQueuedLocked()
        }
        if (started == null) {
            _downloadState.value = DownloadState.Error(
                spec.modelId,
                getString(R.string.model_storage_moving_blocked),
            )
        }
    }

    private fun pauseDownload(modelId: String?) {
        val wasActive = synchronized(queueLock) {
            val activePaused = reducer.pause(modelId)
            _queueState.value = reducer.snapshot()
            activePaused
        }
        if (wasActive) {
            activeJob?.cancel()
            activeJob = null
            launchNextQueuedLocked()
        }
    }

    private fun resumeDownload(modelId: String) {
        val resumed = synchronized(queueLock) {
            val ok = reducer.resume(modelId)
            _queueState.value = reducer.snapshot()
            ok
        }
        if (resumed) {
            launchNextQueuedLocked()
        }
    }

    private fun cancelDownload(modelId: String?) {
        val (removedSpec, wasActive) = synchronized(queueLock) {
            val res = reducer.cancel(modelId)
            _queueState.value = reducer.snapshot()
            res
        }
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
        val nextItem = synchronized(queueLock) {
            val item = reducer.promoteNextIfIdle()
            _queueState.value = reducer.snapshot()
            item
        }
        if (nextItem == null) {
            stopIfIdle()
            return
        }

        val spec = nextItem.spec
        startForeground(
            DownloadNotificationHelper.NOTIFICATION_ID,
            notificationHelper.buildProgressNotification(spec.modelName, nextItem.progress),
        )
        _downloadState.value = DownloadState.Downloading(
            modelId = spec.modelId,
            progress = nextItem.progress,
            downloadedBytes = nextItem.downloadedBytes,
            totalBytes = nextItem.totalBytes,
        )

        activeJob = serviceScope.launch {
            runTask(spec)
        }
    }

    private suspend fun runTask(spec: DownloadTaskSpec) {
        try {
            val hfToken = preferences.getHfAccessToken().takeIf { it.isNotBlank() }
            downloadEngine.executeTask(spec, hfToken, progressSink)

            synchronized(queueLock) {
                _queueState.value = reducer.markCompleted(spec.modelId)
            }
            _downloadState.value = DownloadState.Success(spec.modelId)
            notificationHelper.notifyProgress(spec.modelName, 100f, success = true)

            delay(1200)
            advanceAfterTerminal(spec.modelId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Download failed for ${spec.modelId}", e)
            val message = e.message ?: getString(R.string.unknown_error)
            synchronized(queueLock) {
                _queueState.value = reducer.markFailed(spec.modelId, message)
            }
            _downloadState.value = DownloadState.Error(spec.modelId, message)
            notificationHelper.notifyProgress(spec.modelName, 0f, error = message)

            delay(1800)
            advanceAfterTerminal(spec.modelId)
        }
    }

    private suspend fun advanceAfterTerminal(finishedId: String) {
        val hasMore = synchronized(queueLock) {
            _queueState.value.queuedItems.isNotEmpty()
        }
        if (hasMore) {
            launchNextQueuedLocked()
        } else {
            withContext(Dispatchers.Main) {
                if (_downloadState.value.let {
                        (it is DownloadState.Success && it.modelId == finishedId) ||
                            (it is DownloadState.Error && it.modelId == finishedId)
                    }
                ) {
                    _downloadState.value = DownloadState.Idle
                }
                stopIfIdle()
            }
        }
    }

    private fun stopIfIdle() {
        val snap = synchronized(queueLock) { _queueState.value }
        if (!snap.hasPendingWork) {
            if (_downloadState.value is DownloadState.Downloading ||
                _downloadState.value is DownloadState.Extracting
            ) {
                _downloadState.value = DownloadState.Idle
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun publishProgress(
        modelId: String,
        modelName: String,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        etaSeconds: Long,
        reusedComponents: Int,
    ) {
        val progress = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        synchronized(queueLock) {
            _queueState.value = reducer.updateActive(
                status = DownloadTaskStatus.DOWNLOADING,
                progress = progress,
                downloadedBytes = downloadedBytes,
                totalBytes = totalBytes,
                speedBytesPerSec = speedBytesPerSec,
                etaSeconds = etaSeconds,
                reusedComponents = reusedComponents,
            )
        }
        _downloadState.value = DownloadState.Downloading(
            modelId = modelId,
            progress = progress,
            downloadedBytes = downloadedBytes,
            totalBytes = totalBytes,
            speedBytesPerSec = speedBytesPerSec,
            etaSeconds = etaSeconds,
        )
        val detail = buildString {
            val spd = DownloadTransferHelpers.formatSpeed(speedBytesPerSec)
            val eta = DownloadTransferHelpers.formatEta(etaSeconds)
            if (spd.isNotEmpty()) append(spd)
            if (eta.isNotEmpty()) {
                if (isNotEmpty()) append(" · ")
                append("ETA $eta")
            }
        }
        notificationHelper.notifyProgress(modelName, progress, subText = detail.ifEmpty { null })
    }

    private fun emitVerifying(modelName: String) {
        synchronized(queueLock) {
            _queueState.value = reducer.updateActive(
                status = DownloadTaskStatus.VERIFYING,
                speedBytesPerSec = 0L,
                etaSeconds = -1L,
            )
        }
        notificationHelper.notifyProgress(modelName, 1f, isExtracting = true)
    }

    private fun emitExtracting(modelId: String, modelName: String) {
        synchronized(queueLock) {
            _queueState.value = reducer.updateActive(
                status = DownloadTaskStatus.EXTRACTING,
                speedBytesPerSec = 0L,
                etaSeconds = -1L,
            )
        }
        _downloadState.value = DownloadState.Extracting(modelId)
        notificationHelper.notifyProgress(modelName, 0f, isExtracting = true)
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
        _downloadState.value = DownloadState.Error("timeout", "Foreground service timeout")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
