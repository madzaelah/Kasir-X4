package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightPosColorScheme = lightColorScheme(
    primary = SkyBluePrimary,
    onPrimary = Color.White,
    primaryContainer = SkyBlueContainer,
    onPrimaryContainer = SkyBlueOnContainer,
    secondary = AzureSecondary,
    onSecondary = Color.White,
    secondaryContainer = AzureContainer,
    onSecondaryContainer = AzureOnContainer,
    tertiary = EmeraldProfit,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldProfitBg,
    onTertiaryContainer = Color(0xFF064E3B),
    background = CrispBackground,
    onBackground = InkDark,
    surface = PureWhiteSurface,
    onSurface = InkDark,
    surfaceVariant = SoftSlateSurface,
    onSurfaceVariant = InkMuted,
    outline = BorderSlate,
    error = RoseDanger,
    onError = Color.White,
    errorContainer = RoseDangerBg,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkPosColorScheme = darkColorScheme(
    primary = Color(0xFF7DD3FC), onPrimary = Color(0xFF082F49),
    primaryContainer = Color(0xFF0C4A6E), onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF93C5FD), onSecondary = Color(0xFF1E3A8A),
    secondaryContainer = Color(0xFF1E40AF), onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = Color(0xFF6EE7B7), onTertiary = Color(0xFF064E3B),
    tertiaryContainer = Color(0xFF065F46), onTertiaryContainer = Color(0xFFD1FAE5),
    background = Color(0xFF0F172A), onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF1E293B), onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF334155), onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF475569), error = Color(0xFFFCA5A5), onError = Color(0xFF7F1D1D),
    errorContainer = Color(0xFF7F1D1D), onErrorContainer = Color(0xFFFEE2E2)
)

private val PosShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun KasirSembakoTheme(
    themeMode: String = "SISTEM",
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        "GELAP" -> true
        "TERANG" -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkPosColorScheme else LightPosColorScheme,
        typography = AppTypography,
        shapes = PosShapes,
        content = content
    )
}
