package com.zenith.detox.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.zenith.detox.data.prefs.DetoxSettings
import com.zenith.detox.data.prefs.FontChoice
import com.zenith.detox.data.prefs.LauncherThemeMode

@Composable
fun ZenithTheme(
    settings: DetoxSettings,
    content: @Composable () -> Unit
) {
    val accent = if (settings.themeMode == LauncherThemeMode.MONOCHROME_DETOX) {
        Color(0xFFE5E7EB)
    } else {
        Color(settings.accentColorHex)
    }

    val colorScheme = when (settings.themeMode) {
        LauncherThemeMode.MONOCHROME_DETOX -> darkColorScheme(
            primary = Color(0xFFF3F4F6),
            onPrimary = Color(0xFF0A0B0E),
            secondary = Color(0xFF9CA3AF),
            background = Color(0xFF07080B),
            surface = Color(0xFF101218),
            surfaceVariant = Color(0xFF181B24),
            onBackground = Color(0xFFF3F4F6),
            onSurface = Color(0xFFE5E7EB),
            onSurfaceVariant = Color(0xFF9CA3AF),
            error = Color(0xFFF87171)
        )
        LauncherThemeMode.MATERIAL_DARK -> darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF081014),
            secondary = Color(0xFF93C5FD),
            background = Color(0xFF0B0E14),
            surface = Color(0xFF141822),
            surfaceVariant = Color(0xFF1D2331),
            onBackground = Color(0xFFF8FAFC),
            onSurface = Color(0xFFE2E8F0),
            onSurfaceVariant = Color(0xFF94A3B8),
            error = Color(0xFFF87171)
        )
        LauncherThemeMode.MATERIAL_LIGHT -> lightColorScheme(
            primary = Color(0xFF0F766E),
            onPrimary = Color.White,
            secondary = accent,
            background = Color(0xFFF8FAFC),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFE2E8F0),
            onBackground = Color(0xFF0F172A),
            onSurface = Color(0xFF1E293B),
            onSurfaceVariant = Color(0xFF64748B),
            error = Color(0xFFDC2626)
        )
    }

    val fontFamily = when (settings.fontChoice) {
        FontChoice.SANS -> FontFamily.SansSerif
        FontChoice.SERIF -> FontFamily.Serif
        FontChoice.MONO -> FontFamily.Monospace
        FontChoice.ROUNDED -> FontFamily.Cursive
    }

    val base = Typography()
    val customTypography = Typography(
        displayLarge = base.displayLarge.copy(fontFamily = fontFamily),
        displayMedium = base.displayMedium.copy(fontFamily = fontFamily),
        headlineLarge = base.headlineLarge.copy(fontFamily = fontFamily),
        headlineMedium = base.headlineMedium.copy(fontFamily = fontFamily),
        titleLarge = base.titleLarge.copy(fontFamily = fontFamily),
        titleMedium = base.titleMedium.copy(fontFamily = fontFamily),
        bodyLarge = base.bodyLarge.copy(fontFamily = fontFamily),
        bodyMedium = base.bodyMedium.copy(fontFamily = fontFamily),
        labelLarge = base.labelLarge.copy(fontFamily = fontFamily),
        labelMedium = base.labelMedium.copy(fontFamily = fontFamily)
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = customTypography,
        content = content
    )
}
