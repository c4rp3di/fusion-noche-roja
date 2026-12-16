package com.nocheroja.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Mismo tema rojo nocturno que Day0. */
private val RedNight = darkColorScheme(
    primary = Color(0xFFFF5252), onPrimary = Color(0xFF1A0000),
    secondary = Color(0xFFD84343), onSecondary = Color(0xFF1A0000),
    tertiary = Color(0xFFFF8A80),
    background = Color(0xFF0D0303), onBackground = Color(0xFFFFB3B3),
    surface = Color(0xFF1A0707), onSurface = Color(0xFFFFB3B3),
    surfaceVariant = Color(0xFF270B0B), onSurfaceVariant = Color(0xFFE08A8A),
    error = Color(0xFFFF8A80), onError = Color(0xFF1A0000),
    outline = Color(0xFF5A2020)
)

@Composable
fun NocheTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = RedNight) {
        Surface(color = RedNight.background, contentColor = RedNight.onBackground, content = content)
    }
}
