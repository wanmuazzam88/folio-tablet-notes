package com.folio.notes.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.folio.notes.model.AppThemeMode

@Immutable
data class FolioExtendedColors(
    val desk: Color,
    val sidebar: Color,
    val toolbar: Color,
    val cardElevated: Color,
    val divider: Color,
    val accentSoft: Color,
    val inkMuted: Color
)

val LocalFolioColors = staticCompositionLocalOf {
    FolioExtendedColors(
        desk = DeskLight,
        sidebar = SidebarLight,
        toolbar = ToolbarLight,
        cardElevated = CardElevatedLight,
        divider = DividerLight,
        accentSoft = AccentTerracottaSoft,
        inkMuted = InkSecondaryLight
    )
}

private val LightColorScheme = lightColorScheme(
    primary = AccentTerracotta,
    onPrimary = Color.White,
    primaryContainer = AccentTerracottaSoft,
    onPrimaryContainer = InkPrimaryLight,
    secondary = AccentSage,
    onSecondary = Color.White,
    background = DeskLight,
    onBackground = InkPrimaryLight,
    surface = SurfacePaperLight,
    onSurface = InkPrimaryLight,
    surfaceVariant = SidebarLight,
    onSurfaceVariant = InkSecondaryLight,
    surfaceContainer = CardElevatedLight,
    surfaceContainerLow = ToolbarLight,
    surfaceContainerHigh = CardElevatedLight,
    surfaceContainerHighest = SidebarLight,
    outline = DividerLight,
    outlineVariant = DividerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = AccentCopper,
    onPrimary = Color(0xFF1D1510),
    primaryContainer = AccentCopperSoft,
    onPrimaryContainer = InkPrimaryDark,
    secondary = AccentSageDark,
    onSecondary = Color(0xFF161D15),
    background = DeskDark,
    onBackground = InkPrimaryDark,
    surface = SurfacePaperDark,
    onSurface = InkPrimaryDark,
    surfaceVariant = SidebarDark,
    onSurfaceVariant = InkSecondaryDark,
    surfaceContainer = CardElevatedDark,
    surfaceContainerLow = ToolbarDark,
    surfaceContainerHigh = CardElevatedDark,
    surfaceContainerHighest = SidebarDark,
    outline = DividerDark,
    outlineVariant = DividerDark
)

@Composable
fun FolioTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val extendedColors = if (isDark) {
        FolioExtendedColors(
            desk = DeskDark,
            sidebar = SidebarDark,
            toolbar = ToolbarDark,
            cardElevated = CardElevatedDark,
            divider = DividerDark,
            accentSoft = AccentCopperSoft,
            inkMuted = InkSecondaryDark
        )
    } else {
        FolioExtendedColors(
            desk = DeskLight,
            sidebar = SidebarLight,
            toolbar = ToolbarLight,
            cardElevated = CardElevatedLight,
            divider = DividerLight,
            accentSoft = AccentTerracottaSoft,
            inkMuted = InkSecondaryLight
        )
    }

    CompositionLocalProvider(LocalFolioColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FolioTypography,
            content = content
        )
    }
}
