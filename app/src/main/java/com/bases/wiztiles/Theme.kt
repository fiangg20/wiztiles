package com.bases.wiztiles

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Warm gold on soft graphite / cream. No red anywhere, one font family (the system default).
private val LightColors = lightColorScheme(
    primary = Color(0xFF6B5300),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE08A),
    onPrimaryContainer = Color(0xFF221B00),
    secondary = Color(0xFF665E40),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEEE2BC),
    onSecondaryContainer = Color(0xFF211B04),
    background = Color(0xFFFFF8EF),
    onBackground = Color(0xFF1E1B13),
    surface = Color(0xFFFFF8EF),
    onSurface = Color(0xFF1E1B13),
    surfaceVariant = Color(0xFFEBE2CF),
    onSurfaceVariant = Color(0xFF4B4739),
    outline = Color(0xFF7D7767),
    outlineVariant = Color(0xFFCEC6B4),
    surfaceContainerLow = Color(0xFFF9F2E5),
    surfaceContainer = Color(0xFFF3ECDF),
    surfaceContainerHigh = Color(0xFFEDE6D9),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE9C349),
    onPrimary = Color(0xFF3B2F00),
    primaryContainer = Color(0xFF554500),
    onPrimaryContainer = Color(0xFFFFE08A),
    secondary = Color(0xFFD1C6A1),
    onSecondary = Color(0xFF363016),
    secondaryContainer = Color(0xFF4D472A),
    onSecondaryContainer = Color(0xFFEEE2BC),
    background = Color(0xFF15130B),
    onBackground = Color(0xFFE8E2D4),
    surface = Color(0xFF15130B),
    onSurface = Color(0xFFE8E2D4),
    surfaceVariant = Color(0xFF4A4739),
    onSurfaceVariant = Color(0xFFCDC6B4),
    outline = Color(0xFF969080),
    outlineVariant = Color(0xFF4A4739),
    surfaceContainerLow = Color(0xFF1E1B13),
    surfaceContainer = Color(0xFF222017),
    surfaceContainerHigh = Color(0xFF2D2A21),
)

private val WizShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun WizTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        shapes = WizShapes,
        content = content,
    )
}
