package io.github.xororz.localdream.service

import android.app.*
import android.content.Intent
import android.os.IBinder
import android.util.Log
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.service.backend.BackendConfig
import io.github.xororz.localdream.service.backend.BackendConfigRules
import io.github.xororz.localdream.service.backend.BackendFlowController
import io.github.xororz.localdream.service.backend.BackendPlanLogLevel
import io.github.xororz.localdream.service.backend.BackendProcessMonitor
import io.github.xororz.localdream.service.backend.BackendProcessStopOutcome
import io.github.xororz.localdream.service.backend.BackendRuntimeAssetPreparer
import io.github.xororz.localdream.service.backend.BackendRuntimePreparer
import io.github.xororz.localdream.service.backend.BackendServiceHelpers
import io.github.xororz.localdream.service.backend.BackendServiceIntentReader
import io.github.xororz.localdream.service.backend.BackendServiceNotifications
import io.github.xororz.localdream.service.backend.BackendServiceRuntimeAssets
import io.github.xororz.localdream.service.backend.BackendServiceStartRequestFactory
import io.github.xororz.localdream.service.backend.BackendStartPlan
import io.github.xororz.localdream.service.backend.BackendStartPlanner
import io.github.xororz.localdream.service.backend.ScopedBackendFlowScheduler
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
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

    private val flowScheduler = ScopedBackendFlowScheduler(serviceScope)

    // Desired-state reconciliation and stop-grace coordination live in the
    // JVM-testable controller; it runs only on the single backend thread.
    private val flow = BackendFlowController(
        idleGraceMs = IDLE_GRACE_MS,
        scheduler = flowScheduler,
        runtimeReady = { runtimeDirReady },
        processAlive = { process?.isAlive == true },
        hostModeRunning = { RemoteHostService.isRunning.value },
        startBackend = ::startBackend,
        stopBackend = ::stopBackend,
        tryMarkStarting = { ModelStorage.unlessMoving { updateState(BackendState.Starting) } != null },
        stopSelfResult = { startId -> stopSelfResult(startId) },
        stopForeground = { stopForeground(STOP_FOREGROUND_REMOVE) },
        onServingChanged = { config -> updateServing(config) },
        onStateRunning = { updateState(BackendState.Running) },
        onStateError = { message, modelId -> updateState(BackendState.Error(message, modelId)) },
        modelStorageMovingMessage = { getString(R.string.model_storage_moving_blocked) },
        logInfo = { Log.i(TAG, it) },
        logError = { message, error -> Log.e(TAG, message, error) },
    )

    companion object {
        private const val TAG = "BackendService"
        private const val EXECUTABLE_NAME = "libstable_diffusion_core.so"
        const val RUNTIME_DIR = "runtime_libs"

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
        BackendServiceNotifications.createChannel(this)
        serviceScope.launch { prepareRuntimeDir() }
    }

    override fun onBind(intent: Intent): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(TAG, "service command: ${intent?.action}")
        try {
            startForeground(
                BackendServiceNotifications.NOTIFICATION_ID,
                BackendServiceNotifications.build(this, getString(R.string.backend_notify)),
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
            ACTION_STOP -> serviceScope.launch { flow.requestStop(startId) }

            // Foreground promotion only; no backend change.
            ACTION_STANDBY -> {}

            else -> {
                val forceRestart = intent?.action == ACTION_RESTART
                val config = parseConfig(intent)
                serviceScope.launch { flow.requestStart(config, forceRestart) }
            }
        }

        return START_NOT_STICKY
    }

    private fun parseConfig(intent: Intent?): BackendConfig? {
        val parsed = BackendServiceIntentReader.parseConfig(this, intent) {
            RemoteHostService.isRunning.value
        }
        parsed.warning?.let { Log.w(TAG, it) }
        return parsed.config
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
            flow.teardownAfterTimeout()
        }
    }

    private val runtimeAssets: BackendRuntimeAssetPreparer by lazy {
        BackendServiceRuntimeAssets.create(this)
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

            val request = BackendServiceStartRequestFactory.create(
                context = this,
                config = config,
                executablePath = executableFile.absolutePath,
                runtimeDir = runtimeDir,
                modelsDir = modelsDir,
            )
            return when (val plan = BackendStartPlanner.plan(request)) {
                is BackendStartPlan.DitEngineMissing -> {
                    Log.e(TAG, "DiT engine missing at ${plan.ditEngineDir.absolutePath}")
                    updateState(BackendState.Error(getString(R.string.dit_engine_missing)))
                    false
                }

                is BackendStartPlan.Launch -> {
                    BackendServiceHelpers.logLaunchPlan(plan, runtimeDir, TAG) { level, tag, message ->
                        when (level) {
                            BackendPlanLogLevel.DEBUG -> Log.d(tag, message)
                            BackendPlanLogLevel.INFO -> Log.i(tag, message)
                            BackendPlanLogLevel.WARN -> Log.w(tag, message)
                        }
                    }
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
            flow.shutdown()
            backendDispatcher.close()
        }
    }

    private fun stopBackend() {
        Log.i(TAG, "to stop backend")
        // Mark the upcoming exit as intentional before destroy() so the monitor
        // thread (which wakes the instant the process dies) won't race ahead and
        // report it as a crash.
        stopping = true
        val proc = process
        try {
            when (val outcome = BackendServiceHelpers.stopProcess(proc)) {
                BackendProcessStopOutcome.NoProcess -> {}

                is BackendProcessStopOutcome.Stopped -> {
                    Log.i(TAG, "process end, code: ${outcome.exitCode}")
                    updateState(BackendState.Idle)
                }

                is BackendProcessStopOutcome.Failed -> {
                    Log.e(TAG, "error", outcome.error)
                    updateState(BackendState.Error("error: ${outcome.error.message}"))
                }
            }
        } finally {
            process = null
        }
    }
}
