package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ChispaDarkColorScheme = darkColorScheme(
    primary = ChispaRed,
    onPrimary = CrispWhite,
    primaryContainer = ChispaRedDark,
    onPrimaryContainer = CrispWhite,
    secondary = VipGold,
    onSecondary = ObsidianBg,
    secondaryContainer = VipGoldDark,
    onSecondaryContainer = VipGold,
    tertiary = ChispaRedBright,
    onTertiary = CrispWhite,
    background = ObsidianBg,
    onBackground = CrispWhite,
    surface = NoirSurface,
    onSurface = CrispWhite,
    surfaceVariant = NoirSurfaceElevated,
    onSurfaceVariant = SilverMuted,
    outline = NoirBorder,
    outlineVariant = SlateDim,
    error = CrimsonError,
    onError = CrispWhite
)

val ChispaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ChispaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ChispaDarkColorScheme,
        typography = ChispaTypography,
        shapes = ChispaShapes,
        content = content
    )
}
