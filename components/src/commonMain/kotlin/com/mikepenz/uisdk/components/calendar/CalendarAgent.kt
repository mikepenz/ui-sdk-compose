package com.mikepenz.uisdk.components.calendar

import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.CalendarState
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.MonthChangeReason
import com.mikepenz.uisdk.core.date.startOfMonth

/** The selection as agents read and write it: ISO dates, a range as `start..end`; `null` when nothing is selected. */
internal fun DateSelection.agentText(hidden: (IsoDate) -> Boolean): String? = when (this) {
    DateSelection.Empty -> null
    is DateSelection.Single -> date.takeUnless(hidden)?.toString()
    is DateSelection.Multiple -> dates.filterNot(hidden).joinToString(", ").ifEmpty { null }
    // Half a range says nothing that can be written back.
    is DateSelection.Span -> if (hidden(range.start) || hidden(range.end)) null else "${range.start}..${range.end}"
}

/**
 * Selects what an agent wrote through [mutate]. `null` on success (also when it already is the selection), else why it
 * was refused. A day that is [hidden] from the agent is left as it is: it is not picked, picked ones stay where several
 * can be, and no selection that holds one is emptied.
 */
internal fun CalendarState.agentSelect(
    values: List<String>,
    hidden: (IsoDate) -> Boolean,
    mutate: (DateValueReason, DateSelection) -> Boolean,
): String? {
    val parsed = parseSelection(values, config.mode)
        ?: return when (config.mode) {
            CalendarMode.Single -> "takes a date as YYYY-MM-DD"
            CalendarMode.Multiple -> "takes dates as YYYY-MM-DD"
            CalendarMode.Range -> "takes a range as YYYY-MM-DD..YYYY-MM-DD"
        }
    if (parsed == selection) return null
    val picked = selection.days()
    if (parsed.days().any { hidden(it) && it !in picked }) return "that cannot be picked"
    val kept = picked.filter(hidden)
    val next = when {
        kept.isEmpty() -> parsed
        config.mode == CalendarMode.Multiple -> DateSelection.Multiple((parsed.days() + kept).distinct().sorted())
        parsed == DateSelection.Empty -> return AgentRefusal.UNAVAILABLE
        else -> parsed
    }
    if (next == selection) return null
    // Named by what was asked for: what is kept beside it can be hidden.
    if (!canPick(next)) return "${parsed.agentText(hidden) ?: "that"} cannot be picked"
    return if (mutate(DateValueReason.Imperative, next)) null else "refused"
}

private fun parseSelection(values: List<String>, mode: CalendarMode): DateSelection? {
    val parts = values.flatMap { it.split("..", ",") }.map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.isEmpty()) return DateSelection.Empty
    val dates = parts.map { IsoDate.parse(it) ?: return null }
    return when (mode) {
        CalendarMode.Single -> dates.singleOrNull()?.let { DateSelection.Single(it) }
        CalendarMode.Multiple -> DateSelection.Multiple(dates.distinct().sorted())
        CalendarMode.Range -> dates.takeIf { it.size == 2 && it[0] <= it[1] }?.let { DateSelection.Span(DateRange(it[0], it[1])) }
    }
}

/** The selected days, of a range its ends. */
internal fun DateSelection.days(): List<IsoDate> = when (this) {
    DateSelection.Empty -> emptyList()
    is DateSelection.Single -> listOf(date)
    is DateSelection.Multiple -> dates
    is DateSelection.Span -> listOf(range.start, range.end)
}

/**
 * The named actions of a calendar. The answers name no date: an argument is what the agent wrote, not something the
 * calendar has. Paging the months changes no value, so it stays for a read-only calendar.
 */
internal fun calendarActions(gate: AgentActionGate, runtime: CalendarRuntime): List<AgentAction> {
    fun write(next: DateSelection): String? =
        if (runtime.mutate { it.setSelection(next, DateValueReason.Imperative) }) null else AgentRefusal.CANCELED

    fun select(values: List<String>): String? {
        val state = runtime.state
        val dates = values.map { IsoDate.parse(it) ?: return AgentRefusal.ARGUMENTS }.distinct()

        // A day that is hidden from the agent is left as it is, like one that cannot be picked.
        fun hidden(date: IsoDate) = runtime.hidesFromAgent(date)
        fun selectable(date: IsoDate) = state.isSelectable(date) && !hidden(date)

        // Only a `deselectable` calendar can be emptied by hand, except that every date of a multiple one can be toggled.
        fun empty(): String? = when {
            state.selection == DateSelection.Empty -> null
            state.selection.days().any(::hidden) -> AgentRefusal.UNAVAILABLE
            state.config.deselectable -> write(DateSelection.Empty)
            else -> AgentRefusal.UNAVAILABLE
        }
        return when (state.config.mode) {
            CalendarMode.Single -> when {
                dates.size > 1 -> AgentRefusal.ONE_OPTION
                dates.isEmpty() -> empty()
                state.selection == DateSelection.Single(dates[0]) -> null
                !selectable(dates[0]) -> AgentRefusal.DISABLED_OPTION
                else -> write(DateSelection.Single(dates[0]))
            }
            CalendarMode.Multiple -> {
                val selected = (state.selection as? DateSelection.Multiple)?.dates.orEmpty()
                if (!dates.all { it in selected || selectable(it) }) return AgentRefusal.DISABLED_OPTION
                val next = (selected.filter { !selectable(it) } + dates).distinct().sorted()
                if (next == selected) null else write(if (next.isEmpty()) DateSelection.Empty else DateSelection.Multiple(next))
            }
            CalendarMode.Range -> when {
                values.isEmpty() -> empty()
                values.size != 2 -> AgentRefusal.ARGUMENTS
                else -> {
                    val start = IsoDate.parse(values[0])!!
                    val end = IsoDate.parse(values[1])!!
                    val span = DateSelection.Span(DateRange.ordered(start, end))
                    when {
                        end < start -> AgentRefusal.ARGUMENTS
                        state.selection == span -> null
                        !selectable(start) || !selectable(end) -> AgentRefusal.DISABLED_OPTION
                        !state.isRangeValid(span.range) -> AgentRefusal.UNAVAILABLE
                        else -> write(span)
                    }
                }
            }
        }
    }

    fun page(possible: Boolean, turn: (CalendarState) -> Boolean): String? = when {
        !possible -> AgentRefusal.UNAVAILABLE
        runtime.mutate(turn) -> null
        else -> AgentRefusal.CANCELED
    }

    return listOf(
        gate.action("setValue", AgentArg("date", rest = true), unnamedItems = true, run = ::select),
        gate.action("setMonth", AgentArg("month"), changesValue = false) { values ->
            val config = runtime.state.config
            val month = IsoDate.parse("${values.single()}-01")
            when {
                month == null -> AgentRefusal.ARGUMENTS
                config.min != null && month < startOfMonth(config.min!!) -> AgentRefusal.OUT_OF_RANGE
                config.max != null && month > startOfMonth(config.max!!) -> AgentRefusal.OUT_OF_RANGE
                else -> agentChange(isThere = runtime.state.month == month) {
                    runtime.mutate { it.showMonth(month, MonthChangeReason.Imperative) }
                }
            }
        },
        gate.action("previous", changesValue = false) {
            page(runtime.state.canGoPrevious) { it.goPrevious(MonthChangeReason.Imperative) }
        },
        gate.action("next", changesValue = false) {
            page(runtime.state.canGoNext) { it.goNext(MonthChangeReason.Imperative) }
        },
    )
}
