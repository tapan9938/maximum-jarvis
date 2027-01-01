package com.jarvis.maximum

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

object JarvisBackgroundEngine {

    private const val CHANNEL_ID = "jarvis_command_channel"

    fun showAppNotification(
        context: Context,
        appName: String,
        appIntent: Intent
    ) {
        val manager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "JARVIS App Launcher",
                NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(channel)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            appName.hashCode(),
            appIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.app.Notification.Builder(context, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            android.app.Notification.Builder(context)
        }

        val notification = builder
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("MAXIMUM JARVIS")
            .setContentText("$appName ଖୋଲିବାକୁ tap କରନ୍ତୁ")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(appName.hashCode(), notification)
    }
}
