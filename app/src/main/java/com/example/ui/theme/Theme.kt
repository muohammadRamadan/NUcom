package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val NuComDarkColorScheme = darkColorScheme(
    primary = SignalCyanLight,
    onPrimary = Color(0xFF002635),
    primaryContainer = SignalCyanContainerDark,
    onPrimaryContainer = OnSignalCyanContainerDark,
    secondary = FiberEmeraldLight,
    onSecondary = Color(0xFF00291B),
    secondaryContainer = FiberEmeraldContainerDark,
    onSecondaryContainer = OnFiberEmeraldContainerDark,
    tertiary = AmberWarnLight,
    onTertiary = Color(0xFF331F00),
    tertiaryContainer = AmberWarnContainerDark,
    onTertiaryContainer = Color(0xFFFFE0A6),
    error = RebootCoralLight,
    onError = Color(0xFF3B0902),
    errorContainer = RebootCoralContainerDark,
    onErrorContainer = OnRebootCoralContainerDark,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF213142),
    outline = DarkOutline,
    outlineVariant = DarkOutlineStrong
)

private val NuComLightColorScheme = lightColorScheme(
    primary = SignalCyan,
    onPrimary = Color.White,
    primaryContainer = SignalCyanContainerLight,
    onPrimaryContainer = OnSignalCyanContainerLight,
    secondary = FiberEmerald,
    onSecondary = Color.White,
    secondaryContainer = FiberEmeraldContainerLight,
    onSecondaryContainer = OnFiberEmeraldContainerLight,
    tertiary = AmberWarn,
    onTertiary = Color.White,
    tertiaryContainer = AmberWarnContainerLight,
    onTertiaryContainer = Color(0xFF472A00),
    error = RebootCoral,
    onError = Color.White,
    errorContainer = RebootCoralContainerLight,
    onErrorContainer = OnRebootCoralContainerLight,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurfaceElevated,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = Color(0xFFD9E4EE),
    outline = LightOutline,
    outlineVariant = LightOutlineStrong
)

val NuComShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NuComTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NuComDarkColorScheme else NuComLightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = NuComShapes,
            content = content
        )
    }
}
