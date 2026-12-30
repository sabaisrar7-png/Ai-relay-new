package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorTokenHighest = androidx.compose.ui.graphics.Color(0xFF2B2B36)

private val RelayDarkColorScheme = darkColorScheme(
    primary = CobaltPrimary,
    onPrimary = ZincWhite,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = OnCobaltContainer,
    secondary = CobaltBright,
    onSecondary = ObsidianBg,
    secondaryContainer = SurfaceElevated,
    onSecondaryContainer = ZincWhite,
    tertiary = EmeraldFree,
    onTertiary = ObsidianBg,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldFree,
    background = ObsidianBg,
    onBackground = ZincWhite,
    surface = CharcoalSurface,
    onSurface = ZincWhite,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = ColorTokenHighest,
    outline = HairlineOutline,
    outlineVariant = HairlineSubtle,
    error = RoseError,
    onError = ZincWhite,
    errorContainer = RoseContainer,
    onErrorContainer = RoseError
)

val RelayShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun AiRelayTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RelayDarkColorScheme,
        typography = AppTypography,
        shapes = RelayShapes,
        content = content
    )
}
