package com.mikepenz.uisdk.core.rating

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.layer.ChangeReason
import com.mikepenz.uisdk.core.number.decimalsOf
import com.mikepenz.uisdk.core.number.formatNumber
import com.mikepenz.uisdk.core.number.roundTo

/** Why a [RatingMachine] value changed. */
public enum class RatingReason : ChangeReason {
    ItemPress,
    ListNavigation,
    Reset,
    Restore,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** Keys the rating group handles. */
public enum class RatingKey { ArrowRight, ArrowUp, ArrowLeft, ArrowDown, Space, Home, End }

/**
 * What a star renders: [fill] 0..1 is how much of it the shown score covers; [checked] marks the star the score
 * ends in; [highlighted] marks stars reached by a hover preview.
 */
public data class RatingItemFill(
    val index: Int,
    val fill: Double,
    val checked: Boolean,
    val highlighted: Boolean,
    val disabled: Boolean,
    val readOnly: Boolean,
) {
    /** `data-filled`: covered completely. */
    val filled: Boolean get() = fill >= 1.0

    /** `data-partial`: the score ends part-way through. */
    val partial: Boolean get() = fill > 0.0 && fill < 1.0
}

/** Default accessible name of a score: `1 star`, `3 stars`, `2.5 stars`. */
public fun defaultRatingLabel(value: Double, max: Int): String {
    val text = formatNumber(value)
    return if (value == 1.0) "$text star" else "$text stars"
}

/**
 * Pure model of the Rating (a WAI-ARIA radio group of stars).
 *
 * - [step] is the smallest change as a fraction of a star (`0.5` = half stars); scores are `step, 2*step ... max`.
 * - Arrow keys move to the next/previous score and check it, stopping at the ends unless [loop].
 * - Space checks the focused score; on the checked score of a [deselectable] rating it clears to `null`. Pressing the
 *   checked score with `deselectable` also clears. Enter is left to the form.
 * - Hover preview ([hover]) shows the pointer's score as `highlighted` until [leave]; touch taps select immediately.
 * - A [readOnly] rating displays any score (e.g. an average of 4.2) and ignores changes.
 *
 * Callback first, then state; `cancel()` keeps the current score.
 */
public class RatingMachine internal constructor(
    public val max: Int = 5,
    public val step: Double = 1.0,
    initialValue: Double? = null,
    public val deselectable: Boolean = false,
    public val disabled: Boolean = false,
    public val readOnly: Boolean = false,
    public val loop: Boolean = false,
    public val previewOnHover: Boolean = true,
    private val onValueChange: (Double?, ChangeDetails<RatingReason>) -> Unit = { _, _ -> },
) {
    init {
        require(max >= 1) { "max must be >= 1" }
        require(step > 0.0 && step <= 1.0) { "step must be in (0, 1]" }
    }

    private val precision: Int = decimalsOf(step)

    /** Every selectable score in ascending order. */
    public val scores: List<Double> =
        generateSequence(1) { it + 1 }.map { roundTo(it * step, precision) }.takeWhile { it <= max + 1e-9 }.toList()

    /** The score, `null` when nothing is rated. A read-only rating may hold any number in `0..max`. */
    public var value: Double? = initialValue?.coerceIn(0.0, max.toDouble())
        private set

    /** The hover-previewed score, `null` when no preview is active. */
    public var highlighted: Double? = null
        private set

    /** The score that holds roving focus (the checked one, else the first). */
    public var focusedScore: Double = value?.takeIf { it > 0.0 }?.let { nearestScore(it) } ?: scores.first()
        private set

    private val interactive: Boolean get() = !disabled && !readOnly

    private fun nearestScore(v: Double): Double = scores.minByOrNull { kotlin.math.abs(it - v) } ?: scores.first()

    /** The score drawn: the hover preview while active, else [value]. */
    public val displayValue: Double? get() = if (previewOnHover) highlighted ?: value else value

    /** Per-star render state. */
    public val items: List<RatingItemFill>
        get() {
            val shown = displayValue ?: 0.0
            val actual = value
            return List(max) { i ->
                RatingItemFill(
                    index = i,
                    fill = (shown - i).coerceIn(0.0, 1.0),
                    checked = actual != null && actual > i && actual <= i + 1.0 + 1e-9,
                    highlighted = highlighted != null && highlighted!! > i,
                    disabled = disabled,
                    readOnly = readOnly,
                )
            }
        }

    /** Name of the current score for assistive technology (read-only ratings: the one `img` name). */
    public fun valueLabel(getValueLabel: (Double, Int) -> String = ::defaultRatingLabel): String? = value?.let { getValueLabel(it, max) }

    private fun write(next: Double?, reason: RatingReason, source: ChangeSource): Boolean {
        if (!interactive || next == value) return false
        val details = ChangeDetails(reason, source)
        onValueChange(next, details)
        if (details.canceled) return false
        value = next
        next?.let { focusedScore = nearestScore(it) }
        return true
    }

    /** The score a press at fraction [within] (0..1 from the left/start) of star [index] stands for. */
    public fun scoreAt(index: Int, within: Double): Double {
        val raw = index + within.coerceIn(0.0, 1.0)
        val steps = kotlin.math.ceil(raw / step - 1e-9).coerceAtLeast(1.0)
        return roundTo(minOf(steps * step, max.toDouble()), precision)
    }

    /** Pointer/touch press on [score] (pointer: pass [scoreAt]). On the checked score of a deselectable rating it clears. */
    public fun select(score: Double, source: ChangeSource = ChangeSource.Mouse): Boolean {
        if (!interactive || score !in scores) return false
        val next = if (deselectable && score == value) null else score
        return write(next, RatingReason.ItemPress, source)
    }

    /** Pointer moved over a star at fraction [within]: sets the preview (ignored for touch: pass `touch = true`). */
    public fun hover(index: Int, within: Double, touch: Boolean = false) {
        if (!interactive || touch || !previewOnHover) return
        highlighted = scoreAt(index, within)
    }

    /** Pointer left the stars: the actual score is shown again. */
    public fun leave() {
        highlighted = null
    }

    /** Moves roving focus to [score] without checking it (e.g. Tab landed). */
    public fun focus(score: Double) {
        if (score in scores) focusedScore = score
    }

    /** Keyboard rules; returns whether the key was handled (consume it). Enter is never handled. */
    public fun onKey(key: RatingKey): Boolean {
        val index = scores.indexOf(focusedScore).let { if (it < 0) 0 else it }
        val target: Int? = when (key) {
            RatingKey.ArrowRight, RatingKey.ArrowUp -> if (index + 1 < scores.size) index + 1 else if (loop) 0 else null
            RatingKey.ArrowLeft, RatingKey.ArrowDown -> if (index > 0) index - 1 else if (loop) scores.lastIndex else null
            RatingKey.Home -> 0
            RatingKey.End -> scores.lastIndex
            RatingKey.Space -> {
                if (!interactive) return true
                select(focusedScore, ChangeSource.Keyboard)
                return true
            }
        }
        if (!interactive) return true
        if (target != null) {
            focusedScore = scores[target]
            write(scores[target], RatingReason.ListNavigation, ChangeSource.Keyboard)
        }
        return true
    }

    /**
     * Controller `setValue`: returns false for a score no star can show (off the step grid or out of range), when the
     * rating is disabled/read-only, or when canceled/unchanged. `null` clears.
     */
    public fun setValue(score: Double?, reason: RatingReason = RatingReason.Imperative): Boolean {
        if (score != null && score !in scores) return false
        return write(score, reason, ChangeSource.Programmatic)
    }

    /** Form reset. */
    public fun reset(default: Double?): Boolean = write(default?.takeIf { it in scores }, RatingReason.Reset, ChangeSource.Programmatic)

    /** Browser restore. */
    public fun restore(restored: Double?): Boolean = write(restored?.takeIf { it in scores }, RatingReason.Restore, ChangeSource.Programmatic)

    /** Controlled value from outside (no callback); a read-only rating may show any score in `0..max`. */
    public fun syncValue(score: Double?) {
        value = score?.coerceIn(0.0, max.toDouble())
        value?.takeIf { it > 0.0 }?.let { focusedScore = nearestScore(it) }
    }
}

/** A new [RatingMachine]; the parameters are those it documents. */
public fun createRating(
    max: Int = 5,
    step: Double = 1.0,
    initialValue: Double? = null,
    deselectable: Boolean = false,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    loop: Boolean = false,
    previewOnHover: Boolean = true,
    onValueChange: (Double?, ChangeDetails<RatingReason>) -> Unit = { _, _ -> },
): RatingMachine = RatingMachine(max, step, initialValue, deselectable, disabled, readOnly, loop, previewOnHover, onValueChange)
