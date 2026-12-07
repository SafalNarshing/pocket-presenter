package com.presenterremote.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/**
 * Exists only to keep the app at foreground-service importance.
 *
 * Android's HID device service unregisters any HID app whose process drops below
 * that importance: a dialog on top (like the pairing prompt), switching apps, or
 * locking the screen would otherwise cut the remote off mid-presentation.
 */
class RemoteService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Remote active", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_fg)
            .setContentTitle("Pocket Presenter is active")
            .setContentText("Your phone is acting as a Bluetooth remote")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(ID, notification)
        }
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL = "remote"
        private const val ID = 1

        fun start(ctx: Context) = ctx.startForegroundService(Intent(ctx, RemoteService::class.java))
        fun stop(ctx: Context) = ctx.stopService(Intent(ctx, RemoteService::class.java))
    }
}
