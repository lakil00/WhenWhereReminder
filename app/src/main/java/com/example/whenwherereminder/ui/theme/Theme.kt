package com.example.whenwherereminder.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = LightAccent,
    onPrimary = Color.White,
    primaryContainer = LightAccentContainer,
    onPrimaryContainer = Color(0xFF00201C),
    background = Color(0xFFF5F8F7),
    surface = Color(0xFFF9FCFB),
    onBackground = Color(0xFF162322),
    onSurface = Color(0xFF162322),
    surfaceVariant = Color(0xFFDCE8E5),
    onSurfaceVariant = Color(0xFF425452),
    outline = Color(0xFF718581),
    outlineVariant = Color(0xFFCAD8D4),
)

private val DarkColors = darkColorScheme(
    primary = DarkAccent,
    onPrimary = Color(0xFF003730),
    primaryContainer = DarkAccentContainer,
    onPrimaryContainer = Color(0xFFA1F4E3),
    background = Color(0xFF101A1A),
    surface = Color(0xFF152020),
    onBackground = Color(0xFFDEEAE7),
    onSurface = Color(0xFFDEEAE7),
    surfaceVariant = Color(0xFF283B39),
    onSurfaceVariant = Color(0xFFB9CDC8),
    outline = Color(0xFF849C97),
    outlineVariant = Color(0xFF354A47),
)

@Composable
fun WhenWhereReminderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
