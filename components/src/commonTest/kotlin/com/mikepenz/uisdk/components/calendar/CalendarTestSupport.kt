package com.mikepenz.uisdk.components.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.date.IsoDate

/** A plain calendar: previous, heading, next, then [months] grids with weekdays, optional week numbers and days. */
@Composable
internal fun CalendarScope.TestParts(months: Int = 1, weekNumbers: Boolean = false, onDay: (CalendarDayState) -> Unit = {}) {
    Row {
        CalendarPrevious(Modifier.testTag("prev")) { Box(Modifier.size(24.dp)) }
        CalendarHeading(Modifier.testTag("heading")) { BasicText(it.label) }
        CalendarNext(Modifier.testTag("next")) { Box(Modifier.size(24.dp)) }
    }
    Row {
        repeat(months) { offset ->
            CalendarGrid(offset = offset, modifier = Modifier.testTag("grid-$offset")) {
                Column {
                    CalendarWeekdays(weekNumberHeader = if (weekNumbers) ({ Box(Modifier.size(28.dp)) }) else null) { i ->
                        CalendarWeekday(i, Modifier.testTag("wd-$offset-$i")) { w -> BasicText(w.label) }
                    }
                    CalendarWeeks(weekNumber = if (weekNumbers) ({ n -> BasicText("W$n", Modifier.testTag("wn-$offset-$n")) }) else null) { cell ->
                        CalendarDay(cell.date, Modifier.size(28.dp)) {
                            onDay(it)
                            BasicText(it.label)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun hasDate(iso: String): SemanticsMatcher = SemanticsMatcher.expectValue(CalendarDateKey, iso)

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.day(iso: String): SemanticsNodeInteraction = onAllNodes(hasDate(iso)).let { it[0] }

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.dayCount(): Int = onAllNodes(SemanticsMatcher.keyIsDefined(CalendarDateKey)).fetchSemanticsNodes().size

internal fun date(year: Int, month: Int, day: Int) = IsoDate(year, month, day)
