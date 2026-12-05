package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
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

private val PosShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun KasirSembakoTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LightPosColorScheme,
        typography = AppTypography,
        shapes = PosShapes,
        content = content
    )
}
