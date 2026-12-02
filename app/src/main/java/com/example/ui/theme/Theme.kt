package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class ExnessExtendedColors(
    val voidBackground: Color = ObsidianVoid,
    val glassSurface: Color = ObsidianGlass,
    val goldBright: Color = BullionGoldBright,
    val goldHairline: Color = GoldHairline,
    val goldAmbientGlow: Color = GoldAmbientGlow,
    val liveGreen: Color = EmeraldLive,
    val liveGreenContainer: Color = EmeraldLiveContainer,
    val warningAmber: Color = AmberWarning,
    val warningAmberContainer: Color = AmberWarningContainer,
)

val LocalExnessColors = staticCompositionLocalOf { ExnessExtendedColors() }

private val ExnessDarkColorScheme = darkColorScheme(
    primary = BullionGold,
    onPrimary = ObsidianVoid,
    primaryContainer = BullionBronzeContainer,
    onPrimaryContainer = BullionGoldBright,
    secondary = BullionGoldDeep,
    onSecondary = ObsidianVoid,
    secondaryContainer = ObsidianSurfaceVariant,
    onSecondaryContainer = PlatinumWhite,
    tertiary = EmeraldLive,
    onTertiary = ObsidianVoid,
    background = ObsidianBackground,
    onBackground = PlatinumWhite,
    surface = ObsidianSurface,
    onSurface = PlatinumWhite,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceVariant,
    outline = SubtleOutline,
    outlineVariant = GoldHairline,
    error = CoralError,
    onError = ObsidianVoid,
    errorContainer = CoralErrorContainer,
    onErrorContainer = CoralError,
)

private val ExnessShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun ExnessTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalExnessColors provides ExnessExtendedColors(),
    ) {
        MaterialTheme(
            colorScheme = ExnessDarkColorScheme,
            typography = ExnessTypography,
            shapes = ExnessShapes,
            content = content,
        )
    }
}
