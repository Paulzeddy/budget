package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ForestEmerald,
    onPrimary = Color.White,
    primaryContainer = SoftMintContainer,
    onPrimaryContainer = DeepPine,
    secondary = WarmGold,
    onSecondary = Color.White,
    secondaryContainer = SoftAmberContainer,
    onSecondaryContainer = InkCharcoal,
    tertiary = MintAccent,
    onTertiary = Color.White,
    background = IvoryBackground,
    onBackground = InkCharcoal,
    surface = WarmWhiteSurface,
    onSurface = InkCharcoal,
    surfaceVariant = SoftSandContainer,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLow = WarmWhiteSurface,
    surfaceContainer = SoftSandContainer,
    surfaceContainerHigh = SubtleSandVariant,
    outline = HairlineOutline,
    outlineVariant = SubtleSandVariant,
    error = TerracottaAlert,
    onError = Color.White,
    errorContainer = SoftCoralContainer,
    onErrorContainer = TerracottaAlert
)

private val DarkColorScheme = darkColorScheme(
    primary = LuminousMint,
    onPrimary = DeepPine,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = SoftMintContainer,
    secondary = SoftGoldDark,
    onSecondary = InkCharcoal,
    secondaryContainer = Color(0xFF3E2D0F),
    onSecondaryContainer = SoftAmberContainer,
    tertiary = LuminousMint,
    onTertiary = DeepPine,
    background = ObsidianBackground,
    onBackground = CrispOffWhite,
    surface = PineSurface,
    onSurface = CrispOffWhite,
    surfaceVariant = MutedJadeContainer,
    onSurfaceVariant = CoolSageMuted,
    surfaceContainerLow = PineSurface,
    surfaceContainer = MutedJadeContainer,
    surfaceContainerHigh = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkSurfaceVariant,
    error = SoftCoralDark,
    onError = InkCharcoal,
    errorContainer = Color(0xFF4C1D1D),
    onErrorContainer = SoftCoralContainer
)

val LedgerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LedgerWiseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LedgerTypography,
        shapes = LedgerShapes,
        content = content
    )
}
