package com.mikepenz.uisdk.components.calendar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import com.mikepenz.uisdk.components.common.agentHides
import com.mikepenz.uisdk.components.common.reportRequest
import com.mikepenz.uisdk.compose.change.ChangeReporter
import com.mikepenz.uisdk.compose.change.Revision
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.date.AnchorReason
import com.mikepenz.uisdk.core.date.CalendarConfig
import com.mikepenz.uisdk.core.date.CalendarMonth
import com.mikepenz.uisdk.core.date.CalendarState
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DateNames
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import com.mikepenz.uisdk.core.date.FocusedDateReason
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.MonthChangeReason
import com.mikepenz.uisdk.core.date.NameStyle
import com.mikepenz.uisdk.core.date.addMonths
import com.mikepenz.uisdk.core.date.createCalendar
import com.mikepenz.uisdk.core.date.startOfMonth
import com.mikepenz.uisdk.core.number.StepLayout

/** Which day cells receive focus: one [FocusRequester] per in-month date, a pending focus request and the focused date. */
internal class DayFocus {
    private val requesters = HashMap<IsoDate, FocusRequester>()

    /** The focusable day cells on screen. */
    val placed = PlacedDays()

    /** The date a request is waiting for (its cell may not be composed yet, e.g. in a month that is about to show). */
    var pending: IsoDate? by mutableStateOf(null)

    /** The date whose cell holds focus now. */
    var focusedDate: IsoDate? by mutableStateOf(null)

    fun requesterFor(date: IsoDate): FocusRequester = requesters.getOrPut(date) { FocusRequester() }

    fun request(date: IsoDate) {
        pending = date
    }

    /** The day that may take focus in place of [stop] while its cell is not on screen (see [PlacedDays.standIn]). */
    fun standIn(stop: () -> IsoDate?): IsoDate? {
        // A day on screen holds or is about to take focus: the grids have their stop already.
        if (focusedDate?.let { it in placed } == true || pending?.let { it in placed } == true) return null
        return placed.standIn(stop)
    }
}

/** Display settings of a calendar that do not affect selection logic. */
internal data class CalendarDisplay(
    val names: DateNames,
    val weekdayFormat: WeekdayFormat,
    val monthFormat: NameStyle,
)

/**
 * The mutable runtime behind a [Calendar] or a date picker's popup calendar: the pure [CalendarState] plus the
 * recomposition [tick], day focus bookkeeping and the callbacks of the latest composition.
 */
internal class CalendarRuntime {
    val revision: Revision = Revision()
    val dayFocus: DayFocus = DayFocus()
    lateinit var state: CalendarState
    var display: CalendarDisplay = CalendarDisplay(DateNames.English, WeekdayFormat.Short, NameStyle.Long)
    var rtl: Boolean = false
    var reporter: ChangeReporter? = null

    /** The days the app keeps from agents, shown or not. */
    var agentHidden: DateMatcher? by mutableStateOf(null)

    /** Whether [date] is kept from agents: by [agentHidden] or by a mark on its composed cell. Ask while one acts or reads. */
    fun hidesFromAgent(date: IsoDate): Boolean = agentHidden?.matches(date) == true || agentHides(this, date)

    var builtKey: Any? = null
    var syncedValueIn: DateSelection? = null
    var syncedValueOut: DateSelection? = null
    var syncedMonthIn: IsoDate? = null
    var syncedMonthOut: IsoDate? = null

    var onValueChange: ((DateSelection, ChangeDetails<DateValueReason>) -> Unit)? = null
    var onMonthChange: ((IsoDate, ChangeDetails<MonthChangeReason>) -> Unit)? = null
    var onFocusedChange: ((IsoDate, ChangeDetails<FocusedDateReason>) -> Unit)? = null
    var onAnchorChange: ((IsoDate?, ChangeDetails<AnchorReason>) -> Unit)? = null

    /** Replaces what pressing or confirming a date does (a date picker closes its popup); `null` selects in the calendar. */
    var selectHandler: ((IsoDate, ChangeSource) -> Boolean)? = null

    /** Runs [block] on the state and invalidates every part that renders it. */
    fun <T> mutate(block: (CalendarState) -> T): T {
        val result = block(state)
        revision.bump()
        return result
    }

    /** Selects [date] the way the owner wants (see [selectHandler]). */
    fun select(date: IsoDate, source: ChangeSource): Boolean = selectHandler?.invoke(date, source) ?: state.select(date, source)

    /** Visible months as built by the state (reads [tick]). */
    fun months(): List<CalendarMonth> {
        revision.read()
        return List(state.config.months) { state.monthAt(it) }
    }

    /**
     * The single tab stop of the grids: the focused date when visible, else the selected date, else today, else the
     * first enabled date of the first month. `null` when the calendar is disabled or every date is.
     */
    fun tabStop(): IsoDate? {
        revision.read()
        if (state.config.disabled) return null
        val visible = (0 until state.config.months).flatMap { offset ->
            val first = addMonths(startOfMonth(state.month), offset)
            state.monthAt(offset).weeks.flatten().filter { it.date.year == first.year && it.date.month == first.month }
        }
        val usable = visible.filter { !state.isDisabled(it.date) }
        usable.firstOrNull { it.date == state.focused }?.let { return it.date }
        usable.firstOrNull { it.selected }?.let { return it.date }
        usable.firstOrNull { it.today }?.let { return it.date }
        return usable.firstOrNull()?.date
    }

    /** Whether cells may take focus now; a date picker's calendar must not once its popup closes. */
    var focusAllowed: () -> Boolean = { true }

    /** Moves real focus to [date]'s cell once it is composed. */
    fun focusDate(date: IsoDate) {
        if (!focusAllowed()) {
            dayFocus.pending = null
            revision.bump()
            return
        }
        dayFocus.request(date)
        revision.bump()
    }
}

private data class BuildKey(val config: CalendarConfig, val rtl: Boolean)

/**
 * Creates (or, when [config] or the layout direction changed, recreates) the runtime's [CalendarState] and feeds it the
 * controlled [value] / [month]. A controlled value the owner did not accept is put back on the next composition.
 */
internal fun CalendarRuntime.configure(
    config: CalendarConfig,
    rtl: Boolean,
    value: DateSelection?,
    defaultValue: DateSelection,
    month: IsoDate?,
    defaultMonth: IsoDate?,
) {
    this.rtl = rtl
    val key = BuildKey(config, rtl)
    if (builtKey != key) {
        val keep = builtKey != null
        val selection = value ?: if (keep) state.selection else defaultValue
        val shown = month ?: if (keep) state.month else defaultMonth
        state = createCalendar(
            config = config,
            initialSelection = selection,
            initialMonth = shown,
            layout = if (rtl) StepLayout.Rtl else StepLayout.Ltr,
            onValueChange = { v, d ->
                val previous = state.selection
                onValueChange?.invoke(v, d)
                reporter?.reportRequest(v, previous, d, current = { state.selection }, apply = { t ->
                    mutate { it.setSelection(t, DateValueReason.Restore) }
                })
            },
            onMonthChange = { m, d -> onMonthChange?.invoke(m, d) },
            onFocusedChange = { date, d -> onFocusedChange?.invoke(date, d) },
            onAnchorChange = { a, d -> onAnchorChange?.invoke(a, d) },
        )
        builtKey = key
    }
    syncControlled(value, month)
}

/** Applies controlled [value] / [month] to [state] unless it already holds them (or an identical earlier sync). */
internal fun CalendarRuntime.syncControlled(value: DateSelection?, month: IsoDate?) {
    if (value != null && value != state.selection && !(value == syncedValueIn && state.selection == syncedValueOut)) {
        state.syncSelection(value)
        syncedValueIn = value
        syncedValueOut = state.selection
        revision.bump()
    }
    if (month != null) {
        val first = startOfMonth(month)
        if (first != state.month && !(first == syncedMonthIn && state.month == syncedMonthOut)) {
            state.syncMonth(first)
            syncedMonthIn = first
            syncedMonthOut = state.month
            revision.bump()
        }
    }
}

/** Whether [value] has the shape of this calendar's mode and only holds dates that can be picked. */
internal fun CalendarState.canPick(value: DateSelection): Boolean = when (value) {
    DateSelection.Empty -> true
    is DateSelection.Single -> config.mode == com.mikepenz.uisdk.core.date.CalendarMode.Single && isSelectable(value.date)
    is DateSelection.Multiple -> config.mode == com.mikepenz.uisdk.core.date.CalendarMode.Multiple && value.dates.all { isSelectable(it) }
    is DateSelection.Span -> config.mode == com.mikepenz.uisdk.core.date.CalendarMode.Range && isRangeValid(value.range)
}
