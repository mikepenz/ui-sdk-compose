package com.mikepenz.uisdk.components.colorpicker

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.focus.FocusRequester
import com.mikepenz.uisdk.compose.change.ChangeReporter
import com.mikepenz.uisdk.compose.change.Revision
import com.mikepenz.uisdk.core.color.Color
import com.mikepenz.uisdk.core.color.ColorChangeDetails
import com.mikepenz.uisdk.core.color.ColorChannel
import com.mikepenz.uisdk.core.color.ColorFormat
import com.mikepenz.uisdk.core.color.ColorPickerMachine
import com.mikepenz.uisdk.core.color.ColorPickerReason
import com.mikepenz.uisdk.core.color.ColorSpace
import com.mikepenz.uisdk.core.color.Gamut
import com.mikepenz.uisdk.core.color.formatColor
import com.mikepenz.uisdk.core.color.parseColor
import com.mikepenz.uisdk.core.interaction.InteractionState

/** State shared by every part of a [ColorPicker]: the CSS [value], the [color] (may leave the gamut during a drag), and the flags. */
public data class ColorPickerState(
    val value: String,
    val color: Color,
    val space: ColorSpace,
    val disabled: Boolean,
    val readOnly: Boolean,
    val required: Boolean,
    val outOfGamut: Boolean,
    val invalid: Boolean = false,
)

/**
 * State of a [ColorPickerAreaScope] area: its channels [x] and [y], the thumb position as fractions (0..1; [yFraction]
 * counts from the bottom, like `--area-y`) and [colorAt], which samples the color under a place of the area
 * (x from the left, y from the top; use it to paint the area, e.g. OKLCH's curved gamut edge).
 */
public data class ColorPickerAreaState(
    val info: ColorPickerState,
    val x: ColorChannel,
    val y: ColorChannel,
    val xFraction: Double,
    val yFraction: Double,
    val dragging: Boolean,
    val colorAt: (fx: Double, fy: Double) -> Color,
)

/**
 * State of a slider: its [channel], the value in human units ([channelValue], e.g. degrees, 0..255, percent) within
 * [min]..[max], the thumb [fraction] (0..1), the [orientation] and [colorAt], which samples the color at a fraction of the track.
 */
public data class ColorPickerSliderState(
    val info: ColorPickerState,
    val channel: ColorChannel,
    val channelValue: Double,
    val min: Double,
    val max: Double,
    val fraction: Double,
    val orientation: Orientation,
    val dragging: Boolean,
    val colorAt: (fraction: Double) -> Color,
)

/** State of a thumb: the [info], the channels it edits and the pointer/keyboard [interaction]. */
public data class ColorPickerThumbState(
    val info: ColorPickerState,
    val channels: List<ColorChannel>,
    val xFraction: Double,
    val yFraction: Double,
    val dragging: Boolean,
    val interaction: InteractionState,
)

/** State of a swatch (the color display). */
public data class ColorPickerSwatchState(val info: ColorPickerState, val value: String)

/** State of a swatch item: [value] as written, its [color] (`null` when unreadable), [selected] when it matches the picker's color. */
public data class ColorPickerSwatchItemState(
    val value: String,
    val color: Color?,
    val selected: Boolean,
    val disabled: Boolean,
    val interaction: InteractionState,
)

/** State of the text input and the channel input: the [info] and the [channel] (`null` for the full text input). */
public data class ColorPickerInputState(val info: ColorPickerState, val channel: ColorChannel?, val interaction: InteractionState)

/** State of the eye dropper part; it is [supported] when the host passed `onRequestEyedropper`. */
public data class ColorPickerEyeDropperState(val info: ColorPickerState, val supported: Boolean, val interaction: InteractionState)

internal data class ColorConfig(
    val space: ColorSpace,
    val gamut: Gamut?,
    val disabled: Boolean,
    val readOnly: Boolean,
)

/** Mutable runtime of a color picker: the core state plus recomposition tick, thumb focus targets and latest callbacks. */
internal class ColorRuntime {
    val api: ColorPickerApi = ColorPickerApi(this)
    val revision: Revision = Revision()
    lateinit var state: ColorPickerMachine
    var config: ColorConfig? = null
    var format: ColorFormat = ColorFormat.Hex
    var reporter: ChangeReporter? = null
    var required: Boolean = false
    var invalid: Boolean = false
    var rtl: Boolean = false
    val thumbs: MutableList<FocusRequester> = mutableListOf()
    val channelThumbs: MutableMap<String, FocusRequester> = HashMap()
    var syncedIn: String? = null
    var syncedOut: String? = null

    var onValueChange: ((String, ColorChangeDetails) -> Unit)? = null
    var onValueCommit: ((String, ColorChangeDetails) -> Unit)? = null
    var eyedropper: (suspend () -> Color?)? = null

    fun formatted(): String = formatColor(state.value, format)

    fun info(): ColorPickerState = ColorPickerState(
        value = formatted(),
        color = state.color,
        space = state.space,
        disabled = state.disabled,
        readOnly = state.readOnly,
        required = required,
        outOfGamut = state.outOfGamut,
        invalid = invalid,
    )

    fun <T> mutate(block: (ColorPickerMachine) -> T): T {
        val result = block(state)
        revision.bump()
        return result
    }

    fun commit(reason: ColorPickerReason, source: com.mikepenz.uisdk.core.change.ChangeSource) {
        onValueCommit?.invoke(formatted(), ColorChangeDetails(reason, source, state.value))
    }

    /** Applies a controlled [value] when it differs from what the state shows (and was not just applied). */
    fun syncValue(value: String) {
        val shown = formatted()
        if (value == shown || (value == syncedIn && shown == syncedOut)) return
        val parsed = parseColor(value) ?: return
        state.syncColor(parsed)
        syncedIn = value
        syncedOut = formatted()
        revision.bump()
    }
}

/** Human-unit scale of [channel]: 255 for sRGB channels, 100 for alpha and OKLCH lightness, otherwise 1. */
internal fun ColorChannel.humanScale(): Double = when {
    isAlpha -> 100.0
    space == ColorSpace.Srgb -> 255.0
    space == ColorSpace.Oklch && index == 0 -> 100.0
    else -> 1.0
}

/** The channels an area edits for [space]: x then y. */
internal fun defaultAreaChannels(space: ColorSpace): Pair<ColorChannel, ColorChannel> {
    val c = ColorChannel.of(space)
    return when (space) {
        ColorSpace.Srgb -> c[0] to c[1]
        ColorSpace.Oklch -> c[1] to c[0]
        else -> c[1] to c[2]
    }
}

/** The channel a slider edits by default for [space]. */
internal fun defaultSliderChannel(space: ColorSpace): ColorChannel {
    val c = ColorChannel.of(space)
    return when (space) {
        ColorSpace.Srgb -> c[2]
        ColorSpace.Oklch -> c[2]
        else -> c[0]
    }
}
