package io.github.xororz.localdream.service.background

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import io.github.xororz.localdream.R

internal class GenerationNotificationHelper(
    private val context: Context,
    private val channelId: String,
    private val notificationId: Int,
    clock: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private val notificationManager by lazy {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }
    private val throttle = ProgressNotificationThrottle(500L, clock)

    fun createChannel() {
        val name = "Image Generation"
        val descriptionText = "Background image generation"
        val importance = NotificationManager.IMPORTANCE_LOW
        val channel = NotificationChannel(channelId, name, importance).apply {
            description = descriptionText
        }
        notificationManager.createNotificationChannel(channel)
    }

    fun createNotification(progress: Float): Notification {
        val openAppIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE,
        )
        val percent = GenerationRunRules.notificationPercent(progress)

        return NotificationCompat.Builder(context, channelId)
            .setContentTitle(context.getString(R.string.generating_notify))
            .setContentText("Progress: $percent%")
            .setProgress(100, percent, false)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    fun updateNotification(progress: Float) {
        // The system rate-limits notification updates; posting one per
        // diffusion step just gets dropped, so throttle to ~2 per second.
        if (!throttle.allow()) return
        notificationManager.notify(notificationId, createNotification(progress))
    }
}
