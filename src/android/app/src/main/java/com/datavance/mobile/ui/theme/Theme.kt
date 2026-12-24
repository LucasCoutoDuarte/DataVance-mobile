package com.datavance.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** DataVance identity: navy of the α logo, with the Fluent blue of the desktop app as accent. */
val Navy = Color(0xFF1F3864)
val Accent = Color(0xFF0078D4)

private val Light = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E2F5),
    onPrimaryContainer = Color(0xFF0E1F3F),
    secondary = Accent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E6FA),
    onSecondaryContainer = Color(0xFF00284A),
    background = Color(0xFFF7F8FA),
    surface = Color.White,
    surfaceVariant = Color(0xFFEEF1F5),
    onSurfaceVariant = Color(0xFF44474E),
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEEF1F5),
    surfaceContainerHigh = Color(0xFFF7F8FA),
    surfaceContainerHighest = Color(0xFFE6E9EE),
    outline = Color(0xFFC4C7CE),
    error = Color(0xFFC42B1C),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFAFC6F5),
    onPrimary = Color(0xFF0E1F3F),
    primaryContainer = Color(0xFF2B4677),
    onPrimaryContainer = Color(0xFFD9E2F5),
    secondary = Color(0xFF8CC4F5),
    onSecondary = Color(0xFF00284A),
    secondaryContainer = Color(0xFF0C4A7C),
    onSecondaryContainer = Color(0xFFD3E6FA),
    background = Color(0xFF141518),
    surface = Color(0xFF1C1D21),
    surfaceVariant = Color(0xFF2A2C31),
    onSurfaceVariant = Color(0xFFC4C7CE),
    surfaceContainerLow = Color(0xFF1C1D21),
    surfaceContainer = Color(0xFF212328),
    surfaceContainerHigh = Color(0xFF26282D),
    surfaceContainerHighest = Color(0xFF2F3137),
    outline = Color(0xFF4A4D54),
    error = Color(0xFFFF99A4),
)

@Composable
fun DataVanceTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = Typography(),
        content = content,
    )
}
