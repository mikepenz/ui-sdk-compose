package com.mikepenz.uisdk.components.datepicker

import com.mikepenz.uisdk.components.calendar.canPick
import com.mikepenz.uisdk.components.calendar.days
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.DatePickerOpenReason
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.MonthChangeReason

/** The first day of the month written as `YYYY-MM` (or a date in it). */
private fun monthArgument(text: String): IsoDate? =
    IsoDate.parse(if (text.length == 7) "$text-01" else text)?.let { IsoDate(it.year, it.month, 1) }

/** The named actions of a date picker. */
internal fun datePickerActions(gate: AgentActionGate, runtime: DatePickerRuntime): List<AgentAction> {
    fun choose(next: DateSelection): String? {
        if (runtime.picker.selection == next) return null
        val answer = agentChange(isThere = false) {
            runtime.mutate { it.calendar.setSelection(next, DateValueReason.Imperative) }
        }
        // A half typed range and drafts in the inputs would otherwise stay over the new value.
        if (answer == null) runtime.resetText()
        return answer
    }

    /** The months are a person's to page only while they are shown. */
    fun navigate(run: () -> String?): String? = when {
        runtime.suppressed -> AgentRefusal.DISABLED
        !runtime.picker.open -> AgentRefusal.UNAVAILABLE
        else -> run()
    }
    return listOf(
        gate.booleanAction("setOpen", "open", changesValue = false) { open ->
            when {
                runtime.picker.open == open -> null
                runtime.suppressed -> AgentRefusal.DISABLED
                !open && !runtime.dismissible -> AgentRefusal.UNAVAILABLE
                else -> {
                    runtime.openAccepted = false
                    val changed = runtime.mutate {
                        if (open) it.open(DatePickerOpenReason.Imperative) else it.close(DatePickerOpenReason.Imperative)
                    }
                    if (changed || runtime.openAccepted) null else AgentRefusal.CANCELED
                }
            }
        },
        gate.action(
            "setValue",
            AgentArg("date", maxLength = 10, rest = true, accepts = { IsoDate.parse(it) != null }),
            unnamedItems = true,
        ) { values ->
            val dates = values.mapNotNull(IsoDate::parse)
            val range = runtime.picker.calendar.config.mode == CalendarMode.Range
            if (dates.size != values.size || dates.size != if (range) 2 else 1) return@action AgentRefusal.ARGUMENTS
            val next = if (range) DateSelection.Span(DateRange.ordered(dates[0], dates[1])) else DateSelection.Single(dates[0])
            when {
                dates.any(runtime.calendar::hidesFromAgent) -> AgentRefusal.DISABLED_OPTION
                !runtime.picker.calendar.canPick(next) -> AgentRefusal.UNAVAILABLE
                else -> choose(next)
            }
        },
        gate.action("clear") {
            if (runtime.picker.selection.days().any(runtime.calendar::hidesFromAgent)) return@action AgentRefusal.UNAVAILABLE
            runtime.resetText()
            choose(DateSelection.Empty)
        },
        gate.action("setMonth", AgentArg("month", maxLength = 10, accepts = { monthArgument(it) != null }), changesValue = false) { values ->
            val month = monthArgument(values.single()) ?: return@action AgentRefusal.ARGUMENTS
            navigate {
                val calendar = runtime.picker.calendar
                val min = calendar.config.min
                val max = calendar.config.max
                when {
                    min != null && month < IsoDate(min.year, min.month, 1) -> AgentRefusal.OUT_OF_RANGE
                    max != null && month > max -> AgentRefusal.OUT_OF_RANGE
                    else -> agentChange(calendar.month == month) { runtime.turnMonths { it.showMonth(month, MonthChangeReason.Imperative) } }
                }
            }
        },
        gate.action("previous", changesValue = false) {
            navigate {
                if (!runtime.picker.calendar.canGoPrevious) {
                    AgentRefusal.OUT_OF_RANGE
                } else {
                    agentChange(isThere = false) { runtime.turnMonths { it.goPrevious(MonthChangeReason.Imperative) } }
                }
            }
        },
        gate.action("next", changesValue = false) {
            navigate {
                if (!runtime.picker.calendar.canGoNext) {
                    AgentRefusal.OUT_OF_RANGE
                } else {
                    agentChange(isThere = false) { runtime.turnMonths { it.goNext(MonthChangeReason.Imperative) } }
                }
            }
        },
    )
}
