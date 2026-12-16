package com.nocheroja.app

import android.content.Context
import android.content.SharedPreferences

/** Ajustes compartidos entre la app, el servicio del filtro y el tile. */
object Prefs {
    private const val FILE = "noche_roja"
    const val K_ON = "on"
    const val K_INTENSITY = "intensity"
    const val K_BRIGHTNESS = "brightness"

    /** Android 12+ deja de pasar los toques a las apps si una superposición supera 0,8 de opacidad. */
    const val MAX_INTENSITY = 0.8f
    const val MIN_INTENSITY = 0.2f
    const val MIN_BRIGHTNESS = 0.15f

    fun sp(c: Context): SharedPreferences = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun isOn(c: Context) = sp(c).getBoolean(K_ON, false)
    fun setOn(c: Context, v: Boolean) = sp(c).edit().putBoolean(K_ON, v).apply()

    fun intensity(c: Context) = sp(c).getFloat(K_INTENSITY, 0.75f).coerceIn(MIN_INTENSITY, MAX_INTENSITY)
    fun setIntensity(c: Context, v: Float) = sp(c).edit().putFloat(K_INTENSITY, v).apply()

    fun brightness(c: Context) = sp(c).getFloat(K_BRIGHTNESS, 0.8f).coerceIn(MIN_BRIGHTNESS, 1f)
    fun setBrightness(c: Context, v: Float) = sp(c).edit().putFloat(K_BRIGHTNESS, v).apply()
}
