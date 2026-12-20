package io.github.xororz.localdream.service.remotehost

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import io.github.xororz.localdream.R

internal object RemoteHostNotifications {
    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            RemoteHostNotificationRules.CHANNEL_ID,
            RemoteHostNotificationRules.CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = RemoteHostNotificationRules.CHANNEL_DESCRIPTION
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    fun build(context: Context): Notification {
        val openAppIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, RemoteHostNotificationRules.CHANNEL_ID)
            .setContentTitle(context.getString(R.string.remote_host_notify_title))
            .setContentText(context.getString(R.string.remote_host_notify))
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }
}
