package org.mycarcompanion.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Brand palette, matched to the website (site/public/index.html): navy + sky blue.
// Every text pair below is at least 4.5:1 (WCAG AA); see docs/design-review-2026-12.md.
private val Navy = Color(0xFF1B2B50)
private val NavyDeep = Color(0xFF0E1A33)
private val NavySurface = Color(0xFF243460)
private val NavyRaised = Color(0xFF2E3F6E)
private val Sky = Color(0xFF6BBCDE)
private val SkyLight = Color(0xFF8DCDE8)
private val SkyDeep = Color(0xFF1F6F95)
private val Amber = Color(0xFFFBBF24)
private val AmberDeep = Color(0xFFB45309)

private val LightColorScheme = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBF7),
    onPrimaryContainer = Navy,
    inversePrimary = Sky,
    secondary = SkyDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Navy,
    tertiary = AmberDeep,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF451A03),
    background = Color(0xFFF6F8FB),
    onBackground = Navy,
    surface = Color.White,
    onSurface = Navy,
    surfaceVariant = Color(0xFFEAEFF5),
    onSurfaceVariant = Color(0xFF3B4A66),
    surfaceTint = Navy,
    // M3 cards default to surfaceContainerHighest; without these they pick up the stock lavender tint
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F4F8),
    surfaceContainerHigh = Color(0xFFECF0F5),
    surfaceContainerHighest = Color(0xFFE7ECF3),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFDDE3EB),
    error = Color(0xFFC62828),
    onError = Color.White,
    errorContainer = Color(0xFFFDE2E1),
    onErrorContainer = Color(0xFF5C0A0A),
    outline = Color(0xFF5F6E88),
    outlineVariant = Color(0xFFD5DCE6),
)

private val DarkColorScheme = darkColorScheme(
    primary = Sky,
    onPrimary = NavyDeep,
    primaryContainer = NavyRaised,
    onPrimaryContainer = Color.White,
    inversePrimary = Navy,
    secondary = SkyLight,
    onSecondary = NavyDeep,
    secondaryContainer = NavyRaised,
    onSecondaryContainer = Color.White,
    tertiary = Amber,
    onTertiary = NavyDeep,
    tertiaryContainer = Color(0xFF4A3200),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = Navy,
    onBackground = Color.White,
    surface = NavySurface,
    onSurface = Color.White,
    surfaceVariant = NavyRaised,
    onSurfaceVariant = Color(0xFFA8BAD4),
    surfaceTint = Sky,
    surfaceContainerLowest = NavyDeep,
    surfaceContainerLow = Color(0xFF1F305A),
    surfaceContainer = NavySurface,
    surfaceContainerHigh = Color(0xFF2A3A68),
    surfaceContainerHighest = Color(0xFF33467A),
    surfaceBright = Color(0xFF33467A),
    surfaceDim = Navy,
    error = Color(0xFFFF8A80),
    onError = NavyDeep,
    errorContainer = Color(0xFF5C1A1A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8497BA),
    outlineVariant = NavyRaised,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

private val AppTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 57.sp, lineHeight = 64.sp),
    displayMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 45.sp, lineHeight = 52.sp),
    displaySmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 36.sp, lineHeight = 44.sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.15.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.25.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
)

@Composable
fun AppTheme(
    darkTheme: Boolean = ThemeSettings.isDark(isSystemInDarkTheme()),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = AppShapes,
        typography = AppTypography,
        content = content
    )
}
