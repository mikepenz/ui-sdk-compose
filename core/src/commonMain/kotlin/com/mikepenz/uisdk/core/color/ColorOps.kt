package com.mikepenz.uisdk.core.color

import kotlin.math.abs
import kotlin.math.sqrt

private const val GAMUT_EPSILON = 0.000075

private fun gamutSpace(gamut: Gamut): ColorSpace = if (gamut == Gamut.P3) ColorSpace.DisplayP3 else ColorSpace.Srgb

/** Whether [color] fits [gamut] (sRGB by default; `Gamut.P3` for Display P3). */
public fun isInGamut(color: Color, gamut: Gamut = Gamut.Srgb): Boolean {
    val c = convertColor(color, gamutSpace(gamut))
    return (0..2).all { c[it] >= -GAMUT_EPSILON && c[it] <= 1.0 + GAMUT_EPSILON }
}

private fun clipTo(color: Color, space: ColorSpace): Color {
    val c = convertColor(color, space)
    return c.copy(coords = c.coords.map { it?.coerceIn(0.0, 1.0) })
}

/**
 * The closest color that fits [gamut], in the color's own space; the input unchanged if it already fits. Follows the
 * CSS Color 4 approach: in OKLCH it lowers chroma, keeping lightness and hue, until the remaining clipping is
 * imperceptible (preserves hue better than clipping each channel).
 */
public fun toGamut(color: Color, gamut: Gamut = Gamut.Srgb): Color {
    if (isInGamut(color, gamut)) return color
    val space = gamutSpace(gamut)
    val origin = convertColor(color, ColorSpace.Oklch)
    val l = origin[0]
    val result: Color = when {
        l >= 1.0 -> convertColor(Color(space, listOf(1.0, 1.0, 1.0), color.alpha), color.space)
        l <= 0.0 -> convertColor(Color(space, listOf(0.0, 0.0, 0.0), color.alpha), color.space)
        else -> {
            val jnd = 0.02
            val epsilon = 0.0001
            var min = 0.0
            var max = origin[1]
            var minInGamut = true
            var current = origin
            var clipped = clipTo(current, space)
            while (max - min > epsilon) {
                val chroma = (min + max) / 2.0
                current = origin.with(1, chroma)
                if (minInGamut && isInGamut(current, gamut)) {
                    min = chroma
                    continue
                }
                clipped = clipTo(current, space)
                val e = deltaEOk(clipped, current)
                if (e < jnd) {
                    if (jnd - e < epsilon) break
                    minInGamut = false
                    min = chroma
                } else {
                    max = chroma
                }
            }
            convertColor(clipped, color.space)
        }
    }
    return result.copy(alpha = color.alpha)
}

private fun deltaEOk(a: Color, b: Color): Double {
    val x = convertColor(a, ColorSpace.Oklab)
    val y = convertColor(b, ColorSpace.Oklab)
    return sqrt((x[0] - y[0]) * (x[0] - y[0]) + (x[1] - y[1]) * (x[1] - y[1]) + (x[2] - y[2]) * (x[2] - y[2]))
}

/** Distance of two colors in Oklab; about 0.02 is the smallest difference most people notice. */
public fun colorDistance(a: Color, b: Color): Double = deltaEOk(a, b)

/** How the hue is interpolated by [mixColor] in hued spaces. */
public enum class HueInterpolation { Shorter, Longer, Increasing, Decreasing }

/** Options for [mixColor]. */
public data class MixOptions(val space: ColorSpace = ColorSpace.Oklab, val hue: HueInterpolation = HueInterpolation.Shorter)

private fun fixHues(a: Double, b: Double, method: HueInterpolation): Pair<Double, Double> {
    var h1 = ((a % 360.0) + 360.0) % 360.0
    var h2 = ((b % 360.0) + 360.0) % 360.0
    val d = h2 - h1
    when (method) {
        HueInterpolation.Shorter -> if (d > 180.0) h1 += 360.0 else if (d < -180.0) h2 += 360.0
        HueInterpolation.Longer -> if (d > 0.0 && d < 180.0) h1 += 360.0 else if (d > -180.0 && d <= 0.0) h2 += 360.0
        HueInterpolation.Increasing -> if (h2 < h1) h2 += 360.0
        HueInterpolation.Decreasing -> if (h1 < h2) h1 += 360.0
    }
    return h1 to h2
}

/**
 * Mixes [a] and [b] like CSS `color-mix()`; [amount] is the share of [b] (0..1). The default space is Oklab (even
 * perceptual steps); the result is in the mix space. Translucent colors are weighted by alpha, so a transparent color
 * does not darken the other. For hued spaces [MixOptions.hue] picks the path (red to violet in OKLCH at 0.5 gives hue
 * 344.5 `Shorter`, 164.5 `Longer`).
 */
public fun mixColor(a: Color, b: Color, amount: Double, options: MixOptions = MixOptions()): Color {
    val t = amount.coerceIn(0.0, 1.0)
    val space = options.space
    val ca = convertColor(a, space)
    val cb = convertColor(b, space)
    val alpha = ca.alpha * (1 - t) + cb.alpha * t
    val hueIndex = space.hueIndex
    val out = MutableList<Double?>(3) { null }
    for (i in 0..2) {
        val x = ca.coords[i]
        val y = cb.coords[i]
        if (x == null && y == null) continue
        if (i == hueIndex) {
            val h1 = x ?: y!!
            val h2 = y ?: x!!
            val (f, g) = fixHues(h1, h2, options.hue)
            val h = f * (1 - t) + g * t
            out[i] = ((h % 360.0) + 360.0) % 360.0
        } else {
            val v1 = x ?: y!!
            val v2 = y ?: x!!
            val p1 = v1 * ca.alpha
            val p2 = v2 * cb.alpha
            val p = p1 * (1 - t) + p2 * t
            out[i] = if (alpha == 0.0) p else p / alpha
        }
    }
    return Color(space, out, alpha)
}

private fun luminance(color: Color): Double {
    val lin = convertColor(color, ColorSpace.SrgbLinear)
    val r = lin[0].coerceIn(0.0, 1.0)
    val g = lin[1].coerceIn(0.0, 1.0)
    val b = lin[2].coerceIn(0.0, 1.0)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

/**
 * WCAG 2 contrast ratio from 1 to 21; order does not matter and alpha is ignored (blend a translucent color over its
 * background first, with [mixColor] or [compositeOver]). Thresholds: 4.5 normal text, 3 large text.
 */
public fun contrastRatio(a: Color, b: Color): Double {
    val la = luminance(a)
    val lb = luminance(b)
    val hi = maxOf(la, lb)
    val lo = minOf(la, lb)
    return (hi + 0.05) / (lo + 0.05)
}

/** [top] blended over an opaque [background] in sRGB (the usual alpha compositing), result opaque sRGB. */
public fun compositeOver(top: Color, background: Color): Color {
    val t = convertColor(top, ColorSpace.Srgb)
    val b = convertColor(background, ColorSpace.Srgb)
    val a = t.alpha
    return Color(ColorSpace.Srgb, List(3) { t[it] * a + b[it] * (1 - a) }, 1.0)
}

/** True when two colors differ by less than [threshold] (default: just under one noticeable step). */
public fun isSimilarColor(a: Color, b: Color, threshold: Double = 0.02): Boolean = abs(colorDistance(a, b)) < threshold
