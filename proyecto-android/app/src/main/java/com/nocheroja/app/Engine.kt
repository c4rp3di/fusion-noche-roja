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
        val ok = try {
            if (useFull(c)) {
                val shown = NightAccessibilityService.instance?.show() == true
                if (shown) { Prefs.setOn(c, true); OverlayService.refreshTile(c) }
                shown
            } else if (Settings.canDrawOverlays(c)) {
                OverlayService.start(c)
                true
            } else false
        } catch (e: Exception) {
            false
        }
        if (ok) Prefs.setWant(c, true)
        return ok
    }

    fun stop(c: Context) {
        Prefs.setWant(c, false)
        NightAccessibilityService.instance?.hide()
        OverlayService.stop(c)
    }

    /** ¿Debería estar encendido ahora? Manda la programación; si no hay, la última intención si "recordar" está activo. */
    fun shouldBeOn(c: Context): Boolean =
        if (Prefs.schedOn(c)) Schedule.inWindow(c) else Prefs.restore(c) && Prefs.want(c)

    fun restoreIfNeeded(c: Context) {
        if (!isRunning(c) && shouldBeOn(c) && canRun(c)) start(c)
    }
}
