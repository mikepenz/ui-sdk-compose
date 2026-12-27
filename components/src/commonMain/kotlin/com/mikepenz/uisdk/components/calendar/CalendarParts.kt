package com.mikepenz.uisdk.components.calendar

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentOption
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.keys.toChangeSource
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.hideSubtreeFromAccessibility
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.date.CalendarDay
import com.mikepenz.uisdk.core.date.CalendarKey
import com.mikepenz.uisdk.core.date.CalendarMonth
import com.mikepenz.uisdk.core.date.FocusedDateReason
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.addMonths
import com.mikepenz.uisdk.core.interaction.InteractionState

/** Semantics key carrying a day cell's ISO date (`data-value` of ui-sdk's `CalendarDay`). */
public val CalendarDateKey: SemanticsPropertyKey<String> = SemanticsPropertyKey("UiCalendarDate")

/** Reads/writes the ISO date of a day cell in semantics. */
public var SemanticsPropertyReceiver.calendarDate: String by CalendarDateKey

/** One cell of a grid week: its [date], whether it belongs to a neighbouring month ([outside]) and whether it is [hidden]. */
public data class CalendarGridCell(val date: IsoDate, val outside: Boolean, val hidden: Boolean)

/** State of [CalendarScope.CalendarHeading]: the first shown [month] and its [label] (`October 2026`). */
public data class CalendarHeadingState(val month: IsoDate, val label: String)

/** State of [CalendarScope.CalendarPrevious] / [CalendarScope.CalendarNext]: the target [month] and whether it is [disabled] (at `min`/`max`). */
public data class CalendarNavState(val month: IsoDate, val disabled: Boolean, val interaction: InteractionState)

/** One option of a month or year select; [disabled] months lie outside `min`/`max`. */
public data class CalendarSelectOption(val value: Int, val label: String, val selected: Boolean, val disabled: Boolean = false)

/** State of the month and year selects: the current [value], its [options] and [select], which changes the shown month. */
public data class CalendarSelectState(
    val value: Int,
    val options: List<CalendarSelectOption>,
    val disabled: Boolean,
    val select: (Int) -> Boolean,
)

/** State of one [CalendarScope.CalendarGrid]: its [month], [label], column [weekdays] (0 = Sunday), [weeks] of seven cells and ISO/US [weekNumbers]. */
public data class CalendarGridState(
    val month: IsoDate,
    val label: String,
    val weekdays: List<Int>,
    val weeks: List<List<CalendarGridCell>>,
    val weekNumbers: List<Int>,
    val disabled: Boolean,
)

/** State of one weekday column header: [weekday] (0 = Sunday), the display [label] and the spoken full [name]. */
public data class CalendarWeekdayState(val weekday: Int, val label: String, val name: String)

/** State of a [CalendarScope.CalendarDay]. */
public data class CalendarDayState(
    val date: IsoDate,
    /** Day of month as text. */
    val label: String,
    val selected: Boolean,
    val today: Boolean,
    val outside: Boolean,
    val disabled: Boolean,
    val unavailable: Boolean,
    val hidden: Boolean,
    val focused: Boolean,
    val rangeStart: Boolean,
    val rangeEnd: Boolean,
    val inRange: Boolean,
    /** In the range being picked (anchor to pointer or focus). */
    val preview: Boolean,
    val interaction: InteractionState,
) {
    /** ui-sdk `data-range-middle`. */
    val rangeMiddle: Boolean get() = inRange
}

internal class GridContext(val month: CalendarMonth, val offset: Int, val byDate: Map<IsoDate, CalendarDay>, val tabStop: IsoDate?)

internal val LocalGridContext = compositionLocalOf<GridContext?> { null }

private fun Key.toCalendarKey(): CalendarKey? = when (this) {
    Key.DirectionLeft -> CalendarKey.ArrowLeft
    Key.DirectionRight -> CalendarKey.ArrowRight
    Key.DirectionUp -> CalendarKey.ArrowUp
    Key.DirectionDown -> CalendarKey.ArrowDown
    Key.MoveHome -> CalendarKey.Home
    Key.MoveEnd -> CalendarKey.End
    Key.PageUp -> CalendarKey.PageUp
    Key.PageDown -> CalendarKey.PageDown
    Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> CalendarKey.Enter
    Key.Spacebar -> CalendarKey.Space
    Key.Escape -> CalendarKey.Escape
    else -> null
}

private fun KeyEvent.hasCommandModifier(): Boolean = isCtrlPressed || isAltPressed || isMetaPressed

/**
 * Parts of a [Calendar] (and of the calendar inside a date picker's popup). Compose the usual structure:
 * `CalendarPrevious`, `CalendarHeading`, `CalendarNext`, then a `CalendarGrid` with `CalendarWeekdays` and `CalendarWeeks`.
 * Each part's `render` draws its element instead ([PartRender]).
 */
@UiPartScope
public class CalendarScope internal constructor(private val runtime: CalendarRuntime) {
    /** The controller API of this calendar, for parts of your own. */
    public val api: CalendarApi = CalendarApi(runtime)

    private val calendarDisabled: Boolean get() = runtime.state.config.disabled

    /** `CalendarPrevious`: a button that shows the previous month (page); disabled once `min`'s month is shown. */
    @Composable
    public fun CalendarPrevious(
        modifier: Modifier = Modifier,
        label: String = LocalScreenReaderStrings.current.previousMonth,
        render: PartRender<CalendarNavState>? = null,
        content: @Composable (CalendarNavState) -> Unit,
    ) {
        NavButton("calendar-previous", -1, label, modifier, render, content)
    }

    /** `CalendarNext`: a button that shows the next month (page); disabled once `max`'s month is shown. */
    @Composable
    public fun CalendarNext(
        modifier: Modifier = Modifier,
        label: String = LocalScreenReaderStrings.current.nextMonth,
        render: PartRender<CalendarNavState>? = null,
        content: @Composable (CalendarNavState) -> Unit,
    ) {
        NavButton("calendar-next", 1, label, modifier, render, content)
    }

    @Composable
    private fun NavButton(
        slot: String,
        direction: Int,
        label: String,
        modifier: Modifier,
        render: PartRender<CalendarNavState>?,
        content: @Composable (CalendarNavState) -> Unit,
    ) {
        runtime.revision.read()
        val state = runtime.state
        val page = if (state.config.pageBy == com.mikepenz.uisdk.core.date.PageBy.Page) state.config.months else 1
        val canMove = if (direction < 0) state.canGoPrevious else state.canGoNext
        val off = calendarDisabled || !canMove
        val interaction = rememberInteractionState(disabled = off)
        val target = addMonths(state.month, direction * page)
        val requester = remember { FocusRequester() }
        val current = CalendarNavState(target, off, interaction.value)
        PartElement(
            render,
            current,
            library = modifier,
            wiring = Modifier
                .uiSlot(slot)
                .interactionTracking(interaction, focusable = false)
                .takeFocusOnPress(requester, enabled = !off)
                .uiPress(enabled = !off) { _ ->
                    runtime.mutate { if (direction < 0) it.goPrevious() else it.goNext() }
                }
                .semantics {
                    role = Role.Button
                    contentDescription = label
                    if (off) disabled()
                },
            content = { content(current) },
        )
    }

    /** `CalendarHeading`: names the months shown (`October 2026`, `October – November 2026`); announced politely when it changes. */
    @Composable
    public fun CalendarHeading(
        modifier: Modifier = Modifier,
        render: PartRender<CalendarHeadingState>? = null,
        content: @Composable (CalendarHeadingState) -> Unit,
    ) {
        runtime.revision.read()
        val state = runtime.state
        val d = runtime.display
        val label = headingLabel(d.names, d.monthFormat, state.month, addMonths(state.month, state.config.months - 1))
        val current = CalendarHeadingState(state.month, label)
        PartElement(
            render,
            current,
            library = modifier,
            wiring = Modifier
                .uiSlot("calendar-heading")
                .semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = label
                },
            content = { content(current) },
        )
    }

    /** `CalendarMonthSelect`: the months of the locale; selecting one changes the first month shown (reason `select-change`). */
    @Composable
    public fun CalendarMonthSelect(
        modifier: Modifier = Modifier,
        render: PartRender<CalendarSelectState>? = null,
        content: @Composable (CalendarSelectState) -> Unit,
    ) {
        runtime.revision.read()
        val state = runtime.state
        val d = runtime.display
        val min = state.config.min
        val max = state.config.max
        val year = state.month.year
        val options = (1..12).map {
            val outside = (min != null && year * 12 + it < min.year * 12 + min.month) || (max != null && year * 12 + it > max.year * 12 + max.month)
            CalendarSelectOption(it, monthLabel(d.names, d.monthFormat, it), it == state.month.month, outside)
        }
        val current = CalendarSelectState(state.month.month, options, calendarDisabled) { m ->
            !calendarDisabled && runtime.mutate { it.selectMonth(m) }
        }
        PartElement(
            render,
            current,
            library = modifier,
            wiring = Modifier.uiSlot("calendar-month-select"),
            content = { content(current) },
        )
    }

    /** `CalendarYearSelect`: years from `min` to `max`, or ten years either side of the shown year without bounds. */
    @Composable
    public fun CalendarYearSelect(
        modifier: Modifier = Modifier,
        render: PartRender<CalendarSelectState>? = null,
        content: @Composable (CalendarSelectState) -> Unit,
    ) {
        runtime.revision.read()
        val state = runtime.state
        val shown = state.month.year
        val from = state.config.min?.year ?: (shown - 10)
        val to = state.config.max?.year ?: (shown + 10)
        val options = (from..to).map { CalendarSelectOption(it, it.toString(), it == shown) }
        val current = CalendarSelectState(shown, options, calendarDisabled) { y ->
            !calendarDisabled && runtime.mutate { it.selectYear(y) }
        }
        PartElement(
            render,
            current,
            library = modifier,
            wiring = Modifier.uiSlot("calendar-year-select"),
            content = { content(current) },
        )
    }

    /**
     * A whole month as one block: a [CalendarGrid] with its [CalendarWeekdays] and a [CalendarDay] per cell of
     * [CalendarWeeks], so slots, keys and semantics are those of the parts. [cellModifier] goes on every weekday header
     * and day; give it a size so the columns line up. [weekday] and [day] draw the inside of a cell, by default its
     * label. [modifier] and [render] are the grid's. Compose the parts yourself for week numbers or a day `onPress`.
     */
    @Composable
    public fun CalendarMonth(
        modifier: Modifier = Modifier,
        offset: Int = 0,
        cellModifier: Modifier = Modifier,
        weekday: @Composable (CalendarWeekdayState) -> Unit = { BasicText(it.label) },
        render: PartRender<CalendarGridState>? = null,
        day: @Composable (CalendarDayState) -> Unit = { BasicText(it.label) },
    ) {
        CalendarGrid(modifier, offset, render) {
            Column {
                CalendarWeekdays { index -> CalendarWeekday(index, cellModifier, content = weekday) }
                CalendarWeeks { cell -> CalendarDay(cell.date, cellModifier, content = day) }
            }
        }
    }

    /**
     * `CalendarGrid`: one month's grid ([offset] 0 is the first shown month), named by its month. Keyboard focus is a single
     * tab stop: arrows move by day/week, Home/End within the week, PageUp/PageDown by month (Shift: year), Enter/Space
     * select, Escape cancels an unfinished range.
     */
    @Composable
    public fun CalendarGrid(
        modifier: Modifier = Modifier,
        offset: Int = 0,
        render: PartRender<CalendarGridState>? = null,
        content: @Composable (CalendarGridState) -> Unit,
    ) {
        runtime.revision.read()
        val state = runtime.state
        val d = runtime.display
        val month = state.monthAt(offset)
        val byDate = month.weeks.flatten().associateBy { it.date }
        val weekdays = List(7) { (state.config.weekStartsOn + it) % 7 }
        val label = monthYearLabel(d.names, d.monthFormat, month.month)
        val showOutside = state.config.showOutsideDays
        val grid = CalendarGridState(
            month = month.month,
            label = label,
            weekdays = weekdays,
            weeks = month.weeks.map { week ->
                week.map { CalendarGridCell(it.date, it.outside, it.outside && !showOutside) }
            },
            weekNumbers = month.weekNumbers,
            disabled = calendarDisabled,
        )
        PartElement(
            render,
            grid,
            library = modifier,
            wiring = Modifier
                .uiSlot("calendar-grid")
                .semantics {
                    contentDescription = label
                    collectionInfo = CollectionInfo(rowCount = month.weeks.size + 1, columnCount = 7)
                    if (calendarDisabled) disabled()
                },
            content = {
                CompositionLocalProvider(LocalGridContext provides GridContext(month, offset, byDate, runtime.tabStop())) { content(grid) }
            },
        )
    }

    /**
     * `CalendarWeekdays`: the header row; [content] renders the column header at an index (usually a [CalendarWeekday]).
     * An element of your own ([render]) lays the headers out as a row.
     */
    @Composable
    public fun CalendarWeekdays(
        modifier: Modifier = Modifier,
        weekNumberHeader: (@Composable () -> Unit)? = null,
        render: PartRender<Unit>? = null,
        content: @Composable (index: Int) -> Unit,
    ) {
        PartElement(
            render,
            Unit,
            library = modifier,
            wiring = Modifier.uiSlot("calendar-weekdays"),
            content = {
                weekNumberHeader?.invoke()
                repeat(7) { content(it) }
            },
        ) { element, inner -> Row(element) { inner() } }
    }

    /** `CalendarWeekday` for column [index]: a column header named by the full weekday. */
    @Composable
    public fun CalendarWeekday(
        index: Int,
        modifier: Modifier = Modifier,
        render: PartRender<CalendarWeekdayState>? = null,
        content: @Composable (CalendarWeekdayState) -> Unit,
    ) {
        val d = runtime.display
        val weekday = (runtime.state.config.weekStartsOn + index) % 7
        val label = weekdayLabel(d.names, d.weekdayFormat, weekday)
        val name = d.names.weekdays[weekday]
        val current = CalendarWeekdayState(weekday, label, name)
        PartElement(
            render,
            current,
            library = modifier,
            wiring = Modifier.uiSlot("calendar-weekday").semantics { contentDescription = name },
            content = { content(current) },
        )
    }

    /**
     * `CalendarWeeks`: one row per week of the enclosing grid; [content] renders each cell (usually a [CalendarDay]).
     * [weekNumber] renders an optional leading week-number cell per row (ISO 8601 numbers when weeks start on Monday).
     * An element of your own ([render]) lays the week rows out as a column.
     */
    @Composable
    public fun CalendarWeeks(
        modifier: Modifier = Modifier,
        weekNumber: (@Composable (Int) -> Unit)? = null,
        render: PartRender<Unit>? = null,
        content: @Composable (CalendarGridCell) -> Unit,
    ) {
        val grid = LocalGridContext.current ?: return
        val showOutside = runtime.state.config.showOutsideDays
        PartElement(
            render,
            Unit,
            library = modifier,
            wiring = Modifier.uiSlot("calendar-weeks"),
            content = {
                grid.month.weeks.forEachIndexed { row, week ->
                    Row(Modifier.uiSlot("calendar-week")) {
                        weekNumber?.invoke(grid.month.weekNumbers[row])
                        week.forEach { content(CalendarGridCell(it.date, it.outside, it.outside && !showOutside)) }
                    }
                }
            },
        ) { element, inner -> Column(element) { inner() } }
    }

    /**
     * `CalendarDay` for [value] in the enclosing grid. Pressing selects it (per mode); focusable only while it is the grid's
     * tab stop, or while the stop's day is not on screen (a month scrolled out of a lazy list, a day you leave out), when a
     * day on screen may take focus and becomes the stop. Days of another month are pressable but not focusable. Disabled
     * (out of `min`/`max`) days are inert, unavailable days stay focusable. Hidden outside days keep their space but are
     * removed from the tree. A screen reader hears [com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings.calendarDay].
     * [render] draws the element of the day instead ([PartRender]).
     *
     * [onPress] hears every press of the day with what pressed it: pointer, Enter or Space, or a screen reader's click. It
     * runs after the press has selected, so also for a press that changed nothing (the day already selected, an
     * unavailable or read-only one), which `onValueChange` does not report. A disabled or hidden day has no press.
     */
    @Composable
    public fun CalendarDay(
        value: IsoDate,
        modifier: Modifier = Modifier,
        onPress: ((ChangeSource) -> Unit)? = null,
        render: PartRender<CalendarDayState>? = null,
        content: @Composable (CalendarDayState) -> Unit,
    ) {
        val latestPress by rememberUpdatedState(onPress)
        runtime.revision.read()
        val grid = LocalGridContext.current ?: return
        val day = grid.byDate[value] ?: return

        val state = runtime.state
        val showOutside = state.config.showOutsideDays
        val hidden = day.outside && !showOutside
        // An unavailable day, or one that cannot end the range, keeps focus and only refuses the pick.
        val inert = hidden || state.isDisabled(value)
        val focusFlow = runtime.dayFocus
        val tabStop = grid.tabStop == value && !day.outside
        val pending = focusFlow.pending == value && !day.outside
        val interaction = rememberInteractionState(disabled = inert, selected = day.selected)
        val requester = remember(value) { focusFlow.requesterFor(value) }
        if (pending && !day.outside) {
            LaunchedEffect(value, focusFlow.pending) {
                repeat(3) {
                    withFrameNanos { }
                    try {
                        requester.requestFocus()
                        if (focusFlow.focusedDate == value) return@LaunchedEffect
                    } catch (_: IllegalStateException) {
                        // not attached yet
                    }
                }
            }
        }
        val current = CalendarDayState(
            date = value,
            label = day.label,
            selected = day.selected,
            today = day.today,
            outside = day.outside,
            disabled = day.disabled,
            unavailable = day.unavailable,
            hidden = hidden,
            focused = focusFlow.focusedDate == value,
            rangeStart = day.rangeStart,
            rangeEnd = day.rangeEnd,
            inRange = day.inRange,
            preview = day.preview,
            interaction = interaction.value,
        )
        val strings = LocalScreenReaderStrings.current
        val full = strings.calendarDay(value, runtime.display.names)
        PartElement(
            render,
            current,
            library = (if (hidden) modifier.alpha(0f) else modifier)
                .then(if (runtime.agentHidden?.matches(value) == true) Modifier.agentHidden() else Modifier),
            wiring = Modifier
                .uiSlot("calendar-day")
                .agentOption(runtime, value)
                .interactionTracking(interaction, focusable = false)
                .then(
                    if (hidden) {
                        Modifier
                    } else {
                        // A press must never leave the grid without focus: popups read that as focus leaving.
                        Modifier.pointerInput(value, grid.tabStop, inert, day.outside) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                down.consume()
                                val target = if (inert || day.outside) grid.tabStop else value
                                if (target != null) {
                                    focusFlow.pending = target
                                    Snapshot.sendApplyNotifications()
                                    try {
                                        focusFlow.requesterFor(target).requestFocus()
                                    } catch (_: IllegalStateException) {
                                        // not attached
                                    }
                                }
                            }
                        }
                    },
                )
                .then(
                    if (inert || day.outside) {
                        Modifier
                    } else {
                        Modifier
                            .then(DayPlacedElement(focusFlow.placed, value))
                            .focusRequester(requester)
                            .focusProperties {
                                canFocus = tabStop ||
                                    focusFlow.pending == value ||
                                    focusFlow.focusedDate == value ||
                                    focusFlow.standIn(runtime::tabStop) == value
                            }
                            .onFocusChanged {
                                if (it.isFocused) {
                                    focusFlow.focusedDate = value
                                    if (focusFlow.pending == value) focusFlow.pending = null
                                    if (state.focused != value) runtime.mutate { s -> s.focus(value, FocusedDateReason.FocusIn) }
                                } else if (focusFlow.focusedDate == value) {
                                    focusFlow.focusedDate = null
                                }
                            }
                            .focusable()
                    },
                )
                .then(
                    if (inert) {
                        Modifier
                    } else {
                        Modifier
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown || event.hasCommandModifier()) return@onPreviewKeyEvent false
                                val key = event.key.toCalendarKey() ?: return@onPreviewKeyEvent false
                                val confirm = key == CalendarKey.Enter || key == CalendarKey.Space
                                val handled = if (confirm && runtime.selectHandler != null) {
                                    runtime.mutate { runtime.select(it.focused, ChangeSource.Keyboard) }
                                    true
                                } else {
                                    runtime.mutate { it.onKey(key, event.isShiftPressed) }
                                }
                                if (handled && key != CalendarKey.Escape) runtime.focusDate(state.focused)
                                if (confirm) latestPress?.invoke(ChangeSource.Keyboard)
                                handled
                            }
                            .pointerInput(value) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val up = waitForUpOrCancellation()
                                    if (up != null) {
                                        val source = down.type.toChangeSource()
                                        press(value, source)
                                        latestPress?.invoke(source)
                                    }
                                }
                            }
                            .pointerInput(value) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        when (event.type) {
                                            PointerEventType.Enter -> hover(value)
                                            PointerEventType.Exit -> hover(null)
                                        }
                                    }
                                }
                            }
                    },
                )
                .then(
                    if (hidden) {
                        Modifier.hideSubtreeFromAccessibility()
                    } else {
                        Modifier.semantics {
                            contentDescription = full
                            calendarDate = value.toString()
                            this.selected = day.selected
                            val flags = listOfNotNull(
                                if (day.today) strings.today else null,
                                if (day.unavailable) strings.unavailable else null,
                                if (day.rangeStart) strings.rangeStart else null,
                                if (day.rangeEnd) strings.rangeEnd else null,
                            )
                            if (flags.isNotEmpty()) stateDescription = flags.joinToString(", ")
                            if (day.disabled) disabled()
                            if (!inert) {
                                onClick {
                                    press(value, ChangeSource.Virtual)
                                    latestPress?.invoke(ChangeSource.Virtual)
                                    true
                                }
                            }
                        }
                    },
                ),
            content = { content(current) },
        )
    }

    private fun press(date: IsoDate, source: ChangeSource) {
        runtime.mutate {
            if (it.isDisabled(date)) return@mutate
            if (!runtime.select(date, source)) it.focus(date)
        }
        runtime.focusDate(date)
    }

    private fun hover(date: IsoDate?) {
        val state = runtime.state
        if (state.hovered == date) return
        state.hover(date)
        if (state.anchor != null) runtime.revision.bump()
    }
}

/**
 * A press on an element that is only `focusable` does not move focus to it; without this a press inside a popup leaves
 * nothing focused and the popup reads that as focus leaving. Apply before the element's own focus handling.
 */
internal fun Modifier.takeFocusOnPress(requester: FocusRequester, enabled: Boolean = true): Modifier = if (!enabled) {
    this
} else {
    this
        .focusRequester(requester)
        .pointerInput(requester) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                try {
                    requester.requestFocus()
                } catch (_: IllegalStateException) {
                    // not attached
                }
            }
        }
}
