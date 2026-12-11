package com.tejasjain.noir.core.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.tejasjain.noir.domain.model.NoirThemeMode

@Immutable
data class NoirExtendedColors(
    val borderSubtle: Color,
    val borderMedium: Color,
    val textMuted: Color,
    val cardSurface: Color,
    val cardElevated: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassRim: Color,
    val glassPill: Color,
    val glassPillActive: Color,
    val echoAccent: Color,
    val echoAccentSoft: Color,
    val echoAccentBorder: Color,
    val isDark: Boolean
)

val LocalNoirColors = staticCompositionLocalOf {
    NoirExtendedColors(
        borderSubtle = NoirPalette.DarkBorderSubtle,
        borderMedium = NoirPalette.DarkBorderMedium,
        textMuted = NoirPalette.DarkTextMuted,
        cardSurface = NoirPalette.CharcoalCard,
        cardElevated = NoirPalette.CharcoalElevated,
        glassSurface = NoirPalette.DarkGlassSurface,
        glassSurfaceStrong = NoirPalette.DarkGlassSurfaceStrong,
        glassRim = NoirPalette.DarkGlassRim,
        glassPill = NoirPalette.DarkGlassPill,
        glassPillActive = NoirPalette.DarkGlassPillActive,
        echoAccent = NoirPalette.EchoCrimsonDark,
        echoAccentSoft = NoirPalette.EchoCrimsonSoftDark,
        echoAccentBorder = NoirPalette.EchoCrimsonBorderDark,
        isDark = true
    )
}

@Composable
fun NoirTheme(
    themeMode: NoirThemeMode = NoirThemeMode.DARK,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        NoirThemeMode.DARK -> true
        NoirThemeMode.LIGHT -> false
        NoirThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    val colorScheme = if (isDark) {
        val bg = if (pureBlack) NoirPalette.PureBlack else NoirPalette.VoidBlack
        darkColorScheme(
            primary = NoirPalette.DarkTextPrimary,
            onPrimary = NoirPalette.VoidBlack,
            secondary = NoirPalette.EchoCrimsonDark,
            onSecondary = NoirPalette.DarkTextPrimary,
            background = bg,
            onBackground = NoirPalette.DarkTextPrimary,
            surface = NoirPalette.CharcoalSurface,
            onSurface = NoirPalette.DarkTextPrimary,
            surfaceVariant = NoirPalette.CharcoalCard,
            onSurfaceVariant = NoirPalette.DarkTextSecondary,
            outline = NoirPalette.DarkBorderMedium,
            outlineVariant = NoirPalette.DarkBorderSubtle,
            error = NoirPalette.DangerRed
        )
    } else {
        lightColorScheme(
            primary = NoirPalette.LightTextPrimary,
            onPrimary = NoirPalette.PaperWhite,
            secondary = NoirPalette.EchoCrimsonLight,
            onSecondary = NoirPalette.PaperWhite,
            background = NoirPalette.StudioOffWhite,
            onBackground = NoirPalette.LightTextPrimary,
            surface = NoirPalette.PaperWhite,
            onSurface = NoirPalette.LightTextPrimary,
            surfaceVariant = NoirPalette.LightSurfaceElevated,
            onSurfaceVariant = NoirPalette.LightTextSecondary,
            outline = NoirPalette.LightBorderMedium,
            outlineVariant = NoirPalette.LightBorderSubtle,
            error = NoirPalette.DangerRed
        )
    }

    val extended = if (isDark) {
        NoirExtendedColors(
            borderSubtle = NoirPalette.DarkBorderSubtle,
            borderMedium = NoirPalette.DarkBorderMedium,
            textMuted = NoirPalette.DarkTextMuted,
            cardSurface = if (pureBlack) Color(0xCC101014) else NoirPalette.CharcoalCard,
            cardElevated = NoirPalette.CharcoalElevated,
            glassSurface = if (pureBlack) Color(0xCC0D0D11) else NoirPalette.DarkGlassSurface,
            glassSurfaceStrong = if (pureBlack) Color(0xF00A0A0E) else NoirPalette.DarkGlassSurfaceStrong,
            glassRim = NoirPalette.DarkGlassRim,
            glassPill = NoirPalette.DarkGlassPill,
            glassPillActive = NoirPalette.DarkGlassPillActive,
            echoAccent = NoirPalette.EchoCrimsonDark,
            echoAccentSoft = NoirPalette.EchoCrimsonSoftDark,
            echoAccentBorder = NoirPalette.EchoCrimsonBorderDark,
            isDark = true
        )
    } else {
        NoirExtendedColors(
            borderSubtle = NoirPalette.LightBorderSubtle,
            borderMedium = NoirPalette.LightBorderMedium,
            textMuted = NoirPalette.LightTextMuted,
            cardSurface = NoirPalette.LightCard,
            cardElevated = NoirPalette.LightSurfaceElevated,
            glassSurface = NoirPalette.LightGlassSurface,
            glassSurfaceStrong = NoirPalette.LightGlassSurfaceStrong,
            glassRim = NoirPalette.LightGlassRim,
            glassPill = NoirPalette.LightGlassPill,
            glassPillActive = NoirPalette.LightGlassPillActive,
            echoAccent = NoirPalette.EchoCrimsonLight,
            echoAccentSoft = NoirPalette.EchoCrimsonSoftLight,
            echoAccentBorder = NoirPalette.EchoCrimsonBorderLight,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalNoirColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NoirTypography,
            shapes = NoirShapes,
            content = content
        )
    }
}
