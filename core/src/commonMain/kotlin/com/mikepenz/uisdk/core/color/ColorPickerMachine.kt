package com.mikepenz.uisdk.core.color

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.layer.ChangeReason
import com.mikepenz.uisdk.core.number.BoundEnd
import com.mikepenz.uisdk.core.number.StepDirection
import com.mikepenz.uisdk.core.number.StepKey
import com.mikepenz.uisdk.core.number.StepKeyEvent
import com.mikepenz.uisdk.core.number.StepMove
import com.mikepenz.uisdk.core.number.StepSize
import com.mikepenz.uisdk.core.number.stepBy
import com.mikepenz.uisdk.core.number.stepFromKey

/** [ChangeDetails] of a color picker: [color] is the new color (ui-sdk `details.color`). */
public class ColorChangeDetails(
    reason: ColorPickerReason,
    source: ChangeSource,
    public val color: Color,
) : ChangeDetails<ColorPickerReason>(reason, source)

/** Why a [ColorPickerMachine] value changed (ui-sdk Color Picker reasons). */
public enum class ColorPickerReason : ChangeReason {
    TrackPress,
    Drag,
    StepKey,
    InputCommit,
    ItemPress,
    EyeDropperPick,
    Reset,
    Restore,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/**
 * Pure model of the Color Picker: one color held in the working [space] (`Hsv`, `Hsl`, `Srgb` or `Oklch`), edited
 * through area, slider, text and swatch interactions.
 *
 * - Channels are written in the working space, so dragging to grey and back keeps the hue (a color parsed from
 *   another space whose hue is missing reuses the last known hue).
 * - Keyboard (area and slider): arrows step, Shift ×10, PageUp/PageDown a tenth of the range, Home/End min/max.
 * - [outOfGamut] reports a color outside [gamut] (OKLCH can leave sRGB); [valueText] clips like CSS would.
 *
 * Callback first, then state: cancelling refuses the change.
 */
public class ColorPickerMachine internal constructor(
    initial: Color,
    public val space: ColorSpace = ColorSpace.Hsv,
    public val gamut: Gamut? = Gamut.Srgb,
    public val disabled: Boolean = false,
    public val readOnly: Boolean = false,
    private val onValueChange: (Color, ColorChangeDetails) -> Unit = { _, _ -> },
    private val onValueCommit: (Color, ColorChangeDetails) -> Unit = { _, _ -> },
) {
    /** The three channels of the working [space]. */
    public val channels: List<ColorChannel> = ColorChannel.of(space)

    private var hueMemory: Double = 0.0

    /** The current color, in the working space with every channel set. */
    public var color: Color = normalize(initial)
        private set

    /** True while an area or slider drag is in progress. */
    public var dragging: Boolean = false
        private set

    /** [color] held inside [gamut]: what [onValueChange] reports and [valueText] writes. A drag leaves [color] past the edge until it ends. */
    public val value: Color get() = inside(color)

    private fun inside(color: Color): Color =
        if (gamut == null || isInGamut(color, gamut)) color else normalize(toGamut(color, gamut))

    /** The color is outside [gamut] (always false when [gamut] is `null`). */
    public val outOfGamut: Boolean get() = gamut != null && !isInGamut(color, gamut)

    private val interactive: Boolean get() = !disabled && !readOnly

    private fun normalize(input: Color): Color {
        val converted = convertColor(input, space)
        val hueIndex = space.hueIndex
        val coords = converted.coords.mapIndexed { i, v ->
            when {
                v != null -> v
                i == hueIndex -> hueMemory
                else -> 0.0
            }
        }
        if (hueIndex >= 0) hueMemory = coords[hueIndex]
        return converted.copy(coords = coords, alpha = input.alpha.coerceIn(0.0, 1.0))
    }

    private fun write(next: Color, reason: ColorPickerReason, source: ChangeSource): Boolean {
        if (!interactive) return false
        val normalized = normalize(next)
        val mapped = inside(normalized)
        val next = if (dragging) normalized else mapped
        if (next == color) return false
        if (mapped != value) {
            val details = ColorChangeDetails(reason, source, mapped)
            onValueChange(mapped, details)
            if (details.canceled) return false
        }
        color = next
        return true
    }

    /** CSS text of the current color in [format] (default: the working space), gamut-mapped for sRGB-only formats. */
    public fun valueText(format: ColorFormat? = null, precision: Int = 5): String = formatColor(value, format, precision)

    /** Controlled value from outside (no callback). */
    public fun syncColor(value: Color) {
        color = normalize(value)
    }

    /** Sets one channel (reason `StepKey` unless given). */
    public fun setChannel(channel: ColorChannel, value: Double, reason: ColorPickerReason = ColorPickerReason.Imperative, source: ChangeSource = ChangeSource.Programmatic): Boolean =
        write(withChannel(color, channel, value), reason, source)

    /** Slider press or drag at [fraction] (0..1 along the track, minimum first). */
    public fun pressSlider(channel: ColorChannel, fraction: Double, drag: Boolean = false, source: ChangeSource = ChangeSource.Mouse): Boolean {
        if (!drag) startDrag()
        return write(colorAtChannelFraction(color, channel, fraction), if (drag) ColorPickerReason.Drag else ColorPickerReason.TrackPress, source)
    }

    /** Area press or drag at [fx], [fy] (0..1; y from the top). */
    public fun pressArea(x: ColorChannel, y: ColorChannel, fx: Double, fy: Double, drag: Boolean = false, source: ChangeSource = ChangeSource.Mouse): Boolean {
        if (!drag) startDrag()
        return write(colorAtArea(color, x, y, fx, fy), if (drag) ColorPickerReason.Drag else ColorPickerReason.TrackPress, source)
    }

    private fun startDrag() {
        if (interactive) dragging = true
    }

    /** Ends a drag and fires `onValueCommit`. */
    public fun endDrag(source: ChangeSource = ChangeSource.Mouse) {
        if (!dragging) return
        dragging = false
        color = value
        onValueCommit(color, ColorChangeDetails(ColorPickerReason.Drag, source, value))
    }

    private fun stepChannel(channel: ColorChannel, event: StepKeyEvent): Boolean {
        val move = stepFromKey(event) ?: return false
        if (!interactive) return true
        val current = channelValue(color, channel)
        val range = channel.range
        val next = when {
            move is StepMove.Step && event.key.let { it == StepKey.PageUp || it == StepKey.PageDown } ->
                stepBy(current, StepMove.Step(move.direction, StepSize.Large), range.copy(largeStep = (channel.max - channel.min) / 10.0))
            move is StepMove.Step -> stepBy(current, StepMove.Step(move.direction, if (event.shift) StepSize.Large else StepSize.Normal), range)
            else -> stepBy(current, move, range)
        }
        write(withChannel(color, channel, next), ColorPickerReason.StepKey, ChangeSource.Keyboard)
        onValueCommit(color, ColorChangeDetails(ColorPickerReason.StepKey, ChangeSource.Keyboard, value))
        return true
    }

    /**
     * Keyboard on a slider thumb of [channel]: Up/Right increase, Down/Left decrease (Shift ×10), PageUp/PageDown a
     * tenth of the range, Home/End min/max. Returns whether the key was handled.
     */
    public fun onSliderKey(channel: ColorChannel, event: StepKeyEvent): Boolean = stepChannel(channel, event)

    /**
     * Keyboard on the area thumb: Left/Right move [x], Up/Down move [y]; Page keys and Home/End act on [y].
     */
    public fun onAreaKey(x: ColorChannel, y: ColorChannel, event: StepKeyEvent): Boolean = when (event.key) {
        StepKey.ArrowLeft, StepKey.ArrowRight -> stepChannel(x, event)
        else -> stepChannel(y, event)
    }

    /**
     * Text commit (Enter or blur) of any CSS color. Returns whether the text was a color; unparseable text leaves the
     * color alone (the caller resets the text, as Escape does).
     */
    public fun commitText(text: String): Boolean {
        val parsed = parseColor(text) ?: return false
        write(parsed, ColorPickerReason.InputCommit, ChangeSource.Keyboard)
        onValueCommit(color, ColorChangeDetails(ColorPickerReason.InputCommit, ChangeSource.Keyboard, value))
        return true
    }

    /** A swatch was pressed. */
    public fun selectSwatch(swatch: Color): Boolean = writeAndCommit(swatch, ColorPickerReason.ItemPress)

    /** The eye dropper picked [picked]. */
    public fun pickWithEyeDropper(picked: Color): Boolean = writeAndCommit(picked, ColorPickerReason.EyeDropperPick)

    private fun writeAndCommit(next: Color, reason: ColorPickerReason): Boolean {
        if (!write(next, reason, ChangeSource.Mouse)) return false
        onValueCommit(color, ColorChangeDetails(reason, ChangeSource.Mouse, value))
        return true
    }

    /** Programmatic change. */
    public fun setColor(value: Color): Boolean = setColor(value, ColorPickerReason.Imperative)

    /** Like [setColor] reporting [reason]. */
    public fun setColor(value: Color, reason: ColorPickerReason): Boolean = write(value, reason, ChangeSource.Programmatic)

    /** Form reset. */
    public fun reset(default: Color): Boolean = write(default, ColorPickerReason.Reset, ChangeSource.Programmatic)

    /** Browser restore. */
    public fun restore(restored: Color): Boolean = write(restored, ColorPickerReason.Restore, ChangeSource.Programmatic)

    /** Assistive-technology adjust: steps [channel] by [steps] (negative steps down). */
    public fun adjust(channel: ColorChannel, steps: Int): Boolean {
        val direction = if (steps >= 0) StepDirection.Up else StepDirection.Down
        var value = channelValue(color, channel)
        repeat(kotlin.math.abs(steps)) { value = stepBy(value, StepMove.Step(direction, StepSize.Normal), channel.range) }
        return setChannel(channel, value, ColorPickerReason.StepKey, ChangeSource.Virtual)
    }

    /** Jumps a channel to its [end] bound. */
    public fun toBound(channel: ColorChannel, end: BoundEnd): Boolean =
        setChannel(channel, if (end == BoundEnd.Min) channel.min else channel.max, ColorPickerReason.StepKey, ChangeSource.Keyboard)
}

/** A new [ColorPickerMachine]; the parameters are those it documents. */
public fun createColorPicker(
    initial: Color,
    space: ColorSpace = ColorSpace.Hsv,
    gamut: Gamut? = Gamut.Srgb,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    onValueChange: (Color, ColorChangeDetails) -> Unit = { _, _ -> },
    onValueCommit: (Color, ColorChangeDetails) -> Unit = { _, _ -> },
): ColorPickerMachine = ColorPickerMachine(initial, space, gamut, disabled, readOnly, onValueChange, onValueCommit)
