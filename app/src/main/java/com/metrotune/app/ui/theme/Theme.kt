package com.metrotune.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrotune.app.R

// Palette: deep blue-black surfaces, periwinkle primary, amber accent, mint for "in tune".
val Ink = Color(0xFF0A0D12)
val Surface1 = Color(0xFF10151C)
val Surface2 = Color(0xFF151B24)
val Surface3 = Color(0xFF1B232E)
val Surface4 = Color(0xFF232D3A)
val OutlineSoft = Color(0xFF2A3544)
val Periwinkle = Color(0xFF8AA4FF)
val PeriwinkleDeep = Color(0xFF1E2A55)
val Amber = Color(0xFFFFB454)
val AmberDeep = Color(0xFF3A2A10)
val Mint = Color(0xFF4ADE80)
val Coral = Color(0xFFFF6B6B)
val TextHigh = Color(0xFFEAF0F7)
val TextMedium = Color(0xFF9AA8B8)
val TextLow = Color(0xFF5E6B7B)

private val MetroTuneColors = darkColorScheme(
    primary = Periwinkle,
    onPrimary = Color(0xFF0B1230),
    primaryContainer = PeriwinkleDeep,
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = Amber,
    onSecondary = Color(0xFF2A1A00),
    secondaryContainer = AmberDeep,
    onSecondaryContainer = Color(0xFFFFE2B8),
    tertiary = Mint,
    onTertiary = Color(0xFF00210D),
    background = Ink,
    onBackground = TextHigh,
    surface = Ink,
    onSurface = TextHigh,
    surfaceVariant = Surface3,
    onSurfaceVariant = TextMedium,
    surfaceContainerLowest = Ink,
    surfaceContainerLow = Surface1,
    surfaceContainer = Surface2,
    surfaceContainerHigh = Surface3,
    surfaceContainerHighest = Surface4,
    outline = Color(0xFF4A586A),
    outlineVariant = OutlineSoft,
    error = Coral,
    onError = Color(0xFF2B0000),
)

private val MetroTuneFontFamily = FontFamily(
    Font(R.font.lato_regular, FontWeight.Normal),
    Font(R.font.lato_bold, FontWeight.Bold),
)

private val DefaultTypography = Typography()

private val MetroTuneTypography = Typography(
    displayLarge = DefaultTypography.displayLarge.copy(
        fontWeight = FontWeight.Light, fontSize = 96.sp, lineHeight = 100.sp, letterSpacing = (-2).sp,
    ).withMetroTuneFont(),
    displayMedium = DefaultTypography.displayMedium.copy(
        fontWeight = FontWeight.Light, fontSize = 72.sp, lineHeight = 76.sp, letterSpacing = (-1).sp,
    ).withMetroTuneFont(),
    displaySmall = DefaultTypography.displaySmall.withMetroTuneFont(),
    headlineLarge = DefaultTypography.headlineLarge.withMetroTuneFont(),
    headlineMedium = DefaultTypography.headlineMedium.copy(
        fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp,
    ).withMetroTuneFont(),
    headlineSmall = DefaultTypography.headlineSmall.withMetroTuneFont(),
    titleLarge = DefaultTypography.titleLarge.copy(
        fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp,
    ).withMetroTuneFont(),
    titleMedium = DefaultTypography.titleMedium.copy(
        fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.1.sp,
    ).withMetroTuneFont(),
    titleSmall = DefaultTypography.titleSmall.withMetroTuneFont(),
    bodyLarge = DefaultTypography.bodyLarge.withMetroTuneFont(),
    bodyMedium = DefaultTypography.bodyMedium.withMetroTuneFont(),
    bodySmall = DefaultTypography.bodySmall.withMetroTuneFont(),
    labelLarge = DefaultTypography.labelLarge.copy(
        fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.2.sp,
    ).withMetroTuneFont(),
    labelMedium = DefaultTypography.labelMedium.copy(
        fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 1.2.sp,
    ).withMetroTuneFont(),
    labelSmall = DefaultTypography.labelSmall.withMetroTuneFont(),
)

private fun TextStyle.withMetroTuneFont(): TextStyle = copy(fontFamily = MetroTuneFontFamily)

private val MetroTuneShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** MetroTune is dark-only by design, so there is no light scheme or dynamic colour. */
@Composable
fun MetroTuneTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MetroTuneColors,
        typography = MetroTuneTypography,
        shapes = MetroTuneShapes,
        content = content,
    )
}
