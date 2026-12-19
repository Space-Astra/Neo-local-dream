package io.github.xororz.localdream.service.backend

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import io.github.xororz.localdream.BuildConfig
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DitEngine
import java.io.File

internal object BackendServiceNotifications {
    const val NOTIFICATION_ID = 2
    private const val CHANNEL_ID = "backend_service_channel"
    private const val CHANNEL_NAME = "Backend Service"
    private const val CHANNEL_DESCRIPTION = "Backend service for image generation"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = CHANNEL_DESCRIPTION
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    fun build(context: Context, contentText: String): Notification {
        val openAppIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(context.getString(R.string.backend_notify_title))
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }
}

internal object BackendServiceIntentReader {
    fun parseConfig(
        context: Context,
        intent: Intent?,
        hostModeRunning: () -> Boolean,
    ): BackendFlowParsedStartConfig {
        val resolvedIntent = intent ?: return BackendFlowParsedStartConfig(config = null, warning = null)
        // Backend type is decided by the caller (it already has the Model);
        // re-deriving it here would require a full model-directory scan.
        val modelId = resolvedIntent.getStringExtra(BackendFlowRules.EXTRA_MODEL_ID)
            ?: return BackendFlowParsedStartConfig(config = null, warning = null)
        val backendType = resolvedIntent.getStringExtra(BackendFlowRules.EXTRA_BACKEND_TYPE)
            ?: return BackendFlowParsedStartConfig(config = null, warning = null)
        val requestedWidth = resolvedIntent.getIntExtra(BackendFlowRules.EXTRA_WIDTH, BackendFlowRules.DEFAULT_WIDTH)
        val requestedHeight = resolvedIntent.getIntExtra(BackendFlowRules.EXTRA_HEIGHT, BackendFlowRules.DEFAULT_HEIGHT)
        // Host mode is read from RemoteHostService's in-process state, not a
        // persisted flag: a crash can never leave a stale "expose the port"
        // bit behind, and a config-equality check below forces a restart when
        // the bind address requirement changes.
        val listenOnAll = context.getSharedPreferences(BackendFlowRules.PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(BackendFlowRules.PREF_LISTEN_ON_ALL, false) || hostModeRunning()
        return BackendFlowRules.parseStartConfig(
            modelId = modelId,
            backendType = backendType,
            requestedWidth = requestedWidth,
            requestedHeight = requestedHeight,
            listenOnAll = listenOnAll,
        )
    }
}

internal object BackendServiceRuntimeAssets {
    private const val TAG = "BackendService"

    fun create(context: Context): BackendRuntimeAssetPreparer = BackendRuntimeAssetPreparer(
        listAssets = { path -> context.assets.list(path)?.toList() },
        openAsset = { path -> context.assets.open(path) },
        packageUpdateTime = { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime },
        ditSupportedDevice = DitEngine.isSupportedDevice(),
        filterFlavor = BuildConfig.FLAVOR == "filter",
        onDebug = { Log.d(TAG, it) },
        onInfo = { Log.i(TAG, it) },
        onError = { message, error -> Log.e(TAG, message, error) },
    )
}

internal object BackendServiceStartRequestFactory {
    fun create(
        context: Context,
        config: BackendConfig,
        executablePath: String,
        runtimeDir: File,
        modelsDir: File,
    ): BackendStartRequest {
        val preferences = context.getSharedPreferences(BackendFlowRules.PREFS_NAME, Context.MODE_PRIVATE)
        // DiT types load libdit_engine.so and its FastRPC skel from the
        // native library directory they ship in, not the QNN runtime dir.
        val ditEngineDir = if (BackendConfigRules.isDitBackend(config.backendType)) DitEngine.dir(context) else null
        val ditEngineInstalled = ditEngineDir == null || DitEngine.isInstalled(context)
        val prefs = BackendServiceHelpers.readStartPrefs { key, default ->
            preferences.getBoolean(key, default)
        }
        return BackendServiceHelpers.buildStartRequest(
            config = config,
            executablePath = executablePath,
            runtimeDir = runtimeDir,
            modelsDir = modelsDir,
            filesDir = context.filesDir,
            filterFlavor = BuildConfig.FLAVOR == "filter",
            ditEngineDir = ditEngineDir,
            ditEngineInstalled = ditEngineInstalled,
            prefs = prefs,
            useConvRotWeights = { DitEngine.usesConvRotWeights() },
            mali = { MaliPathResolver.resolve() },
        )
    }
}
