package com.smartgloveapp.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// ═══════════════════════════════════════════════════════════════
// TEMA MODE ENUM
// ═══════════════════════════════════════════════════════════════
enum class AppThemeMode { DARK, LIGHT, SYSTEM }

// ═══════════════════════════════════════════════════════════════
// AppColors — container warna yang bisa diakses dari mana saja
// ═══════════════════════════════════════════════════════════════
@Immutable
data class AppColors(
    val bg950: Color,
    val bg900: Color,
    val bg800: Color,
    val bg750: Color,
    val bg700: Color,
    val violetPrimary: Color,
    val violetLight: Color,
    val violetGlow: Color,
    val cyanAccent: Color,
    val emeraldGreen: Color,
    val emeraldLight: Color,
    val roseRed: Color,
    val amberColor: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val glassBorder: Color,
    val glassBorderHi: Color,
    val isDark: Boolean
)

val DarkAppColors = AppColors(
    bg950         = Dark_Bg950,
    bg900         = Dark_Bg900,
    bg800         = Dark_Bg800,
    bg750         = Dark_Bg750,
    bg700         = Dark_Bg700,
    violetPrimary = Dark_VioletPrimary,
    violetLight   = Dark_VioletLight,
    violetGlow    = Dark_VioletGlow,
    cyanAccent    = Dark_CyanAccent,
    emeraldGreen  = Dark_EmeraldGreen,
    emeraldLight  = Dark_EmeraldLight,
    roseRed       = Dark_RoseRed,
    amberColor    = Dark_AmberColor,
    textPrimary   = Dark_TextPrimary,
    textSecondary = Dark_TextSecondary,
    textMuted     = Dark_TextMuted,
    glassBorder   = Dark_GlassBorder,
    glassBorderHi = Dark_GlassBorderHi,
    isDark        = true
)

val LightAppColors = AppColors(
    bg950         = Light_Bg950,
    bg900         = Light_Bg900,
    bg800         = Light_Bg800,
    bg750         = Light_Bg750,
    bg700         = Light_Bg700,
    violetPrimary = Light_VioletPrimary,
    violetLight   = Light_VioletLight,
    violetGlow    = Light_VioletGlow,
    cyanAccent    = Light_CyanAccent,
    emeraldGreen  = Light_EmeraldGreen,
    emeraldLight  = Light_EmeraldLight,
    roseRed       = Light_RoseRed,
    amberColor    = Light_AmberColor,
    textPrimary   = Light_TextPrimary,
    textSecondary = Light_TextSecondary,
    textMuted     = Light_TextMuted,
    glassBorder   = Light_GlassBorder,
    glassBorderHi = Light_GlassBorderHi,
    isDark        = false
)

// ═══════════════════════════════════════════════════════════════
// CompositionLocal — akses warna di seluruh app
// ═══════════════════════════════════════════════════════════════
val LocalAppColors = staticCompositionLocalOf { DarkAppColors }

// ═══════════════════════════════════════════════════════════════
// Material3 Color Scheme mapping
// ═══════════════════════════════════════════════════════════════
private fun buildDarkColorScheme() = darkColorScheme(
    primary          = Dark_VioletPrimary,
    onPrimary        = Color.White,
    primaryContainer = Dark_VioletGlow,
    secondary        = Dark_CyanAccent,
    background       = Dark_Bg950,
    surface          = Dark_Bg900,
    onBackground     = Dark_TextPrimary,
    onSurface        = Dark_TextPrimary,
    outline          = Dark_GlassBorderHi
)

private fun buildLightColorScheme() = lightColorScheme(
    primary          = Light_VioletPrimary,
    onPrimary        = Color.White,
    primaryContainer = Light_VioletLight,
    secondary        = Light_CyanAccent,
    background       = Light_Bg950,
    surface          = Light_Bg900,
    onBackground     = Light_TextPrimary,
    onSurface        = Light_TextPrimary,
    outline          = Light_GlassBorderHi
)

// ═══════════════════════════════════════════════════════════════
// ROOT THEME — Gunakan ini di MainActivity dan seluruh app
// ═══════════════════════════════════════════════════════════════
@Composable
fun SmartGloveAppTheme(
    isDark: Boolean = true,
    content: @Composable () -> Unit
) {
    val appColors = if (isDark) DarkAppColors else LightAppColors
    val colorScheme = if (isDark) buildDarkColorScheme() else buildLightColorScheme()
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // Set warna background status bar mengikuti tema (misal bg950)
            window.statusBarColor = appColors.bg950.toArgb()
            
            // Atur agar ikon status bar (jam, baterai) berwarna terang jika mode gelap, 
            // dan berwarna gelap jika mode terang.
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
        }
    }

    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography  = Typography,
            shapes      = Shapes,
            content     = content
        )
    }
}