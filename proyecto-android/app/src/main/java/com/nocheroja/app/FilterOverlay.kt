package com.nocheroja.app

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Capa de color a pantalla completa que no recibe toques. Se usa con dos tipos de ventana:
 * TYPE_APPLICATION_OVERLAY (queda bajo las barras del sistema) y TYPE_ACCESSIBILITY_OVERLAY (las cubre).
 */
class FilterOverlay(private val ctx: Context, private val type: Int, private val alphaCap: Float) {

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: View? = null

    val isShown: Boolean get() = view != null

    fun show(): Boolean {
        if (view != null) { apply(); return true }
        val v = View(ctx)
        return try {
            wm.addView(v, params())
            view = v
            apply()
            true
        } catch (e: Exception) {
            false
        }
    }

    fun hide() {
        view?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        view = null
    }

    fun apply() {
        val v = view ?: return
        val prof = Prefs.activeProfile(ctx)
        v.setBackgroundColor(prof.overlayColor())
        val lp = v.layoutParams as? WindowManager.LayoutParams ?: return
        lp.alpha = minOf(prof.intensity, alphaCap)
        try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
    }

    /** Cuadrado más grande que la pantalla: cubre barras, muesca y ambas orientaciones sin reaccionar al giro. */
    private fun params(): WindowManager.LayoutParams {
        val side = maxScreenSide() + 600
        val lp = WindowManager.LayoutParams(
            side, side, type,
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
        lp.alpha = minOf(Prefs.activeProfile(ctx).intensity, alphaCap)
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
}
