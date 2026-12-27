package com.mikepenz.uisdk.core.color

import com.mikepenz.uisdk.core.number.NumberRange

/**
 * One adjustable channel of a color picker: a [space] channel [index] (0..2) or the alpha channel ([index] -1) with
 * its value range, keyboard [step] and whether it is a hue (degrees).
 */
public class ColorChannel(
    public val id: String,
    public val space: ColorSpace,
    public val index: Int,
    public val min: Double,
    public val max: Double,
    public val step: Double,
) {
    /** Whether the channel is a hue angle. */
    public val isHue: Boolean get() = index >= 0 && space.hueIndex == index

    /** Whether this is the alpha channel. */
    public val isAlpha: Boolean get() = index < 0

    /** The channel as a number range for [com.mikepenz.uisdk.core.number.stepBy] (`largeStep` = 10 steps). */
    public val range: NumberRange get() = NumberRange(min, max, step, largeStep = step * 10.0)

    override fun toString(): String = "ColorChannel($id)"

    public companion object {
        /** Alpha, 0..1 in steps of 0.01. */
        public val Alpha: ColorChannel = ColorChannel("alpha", ColorSpace.Srgb, -1, 0.0, 1.0, 0.01)

        /** The three channels of [space]; supported for the picker spaces `Hsv`, `Hsl`, `Srgb`, `Oklch` (others get 0..1 channels). */
        public fun of(space: ColorSpace): List<ColorChannel> = when (space) {
            ColorSpace.Hsv -> listOf(
                ColorChannel("hue", space, 0, 0.0, 360.0, 1.0),
                ColorChannel("saturation", space, 1, 0.0, 100.0, 1.0),
                ColorChannel("brightness", space, 2, 0.0, 100.0, 1.0),
            )
            ColorSpace.Hsl -> listOf(
                ColorChannel("hue", space, 0, 0.0, 360.0, 1.0),
                ColorChannel("saturation", space, 1, 0.0, 100.0, 1.0),
                ColorChannel("lightness", space, 2, 0.0, 100.0, 1.0),
            )
            ColorSpace.Hwb -> listOf(
                ColorChannel("hue", space, 0, 0.0, 360.0, 1.0),
                ColorChannel("whiteness", space, 1, 0.0, 100.0, 1.0),
                ColorChannel("blackness", space, 2, 0.0, 100.0, 1.0),
            )
            ColorSpace.Srgb -> listOf(
                ColorChannel("red", space, 0, 0.0, 1.0, 1.0 / 255.0),
                ColorChannel("green", space, 1, 0.0, 1.0, 1.0 / 255.0),
                ColorChannel("blue", space, 2, 0.0, 1.0, 1.0 / 255.0),
            )
            ColorSpace.Oklch -> listOf(
                ColorChannel("lightness", space, 0, 0.0, 1.0, 0.01),
                ColorChannel("chroma", space, 1, 0.0, 0.4, 0.004),
                ColorChannel("hue", space, 2, 0.0, 360.0, 1.0),
            )
            else -> List(3) { ColorChannel("channel-${it + 1}", space, it, 0.0, 1.0, 0.01) }
        }
    }
}

/** The channel's current value in [color] (converted to the channel's space first; alpha reads [Color.alpha]). */
public fun channelValue(color: Color, channel: ColorChannel): Double =
    if (channel.isAlpha) color.alpha else convertColor(color, channel.space)[channel.index]

/** [color] with [channel] set to [value] (clamped to the channel range), in the channel's space. */
public fun withChannel(color: Color, channel: ColorChannel, value: Double): Color {
    val v = if (value.isNaN()) channel.min else value.coerceIn(channel.min, channel.max)
    if (channel.isAlpha) return color.copy(alpha = v)
    return convertColor(color, channel.space).with(channel.index, v)
}

/** Position 0..1 of the channel value between its minimum and maximum (a slider thumb or area axis position). */
public fun channelFraction(color: Color, channel: ColorChannel): Double {
    val span = channel.max - channel.min
    return if (span <= 0.0) 0.0 else ((channelValue(color, channel) - channel.min) / span).coerceIn(0.0, 1.0)
}

/** [color] with [channel] set to the value at [fraction] (0..1) of its range. */
public fun colorAtChannelFraction(color: Color, channel: ColorChannel, fraction: Double): Color =
    withChannel(color, channel, channel.min + fraction.coerceIn(0.0, 1.0) * (channel.max - channel.min))

/** Position of [color] in a 2-D color area: `first` is x (0 = left), `second` is y (0 = top, which is the channel maximum). */
public fun areaPosition(color: Color, x: ColorChannel, y: ColorChannel): Pair<Double, Double> =
    channelFraction(color, x) to 1.0 - channelFraction(color, y)

/** [color] for a press at area position [fx], [fy] (0..1, y measured from the top). */
public fun colorAtArea(color: Color, x: ColorChannel, y: ColorChannel, fx: Double, fy: Double): Color {
    val withX = colorAtChannelFraction(color, x, fx)
    return colorAtChannelFraction(withX, y, 1.0 - fy)
}
