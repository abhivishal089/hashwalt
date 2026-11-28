package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorAlphaOutline = MetallicBorder.copy(alpha = 0.55f)

private val HashVaultDarkColorScheme = darkColorScheme(
    primary = MoltenGold,
    onPrimary = ObsidianVoid,
    primaryContainer = DeepBronze,
    onPrimaryContainer = SunburstGold,
    secondary = NeonAmber,
    onSecondary = ObsidianVoid,
    secondaryContainer = ForgeAmberContainer,
    onSecondaryContainer = SunburstGold,
    tertiary = EmeraldLive,
    onTertiary = ObsidianVoid,
    tertiaryContainer = EmeraldSurface,
    onTertiaryContainer = EmeraldLive,
    background = ObsidianVoid,
    onBackground = AlabasterText,
    surface = CarbonSlate,
    onSurface = AlabasterText,
    surfaceVariant = TitaniumCard,
    onSurfaceVariant = CoolSteelText,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = CarbonSlate,
    surfaceContainer = TitaniumCard,
    surfaceContainerHigh = ElevatedSlate,
    outline = MetallicBorder,
    outlineVariant = ColorAlphaOutline,
    error = CrimsonAlert,
    onError = ObsidianVoid,
    errorContainer = CrimsonSurface,
    onErrorContainer = CrimsonAlert
)

val HashVaultShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HashVaultTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = HashVaultDarkColorScheme,
        typography = AppTypography,
        shapes = HashVaultShapes,
        content = content
    )
}
