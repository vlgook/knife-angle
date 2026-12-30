package io.github.vlgook.knifeangle

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Запасна палітра для Android 8–11: сталевий синій від кольору іконки
private val Light = lightColorScheme(
    primary = Color(0xFF2B638B), onPrimary = Color.White,
    primaryContainer = Color(0xFFCCE5FF), onPrimaryContainer = Color(0xFF001E31),
    secondaryContainer = Color(0xFFD5E4F7), onSecondaryContainer = Color(0xFF0E1D2A),
    background = Color(0xFFF7F9FF), surface = Color(0xFFF7F9FF),
    surfaceContainer = Color(0xFFEBEEF3), surfaceContainerHigh = Color(0xFFE5E8ED),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF98CCF9), onPrimary = Color(0xFF003350),
    primaryContainer = Color(0xFF064B72), onPrimaryContainer = Color(0xFFCCE5FF),
    secondaryContainer = Color(0xFF3A4857), onSecondaryContainer = Color(0xFFD5E4F7),
    background = Color(0xFF101418), surface = Color(0xFF101418),
    surfaceContainer = Color(0xFF1C2024), surfaceContainerHigh = Color(0xFF272A2F),
)

/** Material You: на Android 12+ кольори зі шпалер. */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val c = LocalContext.current
        if (dark) dynamicDarkColorScheme(c) else dynamicLightColorScheme(c)
    } else if (dark) Dark else Light
    MaterialTheme(colorScheme = scheme, content = content)
}
