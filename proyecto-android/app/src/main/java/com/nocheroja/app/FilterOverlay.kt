package com.nocheroja.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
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
 * Además puede fijar el brillo real de la pantalla mientras está visible (screenBrightness de la ventana).
 */
class FilterOverlay(private val ctx: Context, private val type: Int, private val alphaCap: Float) {

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: View? = null
    private var anim: ValueAnimator? = null
    private var fadingOut = false

    val isShown: Boolean get() = view != null && !fadingOut

    private fun target() = minOf(Prefs.activeProfile(ctx).intensity, alphaCap)

    fun show(): Boolean {
        cancelAnim()
        fadingOut = false
        val fade = Prefs.fade(ctx)
        val existing = view
        if (existing == null) {
            val v = View(ctx)
            val lp = params()
            lp.alpha = if (fade) 0f else target()
            try {
                wm.addView(v, lp)
            } catch (e: Exception) {
                return false
            }
            view = v
            style(v)
            if (fade) animate(0f, target(), null)
            return true
        }
        style(existing)
        val cur = (existing.layoutParams as? WindowManager.LayoutParams)?.alpha ?: target()
        if (fade && cur < target()) animate(cur, target(), null) else setAlpha(existing, target())
        return true
    }

    /** Con animated = true hace un fundido de salida (si la transición suave está activada). */
    fun hide(animated: Boolean = false, onDone: (() -> Unit)? = null) {
        val v = view
        if (v == null) { onDone?.invoke(); return }
        cancelAnim()
        if (animated && Prefs.fade(ctx)) {
            fadingOut = true
            val cur = (v.layoutParams as? WindowManager.LayoutParams)?.alpha ?: 0f
            animate(cur, 0f) { removeNow(); onDone?.invoke() }
        } else {
            removeNow()
            onDone?.invoke()
        }
    }

    /** Relee el perfil activo y lo aplica en vivo. */
    fun apply() {
        val v = view ?: return
        style(v)
        if (anim == null && !fadingOut) setAlpha(v, target())
    }

    // ---------- internos ----------

    private fun style(v: View) {
        val prof = Prefs.activeProfile(ctx)
        v.setBackgroundColor(prof.overlayColor())
        val lp = v.layoutParams as? WindowManager.LayoutParams ?: return
        lp.screenBrightness =
            if (prof.dim < 0.995f) prof.dim else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
    }

    private fun setAlpha(v: View, a: Float) {
        val lp = v.layoutParams as? WindowManager.LayoutParams ?: return
        lp.alpha = a
        try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
    }

    private fun animate(from: Float, to: Float, onEnd: (() -> Unit)?) {
        val v = view ?: return
        val a = ValueAnimator.ofFloat(from, to).setDuration(FADE_MS)
        a.addUpdateListener { setAlpha(v, it.animatedValue as Float) }
        a.addListener(object : AnimatorListenerAdapter() {
            private var cancelled = false
            override fun onAnimationCancel(animation: Animator) { cancelled = true }
            override fun onAnimationEnd(animation: Animator) {
                if (anim === a) anim = null
                if (!cancelled) onEnd?.invoke()
            }
        })
        anim = a
        a.start()
    }

    private fun cancelAnim() {
        anim?.cancel()
        anim = null
    }

    private fun removeNow() {
        view?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        view = null
        fadingOut = false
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

    companion object {
        private const val FADE_MS = 1200L
    }
}
