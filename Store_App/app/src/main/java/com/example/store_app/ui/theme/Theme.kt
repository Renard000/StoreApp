package com.example.store_app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
private val LightColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3EAFF),
    onPrimaryContainer = Color(0xFF00174D),
    secondary = BrandSky,
    tertiary = BrandViolet,
    background = Paper,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEFF2F9),
    onSurfaceVariant = InkMuted,
    outline = Line,
    error = Danger,
    errorContainer = Color(0xFFFDECEC),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AA8FF),
    onPrimary = Color(0xFF001A55),
    primaryContainer = Color(0xFF1E2A55),
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = BrandSky,
    tertiary = Color(0xFFA894FF),
    background = NightBg,
    onBackground = Color(0xFFE7EAF2),
    surface = NightSurface,
    onSurface = Color(0xFFE7EAF2),
    surfaceVariant = Color(0xFF1E2331),
    onSurfaceVariant = Color(0xFF9AA3B5),
    outline = NightLine,
    error = Color(0xFFFF7A7E),
    errorContainer = Color(0xFF3A1A1C),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)
@Composable
fun Store_AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}