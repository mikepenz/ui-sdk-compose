package com.mikepenz.uisdk.core.date

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.layer.ChangeReason

/** Why a [DatePickerState] opened or closed. */
public enum class DatePickerOpenReason : ChangeReason {
    TriggerPress,
    OutsidePress,
    EscapeKey,
    FocusOut,
    Back,
    Swipe,
    SelectionComplete,
    KeyboardShortcut,
    ClearPress,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/**
 * Pure model of the Date Picker: a text input (or two for ranges), a trigger and a popup [calendar].
 *
 * - Typed text is committed with [commitInput] (Enter/blur): parsed with [pattern], checked against `min`/`max`/
 *   unavailable/range rules; a failure marks [invalid] and leaves the value alone.
 * - Selecting in the calendar writes the value and, with [closeOnSelect], closes the popup once the value is
 *   complete (a range after its second date).
 * - Escape cancels an unfinished range first, then closes. Alt+ArrowDown opens ([openFromKeyboard]).
 * - On open, focus goes to the selected date ([focusDate]).
 *
 * Only [CalendarMode.Single] and [CalendarMode.Range] are meaningful for a picker.
 */
public class DatePickerState internal constructor(
    config: CalendarConfig,
    public val pattern: DatePattern = DatePattern.MonthDayYear,
    public val names: DateNames = DateNames.English,
    public val closeOnSelect: Boolean = true,
    initialSelection: DateSelection = DateSelection.Empty,
    initialOpen: Boolean = false,
    private val onValueChange: (DateSelection, ChangeDetails<DateValueReason>) -> Unit = { _, _ -> },
    private val onOpenChange: (Boolean, ChangeDetails<DatePickerOpenReason>) -> Unit = { _, _ -> },
    private val onMonthChange: (IsoDate, ChangeDetails<MonthChangeReason>) -> Unit = { _, _ -> },
) {
    init {
        require(config.mode != CalendarMode.Multiple) { "a date picker selects one date or one range" }
    }

    /** The popup calendar; shares this picker's value. */
    public val calendar: CalendarState = CalendarState(
        config,
        initialSelection,
        onValueChange = { v, d -> onValueChange(v, d) },
        onMonthChange = { m, d -> onMonthChange(m, d) },
    )

    /** Whether the popup is open. */
    public var open: Boolean = initialOpen
        private set

    /** The last [commitInput] failed to produce a valid value. */
    public var invalid: Boolean = false
        private set

    /** Current value. */
    public val selection: DateSelection get() = calendar.selection

    private fun setOpen(next: Boolean, reason: DatePickerOpenReason, source: ChangeSource): Boolean {
        if (next == open) return false
        if (next && calendar.config.disabled) return false
        val details = ChangeDetails(reason, source)
        onOpenChange(next, details)
        if (details.canceled) return false
        open = next
        if (next) calendar.focus(focusDate())
        if (!next) calendar.cancelRange()
        return true
    }

    /** Date that receives focus when the popup opens: the selection's start, else today (clamped to min/max). */
    public fun focusDate(): IsoDate = when (val s = selection) {
        is DateSelection.Single -> s.date
        is DateSelection.Span -> s.range.start
        is DateSelection.Multiple -> s.dates.first()
        DateSelection.Empty -> clampDate(calendar.config.today, calendar.config.min, calendar.config.max)
    }

    /** Trigger pressed: toggles. */
    public fun toggle(): Boolean = setOpen(!open, DatePickerOpenReason.TriggerPress, ChangeSource.Mouse)

    /** Opens the popup. */
    public fun open(reason: DatePickerOpenReason = DatePickerOpenReason.Imperative): Boolean = setOpen(true, reason, ChangeSource.Programmatic)

    /** Closes the popup. */
    public fun close(reason: DatePickerOpenReason = DatePickerOpenReason.Imperative): Boolean = setOpen(false, reason, ChangeSource.Programmatic)

    /** Alt+ArrowDown on the input or trigger. */
    public fun openFromKeyboard(): Boolean = setOpen(true, DatePickerOpenReason.KeyboardShortcut, ChangeSource.Keyboard)

    /** Escape: cancels an unfinished range, otherwise closes. Returns whether the key was handled. */
    public fun escape(): Boolean {
        if (calendar.cancelRange()) return true
        return setOpen(false, DatePickerOpenReason.EscapeKey, ChangeSource.Keyboard)
    }

    /** Date pressed in the popup calendar (or Enter/Space on the focused date). */
    public fun selectDate(date: IsoDate, source: ChangeSource = ChangeSource.Mouse): Boolean {
        if (calendar.config.readOnly) return false
        val changed = calendar.select(date, source)
        invalid = false
        val complete = when (calendar.config.mode) {
            CalendarMode.Single -> selection is DateSelection.Single
            CalendarMode.Range -> calendar.anchor == null && selection is DateSelection.Span
            CalendarMode.Multiple -> false
        }
        if (closeOnSelect && complete && (changed || selection != DateSelection.Empty)) setOpen(false, DatePickerOpenReason.SelectionComplete, source)
        return changed
    }

    /** Text for the start (or, with [end], the end) input; empty when unset. */
    public fun text(end: Boolean = false): String = when (val s = selection) {
        is DateSelection.Single -> if (end) "" else pattern.format(s.date)
        is DateSelection.Span -> pattern.format(if (end) s.range.end else s.range.start)
        else -> ""
    }

    /**
     * Commits typed [text] (Enter or blur). Empty text clears a single value. Returns whether the value changed;
     * invalid input sets [invalid] and keeps the previous value.
     */
    public fun commitInput(text: String, end: Boolean = false, today: IsoDate = calendar.config.today): Boolean {
        if (text.isBlank()) {
            invalid = false
            return if (calendar.config.mode == CalendarMode.Single) calendar.setSelection(DateSelection.Empty, DateValueReason.InputCommit) else false
        }
        val date = parseDate(text, pattern, names, today)
        if (date == null || !calendar.isSelectable(date)) {
            invalid = true
            return false
        }
        val next: DateSelection = when (calendar.config.mode) {
            CalendarMode.Single -> DateSelection.Single(date)
            else -> {
                val current = (selection as? DateSelection.Span)?.range
                val range = when {
                    current == null -> DateRange(date, date)
                    end -> DateRange.ordered(current.start, date)
                    else -> DateRange.ordered(date, current.end)
                }
                if (!calendar.isRangeValid(range)) {
                    invalid = true
                    return false
                }
                DateSelection.Span(range)
            }
        }
        invalid = false
        val changed = calendar.setSelection(next, DateValueReason.InputCommit)
        if (changed) calendar.showMonth(focusDate())
        return changed
    }

    /**
     * Commits a range typed into two inputs at once (range mode): one change with reason `input-commit`. Returns whether
     * the value changed; an end before the start or an unpickable range sets [invalid].
     */
    public fun commitRange(from: IsoDate, to: IsoDate): Boolean {
        if (calendar.config.mode != CalendarMode.Range || from > to || !calendar.isRangeValid(DateRange(from, to))) {
            invalid = true
            return false
        }
        invalid = false
        val changed = calendar.setSelection(DateSelection.Span(DateRange(from, to)), DateValueReason.InputCommit)
        if (changed) calendar.showMonth(focusDate())
        return changed
    }

    /** Preset pressed (`Today`, `Last 7 days`...). */
    public fun applyPreset(value: DateSelection): Boolean {
        invalid = false
        val changed = calendar.setSelection(value, DateValueReason.PresetPress)
        if (changed) calendar.showMonth(focusDate())
        return changed
    }

    /** Form reset to [default]: also drops an unfinished range and the invalid mark. */
    public fun reset(default: DateSelection): Boolean = write(default, DateValueReason.Reset)

    /** Writes a saved value back, like [reset] with reason `restore`. */
    public fun restore(restored: DateSelection): Boolean = write(restored, DateValueReason.Restore)

    private fun write(value: DateSelection, reason: DateValueReason): Boolean {
        invalid = false
        val _ = calendar.cancelRange()
        val changed = calendar.setSelection(value, reason)
        if (changed) calendar.showMonth(focusDate())
        return changed
    }

    /** Clear button. */
    public fun clear(reason: DateValueReason = DateValueReason.ClearPress): Boolean {
        invalid = false
        return calendar.clear(reason)
    }
}

/** A new [DatePickerState]; the parameters are those it documents. */
public fun createDatePicker(
    config: CalendarConfig,
    pattern: DatePattern = DatePattern.MonthDayYear,
    names: DateNames = DateNames.English,
    closeOnSelect: Boolean = true,
    initialSelection: DateSelection = DateSelection.Empty,
    initialOpen: Boolean = false,
    onValueChange: (DateSelection, ChangeDetails<DateValueReason>) -> Unit = { _, _ -> },
    onOpenChange: (Boolean, ChangeDetails<DatePickerOpenReason>) -> Unit = { _, _ -> },
    onMonthChange: (IsoDate, ChangeDetails<MonthChangeReason>) -> Unit = { _, _ -> },
): DatePickerState = DatePickerState(config, pattern, names, closeOnSelect, initialSelection, initialOpen, onValueChange, onOpenChange, onMonthChange)
