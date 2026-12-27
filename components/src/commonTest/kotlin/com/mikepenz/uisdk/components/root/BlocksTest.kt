package com.mikepenz.uisdk.components.root

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.components.calendar.CalendarDateKey
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.timeinput.TimeInput
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.IsoDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class BlocksTest {
    @Test
    fun calendarMonthSelectsByPointerAndKeys() = runComposeUiTest {
        var value: DateSelection? = null
        setContent {
            Calendar(defaultMonth = IsoDate(2026, 11, 1), today = IsoDate(2026, 11, 7), onValueChange = { next, _ -> value = next }) {
                CalendarMonth(cellModifier = Modifier.size(28.dp))
            }
        }
        val day = { iso: String -> onAllNodes(androidx.compose.ui.test.SemanticsMatcher.expectValue(CalendarDateKey, iso))[0] }
        day("2026-11-10").performMouseInput { click() }
        waitForIdle()
        assertEquals(DateSelection.Single(IsoDate(2026, 11, 10)), value)
        day("2026-11-10").performKeyInput {
            pressKey(Key.DirectionRight)
            pressKey(Key.Enter)
        }
        waitForIdle()
        assertEquals(DateSelection.Single(IsoDate(2026, 11, 11)), value)
        // The weekday headers sit over their columns.
        val header = onAllNodes(hasSlot("calendar-weekday"))[0].fetchSemanticsNode().boundsInRoot
        val sunday = day("2026-11-01").fetchSemanticsNode().boundsInRoot
        assertTrue(header.center.x in sunday.left..sunday.right && header.bottom <= sunday.top)
    }

    @Test
    fun dateAndTimeSegmentBlocksTakeDigits() = runComposeUiTest {
        var date: IsoDate? = null
        var time: String? = null
        setContent {
            androidx.compose.foundation.layout.Column {
                DateInput(onValueChange = { value, _ -> date = value }) {
                    DateInputSegments(Modifier.testTag("date"), segmentModifier = Modifier.testTag("date-segment").size(40.dp, 20.dp))
                }
                TimeInput(onValueChange = { value, _ -> time = value }) {
                    TimeInputSegments(segmentModifier = Modifier.testTag("time-segment").size(40.dp, 20.dp))
                }
            }
        }
        onAllNodes(androidx.compose.ui.test.hasTestTag("date-segment"))[0].performMouseInput { click() }
        onAllNodes(androidx.compose.ui.test.hasTestTag("date-segment"))[0].performKeyInput {
            listOf(Key.One, Key.Two, Key.Two, Key.Four, Key.Two, Key.Zero, Key.Two, Key.Six).forEach { pressKey(it) }
        }
        waitForIdle()
        assertEquals(IsoDate(2026, 12, 24), date)
        onAllNodes(androidx.compose.ui.test.hasTestTag("time-segment"))[0].performMouseInput { click() }
        onAllNodes(androidx.compose.ui.test.hasTestTag("time-segment"))[0].performKeyInput {
            listOf(Key.One, Key.Four, Key.Three, Key.Zero).forEach { pressKey(it) }
        }
        waitForIdle()
        assertEquals("14:30", time)
    }
}
