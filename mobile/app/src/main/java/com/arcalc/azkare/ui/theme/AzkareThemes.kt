package com.arcalc.azkare.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.arcalc.azkare.data.preferences.AzkareThemeId

data class AzkarePalette(
    val id: AzkareThemeId,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val primary: Color,
    val onPrimary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val borderSubtle: Color,
    val isDark: Boolean
)

val LocalAzkarePalette = staticCompositionLocalOf {
    AzkarePalette(
        id = AzkareThemeId.ANDALUSIAN_PARCHMENT,
        background = Color(0xFFF7F1DC),
        surface = Color(0xFFFDF9EC),
        surfaceElevated = Color(0xFFEEE5C8),
        primary = Color(0xFF6E5214),
        onPrimary = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF2B210B),
        textSecondary = Color(0xFF665632),
        borderSubtle = Color(0xFFD8CBA5),
        isDark = false
    )
}

fun paletteForTheme(themeId: AzkareThemeId): AzkarePalette = when (themeId) {
    AzkareThemeId.ANDALUSIAN_PARCHMENT -> AzkarePalette(
        id = themeId,
        background = Color(0xFFF7F1DC),
        surface = Color(0xFFFDF9EC),
        surfaceElevated = Color(0xFFEFE6C9),
        primary = Color(0xFF6E5214),
        onPrimary = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF2B210B),
        textSecondary = Color(0xFF685835),
        borderSubtle = Color(0xFFD7CAA4),
        isDark = false
    )
    AzkareThemeId.DEEP_NAVY_GOLD -> AzkarePalette(
        id = themeId,
        background = Color(0xFF14222B),
        surface = Color(0xFF1B2D39),
        surfaceElevated = Color(0xFF233948),
        primary = Color(0xFFC9A84C),
        onPrimary = Color(0xFF14222B),
        textPrimary = Color(0xFFF4EFE0),
        textSecondary = Color(0xFFAAB8C2),
        borderSubtle = Color(0xFF2E4757),
        isDark = true
    )
    AzkareThemeId.MASJID_EMERALD -> AzkarePalette(
        id = themeId,
        background = Color(0xFF142621),
        surface = Color(0xFF1B332C),
        surfaceElevated = Color(0xFF224038),
        primary = Color(0xFFC5A55A),
        onPrimary = Color(0xFF142621),
        textPrimary = Color(0xFFF2F5EE),
        textSecondary = Color(0xFFA9BEB6),
        borderSubtle = Color(0xFF2D5046),
        isDark = true
    )
    AzkareThemeId.OLED_BLACK -> AzkarePalette(
        id = themeId,
        background = Color(0xFF000000),
        surface = Color(0xFF0D0D0D),
        surfaceElevated = Color(0xFF171717),
        primary = Color(0xFFC9A84C),
        onPrimary = Color(0xFF000000),
        textPrimary = Color(0xFFF5F2E9),
        textSecondary = Color(0xFF9E9E9E),
        borderSubtle = Color(0xFF262626),
        isDark = true
    )
    AzkareThemeId.SOFT_DAYLIGHT -> AzkarePalette(
        id = themeId,
        background = Color(0xFFFAFAFA),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFF0F4F7),
        primary = Color(0xFF1E3240),
        onPrimary = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF1A252E),
        textSecondary = Color(0xFF566673),
        borderSubtle = Color(0xFFDDE4EA),
        isDark = false
    )
}

private fun AzkarePalette.toColorScheme(): ColorScheme {
    return if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = surfaceElevated,
            onPrimaryContainer = textPrimary,
            secondary = primary,
            onSecondary = onPrimary,
            background = background,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceElevated,
            onSurfaceVariant = textSecondary,
            outline = borderSubtle
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = surfaceElevated,
            onPrimaryContainer = textPrimary,
            secondary = primary,
            onSecondary = onPrimary,
            background = background,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceElevated,
            onSurfaceVariant = textSecondary,
            outline = borderSubtle
        )
    }
}

@Composable
fun AzkareTheme(
    themeId: AzkareThemeId,
    followSystemTheme: Boolean,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveThemeId = if (followSystemTheme) {
        if (systemDark) {
            if (themeId.isDark) themeId else AzkareThemeId.DEEP_NAVY_GOLD
        } else {
            if (!themeId.isDark) themeId else AzkareThemeId.ANDALUSIAN_PARCHMENT
        }
    } else {
        themeId
    }

    val palette = paletteForTheme(effectiveThemeId)
    CompositionLocalProvider(LocalAzkarePalette provides palette) {
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            content = content
        )
    }
}
