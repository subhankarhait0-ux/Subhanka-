package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ThetaDeskColorScheme = darkColorScheme(
    primary = BrandGold,
    onPrimary = OnBrandGold,
    primaryContainer = BrandGoldContainer,
    onPrimaryContainer = BrandGold,
    secondary = SignalMint,
    onSecondary = ObsidianBg,
    secondaryContainer = SignalMintContainer,
    onSecondaryContainer = SignalMint,
    tertiary = EthCobalt,
    onTertiary = ObsidianBg,
    tertiaryContainer = EthCobaltContainer,
    onTertiaryContainer = EthCobalt,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurfaceInset,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceElevated,
    surfaceContainerHighest = ObsidianBorder,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderStrong,
    error = SignalCoral,
    onError = TextPrimary,
    errorContainer = SignalCoralContainer,
    onErrorContainer = SignalCoral
)

val ThetaDeskShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ThetaDeskTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ThetaDeskColorScheme,
        typography = AppTypography,
        shapes = ThetaDeskShapes,
        content = content
    )
}
