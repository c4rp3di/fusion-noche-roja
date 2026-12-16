package com.nocheroja.app

import android.content.Context
import android.provider.Settings

/** Decide qué capa usar: la de accesibilidad (cubre barras) si está activa y elegida, o la superposición normal. */
object Engine {

    fun fullAvailable() = NightAccessibilityService.instance != null

    fun useFull(c: Context) = Prefs.full(c) && fullAvailable()

    fun canRun(c: Context) = fullAvailable() || Settings.canDrawOverlays(c)

    /** Estado real (el valor guardado puede quedar viejo tras un reinicio). */
    fun isRunning(@Suppress("UNUSED_PARAMETER") c: Context) =
        NightAccessibilityService.instance?.isShown == true || OverlayService.running

    fun start(c: Context): Boolean {
        return try {
            if (useFull(c)) {
                val ok = NightAccessibilityService.instance?.show() == true
                if (ok) { Prefs.setOn(c, true); OverlayService.refreshTile(c) }
                ok
            } else if (Settings.canDrawOverlays(c)) {
                OverlayService.start(c)
                true
            } else false
        } catch (e: Exception) {
            false
        }
    }

    fun stop(c: Context) {
        NightAccessibilityService.instance?.hide()
        OverlayService.stop(c)
    }
}
