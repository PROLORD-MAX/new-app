package com.routerguard.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.routerguard.model.ThemeMode

val StatusOnlineGreen = Color(0xFF16A34A)
val StatusBlockedRed = Color(0xFFDC2626)
val StatusOfflineGrey = Color(0xFF64748B)
val StatusWarningAmber = Color(0xFFD97706)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0D7A67),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8F3EC),
    onPrimaryContainer = Color(0xFF073B32),
    secondary = Color(0xFF334155),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8EEF0),
    onSecondaryContainer = Color(0xFF1E293B),
    background = Color(0xFFF5F7F6),
    onBackground = Color(0xFF0E171A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0E171A),
    surfaceVariant = Color(0xFFEDF2F1),
    onSurfaceVariant = Color(0xFF4C5F66),
    outline = Color(0xFFD7E0E2),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF3CD1B0),
    onPrimary = Color(0xFF032A22),
    primaryContainer = Color(0xFF12463C),
    onPrimaryContainer = Color(0xFFCFF7EC),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF1A2830),
    onSecondaryContainer = Color(0xFFE2E8F0),
    background = Color(0xFF0A1114),
    onBackground = Color(0xFFF1F5F6),
    surface = Color(0xFF121C21),
    onSurface = Color(0xFFF1F5F6),
    surfaceVariant = Color(0xFF1A2830),
    onSurfaceVariant = Color(0xFF94A8B0),
    outline = Color(0xFF263842),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF451218),
    onErrorContainer = Color(0xFFFECACA),
)

@Composable
fun RouterGuardTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (isDark) DarkColors else LightColors,
        content = content,
    )
}
