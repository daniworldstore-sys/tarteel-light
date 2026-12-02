package com.tarteel.light.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F6B4F),
    onPrimary = Color.White,
    secondary = Color(0xFFB98A1D),
    background = Color(0xFFFAF7EF),
    surface = Color.White,
    error = Color(0xFFB3261E)
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF7BC8A9),
    onPrimary = Color(0xFF003825),
    secondary = Color(0xFFD9B45B),
    background = Color(0xFF12140F),
    surface = Color(0xFF1E211A),
    error = Color(0xFFFFB4AB)
)

/** darkMode: 0 = system, 1 = light, 2 = dark. */
@Composable
fun TarteelTheme(darkMode: Int = 0, content: @Composable () -> Unit) {
    val dark = when (darkMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content
    )
}
