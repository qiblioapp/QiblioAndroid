package com.qiblio.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qiblio.app.domain.model.ThemeMode

// ---------- Palette (§27): Ottoman premium — deep navy, petrol green, warm gold, copper/bronze, cream/beige ----------
// Every text/background pair below was checked for WCAG AA contrast (≥ 4.5:1; see docs/TASARIM_SISTEMI.md).
val Petrol950 = Color(0xFF04181A)
val Petrol900 = Color(0xFF072A2E)
val Petrol800 = Color(0xFF0B3D42)
val Petrol700 = Color(0xFF0F5257)
val Petrol600 = Color(0xFF146A70)
val Petrol500 = Color(0xFF1C8189)
val Petrol400 = Color(0xFF5DB7BD)
val Petrol200 = Color(0xFFA9DADC)
val Petrol100 = Color(0xFFD3ECEB)
val Navy950 = Color(0xFF08111C)
val Navy900 = Color(0xFF0E1A2B)
val Navy850 = Color(0xFF0E1A28)
val Navy800 = Color(0xFF14243C)
val Navy700 = Color(0xFF1B2E4A)
val Navy600 = Color(0xFF172638)
val Navy500 = Color(0xFF2F4A72)
val Gold700 = Color(0xFF6E5310)
val Gold600 = Color(0xFFB08A1E)
val Gold500 = Color(0xFFC9A227)
val Gold400 = Color(0xFFD8B655)
val Gold200 = Color(0xFFEEDDA8)
val Gold100 = Color(0xFFF8EFD4)
val Copper600 = Color(0xFF9A5B24)
val Copper500 = Color(0xFFB87333)
val Copper300 = Color(0xFFD9A06A)
val Copper100 = Color(0xFFF6E3D0)
val Bronze800 = Color(0xFF4A2A10)
val Bronze700 = Color(0xFF5C3311)
val Cream = Color(0xFFFAF6EC)
val CreamDeep = Color(0xFFF3ECD9)
val Beige100 = Color(0xFFF8F3E8)
val Beige200 = Color(0xFFF4EEE2)
val Beige300 = Color(0xFFEFE7D7)
val Beige400 = Color(0xFFEAE1CF)
val Ink = Color(0xFF1A2027)

private val LightColors = lightColorScheme(
    primary = Petrol700,
    onPrimary = Color.White,
    primaryContainer = Petrol100,
    onPrimaryContainer = Color(0xFF062D31),
    secondary = Gold500,
    onSecondary = Color(0xFF14202E),
    secondaryContainer = Gold100,
    onSecondaryContainer = Gold700,
    tertiary = Copper600,
    onTertiary = Color.White,
    tertiaryContainer = Copper100,
    onTertiaryContainer = Bronze700,
    background = Cream,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Beige200,
    onSurfaceVariant = Color(0xFF5A5F58),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Beige100,
    surfaceContainer = Beige200,
    surfaceContainerHigh = Beige300,
    surfaceContainerHighest = Beige400,
    outline = Color(0xFFC9BFA9),
    outlineVariant = Color(0xFFE6DDCB),
    error = Color(0xFFB3261E),
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Petrol400,
    onPrimary = Petrol950,
    primaryContainer = Petrol800,
    onPrimaryContainer = Color(0xFFCDEBEC),
    secondary = Gold400,
    onSecondary = Color(0xFF2A2004),
    secondaryContainer = Color(0xFF473A12),
    onSecondaryContainer = Gold100,
    tertiary = Copper300,
    onTertiary = Bronze800,
    tertiaryContainer = Bronze800,
    onTertiaryContainer = Copper100,
    background = Navy950,
    onBackground = Color(0xFFE3E8EE),
    surface = Navy850,
    onSurface = Color(0xFFE3E8EE),
    surfaceVariant = Navy600,
    onSurfaceVariant = Color(0xFFA9B6C2),
    surfaceContainerLowest = Color(0xFF050B13),
    surfaceContainerLow = Color(0xFF0B1522),
    surfaceContainer = Navy850,
    surfaceContainerHigh = Navy600,
    surfaceContainerHighest = Color(0xFF1D2F45),
    outline = Color(0xFF3E5063),
    outlineVariant = Color(0xFF233446),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
)

/** Brand colours that are not part of the Material colour scheme. */
@Immutable
data class QiblioColors(
    val headerBrush: Brush,
    val heroBrush: Brush,
    val gold: Color,
    val goldSoft: Color,
    val onHeader: Color,
    val onHeaderMuted: Color,
    val cardBorder: Color,
    val success: Color,
    val isDark: Boolean,
    val navy: Color = Navy900,
    val navySoft: Color = Navy700,
    val cream: Color = Cream,
    /** Copper / bronze accents (ornaments, secondary highlights). */
    val copper: Color = Copper500,
    val petrol: Color = Petrol700,
)

private val LightBrand = QiblioColors(
    // Deep navy into petrol green: the header and hero carry the Ottoman night-blue / tile-green mood.
    headerBrush = Brush.linearGradient(listOf(Navy900, Petrol800, Petrol700)),
    heroBrush = Brush.linearGradient(listOf(Navy950, Navy800, Petrol700)),
    gold = Gold500,
    goldSoft = Gold200,
    onHeader = Color.White,
    onHeaderMuted = Color(0xD9FFFFFF),
    cardBorder = Color(0xFFE6DDCB),
    success = Petrol600,
    isDark = false,
    navy = Navy900,
    navySoft = Navy500,
    cream = Cream,
    copper = Copper500,
    petrol = Petrol700,
)

private val DarkBrand = QiblioColors(
    headerBrush = Brush.linearGradient(listOf(Navy950, Navy900, Petrol800)),
    heroBrush = Brush.linearGradient(listOf(Color(0xFF050B13), Navy900, Petrol800)),
    gold = Gold400,
    goldSoft = Color(0xFF6B5A24),
    onHeader = Color.White,
    onHeaderMuted = Color(0xB3FFFFFF),
    cardBorder = Color(0xFF233446),
    success = Petrol400,
    isDark = true,
    navy = Color(0xFF9DB4D6),
    navySoft = Navy700,
    cream = Color(0xFF1A1710),
    copper = Copper300,
    petrol = Petrol400,
)

/** "Qıblio" theme (the System option): same light / dark palettes, gold window frames and ornaments. */
private val QiblioLightBrand = LightBrand.copy(cardBorder = Gold200, goldSoft = Gold100)
private val QiblioDarkBrand = DarkBrand.copy(cardBorder = Color(0xFF4F4320))

val LocalQiblioColors = staticCompositionLocalOf { LightBrand }

/** True for the Qıblio "gold-ornamented window" theme: shared components draw arches and gold frames. */
val LocalQiblioOrnaments = staticCompositionLocalOf { false }

/** Font family used for Quranic / Arabic text (system Noto Naskh Arabic or downloaded Amiri Quran). */
val LocalArabicFontFamily = staticCompositionLocalOf<FontFamily> { FontFamily.Serif }

private val AppTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 42.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 38.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 34.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 25.sp, letterSpacing = 0.15.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp, letterSpacing = 0.15.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp, letterSpacing = 0.2.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.5.sp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun QiblioTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    arabicFontFamily: FontFamily = FontFamily.Serif,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors: ColorScheme = if (dark) DarkColors else LightColors
    val density = androidx.compose.ui.platform.LocalDensity.current
    val ornaments = themeMode == ThemeMode.SYSTEM
    val brand = when {
        ornaments && dark -> QiblioDarkBrand
        ornaments -> QiblioLightBrand
        dark -> DarkBrand
        else -> LightBrand
    }
    CompositionLocalProvider(
        LocalQiblioColors provides brand,
        LocalQiblioOrnaments provides ornaments,
        LocalArabicFontFamily provides arabicFontFamily,
        // Accessibility: the in-app text size multiplies the system font scale.
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, density.fontScale * fontScale),
    ) {
        MaterialTheme(colorScheme = colors, typography = AppTypography, shapes = AppShapes, content = content)
    }
}

/** Text style for Quranic Arabic: right-to-left, generous line height for diacritics. */
fun arabicTextStyle(fontFamily: FontFamily, scale: Float, color: Color): TextStyle = TextStyle(
    fontFamily = fontFamily,
    fontSize = (26f * scale).sp,
    lineHeight = (50f * scale).sp,
    color = color,
    textDirection = TextDirection.Rtl,
)
