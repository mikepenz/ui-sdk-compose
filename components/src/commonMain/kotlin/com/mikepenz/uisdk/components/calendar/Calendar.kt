package com.mikepenz.uisdk.components.calendar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.field.fieldDisabled
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.agentValue
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.date.AnchorReason
import com.mikepenz.uisdk.core.date.CalendarConfig
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DateNames
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import com.mikepenz.uisdk.core.date.FocusedDateReason
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.MonthChangeReason
import com.mikepenz.uisdk.core.date.NameStyle
import com.mikepenz.uisdk.core.date.PageBy
import com.mikepenz.uisdk.core.date.firstDayOfWeek

/** State of the [Calendar] root: [selection], first shown [month], [mode], flags, and the focused date and range [anchor]. */
public data class CalendarRootState(
    val selection: DateSelection,
    val month: IsoDate,
    val mode: CalendarMode,
    val disabled: Boolean,
    val readOnly: Boolean,
    val focused: IsoDate,
    val anchor: IsoDate?,
)

/** Imperative API of a [Calendar] (ui-sdk `createCalendarController`). Write methods return `false` when refused or unchanged. */
@Stable
public class CalendarApi internal constructor(private val runtime: CalendarRuntime) {
    /** The current selection. */
    public val value: DateSelection get() = runtime.state.selection

    /**
     * Replaces the selection, reporting [reason]. `false` when disabled, read-only, canceled, unchanged, the shape does not
     * match the mode, or it contains a date that cannot be picked.
     */
    public fun setValue(value: DateSelection, reason: DateValueReason = DateValueReason.Imperative): Boolean {
        val state = runtime.state
        val ok = state.canPick(value)
        return ok && runtime.mutate { it.setSelection(value, reason) }
    }

    /** The first shown month (day 1). */
    public val month: IsoDate get() = runtime.state.month

    /** Shows the month containing [month] (reason `imperative`). */
    public fun setMonth(month: IsoDate, reason: MonthChangeReason = MonthChangeReason.Imperative): Boolean =
        runtime.mutate { it.showMonth(month, reason) }

    /** Previous month (page). */
    public fun previous(reason: MonthChangeReason = MonthChangeReason.Imperative): Boolean =
        runtime.mutate { it.goPrevious(reason) }

    /** Next month (page). */
    public fun next(reason: MonthChangeReason = MonthChangeReason.Imperative): Boolean =
        runtime.mutate { it.goNext(reason) }

    /** Focuses [date] (turning months to show it), or the tab-stop date when `null`. */
    public fun focus(date: IsoDate? = null) {
        val target = date ?: runtime.tabStop() ?: return
        if (date != null) runtime.mutate { it.focus(date) }
        runtime.focusDate(target)
    }
}

/** Creates the controller handed to a [Calendar]. */
@Composable
public fun rememberCalendarController(): Controller<CalendarApi> = rememberController()

/**
 * ui-sdk `Calendar`: a WAI-ARIA date grid for single, multiple and range selection.
 *
 * [value] (a [DateSelection] whose variant matches [mode]; [DateSelection.Empty] controls an empty calendar) and [month]
 * make it controlled; otherwise [defaultValue]/[defaultMonth] seed it. Callbacks come first, `details.cancel()` refuses
 * an uncontrolled change. [weekStartsOn] (0 = Sunday) defaults to the [locale]'s first weekday; names come from [names].
 * [today] marks today and picks the first month; it defaults to the current date on the platform clock in [timeZone]
 * (an IANA id; `null` is the system time zone), read once when first composed. [fixedWeeks] always shows six rows, [showOutsideDays] fills the
 * edges with neighbouring days, [months] places several months side by side ([pageBy] decides how far previous/next go).
 *
 * [render] draws the element of the root instead ([PartRender]); every part of [CalendarScope] has a `render` of its own.
 *
 * For agents it declares the named actions `setValue(date…)`, `setMonth(month)`, `previous` and `next`, each off until
 * the app's policy lists it (`calendar.next`). Dates are `YYYY-MM-DD`, a month `YYYY-MM`; `setValue` takes one date,
 * any number in multiple mode, or the start and end of a range. They are refused when the calendar is disabled, for a
 * date or month that cannot be picked or shown and when the change is canceled; `setValue` also when it is read-only,
 * and it does not change whether a day that is hidden from the agent is picked, save by picking another single one.
 * Changes report the `Imperative` reason of their callback with `ChangeSource.Agent`. The value an agent is told leaves
 * out a picked day that is hidden from it, and a range with such an end altogether.
 *
 * Name the days agents must not see in [agentHidden]: it holds for any month, shown or not. A mark on a `CalendarDay`'s
 * `modifier` holds only while that day is composed.
 */
@Composable
public fun Calendar(
    modifier: Modifier = Modifier,
    value: DateSelection? = null,
    defaultValue: DateSelection = DateSelection.Empty,
    onValueChange: ((DateSelection, ChangeDetails<DateValueReason>) -> Unit)? = null,
    month: IsoDate? = null,
    defaultMonth: IsoDate? = null,
    onMonthChange: ((IsoDate, ChangeDetails<MonthChangeReason>) -> Unit)? = null,
    onFocusedChange: ((IsoDate, ChangeDetails<FocusedDateReason>) -> Unit)? = null,
    onAnchorChange: ((IsoDate?, ChangeDetails<AnchorReason>) -> Unit)? = null,
    mode: CalendarMode = CalendarMode.Single,
    min: IsoDate? = null,
    max: IsoDate? = null,
    unavailable: DateMatcher? = null,
    agentHidden: DateMatcher? = null,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    deselectable: Boolean = false,
    months: Int = 1,
    pageBy: PageBy = PageBy.Month,
    locale: String? = null,
    weekStartsOn: Int? = null,
    names: DateNames = DateNames.English,
    weekdayFormat: WeekdayFormat = WeekdayFormat.Short,
    monthFormat: NameStyle = NameStyle.Long,
    fixedWeeks: Boolean = false,
    showOutsideDays: Boolean = true,
    today: IsoDate? = null,
    minDays: Int? = null,
    maxDays: Int? = null,
    allowUnavailable: Boolean = false,
    timeZone: String? = null,
    controller: Controller<CalendarApi>? = null,
    render: PartRender<CalendarRootState>? = null,
    content: @Composable CalendarScope.(CalendarRootState) -> Unit,
) {
    val runtime = remember { CalendarRuntime() }
    runtime.reporter = rememberChangeReporter()
    val off = fieldDisabled(disabled)
    runtime.reporter?.editable = { !off && !readOnly }
    val day = remember(today, timeZone) { resolveToday(today, timeZone) }
    val config = CalendarConfig(
        mode = mode,
        min = min,
        max = max,
        unavailable = unavailable,
        disabled = off,
        readOnly = readOnly,
        deselectable = deselectable,
        months = months,
        pageBy = pageBy,
        weekStartsOn = weekStartsOn ?: locale?.let(::firstDayOfWeek) ?: 0,
        fixedWeeks = fixedWeeks,
        showOutsideDays = showOutsideDays,
        today = day,
        minDays = minDays,
        maxDays = maxDays,
        allowUnavailable = allowUnavailable,
    )
    runtime.onValueChange = onValueChange
    runtime.onMonthChange = onMonthChange
    runtime.onFocusedChange = onFocusedChange
    runtime.onAnchorChange = onAnchorChange
    runtime.display = CalendarDisplay(names, weekdayFormat, monthFormat)
    runtime.agentHidden = agentHidden
    runtime.configure(config, isRtl(), value, defaultValue, month, defaultMonth)
    runtime.revision.read()
    val scope = remember(runtime) { CalendarScope(runtime) }
    controller?.AttachEffect(scope.api)
    val state = runtime.state
    val info = CalendarRootState(state.selection, state.month, state.config.mode, off, readOnly, state.focused, state.anchor)
    val gate = rememberAgentActionGate(disabled = off, readOnly = readOnly)
    val actions = calendarActions(gate, runtime)
    PartElement(
        render,
        info,
        library = modifier,
        wiring = Modifier
            .uiSlot("calendar")
            .agentActions(actions)
            .agentPart(
                set = { values -> runtime.state.agentSelect(values, runtime::hidesFromAgent) { reason, next -> runtime.mutate { it.setSelection(next, reason) } } },
            )
            .agentValue { state.selection.agentText(runtime::hidesFromAgent) }
            .semantics { if (off) disabled() },
        content = { scope.content(info) },
    )
}
