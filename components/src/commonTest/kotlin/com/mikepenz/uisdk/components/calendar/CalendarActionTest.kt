package com.mikepenz.uisdk.components.calendar

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.controlsupport.actionRow
import com.mikepenz.uisdk.components.controlsupport.runAction
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.MonthChangeReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class CalendarActionTest {
    private var selection: DateSelection = DateSelection.Empty
    private var shown: IsoDate? = null
    private val values = mutableListOf<Pair<DateValueReason, ChangeSource>>()
    private val months = mutableListOf<Pair<MonthChangeReason, ChangeSource>>()

    @Composable
    private fun Demo(
        mode: CalendarMode = CalendarMode.Single,
        disabled: Boolean = false,
        readOnly: Boolean = false,
        deselectable: Boolean = false,
        cancel: Boolean = false,
    ) {
        Calendar(
            mode = mode,
            today = IsoDate(2026, 3, 10),
            min = IsoDate(2026, 2, 1),
            max = IsoDate(2026, 4, 30),
            unavailable = DateMatcher.Dates(setOf(IsoDate(2026, 3, 15))),
            disabled = disabled,
            readOnly = readOnly,
            deselectable = deselectable,
            onValueChange = { next, details ->
                values += details.reason to details.source
                if (cancel) details.cancel() else selection = next
            },
            onMonthChange = { next, details ->
                months += details.reason to details.source
                if (cancel) details.cancel() else shown = next
            },
        ) {}
    }

    @Test
    fun declaresItsRowOfTheTable() = runComposeUiTest {
        setContent { Demo() }
        assertEquals(listOf("setValue(date...)", "setMonth(month)", "previous()", "next()"), actionRow("calendar"))
    }

    @Test
    fun itPicksADateAsTheAgent() = runComposeUiTest {
        setContent { Demo() }
        assertNull(runAction("calendar", "setValue", "2026-03-12"))
        assertNull(runAction("calendar", "setValue", "2026-03-12"), "already there")
        assertEquals(DateSelection.Single(IsoDate(2026, 3, 12)), selection)
        assertEquals(listOf(DateValueReason.Imperative to ChangeSource.Agent), values)
    }

    @Test
    fun itPicksNothingAPersonCould() = runComposeUiTest {
        setContent { Demo() }
        assertEquals("an option it names is disabled", runAction("calendar", "setValue", "2026-03-15"))
        assertEquals("an option it names is disabled", runAction("calendar", "setValue", "2026-05-01"))
        assertEquals("it does not take these arguments", runAction("calendar", "setValue", "tomorrow"))
        assertEquals("it takes one option", runAction("calendar", "setValue", "2026-03-01", "2026-03-02"))
        assertNull(runAction("calendar", "setValue"), "already empty")
        assertNull(runAction("calendar", "setValue", "2026-03-12"))
        assertEquals("that is not possible now", runAction("calendar", "setValue"), "not deselectable")
        assertEquals(1, values.size)
    }

    @Test
    fun aRangeTakesItsTwoEnds() = runComposeUiTest {
        setContent { Demo(mode = CalendarMode.Range, deselectable = true) }
        assertEquals("it does not take these arguments", runAction("calendar", "setValue", "2026-03-01"))
        assertEquals("it does not take these arguments", runAction("calendar", "setValue", "2026-03-05", "2026-03-01"))
        assertEquals("that is not possible now", runAction("calendar", "setValue", "2026-03-14", "2026-03-16"), "spans an unavailable date")
        assertNull(runAction("calendar", "setValue", "2026-03-01", "2026-03-05"))
        assertNull(runAction("calendar", "setValue"))
        assertEquals(DateSelection.Empty, selection)
        assertEquals(2, values.size)
    }

    @Test
    fun severalDatesInMultipleMode() = runComposeUiTest {
        setContent { Demo(mode = CalendarMode.Multiple) }
        assertNull(runAction("calendar", "setValue", "2026-03-05", "2026-03-01"))
        assertEquals(DateSelection.Multiple(listOf(IsoDate(2026, 3, 1), IsoDate(2026, 3, 5))), selection)
        assertNull(runAction("calendar", "setValue"))
        assertEquals(DateSelection.Empty, selection)
    }

    @Test
    fun itPagesTheMonths() = runComposeUiTest {
        setContent { Demo(readOnly = true) }
        assertNull(runAction("calendar", "next"))
        assertEquals(IsoDate(2026, 4, 1), shown)
        assertEquals("that is not possible now", runAction("calendar", "next"))
        assertNull(runAction("calendar", "previous"))
        assertNull(runAction("calendar", "setMonth", "2026-02"))
        assertNull(runAction("calendar", "setMonth", "2026-02"), "already shown")
        assertEquals("the value is out of range", runAction("calendar", "setMonth", "2026-01"))
        assertEquals("the value is out of range", runAction("calendar", "setMonth", "2027-01"))
        assertEquals("it does not take these arguments", runAction("calendar", "setMonth", "March"))
        assertEquals(List(3) { MonthChangeReason.Imperative to ChangeSource.Agent }, months)
    }

    private fun refused(why: String, content: @Composable CalendarActionTest.() -> Unit) = runComposeUiTest {
        setContent { content() }
        assertEquals(why, runAction("calendar", "setValue", "2026-03-12"))
        assertEquals(DateSelection.Empty, selection)
    }

    @Test
    fun aDisabledOneRefuses() = refused("it is disabled") { Demo(disabled = true) }

    @Test
    fun aReadOnlyOneRefuses() = refused("it is read-only") { Demo(readOnly = true) }

    @Test
    fun aCancelRefuses() = refused("the change was refused") { Demo(cancel = true) }

    @Test
    fun aCanceledMonthRefuses() = runComposeUiTest {
        setContent { Demo(cancel = true) }
        assertEquals("the change was refused", runAction("calendar", "next"))
        assertEquals("the change was refused", runAction("calendar", "setMonth", "2026-04"))
    }
}
