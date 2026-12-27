package com.mikepenz.uisdk.core.color

/**
 * Color spaces. Channel ranges: `Srgb`, `SrgbLinear`, `DisplayP3`: 0..1; `Hsl`, `Hsv`: hue in degrees, saturation and
 * lightness/value 0..100; `Hwb`: hue, whiteness and blackness 0..100; `Lab`/`Lch`: lightness 0..100; `Oklab`/`Oklch`:
 * lightness 0..1; hue channels are degrees; `XyzD65`/`XyzD50`: tristimulus values around 0..1.
 */
public enum class ColorSpace(public val css: String) {
    Srgb("srgb"),
    SrgbLinear("srgb-linear"),
    DisplayP3("display-p3"),
    Hsl("hsl"),
    Hwb("hwb"),
    Hsv("hsv"),
    Lab("lab"),
    Lch("lch"),
    Oklab("oklab"),
    Oklch("oklch"),
    XyzD65("xyz-d65"),
    XyzD50("xyz-d50"),
    ;

    /** Whether the third channel (index 2 for lch/oklch, index 0 for hsl/hsv/hwb) is a hue. */
    public val hueIndex: Int
        get() = when (this) {
            Hsl, Hwb, Hsv -> 0
            Lch, Oklch -> 2
            else -> -1
        }
}

/** Output format of [formatColor]: a CSS notation. HSV has no CSS syntax and writes `hsl()`. */
public enum class ColorFormat { Hex, Srgb, SrgbLinear, DisplayP3, Hsl, Hwb, Hsv, Lab, Lch, Oklab, Oklch, XyzD65, XyzD50 }

/** A display gamut. */
public enum class Gamut { Srgb, P3 }

/**
 * A color: its [space], three [coords] in the ranges documented on [ColorSpace] (`null` is a CSS `none` / missing
 * channel, counted as 0 when converting) and an [alpha] from 0 to 1.
 */
public data class Color(val space: ColorSpace, val coords: List<Double?>, val alpha: Double = 1.0) {
    init {
        require(coords.size == 3) { "a color has three channels" }
    }

    /** Channel [index] with missing channels read as 0. */
    public operator fun get(index: Int): Double = coords[index] ?: 0.0

    /** A copy with channel [index] replaced. */
    public fun with(index: Int, value: Double?): Color = copy(coords = coords.toMutableList().also { it[index] = value })

    public companion object {
        /** sRGB color from 0..1 channels. */
        public fun srgb(r: Double, g: Double, b: Double, alpha: Double = 1.0): Color = Color(ColorSpace.Srgb, listOf(r, g, b), alpha)

        /** sRGB color from 0..255 integer channels. */
        public fun rgb(r: Int, g: Int, b: Int, alpha: Double = 1.0): Color = srgb(r / 255.0, g / 255.0, b / 255.0, alpha)

        /** HSL color: hue degrees, saturation and lightness 0..100. */
        public fun hsl(h: Double?, s: Double, l: Double, alpha: Double = 1.0): Color = Color(ColorSpace.Hsl, listOf(h, s, l), alpha)

        /** HSV (HSB) color: hue degrees, saturation and value 0..100. */
        public fun hsv(h: Double?, s: Double, v: Double, alpha: Double = 1.0): Color = Color(ColorSpace.Hsv, listOf(h, s, v), alpha)

        /** OKLCH color: lightness 0..1, chroma, hue degrees. */
        public fun oklch(l: Double, c: Double, h: Double?, alpha: Double = 1.0): Color = Color(ColorSpace.Oklch, listOf(l, c, h), alpha)

        /** Oklab color. */
        public fun oklab(l: Double, a: Double, b: Double, alpha: Double = 1.0): Color = Color(ColorSpace.Oklab, listOf(l, a, b), alpha)

        /** Transparent black, as CSS `transparent`. */
        public val Transparent: Color = srgb(0.0, 0.0, 0.0, 0.0)
    }
}
