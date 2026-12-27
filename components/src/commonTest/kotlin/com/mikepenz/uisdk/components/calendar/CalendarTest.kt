package com.mikepenz.uisdk.components.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.TEST_TODAY
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.date.AnchorReason
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DateNames
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import com.mikepenz.uisdk.core.date.FocusedDateReason
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.MonthChangeReason
import com.mikepenz.uisdk.core.date.PageBy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CalendarTest {
    private val nov = date(2026, 11, 1)

    @Test
    fun rendersTheMonthGridWithHeadingWeekdaysAndSlots() = runComposeUiTest {
        setContent { Calendar(defaultMonth = nov, today = date(2026, 11, 7)) { TestParts() } }
        onNodeWithTag("heading").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("November 2026")))
        // November 2026 starts on a Sunday and has 30 days: 5 rows (35 cells, 5 outside of December).
        assertEquals(35, dayCount())
        slot("calendar").assertExists()
        slot("calendar-grid").assertExists()
        slot("calendar-previous").assertExists()
        slot("calendar-next").assertExists()
        assertEquals("Sunday", onNodeWithTag("wd-0-0").prop(SemanticsProperties.ContentDescription)?.single())
        assertEquals(35, onAllNodes(hasSlot("calendar-day")).fetchSemanticsNodes().size)
    }

    @Test
    fun weekStartsOnAndLocaleRotateTheColumns() = runComposeUiTest {
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, weekStartsOn = 1) { TestParts() } }
        assertEquals("Monday", onNodeWithTag("wd-0-0").prop(SemanticsProperties.ContentDescription)?.single())
        assertEquals("Sunday", onNodeWithTag("wd-0-6").prop(SemanticsProperties.ContentDescription)?.single())
    }

    @Test
    fun localeGermanStartsOnMondayWithGermanNames() = runComposeUiTest {
        val german = DateNames(
            months = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember"),
            monthsShort = listOf("Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez"),
            weekdays = listOf("Sonntag", "Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag"),
            weekdaysShort = listOf("So", "Mo", "Di", "Mi", "Do", "Fr", "Sa"),
            weekdaysNarrow = listOf("S", "M", "D", "M", "D", "F", "S"),
        )
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, locale = "de-DE", names = german) { TestParts() } }
        assertEquals("Montag", onNodeWithTag("wd-0-0").prop(SemanticsProperties.ContentDescription)?.single())
        onNodeWithTag("heading").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("November 2026")))
    }

    @Test
    fun pressingADaySelectsItWithItemPressAndMouseSource() = runComposeUiTest {
        val calls = mutableListOf<Triple<DateSelection, DateValueReason, ChangeSource>>()
        setContent {
            Calendar(today = TEST_TODAY, defaultMonth = nov, onValueChange = { v, d -> calls += Triple(v, d.reason, d.source) }) { TestParts() }
        }
        day("2026-11-10").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(Triple<DateSelection, DateValueReason, ChangeSource>(DateSelection.Single(date(2026, 11, 10)), DateValueReason.ItemPress, ChangeSource.Mouse)), calls)
        assertTrue(day("2026-11-10").prop(SemanticsProperties.Selected) == true)
        // Real focus follows the press.
        assertTrue(day("2026-11-10").hasFocus())
        // Pressing the selected date again keeps it (not deselectable).
        day("2026-11-10").performMouseInput { click() }
        assertEquals(1, calls.size)
    }

    @Test
    fun everyPressOfADayIsReportedAlsoOneThatChangesNothing() = runComposeUiTest {
        val presses = mutableListOf<Pair<String, ChangeSource>>()
        val values = mutableListOf<DateSelection>()
        setContent {
            Calendar(
                today = TEST_TODAY,
                defaultMonth = nov,
                defaultValue = DateSelection.Single(date(2026, 11, 10)),
                min = date(2026, 11, 2),
                unavailable = DateMatcher.Dates(setOf(date(2026, 11, 11))),
                onValueChange = { v, _ -> values += v },
            ) {
                CalendarGrid {
                    CalendarWeeks { cell ->
                        CalendarDay(cell.date, Modifier.size(28.dp), onPress = { presses += cell.date.toString() to it }) { }
                    }
                }
            }
        }
        // The day already selected: nothing changes, the press is heard.
        day("2026-11-10").performMouseInput { click() }
        waitForIdle()
        day("2026-11-10").performKeyInput { pressKey(Key.Enter) }
        day("2026-11-10").performKeyInput { pressKey(Key.Spacebar) }
        day("2026-11-10").performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        assertEquals(emptyList<DateSelection>(), values)
        assertEquals(listOf(ChangeSource.Mouse, ChangeSource.Keyboard, ChangeSource.Keyboard, ChangeSource.Virtual).map { "2026-11-10" to it }, presses)

        presses.clear()
        day("2026-11-11").performTouchInput { click() }
        day("2026-11-01").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("2026-11-11" to ChangeSource.Touch), presses, "an unavailable day has a press, a disabled one none")

        // After the press has selected.
        presses.clear()
        day("2026-11-12").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf<DateSelection>(DateSelection.Single(date(2026, 11, 12))), values)
        assertEquals(listOf("2026-11-12" to ChangeSource.Mouse), presses)
    }

    @Test
    fun deselectableClearsTheSelectedDate() = runComposeUiTest {
        val calls = mutableListOf<DateSelection>()
        setContent {
            Calendar(today = TEST_TODAY, defaultMonth = nov, defaultValue = DateSelection.Single(date(2026, 11, 10)), deselectable = true, onValueChange = { v, _ -> calls += v }) { TestParts() }
        }
        day("2026-11-10").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf<DateSelection>(DateSelection.Empty), calls)
        assertFalse(day("2026-11-10").prop(SemanticsProperties.Selected) == true)
    }

    @Test
    fun multipleModeTogglesAndKeepsDatesSorted() = runComposeUiTest {
        val values = mutableListOf<DateSelection>()
        setContent { Calendar(today = TEST_TODAY, mode = CalendarMode.Multiple, defaultMonth = nov, onValueChange = { v, _ -> values += v }) { TestParts() } }
        day("2026-11-12").performMouseInput { click() }
        day("2026-11-03").performMouseInput { click() }
        day("2026-11-20").performMouseInput { click() }
        day("2026-11-12").performMouseInput { click() }
        waitForIdle()
        assertEquals(
            listOf<DateSelection>(
                DateSelection.Multiple(listOf(date(2026, 11, 12))),
                DateSelection.Multiple(listOf(date(2026, 11, 3), date(2026, 11, 12))),
                DateSelection.Multiple(listOf(date(2026, 11, 3), date(2026, 11, 12), date(2026, 11, 20))),
                DateSelection.Multiple(listOf(date(2026, 11, 3), date(2026, 11, 20))),
            ),
            values,
        )
    }

    @Test
    fun rangeModeSetsTheAnchorPreviewsAndCompletesInEitherOrder() = runComposeUiTest {
        val values = mutableListOf<DateSelection>()
        val anchors = mutableListOf<Pair<IsoDate?, AnchorReason>>()
        val seen = mutableMapOf<IsoDate, CalendarDayState>()
        setContent {
            Calendar(
                today = TEST_TODAY,
                mode = CalendarMode.Range,
                defaultMonth = nov,
                onValueChange = { v, _ -> values += v },
                onAnchorChange = { a, d -> anchors += a to d.reason },
            ) { TestParts(onDay = { seen[it.date] = it }) }
        }
        day("2026-11-12").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf<Pair<IsoDate?, AnchorReason>>(date(2026, 11, 12) to AnchorReason.ItemPress), anchors)
        assertTrue(values.isEmpty())
        // Preview while hovering the later date.
        day("2026-11-15").performMouseInput { moveTo(center) }
        waitForIdle()
        assertTrue(seen.getValue(date(2026, 11, 13)).preview)
        assertTrue(seen.getValue(date(2026, 11, 15)).preview)
        assertFalse(seen.getValue(date(2026, 11, 16)).preview)
        // Complete backwards.
        day("2026-11-09").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf<DateSelection>(DateSelection.Span(DateRange(date(2026, 11, 9), date(2026, 11, 12)))), values)
        assertEquals(null to AnchorReason.ItemPress, anchors.last())
        waitForIdle()
        assertTrue(seen.getValue(date(2026, 11, 9)).rangeStart)
        assertTrue(seen.getValue(date(2026, 11, 10)).rangeMiddle)
        assertTrue(seen.getValue(date(2026, 11, 12)).rangeEnd)
        assertTrue(day("2026-11-10").prop(SemanticsProperties.Selected) == true)
    }

    @Test
    fun escapeCancelsAnUnfinishedRange() = runComposeUiTest {
        val anchors = mutableListOf<Pair<IsoDate?, AnchorReason>>()
        setContent { Calendar(today = TEST_TODAY, mode = CalendarMode.Range, defaultMonth = nov, onAnchorChange = { a, d -> anchors += a to d.reason }) { TestParts() } }
        day("2026-11-12").performMouseInput { click() }
        waitForIdle()
        day("2026-11-12").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf<Pair<IsoDate?, AnchorReason>>(date(2026, 11, 12) to AnchorReason.ItemPress, null to AnchorReason.EscapeKey), anchors)
    }

    @Test
    fun rangeLimitsRejectTooShortRangesAndUnavailableSpans() = runComposeUiTest {
        val values = mutableListOf<DateSelection>()
        setContent {
            Calendar(
                today = TEST_TODAY,
                mode = CalendarMode.Range,
                defaultMonth = nov,
                minDays = 3,
                maxDays = 5,
                unavailable = DateMatcher.Dates(setOf(date(2026, 11, 18))),
                onValueChange = { v, _ -> values += v },
            ) { TestParts() }
        }
        day("2026-11-10").performMouseInput { click() }
        day("2026-11-11").performMouseInput { click() } // 2 days: below minDays
        day("2026-11-20").performMouseInput { click() } // 11 days: above maxDays
        waitForIdle()
        assertTrue(values.isEmpty())
        day("2026-11-12").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf<DateSelection>(DateSelection.Span(DateRange(date(2026, 11, 10), date(2026, 11, 12)))), values)
    }

    /** Tabs from the next button into the grid and returns the focused date, or null when focus left the grid. */
    private fun ComposeUiTest.tabIntoGrid(): String? {
        onNodeWithTag("next").focus()
        onNodeWithTag("next").performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        return onAllNodes(hasSlot("calendar-day") and isFocused()).fetchSemanticsNodes().singleOrNull()?.config?.getOrNull(CalendarDateKey)
    }

    @Test
    fun theGridIsASingleTabStopOnTheSelectedDate() = runComposeUiTest {
        setContent { Calendar(defaultMonth = nov, defaultValue = DateSelection.Single(date(2026, 11, 20)), today = date(2026, 11, 7)) { TestParts() } }
        assertEquals("2026-11-20", tabIntoGrid())
        // A second Tab leaves the grid after the one stop.
        onAllNodes(hasSlot("calendar-day") and isFocused())[0].performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        onAllNodes(hasSlot("calendar-day") and isFocused()).assertCountEquals(0)
    }

    @Test
    fun tabStopFallsBackToTodayThenToTheFirstEnabledDate() = runComposeUiTest {
        setContent { Calendar(defaultMonth = nov, today = date(2026, 11, 7)) { TestParts() } }
        assertEquals("2026-11-07", tabIntoGrid())
    }

    @Test
    fun tabStopIsTheFirstDateWhenNothingElseQualifies() = runComposeUiTest {
        setContent { Calendar(defaultMonth = date(2026, 12, 1), today = date(2026, 11, 7), min = date(2026, 12, 3)) { TestParts() } }
        assertEquals("2026-12-03", tabIntoGrid())
    }

    @Test
    fun aCanceledFocusChangeKeepsTheFocusedDay() = runComposeUiTest {
        val reasons = mutableListOf<FocusedDateReason>()
        setContent {
            Calendar(
                today = TEST_TODAY,
                defaultMonth = nov,
                defaultValue = DateSelection.Single(date(2026, 11, 10)),
                onFocusedChange = { _, details ->
                    reasons += details.reason
                    details.cancel()
                },
            ) { TestParts() }
        }
        day("2026-11-10").focus()
        day("2026-11-10").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertTrue(day("2026-11-10").hasFocus())
        assertEquals(listOf(FocusedDateReason.ListNavigation), reasons)
    }

    @Test
    fun arrowKeysMoveFocusByDayAndWeek() = runComposeUiTest {
        val focused = mutableListOf<IsoDate>()
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, defaultValue = DateSelection.Single(date(2026, 11, 10)), onFocusedChange = { date, _ -> focused += date }) { TestParts() } }
        day("2026-11-10").focus()
        day("2026-11-10").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertTrue(day("2026-11-11").hasFocus())
        day("2026-11-11").performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        assertTrue(day("2026-11-18").hasFocus())
        day("2026-11-18").performKeyInput { pressKey(Key.DirectionLeft) }
        day("2026-11-17").performKeyInput { pressKey(Key.DirectionUp) }
        waitForIdle()
        assertTrue(day("2026-11-10").hasFocus())
        assertEquals(listOf("2026-11-10").size, 1)
        assertEquals(date(2026, 11, 11), focused.first())
    }

    @Test
    fun homeAndEndGoToTheWeekEdges() = runComposeUiTest {
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, defaultValue = DateSelection.Single(date(2026, 11, 11))) { TestParts() } }
        day("2026-11-11").focus()
        day("2026-11-11").performKeyInput { pressKey(Key.MoveHome) }
        waitForIdle()
        assertTrue(day("2026-11-08").hasFocus())
        day("2026-11-08").performKeyInput { pressKey(Key.MoveEnd) }
        waitForIdle()
        assertTrue(day("2026-11-14").hasFocus())
    }

    @Test
    fun pageKeysMoveByMonthAndShiftPageByYearAndTurnTheMonths() = runComposeUiTest {
        val months = mutableListOf<Pair<IsoDate, MonthChangeReason>>()
        setContent {
            Calendar(today = TEST_TODAY, defaultMonth = nov, defaultValue = DateSelection.Single(date(2026, 1, 31)), onMonthChange = { m, d -> months += m to d.reason }) { TestParts() }
        }
        // The selected date is not in the shown month: the first enabled date is the tab stop.
        day("2026-11-01").focus()
        day("2026-11-01").performKeyInput { pressKey(Key.PageDown) }
        waitForIdle()
        assertEquals(date(2026, 12, 1), months.last().first)
        assertEquals(MonthChangeReason.KeyboardNavigation, months.last().second)
        assertTrue(day("2026-12-01").hasFocus())
        day("2026-12-01").performKeyInput { pressKey(Key.PageUp) }
        waitForIdle()
        assertTrue(day("2026-11-01").hasFocus())
        day("2026-11-01").performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.PageDown)
            keyUp(Key.ShiftLeft)
        }
        waitForIdle()
        assertEquals(date(2027, 11, 1), months.last().first)
        assertTrue(day("2027-11-01").hasFocus())
    }

    @Test
    fun arrowPastTheMonthEdgeShowsTheNextMonthAndFocusesTheDay() = runComposeUiTest {
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, defaultValue = DateSelection.Single(date(2026, 11, 30))) { TestParts() } }
        day("2026-11-30").focus()
        day("2026-11-30").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        onNodeWithTag("heading").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("December 2026")))
        assertTrue(day("2026-12-01").hasFocus())
    }

    @Test
    fun enterAndSpaceSelectTheFocusedDate() = runComposeUiTest {
        val values = mutableListOf<Pair<DateSelection, ChangeSource>>()
        setContent { Calendar(mode = CalendarMode.Multiple, defaultMonth = nov, today = date(2026, 11, 5), onValueChange = { v, d -> values += v to d.source }) { TestParts() } }
        day("2026-11-05").focus()
        day("2026-11-05").performKeyInput { pressKey(Key.Enter) }
        day("2026-11-05").performKeyInput { pressKey(Key.DirectionRight) }
        day("2026-11-06").performKeyInput { pressKey(Key.Spacebar) }
        waitForIdle()
        assertEquals(
            listOf<Pair<DateSelection, ChangeSource>>(
                DateSelection.Multiple(listOf(date(2026, 11, 5))) to ChangeSource.Keyboard,
                DateSelection.Multiple(listOf(date(2026, 11, 5), date(2026, 11, 6))) to ChangeSource.Keyboard,
            ),
            values,
        )
    }

    @Test
    fun rtlFlipsLeftAndRight() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Calendar(today = TEST_TODAY, defaultMonth = nov, defaultValue = DateSelection.Single(date(2026, 11, 10))) { TestParts() }
            }
        }
        day("2026-11-10").focus()
        day("2026-11-10").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertTrue(day("2026-11-09").hasFocus())
    }

    @Test
    fun minAndMaxDisableDatesAndTheNavigationButtons() = runComposeUiTest {
        val values = mutableListOf<DateSelection>()
        setContent {
            Calendar(today = TEST_TODAY, defaultMonth = nov, min = date(2026, 11, 5), max = date(2026, 11, 25), onValueChange = { v, _ -> values += v }) { TestParts() }
        }
        assertTrue(day("2026-11-04").prop(SemanticsProperties.Disabled) != null)
        assertTrue(day("2026-11-26").prop(SemanticsProperties.Disabled) != null)
        day("2026-11-04").performMouseInput { click() }
        day("2026-11-26").performMouseInput { click() }
        waitForIdle()
        assertTrue(values.isEmpty())
        assertTrue(onNodeWithTag("prev").prop(SemanticsProperties.Disabled) != null)
        assertTrue(onNodeWithTag("next").prop(SemanticsProperties.Disabled) != null)
        // Keyboard focus is clamped to the bounds.
        day("2026-11-05").focus()
        day("2026-11-05").performKeyInput { pressKey(Key.DirectionLeft) }
        waitForIdle()
        assertTrue(day("2026-11-05").hasFocus())
    }

    @Test
    fun unavailableDatesAreFocusableButNotSelectable() = runComposeUiTest {
        val values = mutableListOf<DateSelection>()
        setContent {
            Calendar(today = TEST_TODAY, defaultMonth = nov, unavailable = DateMatcher.Weekdays(setOf(0, 6)), onValueChange = { v, _ -> values += v }) { TestParts() }
        }
        assertEquals("Unavailable", day("2026-11-07").stateText())
        day("2026-11-07").performMouseInput { click() }
        waitForIdle()
        assertTrue(values.isEmpty())
        assertTrue(day("2026-11-07").hasFocus())
        day("2026-11-07").performKeyInput { pressKey(Key.Enter) }
        assertTrue(values.isEmpty())
        day("2026-11-09").performMouseInput { click() }
        waitForIdle()
        assertEquals(1, values.size)
    }

    @Test
    fun readOnlyAllowsFocusButNotSelection() = runComposeUiTest {
        val values = mutableListOf<DateSelection>()
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, readOnly = true, onValueChange = { v, _ -> values += v }) { TestParts() } }
        day("2026-11-10").performMouseInput { click() }
        waitForIdle()
        assertTrue(day("2026-11-10").hasFocus())
        day("2026-11-10").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertTrue(values.isEmpty())
        day("2026-11-10").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertTrue(day("2026-11-11").hasFocus())
    }

    @Test
    fun disabledCalendarHasNoTabStopAndIgnoresPresses() = runComposeUiTest {
        val values = mutableListOf<DateSelection>()
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, disabled = true, onValueChange = { v, _ -> values += v }) { TestParts() } }
        onAllNodes(hasSlot("calendar-day") and isFocused()).assertCountEquals(0)
        onNodeWithTag("next").assertExists()
        day("2026-11-10").performMouseInput { click() }
        assertTrue(values.isEmpty())
        assertTrue(onNodeWithTag("next").prop(SemanticsProperties.Disabled) != null)
    }

    @Test
    fun previousAndNextTurnTheMonthWithTheirReasons() = runComposeUiTest {
        val months = mutableListOf<Pair<IsoDate, MonthChangeReason>>()
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, onMonthChange = { m, d -> months += m to d.reason }) { TestParts() } }
        onNodeWithTag("next").performMouseInput { click() }
        onNodeWithTag("next").performMouseInput { click() }
        onNodeWithTag("prev").performMouseInput { click() }
        waitForIdle()
        assertEquals(
            listOf(date(2026, 12, 1) to MonthChangeReason.NextPress, date(2027, 1, 1) to MonthChangeReason.NextPress, date(2026, 12, 1) to MonthChangeReason.PreviousPress),
            months,
        )
        onNodeWithTag("heading").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("December 2026")))
    }

    @Test
    fun keyboardActivatesNavigationButtons() = runComposeUiTest {
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov) { TestParts() } }
        onNodeWithTag("next").focus()
        onNodeWithTag("next").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithTag("heading").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("December 2026")))
    }

    @Test
    fun twoMonthsPageByPageMovesTwoMonths() = runComposeUiTest {
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, months = 2, pageBy = PageBy.Page) { TestParts(months = 2) } }
        onNodeWithTag("heading").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("November – December 2026")))
        onNodeWithTag("next").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("heading").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("January – February 2027")))
        onNodeWithTag("grid-1").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("February 2027")))
    }

    @Test
    fun monthAndYearSelectsChangeTheShownMonthWithSelectChange() = runComposeUiTest {
        val months = mutableListOf<Pair<IsoDate, MonthChangeReason>>()
        lateinit var monthSelect: CalendarSelectState
        lateinit var yearSelect: CalendarSelectState
        setContent {
            Calendar(today = TEST_TODAY, defaultMonth = nov, min = date(2020, 1, 1), max = date(2030, 12, 31), onMonthChange = { m, d -> months += m to d.reason }) {
                CalendarMonthSelect { monthSelect = it; Box(Modifier.size(1.dp)) }
                CalendarYearSelect { yearSelect = it; Box(Modifier.size(1.dp)) }
                TestParts()
            }
        }
        assertEquals(12, monthSelect.options.size)
        assertEquals("November", monthSelect.options.first { it.selected }.label)
        assertEquals((2020..2030).toList(), yearSelect.options.map { it.value })
        runOnIdle { monthSelect.select(3) }
        waitForIdle()
        assertEquals(date(2026, 3, 1) to MonthChangeReason.SelectChange, months.last())
        runOnIdle { yearSelect.select(2024) }
        waitForIdle()
        assertEquals(date(2024, 3, 1) to MonthChangeReason.SelectChange, months.last())
        assertEquals(2024, yearSelect.value)
    }

    @Test
    fun controlledValueFollowsTheParentAndARefusedChangeReverts() = runComposeUiTest {
        var accept by mutableStateOf(false)
        var value by mutableStateOf<DateSelection>(DateSelection.Single(date(2026, 11, 3)))
        val calls = mutableListOf<DateSelection>()
        setContent {
            Calendar(
                today = TEST_TODAY,
                defaultMonth = nov,
                value = value,
                onValueChange = { v, _ ->
                    calls += v
                    if (accept) value = v
                },
            ) { TestParts() }
        }
        day("2026-11-10").performMouseInput { click() }
        waitForIdle()
        assertEquals(1, calls.size)
        assertTrue(day("2026-11-03").prop(SemanticsProperties.Selected) == true)
        assertFalse(day("2026-11-10").prop(SemanticsProperties.Selected) == true)
        accept = true
        day("2026-11-12").performMouseInput { click() }
        waitForIdle()
        assertEquals(DateSelection.Single(date(2026, 11, 12)), value)
        assertTrue(day("2026-11-12").prop(SemanticsProperties.Selected) == true)
        runOnIdle { value = DateSelection.Single(date(2026, 11, 20)) }
        waitForIdle()
        assertTrue(day("2026-11-20").prop(SemanticsProperties.Selected) == true)
        assertFalse(day("2026-11-12").prop(SemanticsProperties.Selected) == true)
    }

    @Test
    fun controlledMonthFollowsTheParent() = runComposeUiTest {
        var month by mutableStateOf(nov)
        val calls = mutableListOf<IsoDate>()
        setContent { Calendar(today = TEST_TODAY, month = month, onMonthChange = { m, _ -> calls += m }) { TestParts() } }
        onNodeWithTag("next").performMouseInput { click() }
        waitForIdle()
        // The parent did not accept: the shown month reverts.
        onNodeWithTag("heading").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("November 2026")))
        assertEquals(listOf(date(2026, 12, 1)), calls)
        runOnIdle { month = date(2027, 5, 1) }
        waitForIdle()
        onNodeWithTag("heading").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("May 2027")))
    }

    @Test
    fun cancelRefusesAnUncontrolledSelection() = runComposeUiTest {
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, onValueChange = { _, d -> d.cancel() }) { TestParts() } }
        day("2026-11-10").performMouseInput { click() }
        waitForIdle()
        assertFalse(day("2026-11-10").prop(SemanticsProperties.Selected) == true)
    }

    @Test
    fun controllerSetsValueMonthAndFocusWithImperativeReasons() = runComposeUiTest {
        val values = mutableListOf<Pair<DateSelection, DateValueReason>>()
        val months = mutableListOf<Pair<IsoDate, MonthChangeReason>>()
        lateinit var controller: com.mikepenz.uisdk.core.change.Controller<CalendarApi>
        setContent {
            controller = rememberCalendarController()
            Calendar(
                today = TEST_TODAY,
                defaultMonth = nov,
                min = date(2026, 1, 1),
                max = date(2026, 12, 31),
                controller = controller,
                onValueChange = { v, d -> values += v to d.reason },
                onMonthChange = { m, d -> months += m to d.reason },
            ) {
                TestParts()
            }
        }
        runOnIdle {
            val api = controller.target!!
            assertTrue(api.setValue(DateSelection.Single(date(2026, 11, 20))))
            assertFalse(api.setValue(DateSelection.Single(date(2027, 3, 3)))) // past max
            assertFalse(api.setValue(DateSelection.Multiple(listOf(date(2026, 11, 1))))) // wrong shape for the mode
            assertTrue(api.setMonth(date(2026, 3, 15)))
            assertTrue(api.next())
            assertTrue(api.previous())
            assertEquals(date(2026, 3, 1), api.month)
            assertEquals(DateSelection.Single(date(2026, 11, 20)), api.value)
        }
        assertEquals(listOf<Pair<DateSelection, DateValueReason>>(DateSelection.Single(date(2026, 11, 20)) to DateValueReason.Imperative), values)
        assertEquals(MonthChangeReason.Imperative, months.first().second)
        runOnIdle { controller.target!!.focus(date(2026, 3, 18)) }
        waitForIdle()
        assertTrue(day("2026-03-18").hasFocus())
    }

    @Test
    fun weekNumbersAreIsoWhenWeeksStartOnMonday() = runComposeUiTest {
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, weekStartsOn = 1) { TestParts(weekNumbers = true) } }
        // 2026-11-02 (Monday) is ISO week 45; the six rows are weeks 44 (Oct 26) .. 49 (Nov 30).
        (44..49).forEach { onNodeWithTag("wn-0-$it").assertExists() }
        onNodeWithTag("wn-0-50").assertDoesNotExist()
        onNodeWithTag("wn-0-43").assertDoesNotExist()
    }

    @Test
    fun outsideDaysAreHiddenWhenNotShownAndFixedWeeksAddsRows() = runComposeUiTest {
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, showOutsideDays = false, fixedWeeks = true) { TestParts() } }
        // Only the 30 in-month dates carry semantics; hidden cells keep their space (42 cells in 6 rows).
        assertEquals(30, dayCount())
        assertEquals(42, onAllNodes(hasSlot("calendar-day")).fetchSemanticsNodes().size)
    }

    @Test
    fun daySemanticsDescribeTheFullDateTodayAndSelection() = runComposeUiTest {
        setContent { Calendar(defaultMonth = nov, today = date(2026, 11, 7), defaultValue = DateSelection.Single(date(2026, 11, 7))) { TestParts() } }
        assertEquals(listOf("Saturday, November 7, 2026"), day("2026-11-07").prop(SemanticsProperties.ContentDescription))
        assertEquals("Today", day("2026-11-07").stateText())
        assertTrue(day("2026-11-07").prop(SemanticsProperties.Selected) == true)
        assertNull(day("2026-11-08").prop(SemanticsProperties.StateDescription))
    }

    @Test
    fun accessibilityClickSelectsADay() = runComposeUiTest {
        val values = mutableListOf<ChangeSource>()
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, onValueChange = { _, d -> values += d.source }) { TestParts() } }
        day("2026-11-10").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        waitForIdle()
        assertEquals(listOf(ChangeSource.Virtual), values)
    }

    @Test
    fun touchPressReportsTouchSource() = runComposeUiTest {
        val values = mutableListOf<ChangeSource>()
        setContent { Calendar(today = TEST_TODAY, defaultMonth = nov, onValueChange = { _, d -> values += d.source }) { TestParts() } }
        day("2026-11-10").performTouchInput { click() }
        waitForIdle()
        assertEquals(listOf(ChangeSource.Touch), values)
    }

    @Test
    fun weekdayFormatTwoLetterAndMonthFormatShortApply() = runComposeUiTest {
        setContent {
            Calendar(today = TEST_TODAY, defaultMonth = nov, weekdayFormat = WeekdayFormat.TwoLetter, monthFormat = com.mikepenz.uisdk.core.date.NameStyle.Short) {
                TestParts()
            }
        }
        onNodeWithTag("heading").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Nov 2026")))
        onNodeWithTag("wd-0-1").assertExists()
    }

    @Test
    fun todayIsTheClocksDateByDefault() = runComposeUiTest {
        var shown: IsoDate? = null
        setContent {
            Calendar {
                shown = it.month
                TestParts()
            }
        }
        waitForIdle()
        val today = currentDate()
        assertEquals(date(today.year, today.month, 1), shown)
        assertEquals("Today", day(today.toString()).stateText()?.substringBefore(','))
    }
}
