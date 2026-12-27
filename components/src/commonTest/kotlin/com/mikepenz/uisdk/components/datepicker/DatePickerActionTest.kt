@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.datepicker

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.calendar.TestParts
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.listpopup.act
import com.mikepenz.uisdk.components.listpopup.actions
import com.mikepenz.uisdk.components.listpopup.declarations
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DatePickerOpenReason
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import com.mikepenz.uisdk.core.date.IsoDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val NAMES = listOf("setOpen", "setValue", "clear", "setMonth", "previous", "next")

class DatePickerActionTest {
    private val values = mutableListOf<Triple<DateSelection, DateValueReason, ChangeSource>>()
    private val opens = mutableListOf<Triple<Boolean, DatePickerOpenReason, ChangeSource>>()
    private val months = mutableListOf<IsoDate>()
    private var disabled by mutableStateOf(false)
    private var readOnly by mutableStateOf(false)
    private var suppressed by mutableStateOf(false)
    private var open by mutableStateOf<Boolean?>(null)
    private var cancel = false

    private fun ComposeUiTest.show(mode: CalendarMode = CalendarMode.Single, trigger: Boolean = true) {
        setContent {
            PopupHost(suppressed = suppressed) {
                TestDatePicker(
                    mode = mode,
                    today = IsoDate(2026, 11, 2),
                    min = IsoDate(2026, 10, 5),
                    max = IsoDate(2027, 1, 20),
                    unavailable = DateMatcher.Dates(setOf(IsoDate(2026, 11, 11))),
                    disabled = disabled,
                    readOnly = readOnly,
                    open = open,
                    onOpenChange = { o, d ->
                        opens += Triple(o, d.reason, d.source)
                        if (cancel) d.cancel()
                    },
                    onValueChange = { v, d ->
                        values += Triple(v, d.reason, d.source)
                        if (cancel) d.cancel()
                    },
                    onMonthChange = { m, _ -> months += m },
                ) {
                    Row {
                        DatePickerInput { info ->
                            info.segments.indices.forEach { i -> DateInputSegment(i) { Box(Modifier.size(20.dp)) } }
                        }
                        if (trigger) DatePickerTrigger { Box(Modifier.size(30.dp)) }
                    }
                    DatePickerContent { TestParts() }
                }
            }
        }
    }

    private fun ComposeUiTest.run(name: String, vararg args: String, on: String = "date-picker-trigger"): String? {
        val result = act(on, name, *args)
        waitForIdle()
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        return result
    }

    private val once = NAMES.associateWith { 1 }

    @Test
    fun theTriggerAloneDeclaresItsRowAlsoWhileTheCalendarIsOpen() = runComposeUiTest {
        show()
        assertEquals(NAMES, actions("date-picker-trigger").map { it.spec.name })
        assertEquals(once, declarations())
        assertNull(run("setOpen", "true"))
        assertEquals(once, declarations())
    }

    @Test
    fun withoutATriggerTheInputDeclaresThem() = runComposeUiTest {
        show(trigger = false)
        assertEquals(NAMES, actions("date-picker-input").map { it.spec.name })
        assertEquals(once, declarations())
    }

    @Test
    fun itOpensPagesAndClosesAsTheAgent() = runComposeUiTest {
        show()
        assertEquals(AgentRefusal.UNAVAILABLE, run("next"))
        assertEquals(AgentRefusal.UNAVAILABLE, run("previous"))
        assertEquals(AgentRefusal.UNAVAILABLE, run("setMonth", "2026-12"))
        assertNull(run("setOpen", "true"))
        assertNull(run("next"))
        assertNull(run("previous"))
        assertNull(run("previous"))
        assertEquals(AgentRefusal.OUT_OF_RANGE, run("previous"))
        assertNull(run("setMonth", "2027-01"))
        assertNull(run("setMonth", "2027-01-31"))
        assertEquals(AgentRefusal.OUT_OF_RANGE, run("next"))
        assertEquals(AgentRefusal.OUT_OF_RANGE, run("setMonth", "2027-02"))
        assertEquals(AgentRefusal.OUT_OF_RANGE, run("setMonth", "2026-09"))
        assertEquals(AgentRefusal.ARGUMENTS, run("setMonth", "2026-13"))
        assertEquals(listOf(12, 11, 10, 1).map { it to 1 }, months.map { it.month to it.day })
        assertNull(run("setOpen", "false"))
        assertNull(run("setOpen", "false"))
        assertEquals(listOf(true, false).map { Triple(it, DatePickerOpenReason.Imperative, ChangeSource.Agent) }, opens)
    }

    @Test
    fun turningTheMonthFromCodeKeepsTheCalendarOpen() = runComposeUiTest {
        var api: DatePickerApi? = null
        setContent {
            DatePicker(today = IsoDate(2026, 11, 2), defaultOpen = false) {
                api = this.api
                DatePickerTrigger { Box(Modifier.size(30.dp)) }
                DatePickerContent { TestParts() }
            }
        }
        // Opened from code, so the focus is on a day and not on the trigger.
        runOnIdle { assertTrue(api!!.open()) }
        waitForIdle()
        for (turn in listOf<DatePickerApi.() -> Boolean>({ next() }, { previous() }, { setMonth(IsoDate(2027, 3, 1)) })) {
            runOnIdle { assertTrue(api!!.turn()) }
            mainClock.advanceTimeBy(1_000)
            waitForIdle()
            runOnIdle { assertTrue(api!!.isOpen) }
        }
    }

    @Test
    fun itSetsAndClearsADate() = runComposeUiTest {
        show()
        assertNull(run("setValue", "2026-11-05"))
        assertNull(run("setValue", "2026-11-05"))
        assertNull(run("clear"))
        assertNull(run("clear"))
        val chosen = listOf(DateSelection.Single(IsoDate(2026, 11, 5)), DateSelection.Empty)
        assertEquals(chosen.map { Triple(it, DateValueReason.Imperative, ChangeSource.Agent) }, values)
    }

    @Test
    fun aDateThatCannotBePickedOrDoesNotReadIsRefused() = runComposeUiTest {
        show()
        for (date in listOf("2026-11-11", "2026-10-04", "2027-01-21")) assertEquals(AgentRefusal.UNAVAILABLE, run("setValue", date), date)
        assertEquals(AgentRefusal.ARGUMENTS, run("setValue"))
        assertEquals(AgentRefusal.ARGUMENTS, run("setValue", "11/05/2026"))
        assertEquals(AgentRefusal.ARGUMENTS, run("setValue", "2026-11-05", "2026-11-06"))
        assertEquals(emptyList(), values)
    }

    @Test
    fun aRangeTakesItsTwoEnds() = runComposeUiTest {
        show(mode = CalendarMode.Range)
        assertEquals(AgentRefusal.ARGUMENTS, run("setValue", "2026-11-05"))
        assertNull(run("setValue", "2026-11-09", "2026-11-05"))
        // An unavailable day inside the range.
        assertEquals(AgentRefusal.UNAVAILABLE, run("setValue", "2026-11-09", "2026-11-13"))
        assertEquals(listOf(DateSelection.Span(DateRange(IsoDate(2026, 11, 5), IsoDate(2026, 11, 9)))), values.map { it.first })
    }

    @Test
    fun aDisabledReadOnlyOrSuppressedPickerIsLeftAlone() = runComposeUiTest {
        show()
        val all = listOf(
            "setOpen" to listOf("true"),
            "setValue" to listOf("2026-11-05"),
            "clear" to emptyList(),
            "setMonth" to listOf("2026-12"),
            "previous" to emptyList(),
            "next" to emptyList(),
        )
        disabled = true
        waitForIdle()
        for ((name, args) in all) assertEquals(AgentRefusal.DISABLED, run(name, *args.toTypedArray()), name)
        disabled = false
        readOnly = true
        waitForIdle()
        for ((name, args) in all.subList(1, 3)) assertEquals(AgentRefusal.READ_ONLY, run(name, *args.toTypedArray()), name)
        for ((name, args) in all.drop(3)) assertEquals(AgentRefusal.UNAVAILABLE, run(name, *args.toTypedArray()), name)
        readOnly = false
        suppressed = true
        waitForIdle()
        assertEquals(AgentRefusal.DISABLED, run("setOpen", "true"))
        assertEquals(AgentRefusal.DISABLED, run("next"))
        assertEquals(emptyList(), opens)
        assertEquals(emptyList(), values)
    }

    @Test
    fun aCanceledChangeFails() = runComposeUiTest {
        show()
        cancel = true
        assertEquals(AgentRefusal.CANCELED, run("setValue", "2026-11-05"))
        assertEquals(AgentRefusal.CANCELED, run("setOpen", "true"))
    }

    @Test
    fun aControlledPickerWaitingForItsOwnerCountsAsAsked() = runComposeUiTest {
        open = false
        show()
        assertNull(run("setOpen", "true"))
        assertEquals(listOf(true), opens.map { it.first })
        assertEquals(AgentRefusal.UNAVAILABLE, run("next"))
        cancel = true
        assertEquals(AgentRefusal.CANCELED, run("setOpen", "true"))
    }
}
