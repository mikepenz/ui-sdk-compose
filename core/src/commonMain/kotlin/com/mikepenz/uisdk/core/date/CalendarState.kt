package com.mikepenz.uisdk.core.date

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.number.StepLayout

/**
 * Pure model of the Calendar (single, multiple and range selection) following the WAI-ARIA date picker grid.
 *
 * Callbacks run before the state is written; cancelling a [ChangeDetails] refuses the change. For controlled use
 * feed values back through [syncSelection] / [syncMonth].
 *
 * Focus rules: the grid has one roving focus date ([focused]); keys move it, clamped to `[min, max]`, and the visible
 * month follows. Unavailable dates stay focusable (they are exposed, not selectable).
 */
public class CalendarState internal constructor(
    public val config: CalendarConfig,
    initialSelection: DateSelection = DateSelection.Empty,
    initialMonth: IsoDate? = null,
    public val layout: StepLayout = StepLayout.Ltr,
    private val onValueChange: (DateSelection, ChangeDetails<DateValueReason>) -> Unit = { _, _ -> },
    private val onMonthChange: (IsoDate, ChangeDetails<MonthChangeReason>) -> Unit = { _, _ -> },
    private val onFocusedChange: (IsoDate, ChangeDetails<FocusedDateReason>) -> Unit = { _, _ -> },
    private val onAnchorChange: (IsoDate?, ChangeDetails<AnchorReason>) -> Unit = { _, _ -> },
) {
    /** The selected value. */
    public var selection: DateSelection = coerce(initialSelection)
        private set

    /** First day of the first displayed month. */
    public var month: IsoDate = startOfMonth(
        initialMonth ?: when (val s = selection) {
            is DateSelection.Single -> s.date
            is DateSelection.Multiple -> s.dates.first()
            is DateSelection.Span -> s.range.start
            DateSelection.Empty -> config.today
        },
    )
        private set

    /** The date holding keyboard focus (the grid's single tab stop). */
    public var focused: IsoDate = clampDate(
        when (val s = selection) {
            is DateSelection.Single -> s.date
            is DateSelection.Multiple -> s.dates.first()
            is DateSelection.Span -> s.range.start
            DateSelection.Empty -> if (isSameMonth(config.today, month)) config.today else month
        },
        config.min,
        config.max,
    )
        private set

    /** Range mode: the first pressed date of an unfinished range. */
    public var anchor: IsoDate? = null
        private set

    /** Range mode: date under the pointer, for the preview. */
    public var hovered: IsoDate? = null

    private fun coerce(input: DateSelection): DateSelection = when (input) {
        DateSelection.Empty -> input
        is DateSelection.Single -> if (config.mode == CalendarMode.Single) input else DateSelection.Empty
        is DateSelection.Multiple -> if (config.mode == CalendarMode.Multiple && input.dates.isNotEmpty()) DateSelection.Multiple(input.dates.distinct().sorted()) else DateSelection.Empty
        is DateSelection.Span -> if (config.mode == CalendarMode.Range) input else DateSelection.Empty
    }

    /** Whether the calendar is interactive. */
    public val interactive: Boolean get() = !config.disabled && !config.readOnly

    /** Out of `[min, max]` or the whole calendar is disabled. */
    public fun isDisabled(date: IsoDate): Boolean =
        config.disabled || (config.min != null && date < config.min) || (config.max != null && date > config.max)

    /** Matches the `unavailable` rule. */
    public fun isUnavailable(date: IsoDate): Boolean = config.unavailable?.matches(date) == true

    /** Whether pressing [date] can select it. */
    public fun isSelectable(date: IsoDate): Boolean = interactive && !isDisabled(date) && !isUnavailable(date)

    // ---- value ---------------------------------------------------------------------------------------------------

    private fun writeSelection(next: DateSelection, reason: DateValueReason, source: ChangeSource): Boolean {
        if (next == selection) return false
        val details = ChangeDetails(reason, source)
        onValueChange(next, details)
        if (details.canceled) return false
        selection = next
        return true
    }

    private fun writeAnchor(next: IsoDate?, reason: AnchorReason, source: ChangeSource): Boolean {
        if (next == anchor) return false
        val details = ChangeDetails(reason, source)
        onAnchorChange(next, details)
        if (details.canceled) return false
        anchor = next
        return true
    }

    /** Controlled selection from outside (no callback). Clears an unfinished range. */
    public fun syncSelection(value: DateSelection) {
        selection = coerce(value)
        anchor = null
    }

    /** Controlled month from outside (no callback). */
    public fun syncMonth(value: IsoDate) {
        month = startOfMonth(value)
    }

    /**
     * Presses [date] (click, Enter or Space): selects per mode. Single toggles off only when `deselectable`;
     * multiple toggles; range alternates between setting the anchor and completing the range (ordered, validated
     * against `minDays`/`maxDays`/unavailable dates). Returns whether state changed.
     */
    public fun select(date: IsoDate, source: ChangeSource = ChangeSource.Mouse): Boolean {
        if (!isSelectable(date)) return false
        setFocus(date, FocusedDateReason.ItemPress)
        return when (config.mode) {
            CalendarMode.Single -> {
                val current = (selection as? DateSelection.Single)?.date
                when {
                    current == date -> config.deselectable && writeSelection(DateSelection.Empty, DateValueReason.ItemPress, source)
                    else -> writeSelection(DateSelection.Single(date), DateValueReason.ItemPress, source)
                }
            }
            CalendarMode.Multiple -> {
                val current = (selection as? DateSelection.Multiple)?.dates.orEmpty()
                val next = if (date in current) current - date else (current + date).sorted()
                writeSelection(if (next.isEmpty()) DateSelection.Empty else DateSelection.Multiple(next), DateValueReason.ItemPress, source)
            }
            CalendarMode.Range -> selectRange(date, source)
        }
    }

    private fun selectRange(date: IsoDate, source: ChangeSource): Boolean {
        val start = anchor
        if (start == null) {
            val current = (selection as? DateSelection.Span)?.range
            if (config.deselectable && current != null && current.start == date && current.end == date) {
                return writeSelection(DateSelection.Empty, DateValueReason.ItemPress, source)
            }
            return writeAnchor(date, AnchorReason.ItemPress, source)
        }
        val range = DateRange.ordered(start, date)
        if (!isRangeValid(range)) return false
        if (selection != DateSelection.Span(range) && !writeSelection(DateSelection.Span(range), DateValueReason.ItemPress, source)) return false
        writeAnchor(null, AnchorReason.ItemPress, source)
        return true
    }

    /** Whether [range] satisfies `minDays`, `maxDays`, bounds and (unless allowed) contains no unavailable date. */
    public fun isRangeValid(range: DateRange): Boolean {
        config.minDays?.let { if (range.days < it) return false }
        config.maxDays?.let { if (range.days > it) return false }
        if (isDisabled(range.start) || isDisabled(range.end)) return false
        if (!config.allowUnavailable && config.unavailable != null && datesBetween(range.start, range.end).any { isUnavailable(it) }) return false
        return true
    }

    /** Escape: cancels an unfinished range. Returns whether there was one. */
    public fun cancelRange(): Boolean = anchor != null && writeAnchor(null, AnchorReason.EscapeKey, ChangeSource.Keyboard)

    /** Clears the selection (reason [DateValueReason.ClearPress]). */
    public fun clear(reason: DateValueReason = DateValueReason.ClearPress): Boolean = interactive && writeSelection(DateSelection.Empty, reason, ChangeSource.Mouse).also { if (it) anchor = null }

    /** Sets the selection programmatically ([reason] `Imperative`, `Reset`, `Restore`, `PresetPress`...). */
    public fun setSelection(value: DateSelection, reason: DateValueReason = DateValueReason.Imperative): Boolean {
        if (!interactive) return false
        return writeSelection(coerce(value), reason, ChangeSource.Programmatic)
    }

    /** The range being previewed while an unfinished range is hovered/focused, else `null`. */
    public val previewRange: DateRange?
        get() {
            val a = anchor ?: return null
            val h = hovered ?: focused
            return DateRange.ordered(a, h)
        }

    // ---- month & focus -------------------------------------------------------------------------------------------

    private fun setMonth(next: IsoDate, reason: MonthChangeReason): Boolean {
        val target = startOfMonth(next)
        if (target == month) return false
        val details = ChangeDetails(reason, ChangeSource.Mouse)
        onMonthChange(target, details)
        if (details.canceled) return false
        month = target
        return true
    }

    private fun lastVisibleMonth(): IsoDate = addMonths(month, config.months - 1)

    /** Whether the previous button can move (no month before `min`'s month). */
    public val canGoPrevious: Boolean get() = config.min == null || monthsBetween(startOfMonth(config.min), month) > 0

    /** Whether the next button can move (no month after `max`'s month). */
    public val canGoNext: Boolean get() = config.max == null || monthsBetween(lastVisibleMonth(), startOfMonth(config.max)) > 0

    private val pageSize: Int get() = if (config.pageBy == PageBy.Page) config.months else 1

    /** Previous button: moves back by one month (or one page). */
    public fun goPrevious(): Boolean = goPrevious(MonthChangeReason.PreviousPress)

    /** [goPrevious] reporting [reason]. */
    public fun goPrevious(reason: MonthChangeReason): Boolean = canGoPrevious && setMonth(addMonths(month, -pageSize), reason)

    /** Next button: moves forward by one month (or one page). */
    public fun goNext(): Boolean = goNext(MonthChangeReason.NextPress)

    /** [goNext] reporting [reason]. */
    public fun goNext(reason: MonthChangeReason): Boolean = canGoNext && setMonth(addMonths(month, pageSize), reason)

    /** Month select: shows [monthNumber] (1..12) of the current first-month year. */
    public fun selectMonth(monthNumber: Int): Boolean =
        monthNumber in 1..12 && setMonth(IsoDate(month.year, monthNumber, 1), MonthChangeReason.SelectChange)

    /** Year select: shows the same month in [year]. */
    public fun selectYear(year: Int): Boolean = setMonth(IsoDate(year, month.month, 1), MonthChangeReason.SelectChange)

    /** Shows the month containing [date] (reason `Imperative`). */
    public fun showMonth(date: IsoDate): Boolean = setMonth(date, MonthChangeReason.Imperative)

    /** Like [showMonth] reporting [reason]. */
    public fun showMonth(date: IsoDate, reason: MonthChangeReason): Boolean = setMonth(date, reason)

    private fun setFocus(date: IsoDate, reason: FocusedDateReason) {
        val target = clampDate(date, config.min, config.max)
        if (target != focused) {
            val source = if (reason == FocusedDateReason.ListNavigation) ChangeSource.Keyboard else ChangeSource.Programmatic
            val details = ChangeDetails(reason, source)
            onFocusedChange(target, details)
            if (details.canceled) return
            focused = target
        }
        val monthReason = when (reason) {
            FocusedDateReason.ItemPress -> MonthChangeReason.ItemPress
            FocusedDateReason.ListNavigation -> MonthChangeReason.KeyboardNavigation
            else -> MonthChangeReason.FocusChange
        }
        val last = lastVisibleMonth()
        if (target < month) {
            setMonth(target, monthReason)
        } else if (target > endOfMonth(last)) {
            setMonth(addMonths(target, -(config.months - 1)), monthReason)
        }
    }

    /** Moves focus to [date] (clamped to `[min, max]`); the visible month follows. */
    public fun focus(date: IsoDate, reason: FocusedDateReason = FocusedDateReason.Imperative): Unit = setFocus(date, reason)

    /** Pointer moved over [date] (range preview). */
    public fun hover(date: IsoDate?) {
        hovered = date
    }

    /**
     * Keyboard rules: arrows move by day/week (Left/Right flip in RTL), Home/End go to the start/end of the week,
     * PageUp/PageDown by month and Shift+Page by year (day clamped), Enter/Space select, Escape cancels an unfinished
     * range. Returns whether the key was handled (consume it).
     */
    public fun onKey(key: CalendarKey, shift: Boolean = false): Boolean {
        val rtl = layout == StepLayout.Rtl
        val target = when (key) {
            CalendarKey.ArrowLeft -> addDays(focused, if (rtl) 1 else -1)
            CalendarKey.ArrowRight -> addDays(focused, if (rtl) -1 else 1)
            CalendarKey.ArrowUp -> addDays(focused, -7)
            CalendarKey.ArrowDown -> addDays(focused, 7)
            CalendarKey.Home -> startOfWeek(focused, config.weekStartsOn)
            CalendarKey.End -> endOfWeek(focused, config.weekStartsOn)
            CalendarKey.PageUp -> if (shift) addYears(focused, -1) else addMonths(focused, -1)
            CalendarKey.PageDown -> if (shift) addYears(focused, 1) else addMonths(focused, 1)
            CalendarKey.Enter, CalendarKey.Space -> {
                select(focused, ChangeSource.Keyboard)
                return true
            }
            CalendarKey.Escape -> return cancelRange()
        }
        setFocus(target, FocusedDateReason.ListNavigation)
        return true
    }

    // ---- grid ----------------------------------------------------------------------------------------------------

    /** First day of every displayed month. */
    public val visibleMonths: List<IsoDate> get() = List(config.months) { addMonths(month, it) }

    /** Weekday header labels in grid order. */
    public fun weekdayLabels(names: DateNames = DateNames.English, style: NameStyle = NameStyle.Short): List<String> =
        weekdayNames(names, style, config.weekStartsOn)

    private fun dayOf(date: IsoDate, shown: IsoDate): CalendarDay {
        val span = (selection as? DateSelection.Span)?.range
        val selected = selection.contains(date)
        val range = previewRange ?: span
        val preview = previewRange?.contains(date) == true
        return CalendarDay(
            date = date,
            label = date.day.toString(),
            selected = selected,
            today = date == config.today,
            outside = !isSameMonth(date, shown),
            disabled = isDisabled(date) || isUnavailable(date) || anchor?.let { !isRangeValid(DateRange.ordered(it, date)) } == true,
            unavailable = isUnavailable(date),
            focused = date == focused,
            rangeStart = range?.start == date,
            rangeEnd = range?.end == date,
            inRange = range?.contains(date) == true,
            preview = preview,
        )
    }

    /** Builds the displayed month at [offset] (0 = first). */
    public fun monthAt(offset: Int = 0): CalendarMonth {
        val shown = addMonths(month, offset)
        val grid = monthGrid(shown, MonthGridOptions(config.weekStartsOn, config.fixedWeeks))
        val weeks = grid.map { row -> row.map { dayOf(it, shown) } }
        val numbers = grid.map { row -> weekOfYear(row[0], config.weekStartsOn, if (config.weekStartsOn == 1) 4 else 1).week }
        return CalendarMonth(shown, weeks, numbers)
    }
}

/** A new [CalendarState]; the parameters are those it documents. */
public fun createCalendar(
    config: CalendarConfig,
    initialSelection: DateSelection = DateSelection.Empty,
    initialMonth: IsoDate? = null,
    layout: StepLayout = StepLayout.Ltr,
    onValueChange: (DateSelection, ChangeDetails<DateValueReason>) -> Unit = { _, _ -> },
    onMonthChange: (IsoDate, ChangeDetails<MonthChangeReason>) -> Unit = { _, _ -> },
    onFocusedChange: (IsoDate, ChangeDetails<FocusedDateReason>) -> Unit = { _, _ -> },
    onAnchorChange: (IsoDate?, ChangeDetails<AnchorReason>) -> Unit = { _, _ -> },
): CalendarState = CalendarState(config, initialSelection, initialMonth, layout, onValueChange, onMonthChange, onFocusedChange, onAnchorChange)
