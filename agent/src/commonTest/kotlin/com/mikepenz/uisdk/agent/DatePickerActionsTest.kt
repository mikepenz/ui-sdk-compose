@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.IsoDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val PICKER_ACTIONS = listOf("setOpen", "setValue", "clear", "setMonth", "previous", "next").map { "date-picker.$it" }.toSet()

private const val OFFERED = "run=[setOpen(open)|setValue(date...)|clear|setMonth(month)|previous|next]"

/** The named actions of a date picker, through the bridge. */
abstract class DatePickerActionsTest(private val via: Via) {
    private var value: DateSelection = DateSelection.Empty

    @Test
    fun theyStayOfferedWhileTheCalendarIsOpen() = agentTest(
        via,
        AgentPolicy(actions = PICKER_ACTIONS),
        content = {
            PopupHost {
                DatePicker(today = IsoDate(2026, 11, 2), onValueChange = { v, _ -> value = v?.let(DateSelection::Single) ?: DateSelection.Empty }) {
                    Row(Modifier.agentLabel("Due")) {
                        DatePickerInput { info ->
                            info.segments.indices.forEach { i -> DateInputSegment(i) { Box(Modifier.size(24.dp, 20.dp)) } }
                        }
                        DatePickerTrigger(Modifier.agentLabel("Due")) { Box(Modifier.size(30.dp)) }
                    }
                    DatePickerContent {
                        CalendarPrevious { BasicText("Previous") }
                        CalendarNext { BasicText("Next") }
                        CalendarGrid {
                            CalendarWeeks { cell -> CalendarDay(cell.date, Modifier.size(20.dp)) { BasicText(it.label) } }
                        }
                    }
                }
            }
        },
    ) {
        assertTrue(OFFERED in snapshot(), snapshot())
        ok(runStep("Due", "setOpen", "true"))
        assertTrue(OFFERED in snapshot(), snapshot())
        ok(runStep("Due", "next"), runStep("Due", "setValue", "2026-12-24"))
        assertEquals(DateSelection.Single(IsoDate(2026, 12, 24)), value)
        ok(runStep("Due", "clear"), runStep("Due", "setOpen", "false"))
        assertEquals(DateSelection.Empty, value)
    }
}

class SemanticsDatePickerActionsTest : DatePickerActionsTest(Via.Semantics)

class RegistryDatePickerActionsTest : DatePickerActionsTest(Via.Registry)
