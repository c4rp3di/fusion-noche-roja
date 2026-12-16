package com.nocheroja.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.service.quicksettings.TileService
import android.view.WindowManager

/**
 * Dibuja una capa roja sobre toda la pantalla (no recibe toques) para conservar la visión nocturna.
 * Es un servicio en primer plano para que el sistema no lo mate mientras el filtro está activo.
 */
class OverlayService : Service() {

    private var overlay: FilterOverlay? = null

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != Prefs.K_ON) overlay?.apply()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        overlay = FilterOverlay(this, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, Prefs.MAX_INTENSITY_STD)
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(listener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Prefs.setWant(this, false)
            fadeOutAndStop()
            return START_NOT_STICKY
        }
        startInForeground()
        if (!Settings.canDrawOverlays(this) || overlay?.show() != true) {
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        Prefs.setOn(this, true)
        refreshTile(this)
        return START_NOT_STICKY
    }

    /** Fundido de salida y después se cierra el servicio. */
    fun fadeOutAndStop() {
        running = false
        val o = overlay
        if (o == null) stopSelf() else o.hide(animated = true) { stopSelf() }
        Prefs.setOn(this, false)
        refreshTile(this)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(listener)
        overlay?.hide()
        overlay = null
        running = false
        Prefs.setOn(this, false)
        refreshTile(this)
        super.onDestroy()
    }

    // ---------- notificación en primer plano ----------

    private fun startInForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Filtro rojo", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n: Notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Noche roja activa")
            .setContentText("Toca para ajustar. El tile de ajustes rápidos también lo apaga.")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_stat), "Apagar", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    companion object {
        const val ACTION_STOP = "com.nocheroja.app.STOP"
        private const val CHANNEL = "filtro_rojo"
        private const val NOTIF_ID = 7

        fun start(c: Context) {
            c.startForegroundService(Intent(c, OverlayService::class.java))
        }

        @Volatile var running = false
        @Volatile private var instance: OverlayService? = null

        fun stop(c: Context) {
            running = false
            val inst = instance
            if (inst != null) inst.fadeOutAndStop() else c.stopService(Intent(c, OverlayService::class.java))
            Prefs.setOn(c, false)
            refreshTile(c)
        }

        fun refreshTile(c: Context) {
            try {
                TileService.requestListeningState(c, ComponentName(c, NightTileService::class.java))
            } catch (_: Exception) {}
        }
    }
}
