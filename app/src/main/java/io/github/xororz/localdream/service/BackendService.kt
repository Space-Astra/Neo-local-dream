package io.github.xororz.localdream.service

import android.app.*
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import io.github.xororz.localdream.BuildConfig
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DitEngine
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.service.backend.BackendConfig
import io.github.xororz.localdream.service.backend.BackendConfigRules
import io.github.xororz.localdream.service.backend.BackendPlanLogLevel
import io.github.xororz.localdream.service.backend.BackendProcessMonitor
import io.github.xororz.localdream.service.backend.BackendReconcilePlan
import io.github.xororz.localdream.service.backend.BackendReconcileRules
import io.github.xororz.localdream.service.backend.BackendRuntimeAssetPreparer
import io.github.xororz.localdream.service.backend.BackendRuntimePreparer
import io.github.xororz.localdream.service.backend.BackendStartPlan
import io.github.xororz.localdream.service.backend.BackendStartPlanner
import io.github.xororz.localdream.service.backend.BackendStartRequest
import io.github.xororz.localdream.service.backend.MaliPathResolver
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class BackendService : Service() {
    @Volatile
    private var process: Process? = null

    // Set true around an intentional teardown (and reset just before a new
    // start) so the monitor thread doesn't surface the resulting process exit
    // as a backend Error. backendState is a process-wide StateFlow shared
    // across Service instances, so a stale Error would otherwise be read by
    // the next model's health check and shown as "backend start failed".
    @Volatile
    private var stopping = false

    // Desired-state reconciliation. `desired` is the config the screen wants
    // running (null = nothing); `serving` is what the live process was actually
    // started for. Both are touched only on the single backend thread via
    // reconcile(), so no extra locking is needed. idleStopJob is the pending
    // grace-period teardown scheduled by a stop request.
    private var desired: BackendConfig? = null
    private var serving: BackendConfig? = null
    private var idleStopJob: Job? = null
    private lateinit var runtimeDir: File

    @Volatile
    private var runtimeDirReady = false

    // All backend process management (asset copies, exec, destroy/waitFor)
    // runs on this single thread: jobs stay ordered relative to each other
    // and the main thread never blocks on waitFor() or large file copies.
    private val backendDispatcher =
        Executors.newSingleThreadExecutor { r -> Thread(r, "backend-control") }
            .asCoroutineDispatcher()
    private val serviceScope = CoroutineScope(SupervisorJob() + backendDispatcher)

    companion object {
        private const val TAG = "BackendService"
        private const val EXECUTABLE_NAME = "libstable_diffusion_core.so"
        const val RUNTIME_DIR = "runtime_libs"
        private const val NOTIFICATION_ID = 2
        private const val CHANNEL_ID = "backend_service_channel"

        // Grace window before a stop request actually tears the backend down.
        // A re-entry within this window (same or different model) cancels the
        // teardown and reconciles in-place, so quick back-then-reopen reuses
        // the live process and model switches stay on one Service instance
        // (single-threaded, no cross-instance start/stop race). Affects only
        // reuse/latency, never correctness: a slower re-entry just starts fresh.
        private const val IDLE_GRACE_MS = 1500L

        const val ACTION_STOP = "io.github.xororz.localdream.STOP_GENERATION"
        const val ACTION_RESTART = "io.github.xororz.localdream.RESTART_BACKEND"

        // Brings the service up as a foreground service without touching any
        // backend process. Sent when host mode starts (while the app is still
        // in the foreground) so later remote /select commands are plain
        // startService() deliveries to an already-foreground service instead
        // of new-FGS starts, which Android 12+ blocks from the background.
        const val ACTION_STANDBY = "io.github.xororz.localdream.STANDBY_BACKEND"

        // Pseudo backend type: native process in --upscaler_mode (no model
        // dir). Used by host mode so a controller's standalone upscale page
        // can run on this device's NPU.
        const val BACKEND_TYPE_UPSCALER = "upscaler"

        // --type values served by the downloadable DiT engine.
        fun isDitBackend(backendType: String): Boolean = BackendConfigRules.isDitBackend(backendType)

        // Kept as a companion entry point for callers; implementation lives in
        // BackendRuntimePreparer so the stamping rule is JVM-testable.
        fun prepareRuntimeDirRoot(filesDir: File): File = BackendRuntimePreparer.prepareRootDir(
            filesDir = filesDir,
            runtimeDirName = RUNTIME_DIR,
            onInfo = { Log.i(TAG, it) },
            onWarn = { message, error -> Log.w(TAG, message, error) },
        )

        private object StateHolder {
            val _backendState = MutableStateFlow<BackendState>(BackendState.Idle)

            // modelId the live process is serving (null when none). Process-wide
            // so a screen can tell whether 8081 is already serving *its* model
            // vs. a previous model still alive in the stop grace window.
            val _servingModelId = MutableStateFlow<String?>(null)

            // Resolution the live process was started for. Reported through
            // host mode's /status so a controller only declares Ready once the
            // backend matches its full config, not just the model id.
            val _servingResolution = MutableStateFlow<Pair<Int, Int>?>(null)
        }

        val backendState: StateFlow<BackendState> = StateHolder._backendState

        val servingModelId: StateFlow<String?> = StateHolder._servingModelId

        val servingResolution: StateFlow<Pair<Int, Int>?> = StateHolder._servingResolution

        private fun updateState(state: BackendState) {
            StateHolder._backendState.value = state
        }

        private fun updateServing(config: BackendConfig?) {
            StateHolder._servingModelId.value = config?.modelId
            StateHolder._servingResolution.value = config?.let { Pair(it.width, it.height) }
        }
    }

    sealed class BackendState {
        object Idle : BackendState()
        object Starting : BackendState()
        object Running : BackendState()

        // modelId is the model this failure pertains to, or null for a failure
        // that affects any model (e.g. runtime preparation). Lets a screen
        // ignore an error left over from a *different* model's process (a crash
        // in the stop grace window) instead of mistaking it for its own.
        data class Error(val message: String, val modelId: String? = null) : BackendState()
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        serviceScope.launch { prepareRuntimeDir() }
    }

    override fun onBind(intent: Intent): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(TAG, "service command: ${intent?.action}")
        try {
            startForeground(
                NOTIFICATION_ID,
                createNotification(this.getString(R.string.backend_notify)),
            )
        } catch (e: Exception) {
            // Android 12+ can reject foreground promotion when the command
            // arrived with the app in the background (e.g. the service was
            // reclaimed and re-created by a remote host-mode command).
            // Continue as a background service rather than crash: the backend
            // process still works, the system may just reclaim it sooner.
            Log.w(TAG, "startForeground rejected: ${e.message}")
        }

        // Commands only declare intent; the single backend thread converges the
        // actual process to it via reconcile(). This keeps every start/stop
        // ordered and race-free regardless of how fast the screen comes and goes.
        when (intent?.action) {
            ACTION_STOP -> serviceScope.launch { requestStop(startId) }

            // Foreground promotion only; no backend change.
            ACTION_STANDBY -> {}

            else -> {
                val forceRestart = intent?.action == ACTION_RESTART
                val config = parseConfig(intent)
                serviceScope.launch { requestStart(config, forceRestart) }
            }
        }

        return START_NOT_STICKY
    }

    private fun parseConfig(intent: Intent?): BackendConfig? {
        val modelId = intent?.getStringExtra("modelId") ?: return null
        // Backend type is decided by the caller (it already has the Model);
        // re-deriving it here would require a full model-directory scan.
        val backendType = intent.getStringExtra("backendType") ?: return null
        val requestedWidth = intent.getIntExtra("width", 512)
        val requestedHeight = intent.getIntExtra("height", 512)
        // Host mode is read from RemoteHostService's in-process state, not a
        // persisted flag: a crash can never leave a stale "expose the port"
        // bit behind, and a config-equality check below forces a restart when
        // the bind address requirement changes.
        val listenOnAll = getSharedPreferences("app_prefs", MODE_PRIVATE)
            .getBoolean("listen_on_all_addresses", false) ||
            RemoteHostService.isRunning.value
        val config = BackendConfigRules.create(
            modelId = modelId,
            backendType = backendType,
            requestedWidth = requestedWidth,
            requestedHeight = requestedHeight,
            listenOnAll = listenOnAll,
        )
        if (config.width != requestedWidth || config.height != requestedHeight) {
            Log.w(
                TAG,
                "unsupported DiT resolution ${requestedWidth}x$requestedHeight; " +
                    "using ${config.width}x${config.height}",
            )
        }
        return config
    }

    // Declares the desired backend and converges to it. Cancels any pending
    // idle teardown first so a quick re-entry keeps the live process.
    private fun requestStart(config: BackendConfig?, forceRestart: Boolean) {
        if (config == null) {
            updateState(BackendState.Error("Model not found"))
            return
        }
        idleStopJob?.cancel()
        idleStopJob = null
        desired = config
        reconcile(forceRestart)
    }

    // Declares that nothing should run, but only tears down after a grace
    // window. A re-entry within the window cancels this job and reconciles in
    // place; otherwise the process is stopped and the Service stops itself.
    private fun requestStop(startId: Int) {
        desired = null
        idleStopJob?.cancel()
        idleStopJob = serviceScope.launch {
            delay(IDLE_GRACE_MS)
            // A re-entry during the delay normally cancels us. The startId guard
            // closes the remaining edge where a new command's onStartCommand
            // raced in just as the grace fired: stopSelfResult() refuses to stop
            // when a newer start exists, leaving the (re)started service alive
            // with its foreground notification intact.
            if (BackendReconcileRules.shouldStopBackendAfterGrace(desired)) {
                stopBackend()
                // While host mode is active the service must survive with its
                // foreground status: remote /select commands arrive over the
                // network with no visible activity, and Android 12+ blocks
                // promoting a freshly started service to the foreground from
                // that state. Keeping this one alive makes those commands
                // plain startService() deliveries to a live FGS.
                val shouldStopService = BackendReconcileRules.shouldFinishServiceAfterGrace(
                    hostModeRunning = RemoteHostService.isRunning.value,
                    stopSelf = { stopSelfResult(startId) },
                )
                if (shouldStopService) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                }
            }
        }
    }

    // Converges the actual process to `desired`. Runs only on the single
    // backend thread, so reading current state and any start/stop are atomic
    // with respect to other commands.
    private fun reconcile(forceRestart: Boolean) {
        val plan = BackendReconcileRules.plan(
            desired = desired,
            runtimeDirReady = runtimeDirReady,
            processAlive = process?.isAlive == true,
            serving = serving,
            forceRestart = forceRestart,
        )
        when (plan) {
            BackendReconcilePlan.NoDesired, BackendReconcilePlan.WaitForRuntime -> return

            is BackendReconcilePlan.AlreadyServing -> {
                val config = plan.config
                Log.i(TAG, "backend already serving ${config.modelId} ${config.width}x${config.height}")
                updateServing(config)
                updateState(BackendState.Running)
            }

            is BackendReconcilePlan.Start -> {
                val config = plan.config
                stopBackend()
                // Published under the move lock: a move either sees this backend as
                // busy and stays put, or is already running and turns the start away.
                if (ModelStorage.unlessMoving { updateState(BackendState.Starting) } == null) {
                    updateState(BackendState.Error(getString(R.string.model_storage_moving_blocked), config.modelId))
                    return
                }
                if (startBackend(config)) {
                    serving = config
                    updateServing(config)
                    updateState(BackendState.Running)
                } else {
                    serving = null
                    updateServing(null)
                    updateState(BackendState.Error("Backend start failed", config.modelId))
                }
            }
        }
    }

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
        updateState(BackendState.Error("Service timeout", servingModelId.value))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        serviceScope.launch {
            desired = null
            idleStopJob?.cancel()
            try {
                stopBackend()
            } catch (e: Exception) {
                Log.e(TAG, "stopBackend on timeout failed", e)
            }
        }
    }

    private fun createNotificationChannel() {
        val name = "Backend Service"
        val descriptionText = "Backend service for image generation"
        val importance = NotificationManager.IMPORTANCE_LOW
        val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
            description = descriptionText
        }
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    private fun createNotification(contentText: String): Notification {
        val openAppIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(this.getString(R.string.backend_notify_title))
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private val runtimeAssets: BackendRuntimeAssetPreparer by lazy {
        BackendRuntimeAssetPreparer(
            listAssets = { path -> assets.list(path)?.toList() },
            openAsset = { path -> assets.open(path) },
            packageUpdateTime = { packageManager.getPackageInfo(packageName, 0).lastUpdateTime },
            ditSupportedDevice = DitEngine.isSupportedDevice(),
            filterFlavor = BuildConfig.FLAVOR == "filter",
            onDebug = { Log.d(TAG, it) },
            onInfo = { Log.i(TAG, it) },
            onError = { message, error -> Log.e(TAG, message, error) },
        )
    }

    private fun prepareRuntimeDir() {
        try {
            runtimeDir = prepareRuntimeDirRoot(filesDir)
            runtimeAssets.populate(runtimeDir, filesDir)
            runtimeDir.setReadable(true, true)
            runtimeDir.setExecutable(true, true)
            runtimeDirReady = true

            Log.i(TAG, "Runtime directory prepared: ${runtimeDir.absolutePath}")
            Log.i(TAG, "Runtime files: ${runtimeDir.list()?.joinToString()}")
        } catch (e: Exception) {
            Log.e(TAG, "Prepare runtime dir failed", e)
            updateState(BackendState.Error("Prepare runtime dir failed: ${e.message}"))
        }
    }

    private fun startBackend(config: BackendConfig): Boolean {
        val modelId = config.modelId
        val backendType = config.backendType
        val width = config.width
        val height = config.height
        Log.i(TAG, "backend start, model: $modelId, resolution: $width×$height")

        // reconcile() has already stopped any previous process; just re-arm
        // crash reporting for the process we are about to start.
        stopping = false
        updateState(BackendState.Starting)

        try {
            val nativeDir = applicationInfo.nativeLibraryDir
            val modelsDir = File(Model.getModelsDir(this), modelId)
            val executableFile = File(nativeDir, EXECUTABLE_NAME)

            if (!executableFile.exists()) {
                Log.e(TAG, "error: executable does not exist: ${executableFile.absolutePath}")
                return false
            }

            val preferences = this.getSharedPreferences("app_prefs", MODE_PRIVATE)
            // DiT types load libdit_engine.so and its FastRPC skel from the
            // native library directory they ship in, not the QNN runtime dir.
            val ditEngineDir = if (isDitBackend(backendType)) DitEngine.dir(this) else null
            val ditEngineInstalled = ditEngineDir == null || DitEngine.isInstalled(this)
            val request = BackendStartRequest(
                executablePath = executableFile.absolutePath,
                runtimeDir = runtimeDir,
                modelsDir = modelsDir,
                filesDir = filesDir,
                backendType = backendType,
                width = width,
                height = height,
                // Part of the config (captured at command time in parseConfig) so
                // reconcile() restarts the process when the bind address
                // requirement changes instead of reusing a mismatched one.
                listenOnAll = config.listenOnAll,
                useImg2img = preferences.getBoolean("use_img2img", true),
                filterFlavor = BuildConfig.FLAVOR == "filter",
                ditEngineDir = ditEngineDir,
                ditEngineInstalled = ditEngineInstalled,
                useConvRotWeights = ditEngineDir != null &&
                    ditEngineInstalled &&
                    DitEngine.usesConvRotWeights(),
                // SDXL and Anima keep separate UI toggles so each can opt in independently.
                sdxlLowRam = preferences.getBoolean("sdxl_lowram", true),
                animaLowRam = preferences.getBoolean("anima_lowram", true),
                animaSeqDit = preferences.getBoolean("anima_seq_dit", false),
                mali = MaliPathResolver.resolve(),
            )
            return when (val plan = BackendStartPlanner.plan(request)) {
                is BackendStartPlan.DitEngineMissing -> {
                    Log.e(TAG, "DiT engine missing at ${plan.ditEngineDir.absolutePath}")
                    updateState(BackendState.Error(getString(R.string.dit_engine_missing)))
                    false
                }

                is BackendStartPlan.Launch -> {
                    logLaunchPlan(plan)
                    val proc = ProcessBuilder(plan.command)
                        .directory(File(nativeDir))
                        .redirectErrorStream(true)
                        .apply { environment().putAll(plan.environment) }
                        .start()
                    process = proc
                    startMonitorThread(proc)
                    true
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "backend start failed", e)
            updateState(BackendState.Error("backend start failed: ${e.message}", config.modelId))
            return false
        }
    }

    private fun logLaunchPlan(plan: BackendStartPlan.Launch) {
        plan.logs.forEach { log ->
            when (log.level) {
                BackendPlanLogLevel.DEBUG -> Log.d(log.tag, log.message)
                BackendPlanLogLevel.INFO -> Log.i(log.tag, log.message)
                BackendPlanLogLevel.WARN -> Log.w(log.tag, log.message)
            }
        }
        Log.d(TAG, "COMMAND: ${plan.command.joinToString(" ")}")
        Log.d(TAG, "DIR: $runtimeDir")
        Log.d(TAG, "LD_LIBRARY_PATH=${plan.environment["LD_LIBRARY_PATH"]}")
        Log.d(TAG, "DSP_LIBRARY_PATH=${plan.environment["DSP_LIBRARY_PATH"]}")
    }

    private fun startMonitorThread(proc: Process) {
        BackendProcessMonitor(
            proc = proc,
            isStopping = { stopping },
            isCurrentProcess = { process === proc },
            servingModelId = { servingModelId.value },
            onStateError = { message, modelId -> updateState(BackendState.Error(message, modelId)) },
            logInfo = { Log.i(TAG, it) },
            logError = { message, error -> Log.e(TAG, message, error) },
        ).start()
    }

    override fun onDestroy() {
        super.onDestroy()
        // The scope is never cancelled, so this job still runs after
        // onDestroy returns; closing the dispatcher afterwards lets its
        // thread wind down once the backend process has exited.
        serviceScope.launch {
            idleStopJob?.cancel()
            stopBackend()
            backendDispatcher.close()
        }
    }

    private fun stopBackend() {
        Log.i(TAG, "to stop backend")
        // Mark the upcoming exit as intentional before destroy() so the monitor
        // thread (which wakes the instant the process dies) won't race ahead and
        // report it as a crash.
        stopping = true
        process?.let { proc ->
            try {
                proc.destroy()

                if (!proc.waitFor(5, TimeUnit.SECONDS)) {
                    proc.destroyForcibly()
                }

                Log.i(TAG, "process end, code: ${proc.exitValue()}")
                updateState(BackendState.Idle)
            } catch (e: Exception) {
                Log.e(TAG, "error", e)
                updateState(BackendState.Error("error: ${e.message}"))
            } finally {
                process = null
            }
        }
        serving = null
        updateServing(null)
    }
}
