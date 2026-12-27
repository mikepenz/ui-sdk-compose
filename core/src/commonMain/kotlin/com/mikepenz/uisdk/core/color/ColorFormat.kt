package com.mikepenz.uisdk.core.color

import com.mikepenz.uisdk.core.number.Decimal

private fun trimNumber(v: Double, decimals: Int): String {
    val dec = Decimal.of(v).roundedTo(decimals)
    if (dec.isZero) return "0"
    val int = dec.integerPart()
    val frac = dec.fractionPart().trimEnd('0')
    return (if (dec.negative) "-" else "") + int + (if (frac.isEmpty()) "" else ".$frac")
}

/** Decimals that give [precision] significant digits against a channel whose largest magnitude is [range]. */
private fun decimalsFor(range: Double, precision: Int): Int {
    var digits = 1
    var r = range
    while (r >= 10.0) {
        r /= 10.0
        digits++
    }
    return (precision - digits).coerceAtLeast(0)
}

private fun num(value: Double?, range: Double, precision: Int): String = if (value == null) "none" else trimNumber(value, decimalsFor(range, precision))

private fun alphaSuffix(alpha: Double, precision: Int): String = if (alpha >= 1.0) "" else " / ${trimNumber(alpha.coerceIn(0.0, 1.0), decimalsFor(1.0, precision))}"

private val SRGB_ONLY = setOf(ColorFormat.Hex, ColorFormat.Srgb, ColorFormat.Hsl, ColorFormat.Hwb, ColorFormat.Hsv)

private fun spaceOf(format: ColorFormat): ColorSpace = when (format) {
    ColorFormat.Hex, ColorFormat.Srgb -> ColorSpace.Srgb
    ColorFormat.SrgbLinear -> ColorSpace.SrgbLinear
    ColorFormat.DisplayP3 -> ColorSpace.DisplayP3
    ColorFormat.Hsl, ColorFormat.Hsv -> ColorSpace.Hsl
    ColorFormat.Hwb -> ColorSpace.Hwb
    ColorFormat.Lab -> ColorSpace.Lab
    ColorFormat.Lch -> ColorSpace.Lch
    ColorFormat.Oklab -> ColorSpace.Oklab
    ColorFormat.Oklch -> ColorSpace.Oklch
    ColorFormat.XyzD65 -> ColorSpace.XyzD65
    ColorFormat.XyzD50 -> ColorSpace.XyzD50
}

private fun formatOf(space: ColorSpace): ColorFormat = when (space) {
    ColorSpace.Srgb -> ColorFormat.Srgb
    ColorSpace.SrgbLinear -> ColorFormat.SrgbLinear
    ColorSpace.DisplayP3 -> ColorFormat.DisplayP3
    ColorSpace.Hsl -> ColorFormat.Hsl
    ColorSpace.Hsv -> ColorFormat.Hsv
    ColorSpace.Hwb -> ColorFormat.Hwb
    ColorSpace.Lab -> ColorFormat.Lab
    ColorSpace.Lch -> ColorFormat.Lch
    ColorSpace.Oklab -> ColorFormat.Oklab
    ColorSpace.Oklch -> ColorFormat.Oklch
    ColorSpace.XyzD65 -> ColorFormat.XyzD65
    ColorSpace.XyzD50 -> ColorFormat.XyzD50
}

private fun clipSrgb(color: Color): Color {
    val rgb = convertColor(color, ColorSpace.Srgb)
    return rgb.copy(coords = rgb.coords.map { it?.coerceIn(0.0, 1.0) }, alpha = color.alpha.coerceIn(0.0, 1.0))
}

private fun byteOf(v: Double): Int = Decimal.of(v.coerceIn(0.0, 1.0) * 255.0).roundedTo(0).toDouble().toInt()

/**
 * Writes [color] as a CSS string. [format] defaults to the color's own space.
 *
 * `Srgb` writes `rgb()`, spaces without their own CSS function write `color()`, HSV (no CSS syntax) writes `hsl()`.
 * Alpha below 1 goes after a slash (hex: a fourth byte). [precision] is the number of significant digits per
 * channel counted against its range (default 5: `rgb()` gets two decimals, OKLCH lightness four). `Hex`, `Srgb`,
 * `Hsl`, `Hsv` and `Hwb` can only hold sRGB: wider colors are clipped (run [toGamut] first to stay closer).
 */
public fun formatColor(color: Color, format: ColorFormat? = null, precision: Int = 5): String {
    val target = format ?: formatOf(color.space)
    val space = spaceOf(target)
    val out: Color = when {
        target in SRGB_ONLY -> {
            val inGamut = color.space == space && isInGamut(color, Gamut.Srgb)
            if (inGamut) color else convertColor(clipSrgb(color), space)
        }
        else -> convertColor(color, space)
    }
    val alpha = out.alpha.coerceIn(0.0, 1.0)
    val a = alphaSuffix(alpha, precision)
    return when (target) {
        ColorFormat.Hex -> {
            val rgb = convertColor(out, ColorSpace.Srgb)
            val bytes = listOf(byteOf(rgb[0]), byteOf(rgb[1]), byteOf(rgb[2])) + if (alpha < 1.0) listOf(byteOf(alpha)) else emptyList()
            "#" + bytes.joinToString("") { it.toString(16).padStart(2, '0') }
        }
        ColorFormat.Srgb -> {
            val c = out.coords
            "rgb(${num(c[0]?.times(255.0), 255.0, precision)} ${num(c[1]?.times(255.0), 255.0, precision)} ${num(c[2]?.times(255.0), 255.0, precision)}$a)"
        }
        ColorFormat.Hsl, ColorFormat.Hsv -> "hsl(${num(out.coords[0], 360.0, precision)} ${num(out.coords[1], 100.0, precision)}% ${num(out.coords[2], 100.0, precision)}%$a)"
        ColorFormat.Hwb -> "hwb(${num(out.coords[0], 360.0, precision)} ${num(out.coords[1], 100.0, precision)}% ${num(out.coords[2], 100.0, precision)}%$a)"
        ColorFormat.Lab -> "lab(${num(out.coords[0], 100.0, precision)} ${num(out.coords[1], 125.0, precision)} ${num(out.coords[2], 125.0, precision)}$a)"
        ColorFormat.Lch -> "lch(${num(out.coords[0], 100.0, precision)} ${num(out.coords[1], 150.0, precision)} ${num(out.coords[2], 360.0, precision)}$a)"
        ColorFormat.Oklab -> "oklab(${num(out.coords[0], 1.0, precision)} ${num(out.coords[1], 1.0, precision)} ${num(out.coords[2], 1.0, precision)}$a)"
        ColorFormat.Oklch -> "oklch(${num(out.coords[0], 1.0, precision)} ${num(out.coords[1], 1.0, precision)} ${num(out.coords[2], 360.0, precision)}$a)"
        ColorFormat.SrgbLinear, ColorFormat.DisplayP3, ColorFormat.XyzD65, ColorFormat.XyzD50 ->
            "color(${out.space.css} ${out.coords.joinToString(" ") { num(it, 1.0, precision) }}$a)"
    }
}
