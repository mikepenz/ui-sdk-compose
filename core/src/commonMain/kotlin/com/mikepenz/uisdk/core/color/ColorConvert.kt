package com.mikepenz.uisdk.core.color

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private val LIN_SRGB_TO_XYZ = doubleArrayOf(
    0.4123907992659595, 0.357584339383878, 0.1804807884018343,
    0.21263900587151036, 0.715168678767756, 0.07219231536073371,
    0.01933081871559185, 0.11919477979462599, 0.9505321522496606,
)
private val XYZ_TO_LIN_SRGB = doubleArrayOf(
    3.2409699419045226, -1.537383177570094, -0.4986107602930034,
    -0.9692436362808796, 1.8759675015077202, 0.04155505740717559,
    0.05563007969699366, -0.20397695888897652, 1.0569715142428786,
)
private val LIN_P3_TO_XYZ = doubleArrayOf(
    0.4865709486482162, 0.26566769316909306, 0.1982172852343625,
    0.2289745640697488, 0.6917385218365064, 0.079286914093745,
    0.0, 0.04511338185890264, 1.043944368900976,
)
private val XYZ_TO_LIN_P3 = doubleArrayOf(
    2.493496911941425, -0.9313836179191239, -0.40271078445071684,
    -0.8294889695615747, 1.7626640603183463, 0.023624685841943577,
    0.03584583024378447, -0.07617238926804182, 0.9568845240076872,
)
private val D65_TO_D50 = doubleArrayOf(
    1.0479298208405488, 0.022946793341019088, -0.05019222954313557,
    0.029627815688159344, 0.990434484573249, -0.01707382502938514,
    -0.009243058152591178, 0.015055144896577895, 0.7518742899580008,
)
private val D50_TO_D65 = doubleArrayOf(
    0.9554734527042182, -0.023098536874261423, 0.0632593086610217,
    -0.028369706963208136, 1.0099954580058226, 0.021041398966943008,
    0.012314001688319899, -0.020507696433477912, 1.3303659366080753,
)
private val D50_WHITE = doubleArrayOf(0.3457 / 0.3585, 1.0, (1.0 - 0.3457 - 0.3585) / 0.3585)
private const val LAB_EPSILON = 216.0 / 24389.0
private const val LAB_KAPPA = 24389.0 / 27.0

private fun mul(m: DoubleArray, v: DoubleArray): DoubleArray = doubleArrayOf(
    m[0] * v[0] + m[1] * v[1] + m[2] * v[2],
    m[3] * v[0] + m[4] * v[1] + m[5] * v[2],
    m[6] * v[0] + m[7] * v[1] + m[8] * v[2],
)

private fun cbrt(x: Double): Double = if (x < 0) -(-x).pow(1.0 / 3.0) else x.pow(1.0 / 3.0)

internal fun linearize(v: Double): Double {
    val a = abs(v)
    return if (a <= 0.04045) v / 12.92 else (if (v < 0) -1.0 else 1.0) * ((a + 0.055) / 1.055).pow(2.4)
}

internal fun gammaEncode(v: Double): Double {
    val a = abs(v)
    return if (a <= 0.0031308) v * 12.92 else (if (v < 0) -1.0 else 1.0) * (1.055 * a.pow(1.0 / 2.4) - 0.055)
}

private fun normHue(h: Double): Double {
    val r = h % 360.0
    return if (r < 0) r + 360.0 else r
}

private fun toRad(deg: Double): Double = deg * PI / 180.0
private fun toDeg(rad: Double): Double = rad * 180.0 / PI

// ---- HSL / HSV / HWB <-> sRGB (all in 0..1 rgb) ---------------------------------------------------------------------

private fun hueToRgb(h: Double, s: Double, l: Double): DoubleArray {
    val hue = normHue(h)
    val a = s * min(l, 1 - l)
    fun f(n: Int): Double {
        val k = (n + hue / 30.0) % 12.0
        return l - a * max(-1.0, min(min(k - 3.0, 9.0 - k), 1.0))
    }
    return doubleArrayOf(f(0), f(8), f(4))
}

private fun hslToSrgb(h: Double, s: Double, l: Double): DoubleArray = hueToRgb(h, s / 100.0, l / 100.0)

private fun hsvToSrgb(h: Double, s: Double, v: Double): DoubleArray {
    val sat = s / 100.0
    val value = v / 100.0
    val l = value * (1 - sat / 2)
    val sl = if (l == 0.0 || l == 1.0) 0.0 else (value - l) / min(l, 1 - l)
    return hueToRgb(h, sl, l)
}

private fun hwbToSrgb(h: Double, w: Double, b: Double): DoubleArray {
    val white = w / 100.0
    val black = b / 100.0
    if (white + black >= 1.0) {
        val gray = white / (white + black)
        return doubleArrayOf(gray, gray, gray)
    }
    val rgb = hueToRgb(h, 1.0, 0.5)
    for (i in 0..2) rgb[i] = rgb[i] * (1 - white - black) + white
    return rgb
}

/** Hue in degrees of an rgb triple, `null` when there is no hue (grey). */
private fun rgbHue(r: Double, g: Double, b: Double): Double? {
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val d = mx - mn
    if (d == 0.0) return null
    val h = when (mx) {
        r -> (g - b) / d + (if (g < b) 6 else 0)
        g -> (b - r) / d + 2
        else -> (r - g) / d + 4
    }
    return normHue(h * 60.0)
}

private fun srgbToHsl(r: Double, g: Double, b: Double): Color {
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val l = (mx + mn) / 2
    val d = mx - mn
    val s = if (d == 0.0 || l == 0.0 || l == 1.0) 0.0 else (mx - l) / min(l, 1 - l)
    val hue = if (abs(s) < 1e-9) null else rgbHue(r, g, b)
    return Color(ColorSpace.Hsl, listOf(hue, s * 100.0, l * 100.0))
}

private fun srgbToHsv(r: Double, g: Double, b: Double): Color {
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val d = mx - mn
    val s = if (mx == 0.0) 0.0 else d / mx
    val hue = if (abs(s) < 1e-9) null else rgbHue(r, g, b)
    return Color(ColorSpace.Hsv, listOf(hue, s * 100.0, mx * 100.0))
}

private fun srgbToHwb(r: Double, g: Double, b: Double): Color {
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val hue = if (mx - mn == 0.0) null else rgbHue(r, g, b)
    return Color(ColorSpace.Hwb, listOf(hue, mn * 100.0, (1 - mx) * 100.0))
}

// ---- Lab / Oklab ----------------------------------------------------------------------------------------------------

private fun labToXyzD50(l: Double, a: Double, b: Double): DoubleArray {
    val fy = (l + 16.0) / 116.0
    val fx = a / 500.0 + fy
    val fz = fy - b / 200.0
    val x = if (fx * fx * fx > LAB_EPSILON) fx * fx * fx else (116.0 * fx - 16.0) / LAB_KAPPA
    val y = if (l > LAB_KAPPA * LAB_EPSILON) ((l + 16.0) / 116.0).pow(3.0) else l / LAB_KAPPA
    val z = if (fz * fz * fz > LAB_EPSILON) fz * fz * fz else (116.0 * fz - 16.0) / LAB_KAPPA
    return doubleArrayOf(x * D50_WHITE[0], y * D50_WHITE[1], z * D50_WHITE[2])
}

private fun xyzD50ToLab(xyz: DoubleArray): DoubleArray {
    fun f(t: Double): Double = if (t > LAB_EPSILON) cbrt(t) else (LAB_KAPPA * t + 16.0) / 116.0
    val fx = f(xyz[0] / D50_WHITE[0])
    val fy = f(xyz[1] / D50_WHITE[1])
    val fz = f(xyz[2] / D50_WHITE[2])
    return doubleArrayOf(116.0 * fy - 16.0, 500.0 * (fx - fy), 200.0 * (fy - fz))
}

private fun oklabToLinSrgb(l: Double, a: Double, b: Double): DoubleArray {
    val l1 = l + 0.3963377774 * a + 0.2158037573 * b
    val m1 = l - 0.1055613458 * a - 0.0638541728 * b
    val s1 = l - 0.0894841775 * a - 1.2914855480 * b
    val l3 = l1 * l1 * l1
    val m3 = m1 * m1 * m1
    val s3 = s1 * s1 * s1
    return doubleArrayOf(
        4.0767416621 * l3 - 3.3077115913 * m3 + 0.2309699292 * s3,
        -1.2684380046 * l3 + 2.6097574011 * m3 - 0.3413193965 * s3,
        -0.0041960863 * l3 - 0.7034186147 * m3 + 1.7076147010 * s3,
    )
}

private fun linSrgbToOklab(rgb: DoubleArray): DoubleArray {
    val l = cbrt(0.4122214708 * rgb[0] + 0.5363325363 * rgb[1] + 0.0514459929 * rgb[2])
    val m = cbrt(0.2119034982 * rgb[0] + 0.6806995451 * rgb[1] + 0.1073969566 * rgb[2])
    val s = cbrt(0.0883024619 * rgb[0] + 0.2817188376 * rgb[1] + 0.6299787005 * rgb[2])
    return doubleArrayOf(
        0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
        1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
        0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s,
    )
}

// ---- hub: XYZ D65 ---------------------------------------------------------------------------------------------------

private fun polarToRect(c: Double, h: Double?): Pair<Double, Double> {
    val hue = toRad(h ?: 0.0)
    return c * cos(hue) to c * sin(hue)
}

/** CIE XYZ (D65) of [color]; missing channels count as 0. */
internal fun toXyzD65(color: Color): DoubleArray {
    val c0 = color[0]
    val c1 = color[1]
    val c2 = color[2]
    return when (color.space) {
        ColorSpace.Srgb -> mul(LIN_SRGB_TO_XYZ, doubleArrayOf(linearize(c0), linearize(c1), linearize(c2)))
        ColorSpace.SrgbLinear -> mul(LIN_SRGB_TO_XYZ, doubleArrayOf(c0, c1, c2))
        ColorSpace.DisplayP3 -> mul(LIN_P3_TO_XYZ, doubleArrayOf(linearize(c0), linearize(c1), linearize(c2)))
        ColorSpace.Hsl -> toXyzD65(rgbColor(hslToSrgb(c0, c1, c2), color.alpha))
        ColorSpace.Hsv -> toXyzD65(rgbColor(hsvToSrgb(c0, c1, c2), color.alpha))
        ColorSpace.Hwb -> toXyzD65(rgbColor(hwbToSrgb(c0, c1, c2), color.alpha))
        ColorSpace.Lab -> mul(D50_TO_D65, labToXyzD50(c0, c1, c2))
        ColorSpace.Lch -> {
            val (a, b) = polarToRect(c1, color.coords[2])
            mul(D50_TO_D65, labToXyzD50(c0, a, b))
        }
        ColorSpace.Oklab -> mul(LIN_SRGB_TO_XYZ, oklabToLinSrgb(c0, c1, c2))
        ColorSpace.Oklch -> {
            val (a, b) = polarToRect(c1, color.coords[2])
            mul(LIN_SRGB_TO_XYZ, oklabToLinSrgb(c0, a, b))
        }
        ColorSpace.XyzD65 -> doubleArrayOf(c0, c1, c2)
        ColorSpace.XyzD50 -> mul(D50_TO_D65, doubleArrayOf(c0, c1, c2))
    }
}

private fun rgbColor(rgb: DoubleArray, alpha: Double): Color = Color(ColorSpace.Srgb, listOf(rgb[0], rgb[1], rgb[2]), alpha)

private const val ACHROMATIC_LCH = 0.0015
private const val ACHROMATIC_OKLCH = 0.0004

private fun fromXyzD65(xyz: DoubleArray, space: ColorSpace, alpha: Double): Color = when (space) {
    ColorSpace.Srgb -> {
        val lin = mul(XYZ_TO_LIN_SRGB, xyz)
        Color(space, listOf(gammaEncode(lin[0]), gammaEncode(lin[1]), gammaEncode(lin[2])), alpha)
    }
    ColorSpace.SrgbLinear -> {
        val lin = mul(XYZ_TO_LIN_SRGB, xyz)
        Color(space, listOf(lin[0], lin[1], lin[2]), alpha)
    }
    ColorSpace.DisplayP3 -> {
        val lin = mul(XYZ_TO_LIN_P3, xyz)
        Color(space, listOf(gammaEncode(lin[0]), gammaEncode(lin[1]), gammaEncode(lin[2])), alpha)
    }
    ColorSpace.Hsl, ColorSpace.Hsv, ColorSpace.Hwb -> {
        val srgb = fromXyzD65(xyz, ColorSpace.Srgb, alpha)
        val (r, g, b) = srgb.coords.map { it ?: 0.0 }
        val out = when (space) {
            ColorSpace.Hsl -> srgbToHsl(r, g, b)
            ColorSpace.Hsv -> srgbToHsv(r, g, b)
            else -> srgbToHwb(r, g, b)
        }
        out.copy(alpha = alpha)
    }
    ColorSpace.Lab -> {
        val lab = xyzD50ToLab(mul(D65_TO_D50, xyz))
        Color(space, listOf(lab[0], lab[1], lab[2]), alpha)
    }
    ColorSpace.Lch -> {
        val lab = xyzD50ToLab(mul(D65_TO_D50, xyz))
        val chroma = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
        val hue = if (chroma < ACHROMATIC_LCH) null else normHue(toDeg(atan2(lab[2], lab[1])))
        Color(space, listOf(lab[0], chroma, hue), alpha)
    }
    ColorSpace.Oklab -> {
        val lab = linSrgbToOklab(mul(XYZ_TO_LIN_SRGB, xyz))
        Color(space, listOf(lab[0], lab[1], lab[2]), alpha)
    }
    ColorSpace.Oklch -> {
        val lab = linSrgbToOklab(mul(XYZ_TO_LIN_SRGB, xyz))
        val chroma = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
        val hue = if (chroma < ACHROMATIC_OKLCH) null else normHue(toDeg(atan2(lab[2], lab[1])))
        Color(space, listOf(lab[0], chroma, hue), alpha)
    }
    ColorSpace.XyzD65 -> Color(space, listOf(xyz[0], xyz[1], xyz[2]), alpha)
    ColorSpace.XyzD50 -> {
        val d50 = mul(D65_TO_D50, xyz)
        Color(space, listOf(d50[0], d50[1], d50[2]), alpha)
    }
}

/**
 * [color] expressed in [space]; the same object is returned when it is already there. A missing channel counts as 0,
 * and a grey converted to a hued space gets a `null` hue (store the last hue yourself to avoid hue jumps).
 */
public fun convertColor(color: Color, space: ColorSpace): Color {
    if (color.space == space) return color
    val direct = convertDirect(color, space)
    if (direct != null) return direct
    return fromXyzD65(toXyzD65(color), space, color.alpha)
}

/** Conversions that need no XYZ round trip (and keep hue exact between hue-based spaces). */
private fun convertDirect(color: Color, space: ColorSpace): Color? {
    val hueSpaces = setOf(ColorSpace.Hsl, ColorSpace.Hsv, ColorSpace.Hwb)
    if (color.space in hueSpaces && space == ColorSpace.Srgb) {
        val c0 = color[0]
        val c1 = color[1]
        val c2 = color[2]
        val rgb = when (color.space) {
            ColorSpace.Hsl -> hslToSrgb(c0, c1, c2)
            ColorSpace.Hsv -> hsvToSrgb(c0, c1, c2)
            else -> hwbToSrgb(c0, c1, c2)
        }
        return rgbColor(rgb, color.alpha)
    }
    if (color.space == ColorSpace.Srgb && space in hueSpaces) {
        val out = when (space) {
            ColorSpace.Hsl -> srgbToHsl(color[0], color[1], color[2])
            ColorSpace.Hsv -> srgbToHsv(color[0], color[1], color[2])
            else -> srgbToHwb(color[0], color[1], color[2])
        }
        return out.copy(alpha = color.alpha)
    }
    if (color.space == ColorSpace.Lab && space == ColorSpace.Lch || color.space == ColorSpace.Oklab && space == ColorSpace.Oklch) {
        val chroma = sqrt(color[1] * color[1] + color[2] * color[2])
        val limit = if (space == ColorSpace.Lch) ACHROMATIC_LCH else ACHROMATIC_OKLCH
        val hue = if (chroma < limit) null else normHue(toDeg(atan2(color[2], color[1])))
        return Color(space, listOf(color[0], chroma, hue), color.alpha)
    }
    if (color.space == ColorSpace.Lch && space == ColorSpace.Lab || color.space == ColorSpace.Oklch && space == ColorSpace.Oklab) {
        val (a, b) = polarToRect(color[1], color.coords[2])
        return Color(space, listOf(color[0], a, b), color.alpha)
    }
    return null
}
