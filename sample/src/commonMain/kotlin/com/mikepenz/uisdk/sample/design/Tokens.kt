package com.mikepenz.uisdk.sample.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Color tokens of the sample's pseudo design system ("Quill"). Plain data: no SDK type appears here. */
@Immutable
data class DsColors(
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val border: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val danger: Color,
    val onDanger: Color,
    val success: Color,
    val focusRing: Color,
    val hover: Color,
    val pressed: Color,
    val selected: Color,
    val scrim: Color,
)

/** Spacing scale. */
@Immutable
data class DsSpacing(val xs: Dp = 4.dp, val sm: Dp = 8.dp, val md: Dp = 12.dp, val lg: Dp = 16.dp, val xl: Dp = 24.dp)

/** Corner radii. */
@Immutable
data class DsRadii(val sm: Dp = 4.dp, val md: Dp = 8.dp, val lg: Dp = 12.dp, val pill: Dp = 999.dp)

/** Type scale. */
@Immutable
data class DsTypography(
    val body: TextStyle,
    val label: TextStyle,
    val title: TextStyle,
    val heading: TextStyle,
    val caption: TextStyle,
    val mono: TextStyle,
)

/** Everything a component of the design system reads. */
@Immutable
data class DsTokens(
    val dark: Boolean,
    val colors: DsColors,
    val spacing: DsSpacing,
    val radii: DsRadii,
    val type: DsTypography,
)

/** The light palette. */
val LightColors: DsColors = DsColors(
    background = Color(0xFFF6F5F2),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFFBFAF8),
    border = Color(0xFFD9D5CC),
    text = Color(0xFF1B1A17),
    textMuted = Color(0xFF6B675E),
    accent = Color(0xFF2F5D50),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFDCEBE5),
    danger = Color(0xFFB3261E),
    onDanger = Color(0xFFFFFFFF),
    success = Color(0xFF2E7D32),
    focusRing = Color(0xFF1F6FEB),
    hover = Color(0x14000000),
    pressed = Color(0x29000000),
    selected = Color(0xFFDCEBE5),
    scrim = Color(0x66000000),
)

/** The dark palette. */
val DarkColors: DsColors = DsColors(
    background = Color(0xFF14130F),
    surface = Color(0xFF1D1C17),
    surfaceRaised = Color(0xFF26251F),
    border = Color(0xFF3B3931),
    text = Color(0xFFEDEAE2),
    textMuted = Color(0xFFA09B8E),
    accent = Color(0xFF7CC3AB),
    onAccent = Color(0xFF0E1D18),
    accentSoft = Color(0xFF24403A),
    danger = Color(0xFFF2B8B5),
    onDanger = Color(0xFF410E0B),
    success = Color(0xFF8BD18F),
    focusRing = Color(0xFF79B0FF),
    hover = Color(0x1AFFFFFF),
    pressed = Color(0x33FFFFFF),
    selected = Color(0xFF24403A),
    scrim = Color(0x99000000),
)

private val Sans = FontFamily.SansSerif

private fun typography(): DsTypography = DsTypography(
    body = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 20.sp),
    label = TextStyle(fontFamily = Sans, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    title = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    heading = TextStyle(fontFamily = Sans, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    caption = TextStyle(fontFamily = Sans, fontSize = 12.sp, lineHeight = 16.sp),
    mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp),
)

/** Builds the tokens for [dark]. */
fun dsTokens(dark: Boolean): DsTokens = DsTokens(dark, if (dark) DarkColors else LightColors, DsSpacing(), DsRadii(), typography())

/** The tokens of the nearest [DsTheme]. */
val LocalDsTokens = staticCompositionLocalOf { dsTokens(dark = false) }

/** Shorthand accessors: `Ds.colors.accent`. */
object Ds {
    val tokens: DsTokens
        @Composable @ReadOnlyComposable
        get() = LocalDsTokens.current
    val colors: DsColors
        @Composable @ReadOnlyComposable
        get() = LocalDsTokens.current.colors
    val spacing: DsSpacing
        @Composable @ReadOnlyComposable
        get() = LocalDsTokens.current.spacing
    val radii: DsRadii
        @Composable @ReadOnlyComposable
        get() = LocalDsTokens.current.radii
    val type: DsTypography
        @Composable @ReadOnlyComposable
        get() = LocalDsTokens.current.type
}

/** Provides the tokens of the light or dark theme to [content]. */
@Composable
fun DsTheme(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDsTokens provides dsTokens(dark), content = content)
}
