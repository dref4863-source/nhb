package com.dref.nhb

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder

/**
 * Mantiene vivo el lector de logcat (mecanismo tipo Button Mapper).
 * Es un servicio en primer plano para que el sistema no lo mate.
 */
class LogcatService : Service() {

    override fun onCreate() {
        super.onCreate()
        val chId = "nhb"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(chId, "NHB", NotificationManager.IMPORTANCE_MIN)
            ch.description = "Escucha de botones"
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(ch)
        }
        val notif: Notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, chId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
            .setContentTitle("NHB activo")
            .setContentText("Escuchando los botones")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setOngoing(true)
            .build()
        startForeground(1, notif)
        KeyLogReader.iniciar(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        KeyLogReader.detener()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}