package com.mikepenz.uisdk.core.number

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.abs

/** Why a [SliderMachine] value changed (ui-sdk Slider reasons). */
public enum class SliderReason : ChangeReason {
    TrackPress,
    Drag,
    StepKey,
    AccessibilityAdjust,
    Reset,
    Restore,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** Where the thumb sits relative to the track ends. */
public enum class ThumbAlignment {
    /** The thumb centre reaches the track ends (thumb overflows). */
    Center,

    /** The thumb stays inside the track: at 0 its edge touches the start, at 1 the end. */
    Edge,
}

/** Pixel offset of a thumb's *centre* along a track for [fraction] (0..1, already direction-adjusted). */
public fun thumbPosition(fraction: Double, trackSize: Double, thumbSize: Double, alignment: ThumbAlignment = ThumbAlignment.Center): Double {
    val f = fraction.coerceIn(0.0, 1.0)
    return when (alignment) {
        ThumbAlignment.Center -> f * trackSize
        ThumbAlignment.Edge -> thumbSize / 2.0 + f * (trackSize - thumbSize)
    }
}

/** Inverse of [thumbPosition]: the fraction (0..1) a pointer at [position] along the track stands for. */
public fun fractionAtPosition(position: Double, trackSize: Double, thumbSize: Double, alignment: ThumbAlignment = ThumbAlignment.Center): Double {
    val usable = if (alignment == ThumbAlignment.Edge) trackSize - thumbSize else trackSize
    if (usable <= 0.0) return 0.0
    val offset = if (alignment == ThumbAlignment.Edge) position - thumbSize / 2.0 else position
    return (offset / usable).coerceIn(0.0, 1.0)
}

/**
 * Pure model of the Slider, single or range (several thumbs).
 *
 * Positions are *fractions along the track* (0 = start end, 1 = far end). With [reverse] (RTL horizontal, or a vertical
 * slider drawn bottom-up) the value minimum sits at fraction 1. Thumbs never cross: each thumb is limited by its
 * neighbours plus `minStepsBetweenThumbs` steps. Values always lie on the step grid.
 *
 * [onValueChange] receives the new values, the index of the thumb that moved and the details; callback first,
 * then state (cancel refuses the change).
 */
public class SliderMachine internal constructor(
    public val range: NumberRange,
    initialValues: List<Double>,
    public val minStepsBetweenThumbs: Int = 0,
    public val reverse: Boolean = false,
    public val scale: NumberScale = NumberScale.Linear,
    public val layout: StepLayout = StepLayout.Ltr,
    public val disabled: Boolean = false,
    public val readOnly: Boolean = false,
    private val onValueChange: (List<Double>, Int, ChangeDetails<SliderReason>) -> Unit = { _, _, _ -> },
    private val onValueCommit: (List<Double>, ChangeDetails<SliderReason>) -> Unit = { _, _ -> },
) {
    init {
        require(initialValues.isNotEmpty()) { "a slider needs at least one thumb" }
        require(minStepsBetweenThumbs >= 0) { "minStepsBetweenThumbs must be >= 0" }
    }

    /** Minimum distance between neighbouring thumbs, in value units. */
    public val minGap: Double = if (range.step > 0.0) minStepsBetweenThumbs * range.step else 0.0

    /** Current values, one per thumb, ascending. */
    public var values: List<Double> = normalize(initialValues)
        private set

    /** True while a thumb is being dragged. */
    public var dragging: Boolean = false
        private set

    /** Index of the thumb being dragged, or the one last interacted with. */
    public var activeThumb: Int = 0
        private set

    private var dragStart: List<Double>? = null

    /** Number of thumbs. */
    public val thumbCount: Int get() = values.size

    /** Whether the slider has more than one thumb. */
    public val isRange: Boolean get() = values.size > 1

    private val interactive: Boolean get() = !disabled && !readOnly

    private fun normalize(raw: List<Double>): List<Double> {
        val sorted = raw.map { scrubTo(it, range, snap = false).value }.sorted().toMutableList()
        for (i in 1 until sorted.size) {
            if (sorted[i] < sorted[i - 1] + minGap) sorted[i] = minOf(sorted[i - 1] + minGap, range.max)
        }
        return sorted.map { scrubTo(it, range, snap = false).value }
    }

    /** Lower bound a thumb may reach given its left neighbour and the gap. */
    public fun lowerBound(thumb: Int): Double = if (thumb == 0) range.min else values[thumb - 1] + minGap

    /** Upper bound a thumb may reach given its right neighbour and the gap (the top bound is the last grid value). */
    public fun upperBound(thumb: Int): Double = if (thumb == values.lastIndex) maxOnGrid(range) else values[thumb + 1] - minGap

    /** Position (0..1 along the track) of [value]; honours [scale] and [reverse]. */
    public fun fractionForValue(value: Double): Double {
        val f = fractionOf(value, range, scale)
        return if (reverse) roundTo(1.0 - f, 12) else f
    }

    /** The (unsnapped) value at track [fraction]; inverse of [fractionForValue]. */
    public fun valueForFraction(fraction: Double): Double = valueAt(if (reverse) 1.0 - fraction else fraction, range, scale)

    /** Track fraction of thumb [thumb]. */
    public fun fraction(thumb: Int): Double = fractionForValue(values[thumb])

    /** Percentage (0..100) of thumb [thumb] along the track. */
    public fun percent(thumb: Int): Double = fraction(thumb) * 100.0

    /** Start of the filled indicator along the track (0..1): `0` for a single thumb, the first thumb for a range. */
    public val indicatorStart: Double
        get() = if (isRange) minOf(fraction(0), fraction(values.lastIndex)) else if (reverse) fraction(0) else 0.0

    /** End of the filled indicator along the track (0..1). */
    public val indicatorEnd: Double
        get() = if (isRange) maxOf(fraction(0), fraction(values.lastIndex)) else if (reverse) 1.0 else fraction(0)

    /** The thumb a press at [fraction] would move: the nearest; for stacked thumbs, the outermost on the pressed side. */
    public fun nearestThumb(fraction: Double): Int {
        val target = valueForFraction(fraction)
        var best = 0
        var bestDistance = Double.POSITIVE_INFINITY
        for (i in values.indices) {
            val d = abs(values[i] - target)
            if (d < bestDistance - 1e-12) {
                best = i
                bestDistance = d
            } else if (abs(d - bestDistance) <= 1e-12) {
                best = if (target < values[i]) minOf(best, i) else i
            }
        }
        return best
    }

    private fun commitValues(newValues: List<Double>, thumb: Int, reason: SliderReason, source: ChangeSource): Boolean {
        if (newValues == values) return false
        val details = ChangeDetails(reason, source)
        onValueChange(newValues, thumb, details)
        if (details.canceled) return false
        values = newValues
        return true
    }

    /** Moves [thumb] to [raw] (snapped to the grid, limited by neighbours). Returns whether the values changed. */
    public fun setThumb(thumb: Int, raw: Double, reason: SliderReason = SliderReason.Imperative, source: ChangeSource = ChangeSource.Programmatic): Boolean {
        if (!interactive || thumb !in values.indices) return false
        val snapped = scrubTo(raw, range, snap = true).value
        val limited = clamp(snapped, lowerBound(thumb), upperBound(thumb))
        val next = values.toMutableList().also { it[thumb] = limited }
        activeThumb = thumb
        return commitValues(next, thumb, reason, source)
    }

    /** Replaces all values (sorted, snapped, gap enforced). Returns whether anything changed. */
    public fun setValues(newValues: List<Double>, reason: SliderReason = SliderReason.Imperative): Boolean {
        if (!interactive || newValues.size != values.size) return false
        return commitValues(normalize(newValues), activeThumb, reason, ChangeSource.Programmatic)
    }

    /** Controlled values from outside (no callback). */
    public fun syncValues(newValues: List<Double>) {
        if (newValues.size == values.size) values = normalize(newValues)
    }

    /**
     * A press on the track at [fraction]: moves the nearest thumb there and starts a drag on it. Returns the thumb.
     */
    public fun pressAt(fraction: Double, source: ChangeSource = ChangeSource.Mouse): Int {
        val thumb = nearestThumb(fraction)
        if (!interactive) return thumb
        dragStart = values
        dragging = true
        setThumb(thumb, valueForFraction(fraction), SliderReason.TrackPress, source)
        activeThumb = thumb
        return thumb
    }

    /** Starts dragging [thumb] (press on the thumb itself). */
    public fun startDrag(thumb: Int) {
        if (!interactive || thumb !in values.indices) return
        dragStart = values
        dragging = true
        activeThumb = thumb
    }

    /** Drag the active thumb to track [fraction]. */
    public fun dragTo(fraction: Double, source: ChangeSource = ChangeSource.Mouse): Boolean {
        if (!dragging) return false
        return setThumb(activeThumb, valueForFraction(fraction), SliderReason.Drag, source)
    }

    /** Ends the drag and fires `onValueCommit`. */
    public fun endDrag(source: ChangeSource = ChangeSource.Mouse) {
        if (!dragging) return
        dragging = false
        dragStart = null
        onValueCommit(values, ChangeDetails(SliderReason.Drag, source))
    }

    /** Escape during a drag: restores the values from before the drag and ends it without a commit. */
    public fun cancelDrag(): Boolean {
        val start = dragStart ?: return false
        dragging = false
        dragStart = null
        return commitValues(start, activeThumb, SliderReason.Drag, ChangeSource.Keyboard)
    }

    /**
     * Keyboard on thumb [thumb]: arrows step (RTL reverses horizontal), PageUp/Down or Shift+arrow large step,
     * Home/End go to the thumb's bounds. Returns whether the key was handled.
     */
    public fun onKey(thumb: Int, event: StepKeyEvent): Boolean {
        val move = stepFromKey(event, StepArrows.All, layout) ?: return false
        if (!interactive || thumb !in values.indices) return true
        val target = when (move) {
            is StepMove.Bound -> if (move.end == BoundEnd.Min) lowerBound(thumb) else upperBound(thumb)
            is StepMove.Step -> stepBy(values[thumb], move, range, snap = true)
        }
        setThumb(thumb, target, SliderReason.StepKey, ChangeSource.Keyboard)
        onValueCommit(values, ChangeDetails(SliderReason.StepKey, ChangeSource.Keyboard))
        return true
    }

    /** Assistive-technology adjust (`increment`/`decrement` actions) by [steps] steps. */
    public fun adjust(thumb: Int, steps: Int): Boolean {
        if (!interactive || thumb !in values.indices) return false
        return setThumb(thumb, stepValue(values[thumb], steps, range), SliderReason.AccessibilityAdjust, ChangeSource.Virtual)
    }

    /** Form reset (reason `Reset`). */
    public fun reset(defaultValues: List<Double>): Boolean = if (defaultValues.size == values.size) commitValues(normalize(defaultValues), activeThumb, SliderReason.Reset, ChangeSource.Programmatic) else false

    /** Browser restore (reason `Restore`). */
    public fun restore(restored: List<Double>): Boolean = if (restored.size == values.size) commitValues(normalize(restored), activeThumb, SliderReason.Restore, ChangeSource.Programmatic) else false

    /** Text for the slider value (`"20 – 80"` with an en dash for ranges). */
    public fun valueText(symbols: NumberSymbols = NumberSymbols.Default, options: NumberFormatOptions = NumberFormatOptions()): String =
        if (isRange) values.joinToString(" \u2013 ") { formatNumber(it, symbols, options) } else formatNumber(values[0], symbols, options)
}

/** A new [SliderMachine]; the parameters are those it documents. */
public fun createSlider(
    range: NumberRange,
    initialValues: List<Double>,
    minStepsBetweenThumbs: Int = 0,
    reverse: Boolean = false,
    scale: NumberScale = NumberScale.Linear,
    layout: StepLayout = StepLayout.Ltr,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    onValueChange: (List<Double>, Int, ChangeDetails<SliderReason>) -> Unit = { _, _, _ -> },
    onValueCommit: (List<Double>, ChangeDetails<SliderReason>) -> Unit = { _, _ -> },
): SliderMachine = SliderMachine(range, initialValues, minStepsBetweenThumbs, reverse, scale, layout, disabled, readOnly, onValueChange, onValueCommit)
