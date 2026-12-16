package com.nocheroja.app

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color

/** Un perfil = una personalización completa de pantalla que el tile aplica con un toque. */
data class Profile(
    val name: String,
    val hue: Float,        // 0..360
    val sat: Float,        // 0..1 (1 = color puro, menos = más claro)
    val intensity: Float,  // opacidad de la capa (Prefs.MIN_INTENSITY..MAX_INTENSITY_FULL)
    val brightness: Float  // 0..1, oscurece el color del filtro
) {
    /** Color opaco del filtro (la opacidad se aplica a la ventana, no al color). */
    fun overlayColor(): Int {
        val base = Color.HSVToColor(floatArrayOf(hue, sat, brightness.coerceIn(0f, 1f)))
        return base
    }
}

/** Ajustes compartidos entre la app, el servicio del filtro y el tile. */
object Prefs {
    private const val FILE = "noche_roja"
    const val K_ON = "on"
    const val K_ACTIVE = "active"
    const val K_FULL = "full"
    const val COUNT = 4

    /** Superposición normal: Android 12+ bloquea los toques hacia otras apps por encima de 0,8 de opacidad. */
    const val MAX_INTENSITY_STD = 0.8f
    /** Capa de accesibilidad: es de confianza, no tiene ese límite. */
    const val MAX_INTENSITY_FULL = 0.95f
    const val MIN_INTENSITY = 0.2f
    const val MIN_BRIGHTNESS = 0.15f

    val DEFAULTS = listOf(
        Profile("Noche roja", 0f, 1f, 0.75f, 0.8f),
        Profile("Ámbar", 35f, 1f, 0.6f, 0.8f),
        Profile("Lectura cálida", 40f, 0.7f, 0.35f, 1f),
        Profile("Dormir", 0f, 1f, 0.8f, 0.3f)
    )

    fun sp(c: Context): SharedPreferences = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun isOn(c: Context) = sp(c).getBoolean(K_ON, false)
    fun setOn(c: Context, v: Boolean) = sp(c).edit().putBoolean(K_ON, v).apply()

    /** Preferencia de cubrir también barras (requiere el servicio de accesibilidad; si no está, se usa el modo normal). */
    fun full(c: Context) = sp(c).getBoolean(K_FULL, true)
    fun setFull(c: Context, v: Boolean) = sp(c).edit().putBoolean(K_FULL, v).apply()

    fun active(c: Context) = sp(c).getInt(K_ACTIVE, 0).coerceIn(0, COUNT - 1)
    fun setActive(c: Context, i: Int) = sp(c).edit().putInt(K_ACTIVE, i.coerceIn(0, COUNT - 1)).apply()

    fun profile(c: Context, i: Int): Profile {
        val d = DEFAULTS[i]
        val s = sp(c)
        return Profile(
            name = s.getString("p${i}_name", d.name) ?: d.name,
            hue = s.getFloat("p${i}_hue", d.hue).coerceIn(0f, 360f),
            sat = s.getFloat("p${i}_sat", d.sat).coerceIn(0f, 1f),
            intensity = s.getFloat("p${i}_int", d.intensity).coerceIn(MIN_INTENSITY, MAX_INTENSITY_FULL),
            brightness = s.getFloat("p${i}_bri", d.brightness).coerceIn(MIN_BRIGHTNESS, 1f)
        )
    }

    fun saveProfile(c: Context, i: Int, p: Profile) {
        sp(c).edit()
            .putString("p${i}_name", p.name)
            .putFloat("p${i}_hue", p.hue)
            .putFloat("p${i}_sat", p.sat)
            .putFloat("p${i}_int", p.intensity)
            .putFloat("p${i}_bri", p.brightness)
            .apply()
    }

    fun resetProfile(c: Context, i: Int) = saveProfile(c, i, DEFAULTS[i])

    fun activeProfile(c: Context) = profile(c, active(c))
}
