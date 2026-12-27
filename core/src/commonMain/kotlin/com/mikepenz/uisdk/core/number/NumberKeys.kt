package com.mikepenz.uisdk.core.number

/** Keys that move a numeric value. */
public enum class StepKey { ArrowUp, ArrowDown, ArrowLeft, ArrowRight, PageUp, PageDown, Home, End }

/** A keyboard event reduced to what [stepFromKey] needs. [composing] is true while an input method is composing text. */
public data class StepKeyEvent(
    val key: StepKey,
    val shift: Boolean = false,
    val alt: Boolean = false,
    val composing: Boolean = false,
)

/** Which arrow keys a control reacts to. */
public enum class StepArrows {
    /** All four arrows. */
    All,

    /** Only Up/Down (Left/Right stay with the text caret, as in a number field). */
    Vertical,

    /** Only Left/Right (Up/Down stay with the page). */
    Horizontal,
}

/** Reading direction of a horizontal control. */
public enum class StepLayout { Ltr, Rtl }

/**
 * Converts a key event into a move, or `null` when the key is not a move (ui-sdk `stepFromKey`).
 * Up/Right step up, Down/Left step down; Shift and Page keys use the large step, Alt the small one; Home/End are
 * bounds. [layout] `Rtl` flips Left/Right. While composing, returns `null`.
 */
public fun stepFromKey(
    event: StepKeyEvent,
    arrows: StepArrows = StepArrows.All,
    layout: StepLayout = StepLayout.Ltr,
): StepMove? {
    if (event.composing) return null
    val size = when {
        event.shift -> StepSize.Large
        event.alt -> StepSize.Small
        else -> StepSize.Normal
    }
    val vertical = arrows != StepArrows.Horizontal
    val horizontal = arrows != StepArrows.Vertical
    val rtl = layout == StepLayout.Rtl
    return when (event.key) {
        StepKey.ArrowUp -> if (vertical) StepMove.Step(StepDirection.Up, size) else null
        StepKey.ArrowDown -> if (vertical) StepMove.Step(StepDirection.Down, size) else null
        StepKey.ArrowRight -> if (horizontal) StepMove.Step(if (rtl) StepDirection.Down else StepDirection.Up, size) else null
        StepKey.ArrowLeft -> if (horizontal) StepMove.Step(if (rtl) StepDirection.Up else StepDirection.Down, size) else null
        StepKey.PageUp -> StepMove.Step(StepDirection.Up, StepSize.Large)
        StepKey.PageDown -> StepMove.Step(StepDirection.Down, StepSize.Large)
        StepKey.Home -> StepMove.Bound(BoundEnd.Min)
        StepKey.End -> StepMove.Bound(BoundEnd.Max)
    }
}

/** Applies [move] to [value] within [range]; [snap] works as in [scrubTo]. Bounds go to `min`/[maxOnGrid]. */
public fun stepBy(value: Double, move: StepMove, range: NumberRange, snap: Boolean = true): Double = when (move) {
    is StepMove.Bound -> when (move.end) {
        BoundEnd.Min -> if (range.min.isFinite()) range.min else value
        BoundEnd.Max -> if (range.max.isFinite()) maxOnGrid(range) else value
    }
    is StepMove.Step -> {
        val amount = range.amountOf(move.size)
        // A step finer than the grid (small step) leaves the grid: only bounds and float noise apply.
        val effective = if (amount < range.step) range.copy(step = 0.0, max = maxOnGrid(range)) else range
        val base = if (effective.step > 0.0) scrubTo(value, effective, snap = false).value else clamp(value, effective.min, effective.max)
        val sign = if (move.direction == StepDirection.Up) 1.0 else -1.0
        val precision = maxOf(decimalsOf(base), decimalsOf(amount))
        scrubTo(roundTo(base + sign * amount, precision), effective, snap).value
    }
}
