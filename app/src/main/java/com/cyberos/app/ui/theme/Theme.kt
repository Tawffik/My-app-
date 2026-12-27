package com.cyberos.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val CyberColors = darkColorScheme(
    primary = CyberAccent,
    onPrimary = CyberAccentOn,
    primaryContainer = CyberAccentContainer,
    onPrimaryContainer = CyberAccentText,
    secondary = CyberAccentText,
    onSecondary = CyberAccentOn,
    tertiary = CyberInfo,
    onTertiary = CyberBackground,
    tertiaryContainer = CyberInfoContainer,
    onTertiaryContainer = CyberInfoText,
    background = CyberBackground,
    onBackground = CyberText,
    surface = CyberSurface,
    onSurface = CyberText,
    surfaceVariant = CyberSurfaceRaised,
    onSurfaceVariant = CyberTextMuted,
    outline = CyberBorder,
    outlineVariant = CyberBorder,
    error = CyberDanger,
    onError = CyberBackground,
    errorContainer = CyberDangerContainer,
    onErrorContainer = CyberDangerText,
    // Complete scheme: without these, Material baseline purple-grey leaks
    // into cards, nav bar, dialogs, chips and stale banners.
    secondaryContainer = CyberWarningContainer,
    onSecondaryContainer = CyberWarningText,
    surfaceContainerLowest = CyberBackground,
    surfaceContainerLow = CyberSurface,
    surfaceContainer = CyberSurface,
    surfaceContainerHigh = CyberSurfaceRaised,
    surfaceContainerHighest = CyberSurfaceRaised,
    surfaceBright = CyberSurfaceRaised,
    surfaceDim = CyberBackground,
    inverseSurface = CyberText,
    inverseOnSurface = CyberBackground,
    inversePrimary = CyberAccentContainer,
    scrim = CyberBackground,
    surfaceTint = CyberSurface
)

/**
 * Type scale: Material 3 sizes, reading-comfort leading.
 * Body text runs ~1.6x line height (Arabic ascenders/diacritics need
 * the room; Latin stays comfortable too). Letter-spacing is 0
 * everywhere — tracking breaks Arabic letter joining, so the Material
 * label tracking is deliberately removed. See docs/DESIGN-SYSTEM.md.
 */
private val CyberTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal,
        fontSize = 57.sp, lineHeight = 64.sp, letterSpacing = 0.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp, lineHeight = 36.sp, letterSpacing = 0.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp, lineHeight = 30.sp, letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 21.sp, letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal,
        fontSize = CyberReading.bodySp.sp, lineHeight = CyberReading.bodyLineSp.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal,
        fontSize = CyberReading.bodySmallSp.sp, lineHeight = CyberReading.bodySmallLineSp.sp,
        letterSpacing = 0.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal,
        fontSize = CyberReading.captionSp.sp, lineHeight = CyberReading.captionLineSp.sp,
        letterSpacing = 0.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium,
        fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 17.sp, letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium,
        fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.sp
    )
)

private val CyberShapes = Shapes(
    extraSmall = RoundedCornerShape(CyberRadius.sm),
    small = RoundedCornerShape(CyberRadius.sm),
    medium = RoundedCornerShape(CyberRadius.md),
    large = RoundedCornerShape(CyberRadius.card),
    extraLarge = RoundedCornerShape(CyberRadius.lg)
)

@Composable
fun CyberTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CyberColors,
        typography = CyberTypography,
        shapes = CyberShapes,
        content = content
    )
}
