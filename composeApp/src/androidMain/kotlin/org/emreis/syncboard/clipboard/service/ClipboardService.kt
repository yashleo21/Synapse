package org.emreis.syncboard.clipboard.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import org.emreis.syncboard.R
import org.emreis.syncboard.manager.P2PManager

class ClipboardService: Service() {

    private val binder = LocalBinder()
    val p2pManager = P2PManager(port = 8088)

    inner class LocalBinder: Binder() {
        fun getService(): ClipboardService = this@ClipboardService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()
        val notification = NotificationCompat.Builder(this, "clipboard_service_channel")
            .setContentTitle("Project Fusion")
            .setContentText("Running clipboard sharing service.")
            .setSmallIcon(R.drawable.ic_launcher_foreground) // Use your app's launcher icon
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // For modern Android, specify the type
            startForeground(
                1,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            // For older versions, use the deprecated method
            @Suppress("DEPRECATION")
            startForeground(1, notification)
        }
        p2pManager.start()

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                "clipboard_service_channel",
                "Clipboard Service Channel",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }

    override fun onDestroy() {
        p2pManager.stop()
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        println("Task removed, stopping service and P2P manager.")
        p2pManager.stop()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }
}