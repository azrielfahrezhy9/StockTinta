package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = OrangePrimary,
    onPrimary = Color.White,
    primaryContainer = OrangeContainer,
    onPrimaryContainer = OrangeOnContainer,
    secondary = OrangeBright,
    onSecondary = Color.White,
    secondaryContainer = StudioSurfaceVariant,
    onSecondaryContainer = OrangeDeep,
    tertiary = YellowAccent,
    onTertiary = Color(0xFF2E1A00),
    tertiaryContainer = YellowContainer,
    onTertiaryContainer = YellowOnContainer,
    background = PaperBackground,
    onBackground = InkCharcoal,
    surface = StudioSurface,
    onSurface = InkCharcoal,
    surfaceVariant = StudioSurfaceVariant,
    onSurfaceVariant = InkSlate,
    outline = StudioBorder,
    error = StatusEmpty,
    onError = Color.White,
    errorContainer = StatusEmptyBg,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = OrangeDarkPrimary,
    onPrimary = Color(0xFF431407),
    primaryContainer = OrangeDarkContainer,
    onPrimaryContainer = Color(0xFFFFEDD5),
    secondary = OrangeBright,
    onSecondary = Color(0xFF431407),
    secondaryContainer = Color(0xFF5B220E),
    onSecondaryContainer = Color(0xFFFFEDD5),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF2E1A00),
    tertiaryContainer = Color(0xFF713F12),
    onTertiaryContainer = Color(0xFFFEF08A),
    background = DarkBackground,
    onBackground = DarkInkText,
    surface = DarkSurface,
    onSurface = DarkInkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    outline = DarkOutline,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

val TintaStokShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TintaStokTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TintaStokTypography,
        shapes = TintaStokShapes,
        content = content
    )
}
