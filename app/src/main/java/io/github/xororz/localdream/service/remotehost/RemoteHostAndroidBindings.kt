package io.github.xororz.localdream.service.remotehost

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import io.github.xororz.localdream.BuildConfig
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.PatchScanner
import io.github.xororz.localdream.remote.RemoteCatalog
import io.github.xororz.localdream.remote.RemoteModelInfo
import io.github.xororz.localdream.remote.RemoteUpscalerInfo
import io.github.xororz.localdream.service.BackendService
import kotlinx.coroutines.runBlocking

internal object RemoteHostAndroidBindings {
    private const val TAG = "RemoteHostService"
    private const val PREFS_NAME = "app_prefs"
    private const val PREF_USE_IMG2IMG = "use_img2img"

    // Keep in sync with UpscalerRepository's fixed upscaler set.
    private val UPSCALER_IDS = listOf("upscaler_anime", "upscaler_realistic")

    fun createApiHandler(context: Context): RemoteHostApiHandler = RemoteHostApiHandler(
        versionName = { BuildConfig.VERSION_NAME },
        deviceName = { Build.MODEL },
        loadCatalog = { loadCatalog(context) },
        findDownloadedModel = { modelId -> findDownloadedModel(context, modelId) },
        startBackend = { request -> startSelectedBackend(context, request) },
        stopBackend = { stopBackendService(context) },
        readBackendSnapshot = { readBackendSnapshot() },
        upscalerBackendType = BackendService.BACKEND_TYPE_UPSCALER,
        logInfo = { message -> Log.i(TAG, message) },
        logError = { message, error -> Log.e(TAG, message, error) },
    )

    fun startStandbyBackend(context: Context) {
        context.startForegroundService(
            Intent(context, BackendService::class.java)
                .setAction(BackendService.ACTION_STANDBY),
        )
    }

    fun stopBackendService(context: Context) {
        context.startService(
            Intent(context, BackendService::class.java)
                .setAction(BackendService.ACTION_STOP),
        )
    }

    private fun startSelectedBackend(context: Context, request: RemoteHostBackendStart) {
        val intent = Intent(context, BackendService::class.java).apply {
            putExtra("modelId", request.modelId)
            putExtra("backendType", request.backendType)
            putExtra("width", request.width)
            putExtra("height", request.height)
        }
        // Plain startService: BackendService is already a live foreground
        // service (standby since host mode started), and this app holds an
        // FGS so background startService is permitted. Starting a NEW FGS
        // here would be blocked on Android 12+ when no activity is visible.
        context.startService(intent)
    }

    private fun loadCatalog(context: Context): RemoteCatalog {
        val appContext = context.applicationContext
        val repository = ModelRepository.getInstance(appContext)
        // Full re-scan so models downloaded/imported after host mode
        // started are visible; /models is called rarely.
        runBlocking { repository.refreshAllModels() }
        val preferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return RemoteCatalog(
            useImg2img = preferences.getBoolean(PREF_USE_IMG2IMG, true),
            models = repository.models
                .filter { it.isDownloaded }
                .map { model -> toRemoteInfo(appContext, model) },
            upscalers = installedUpscalers(appContext),
        )
    }

    private fun findDownloadedModel(context: Context, modelId: String): RemoteHostSelectableModel? {
        val appContext = context.applicationContext
        val repository = ModelRepository.getInstance(appContext)
        runBlocking { repository.ensureLoaded() }
        val model = repository.models.find { it.id == modelId && it.isDownloaded } ?: return null
        return RemoteHostSelectableModel(
            backendType = model.backendType,
            isDit = model.isDit,
        )
    }

    private fun toRemoteInfo(context: Context, model: Model): RemoteModelInfo = RemoteHostCatalogMapper.toRemoteInfo(model) {
        PatchScanner.scanAvailableResolutions(context, model.id)
            .map { it.width to it.height }
    }

    // Upscalers installed on this device, with the absolute weight paths the
    // native /upscale endpoint expects in X-Upscaler-Path. The controller
    // echoes the path back when it requests a remote upscale.
    private fun installedUpscalers(context: Context): List<RemoteUpscalerInfo> = UPSCALER_IDS.mapNotNull { id ->
        val file = Model.resolveUpscalerFile(context, id) ?: return@mapNotNull null
        RemoteUpscalerInfo(id = id, path = file.absolutePath)
    }

    private fun readBackendSnapshot(): RemoteHostBackendSnapshot {
        val state = BackendService.backendState.value
        val resolution = BackendService.servingResolution.value
        return when (state) {
            is BackendService.BackendState.Idle -> RemoteHostBackendSnapshot(
                phase = RemoteHostBackendPhase.Idle,
                servingModelId = null,
            )

            is BackendService.BackendState.Starting -> RemoteHostBackendSnapshot(
                phase = RemoteHostBackendPhase.Starting,
                servingModelId = BackendService.servingModelId.value,
                width = resolution?.first,
                height = resolution?.second,
            )

            is BackendService.BackendState.Running -> RemoteHostBackendSnapshot(
                phase = RemoteHostBackendPhase.Running,
                servingModelId = BackendService.servingModelId.value,
                width = resolution?.first,
                height = resolution?.second,
            )

            is BackendService.BackendState.Error -> RemoteHostBackendSnapshot(
                phase = RemoteHostBackendPhase.Error,
                servingModelId = BackendService.servingModelId.value,
                message = state.message,
                errorModelId = state.modelId,
                width = resolution?.first,
                height = resolution?.second,
            )
        }
    }
}
