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
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.service.quicksettings.TileService
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Dibuja una capa roja sobre toda la pantalla (no recibe toques) para conservar la visión nocturna.
 * Es un servicio en primer plano para que el sistema no lo mate mientras el filtro está activo.
 */
class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private var overlay: View? = null

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == Prefs.K_INTENSITY || key == Prefs.K_BRIGHTNESS) applyLook()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(listener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        startInForeground()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        showOverlay()
        Prefs.setOn(this, true)
        refreshTile(this)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(listener)
        removeOverlay()
        Prefs.setOn(this, false)
        refreshTile(this)
        super.onDestroy()
    }

    // ---------- capa ----------

    private fun showOverlay() {
        if (overlay != null) { applyLook(); return }
        val v = View(this)
        try {
            wm.addView(v, layoutParams())
            overlay = v
            applyLook()
        } catch (e: Exception) {
            // Sin permiso o el sistema la rechaza: apagar limpio
            stopSelf()
        }
    }

    private fun removeOverlay() {
        overlay?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        overlay = null
    }

    private fun applyLook() {
        val v = overlay ?: return
        val red = (255 * Prefs.brightness(this)).toInt().coerceIn(0, 255)
        v.setBackgroundColor(Color.rgb(red, 0, 0))
        val lp = v.layoutParams as? WindowManager.LayoutParams ?: return
        lp.alpha = Prefs.intensity(this)
        try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
    }

    /** Cuadrado más grande que la pantalla: cubre barras, muesca y ambas orientaciones sin tener que reaccionar al giro. */
    private fun layoutParams(): WindowManager.LayoutParams {
        val side = maxScreenSide() + 600
        val lp = WindowManager.LayoutParams(
            side, side,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = -300
        lp.y = -300
        lp.alpha = Prefs.intensity(this)
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        return lp
    }

    @Suppress("DEPRECATION")
    private fun maxScreenSide(): Int {
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.maximumWindowMetrics.bounds
            maxOf(b.width(), b.height())
        } else {
            val dm = DisplayMetrics()
            wm.defaultDisplay.getRealMetrics(dm)
            maxOf(dm.widthPixels, dm.heightPixels)
        }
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

        fun stop(c: Context) {
            c.stopService(Intent(c, OverlayService::class.java))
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
