package com.example.ircstemci

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder

class BaglantiServisi : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val kanalId = "baglanti"
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(kanalId, "Bağlantı", NotificationManager.IMPORTANCE_LOW))
        }
        val bildirim: Notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, kanalId)
                .setContentTitle("DostyeriRC bağlı")
                .setContentText("Sohbet arka planda açık")
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("DostyeriRC bağlı")
                .setContentText("Sohbet arka planda açık")
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .build()
        }
        startForeground(1, bildirim)
        return START_STICKY
    }
}
