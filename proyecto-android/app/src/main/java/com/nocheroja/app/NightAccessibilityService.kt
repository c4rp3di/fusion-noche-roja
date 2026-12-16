package com.nocheroja.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.SharedPreferences
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Aloja la capa en una ventana de accesibilidad, que queda por encima de la barra de estado y los botones del sistema.
 * No escucha eventos ni lee el contenido de la pantalla: solo dibuja el filtro.
 */
class NightAccessibilityService : AccessibilityService() {

    private var overlay: FilterOverlay? = null

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != Prefs.K_ON) overlay?.apply()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlay = FilterOverlay(this, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, Prefs.MAX_INTENSITY_FULL)
        instance = this
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(listener)
        Prefs.setOn(this, false)
        OverlayService.refreshTile(this)
        // Tras reiniciar o reconectarse: recuperar el filtro si toca, cambiando a la capa completa si hay una normal activa
        if (Prefs.full(this) && Engine.shouldBeOn(this)) {
            if (OverlayService.running) OverlayService.stop(this)
            Engine.start(this)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(listener)
        overlay?.hide(animated = false)
        overlay = null
        if (instance === this) instance = null
        Prefs.setOn(this, false)
        OverlayService.refreshTile(this)
    }

    fun show(): Boolean = overlay?.show() ?: false
    fun hide() { overlay?.hide(animated = true) }
    val isShown: Boolean get() = overlay?.isShown == true

    companion object {
        @Volatile var instance: NightAccessibilityService? = null
    }
}
