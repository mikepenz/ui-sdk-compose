package com.mikepenz.uisdk.components.calendar

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CalendarPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<DateSelection, DateValueReason>>()
    private var held: CalendarApi? = null

    private val row: PartRender<Unit> = { modifier, _, content -> Row(modifier) { content() } }
    private val column: PartRender<Unit> = { modifier, _, content -> Column(modifier) { content() } }

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) {
            assertReplaceable(
                "calendar", "calendar-previous", "calendar-heading", "calendar-next", "calendar-month-select",
                "calendar-year-select", "calendar-grid", "calendar-weekdays", "calendar-weekday", "calendar-weeks", "calendar-day",
            )
        }
    }

    @Test
    fun ownPartsAreTheSameCalendar() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        day("2026-11-10").performMouseInput { click() }
        day("2026-11-10").focus()
        press(Key.DirectionRight)
        press(Key.Enter)
        assertEquals(
            listOf<Pair<DateSelection, DateValueReason>>(
                DateSelection.Single(date(2026, 11, 10)) to DateValueReason.ItemPress,
                DateSelection.Single(date(2026, 11, 11)) to DateValueReason.ItemPress,
            ),
            heard,
        )
        slot("calendar-next").performMouseInput { click() }
        day("2026-12-15").assertExists()
        runOnIdle { val _ = held?.previous() }
        day("2026-11-10").assertExists()
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Calendar(
            modifier = parts.modifier("calendar"),
            defaultMonth = date(2026, 11, 1),
            today = date(2026, 11, 2),
            onValueChange = { value, details -> heard += value to details.reason },
            render = parts.render("calendar"),
        ) {
            held = api
            CalendarPrevious(parts.modifier("calendar-previous"), render = parts.render("calendar-previous")) { BasicText("<") }
            CalendarHeading(parts.modifier("calendar-heading"), render = parts.render("calendar-heading")) { BasicText(it.label) }
            CalendarNext(parts.modifier("calendar-next"), render = parts.render("calendar-next")) { BasicText(">") }
            CalendarMonthSelect(parts.modifier("calendar-month-select"), render = parts.render("calendar-month-select")) {
                BasicText("m")
            }
            CalendarYearSelect(parts.modifier("calendar-year-select"), render = parts.render("calendar-year-select")) { BasicText("y") }
            CalendarGrid(modifier = parts.modifier("calendar-grid"), render = parts.render("calendar-grid")) {
                Column {
                    CalendarWeekdays(parts.modifier("calendar-weekdays"), render = parts.render("calendar-weekdays", row)) { i ->
                        CalendarWeekday(i, parts.modifier("calendar-weekday"), render = parts.render("calendar-weekday")) {
                            BasicText(it.label)
                        }
                    }
                    CalendarWeeks(parts.modifier("calendar-weeks"), render = parts.render("calendar-weeks", column)) { cell ->
                        CalendarDay(cell.date, parts.modifier("calendar-day").size(28.dp), render = parts.render("calendar-day")) {
                            BasicText(it.label)
                        }
                    }
                }
            }
        }
    }
}
