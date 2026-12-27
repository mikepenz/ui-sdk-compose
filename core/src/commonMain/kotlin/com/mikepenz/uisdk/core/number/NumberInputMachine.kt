package com.mikepenz.uisdk.core.number

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.layer.ChangeReason

/** Why a [NumberInputMachine] value changed (ui-sdk Number Input reasons). */
public enum class NumberInputReason : ChangeReason {
    InputChange,
    InputCommit,
    StepKey,
    IncrementPress,
    DecrementPress,
    Wheel,
    Scrub,
    Reset,
    Restore,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/**
 * Pure model of the Number Input: a text field whose text is parsed/formatted per [symbols]/[format], with step
 * buttons, keyboard, wheel and scrub-area input.
 *
 * Callback first, then state: if [onValueChange] cancels, the change is refused. For a controlled value feed the
 * result back with [syncValue]. Typed text is stored as typed (only partial or valid numbers are accepted) and the
 * value is clamped/formatted on [commit].
 *
 * @param range bounds and steps. For the component defaults use `smallStep = step / 10` ([withDefaultSmallStep]).
 */
public class NumberInputMachine internal constructor(
    public val range: NumberRange,
    initialValue: Double? = null,
    public val symbols: NumberSymbols = NumberSymbols.Default,
    public val format: NumberFormatOptions = NumberFormatOptions(),
    public val disabled: Boolean = false,
    public val readOnly: Boolean = false,
    public val layout: StepLayout = StepLayout.Ltr,
    private val onValueChange: (Double?, ChangeDetails<NumberInputReason>) -> Unit = { _, _ -> },
    private val onValueCommit: (Double?, ChangeDetails<NumberInputReason>) -> Unit = { _, _ -> },
) {
    /** Current numeric value, `null` when the field is empty. */
    public var value: Double? = initialValue?.let { scrubTo(it, range, snap = false).value }
        private set

    /** Text shown in the field. */
    public var text: String = formatNumber(value, symbols, format)
        private set

    /** True while a scrub-area drag is in progress. */
    public var scrubbing: Boolean = false
        private set

    private var scrubStart: Double? = null

    /** The value is at (or below) the minimum: the decrement button is `at-bound`. */
    public val atMin: Boolean get() = value?.let { range.min.isFinite() && it <= range.min } ?: false

    /** The value is at (or above) the highest grid value: the increment button is `at-bound`. */
    public val atMax: Boolean get() = value?.let { range.max.isFinite() && it >= maxOnGrid(range) } ?: false

    /** Whether text editing and stepping are allowed. */
    public val editable: Boolean get() = !disabled && !readOnly

    private fun write(newValue: Double?, reason: NumberInputReason, source: ChangeSource): Boolean {
        if (!editable) return false
        if (newValue == value) {
            text = formatNumber(newValue, symbols, format)
            return false
        }
        val details = ChangeDetails(reason, source)
        onValueChange(newValue, details)
        if (details.canceled) return false
        value = newValue
        text = formatNumber(newValue, symbols, format)
        return true
    }

    /** Controlled value from outside: no callback, text reformatted. */
    public fun syncValue(newValue: Double?) {
        value = newValue
        text = formatNumber(newValue, symbols, format)
    }

    /**
     * The user typed [newText]. Only empty, partial (`-`, `1.`) or valid numbers are accepted; anything else is
     * rejected and the text stays. Returns whether the text was accepted.
     */
    public fun typeText(newText: String, source: ChangeSource = ChangeSource.Keyboard): Boolean {
        if (!editable) return false
        val trimmed = newText.trim()
        val parsed = if (trimmed.isEmpty()) null else parseNumber(trimmed, symbols, format)
        val accepted = trimmed.isEmpty() || parsed != null || isPartialNumber(trimmed, symbols, format)
        if (!accepted) return false
        if (parsed != value || trimmed.isEmpty() && value != null) {
            val details = ChangeDetails(NumberInputReason.InputChange, source)
            onValueChange(parsed, details)
            if (details.canceled) return false
            value = parsed
        }
        text = newText
        return true
    }

    /**
     * Commits the text (blur / Enter): parses it, clamps to the range (no snap points), formats it. Unparseable
     * non-empty text reverts to the last value. Fires `onValueCommit`.
     */
    public fun commit(source: ChangeSource = ChangeSource.Keyboard): Boolean {
        if (!editable) return false
        val trimmed = text.trim()
        val target = if (trimmed.isEmpty()) null else parseNumber(trimmed, symbols, format)?.let { scrubTo(it, range, snap = false).value } ?: value
        val changed = write(target, NumberInputReason.InputCommit, source)
        if (!changed) text = formatNumber(value, symbols, format)
        onValueCommit(value, ChangeDetails(NumberInputReason.InputCommit, source))
        return changed
    }

    private fun stepBase(): Double = value ?: clamp(0.0, range.min, range.max)

    private fun move(move: StepMove, reason: NumberInputReason, source: ChangeSource): Boolean {
        if (!editable) return false
        val from = stepBase()
        return write(stepBy(from, move, range, snap = false), reason, source)
    }

    /** Increment button / programmatic step up by one step. */
    public fun increment(source: ChangeSource = ChangeSource.Mouse): Boolean =
        move(StepMove.Step(StepDirection.Up, StepSize.Normal), NumberInputReason.IncrementPress, source)

    /** Decrement button / programmatic step down by one step. */
    public fun decrement(source: ChangeSource = ChangeSource.Mouse): Boolean =
        move(StepMove.Step(StepDirection.Down, StepSize.Normal), NumberInputReason.DecrementPress, source)

    /**
     * Keyboard: Up/Down step, Shift or Page keys large step, Alt small step, Home/End to the bounds (Left/Right stay
     * with the caret). Returns true when the key was handled (the caller consumes it).
     */
    public fun onKey(event: StepKeyEvent): Boolean {
        val m = stepFromKey(event, StepArrows.Vertical, layout) ?: return false
        if (m is StepMove.Bound) {
            val bound = if (m.end == BoundEnd.Min) range.min else range.max
            if (!bound.isFinite()) return false
        }
        if (!editable) return true
        move(m, NumberInputReason.StepKey, ChangeSource.Keyboard)
        return true
    }

    /** Wheel over a focused field: scrolling up (negative [deltaY]) increments. Returns whether the value changed. */
    public fun wheel(deltaY: Double): Boolean {
        if (deltaY == 0.0 || !editable) return false
        val direction = if (deltaY < 0) StepDirection.Up else StepDirection.Down
        return move(StepMove.Step(direction, StepSize.Normal), NumberInputReason.Wheel, ChangeSource.Mouse)
    }

    /** Starts a scrub-area drag from the current value. */
    public fun startScrub() {
        if (!editable) return
        scrubbing = true
        scrubStart = stepBase()
    }

    /** Updates a scrub drag: [deltaPixels] since the start, one step per [pixelsPerStep]. */
    public fun scrub(deltaPixels: Double, pixelsPerStep: Double = 8.0): Boolean {
        val start = scrubStart ?: return false
        if (!scrubbing || pixelsPerStep <= 0.0) return false
        val steps = (deltaPixels / pixelsPerStep).let { if (it < 0) -kotlin.math.floor(-it) else kotlin.math.floor(it) }
        val target = scrubTo(start + steps * range.unit, range, snap = false).value
        return write(target, NumberInputReason.Scrub, ChangeSource.Mouse)
    }

    /** Ends a scrub drag and fires `onValueCommit`. */
    public fun endScrub() {
        if (!scrubbing) return
        scrubbing = false
        scrubStart = null
        onValueCommit(value, ChangeDetails(NumberInputReason.Scrub, ChangeSource.Mouse))
    }

    /** Sets the value programmatically (reason `Imperative`), clamped to the range. */
    public fun setValue(newValue: Double?, reason: NumberInputReason = NumberInputReason.Imperative): Boolean =
        write(newValue?.let { scrubTo(it, range, snap = false).value }, reason, ChangeSource.Programmatic)

    /** Form reset: returns to [defaultValue] (reason `Reset`). */
    public fun reset(defaultValue: Double?): Boolean = write(defaultValue, NumberInputReason.Reset, ChangeSource.Programmatic)

    /** Browser state restore (reason `Restore`). */
    public fun restore(restored: Double?): Boolean = write(restored, NumberInputReason.Restore, ChangeSource.Programmatic)

    public companion object {
        /** Component defaults: `smallStep` is `0.1 * step` unless given. */
        public fun withDefaultSmallStep(range: NumberRange): NumberRange =
            if (range.smallStep != null || range.step <= 0.0) range else range.copy(smallStep = roundTo(range.step / 10.0, decimalsOf(range.step) + 1))
    }
}

/** A new [NumberInputMachine]; the parameters are those it documents. */
public fun createNumberInput(
    range: NumberRange,
    initialValue: Double? = null,
    symbols: NumberSymbols = NumberSymbols.Default,
    format: NumberFormatOptions = NumberFormatOptions(),
    disabled: Boolean = false,
    readOnly: Boolean = false,
    layout: StepLayout = StepLayout.Ltr,
    onValueChange: (Double?, ChangeDetails<NumberInputReason>) -> Unit = { _, _ -> },
    onValueCommit: (Double?, ChangeDetails<NumberInputReason>) -> Unit = { _, _ -> },
): NumberInputMachine = NumberInputMachine(range, initialValue, symbols, format, disabled, readOnly, layout, onValueChange, onValueCommit)
