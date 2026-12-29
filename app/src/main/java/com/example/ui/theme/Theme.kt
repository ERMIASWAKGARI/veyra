package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemePreference {
    DARK, LIGHT, SYSTEM;

    companion object {
        fun fromString(value: String?): ThemePreference = when (value?.lowercase()) {
            "light" -> LIGHT
            "system" -> SYSTEM
            else -> DARK
        }
    }
}

@Immutable
data class VeyraExtendedColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceHighlight: Color,
    val border: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textInverse: Color,
    val accent: Color,
    val accentHover: Color,
    val accentLight: Color,
    val accentSubtle: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val errorSubtle: Color,
    val nowPlayingGlow: Color,
    val cardOverlay: Color,
    val playerBackground: Color,
    val isDark: Boolean
)

val DarkVeyraColors = VeyraExtendedColors(
    background = DarkBackground,
    surface = DarkSurface,
    surfaceElevated = DarkSurfaceElevated,
    surfaceHighlight = DarkSurfaceHighlight,
    border = DarkBorder,
    borderSubtle = DarkBorderSubtle,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    textMuted = DarkTextMuted,
    textInverse = DarkTextInverse,
    accent = AccentIndigo,
    accentHover = AccentIndigoHover,
    accentLight = AccentIndigoLight,
    accentSubtle = AccentSubtleDark,
    success = SuccessDark,
    warning = WarningDark,
    error = ErrorDark,
    errorSubtle = ErrorSubtleDark,
    nowPlayingGlow = NowPlayingGlowDark,
    cardOverlay = CardOverlayDark,
    playerBackground = DarkPlayerBackground,
    isDark = true
)

val LightVeyraColors = VeyraExtendedColors(
    background = LightBackground,
    surface = LightSurface,
    surfaceElevated = LightSurfaceElevated,
    surfaceHighlight = LightSurfaceHighlight,
    border = LightBorder,
    borderSubtle = LightBorderSubtle,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textMuted = LightTextMuted,
    textInverse = LightTextInverse,
    accent = AccentIndigo,
    accentHover = AccentIndigoHover,
    accentLight = AccentIndigoLight,
    accentSubtle = AccentSubtleLight,
    success = SuccessLight,
    warning = WarningLight,
    error = ErrorLight,
    errorSubtle = ErrorSubtleLight,
    nowPlayingGlow = NowPlayingGlowLight,
    cardOverlay = CardOverlayDark,
    playerBackground = LightPlayerBackground,
    isDark = false
)

val LocalVeyraColors = staticCompositionLocalOf { DarkVeyraColors }
val LocalHasCustomBackground = staticCompositionLocalOf { false }

private val DarkMaterialColorScheme = darkColorScheme(
    primary = AccentIndigo,
    onPrimary = Color.White,
    primaryContainer = AccentSubtleDark,
    onPrimaryContainer = AccentIndigoLight,
    secondary = AccentIndigoLight,
    onSecondary = Color.White,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    outlineVariant = DarkBorderSubtle,
    error = ErrorDark,
    onError = Color.White
)

private val LightMaterialColorScheme = lightColorScheme(
    primary = AccentIndigo,
    onPrimary = Color.White,
    primaryContainer = AccentSubtleLight,
    onPrimaryContainer = AccentIndigoHover,
    secondary = AccentIndigoLight,
    onSecondary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    outlineVariant = LightBorderSubtle,
    error = ErrorLight,
    onError = Color.White
)

val VeyraShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun VeyraTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    fontPreference: AppFontPreference = AppFontPreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val extendedColors = if (isDark) DarkVeyraColors else LightVeyraColors
    val colorScheme = if (isDark) DarkMaterialColorScheme else LightMaterialColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalVeyraColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildVeyraTypography(fontPreference.fontFamily),
            shapes = VeyraShapes,
            content = content
        )
    }
}

object VeyraTheme {
    val colors: VeyraExtendedColors
        @Composable get() = LocalVeyraColors.current
}
