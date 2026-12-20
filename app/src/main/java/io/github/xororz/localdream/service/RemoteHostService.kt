package io.github.xororz.localdream.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.util.Log
import io.github.xororz.localdream.remote.RemoteHostServer
import io.github.xororz.localdream.remote.RemoteProtocol
import io.github.xororz.localdream.service.remotehost.RemoteHostAction
import io.github.xororz.localdream.service.remotehost.RemoteHostAndroidBindings
import io.github.xororz.localdream.service.remotehost.RemoteHostIntentRules
import io.github.xororz.localdream.service.remotehost.RemoteHostNetwork
import io.github.xororz.localdream.service.remotehost.RemoteHostNotificationRules
import io.github.xororz.localdream.service.remotehost.RemoteHostNotifications
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Host-mode (controlled device, "A") foreground service.
 *
 * Runs the small authenticated control API ([RemoteHostServer]) that lets a
 * controller device list this device's installed models, activate one and
 * watch backend state. While active it also flips the
 * [KEY_HOST_MODE_ACTIVE] preference so [BackendService] starts the native
 * backend with --listen_all, letting the controller talk to the generation
 * port directly.
 */
class RemoteHostService : Service() {
    private var server: RemoteHostServer? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        RemoteHostNotifications.createChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (RemoteHostIntentRules.parseAction(intent?.action, ACTION_STOP) == RemoteHostAction.Stop) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, RemoteHostNotifications.build(this))

        if (server == null) {
            val newServer = RemoteHostServer(
                port = RemoteProtocol.CONTROL_PORT,
                handler = RemoteHostAndroidBindings.createApiHandler(this),
            )
            try {
                newServer.start()
            } catch (e: IOException) {
                Log.e(TAG, "failed to start control server", e)
                updateState(running = false)
                stopSelf()
                return START_NOT_STICKY
            }
            server = newServer
            updateState(running = true)
            // Bring BackendService up as a foreground service now, while the
            // app is still visible (the user just tapped the button). Later
            // remote /select commands then reach a live FGS via plain
            // startService(), which is allowed from the background; starting a
            // NEW foreground service at that point would not be. A stale
            // localhost-only process needs no special handling: listenOnAll is
            // part of the backend config, so the first select restarts it.
            try {
                RemoteHostAndroidBindings.startStandbyBackend(this)
            } catch (e: Exception) {
                Log.e(TAG, "failed to bring backend service to standby", e)
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        server?.shutdown()
        server = null
        // Flip the flag before stopping the backend so its stop-grace logic
        // no longer keeps the service alive for host mode.
        updateState(running = false)
        // The backend was reachable from the LAN; don't leave it running
        // (and exposed) after host mode ends.
        try {
            RemoteHostAndroidBindings.stopBackendService(this)
        } catch (e: Exception) {
            Log.e(TAG, "failed to stop backend on host mode exit", e)
        }
    }

    override fun onTimeout(startId: Int) {
        super.onTimeout(startId)
        handleTimeout()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        super.onTimeout(startId, fgsType)
        handleTimeout()
    }

    private fun handleTimeout() {
        Log.e(TAG, "foreground service timeout")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        private const val TAG = "RemoteHostService"
        private const val NOTIFICATION_ID = RemoteHostNotificationRules.NOTIFICATION_ID

        const val ACTION_STOP = "io.github.xororz.localdream.STOP_REMOTE_HOST"

        private object StateHolder {
            val _isRunning = MutableStateFlow(false)
        }

        val isRunning: StateFlow<Boolean> = StateHolder._isRunning

        private fun updateState(running: Boolean) {
            StateHolder._isRunning.value = running
        }

        fun start(context: Context) {
            context.startForegroundService(
                Intent(context, RemoteHostService::class.java),
            )
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, RemoteHostService::class.java).setAction(ACTION_STOP),
            )
        }

        /** Non-loopback IPv4 addresses of this device, for display. */
        fun localIpAddresses(): List<String> = RemoteHostNetwork.localIpv4Addresses()
    }
}
