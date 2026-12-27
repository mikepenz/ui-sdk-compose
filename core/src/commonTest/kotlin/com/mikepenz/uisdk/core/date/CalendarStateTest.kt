package com.mikepenz.uisdk.core.date

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.number.StepLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun d(s: String): IsoDate = IsoDate.parse(s) ?: error("bad $s")

class CalendarStateTest {
    private class Log {
        val values = mutableListOf<Pair<DateSelection, DateValueReason>>()
        val months = mutableListOf<Pair<IsoDate, MonthChangeReason>>()
        val focus = mutableListOf<IsoDate>()
        val anchors = mutableListOf<Pair<IsoDate?, AnchorReason>>()
        var cancelValue = false
    }

    private fun cal(
        config: CalendarConfig = CalendarConfig(today = d("2026-10-15")),
        selection: DateSelection = DateSelection.Empty,
        log: Log = Log(),
        layout: StepLayout = StepLayout.Ltr,
    ) = CalendarState(
        config, selection, layout = layout,
        onValueChange = { v, det: ChangeDetails<DateValueReason> ->
            log.values += v to det.reason
            if (log.cancelValue) det.cancel()
        },
        onMonthChange = { m, det -> log.months += m to det.reason },
        onFocusedChange = { date, _ -> log.focus += date },
        onAnchorChange = { a, det -> log.anchors += a to det.reason },
    )

    private val today = d("2026-10-15")

    @Test fun startsOnTodaysMonthAndFocus() {
        val c = cal()
        assertEquals(d("2026-10-01"), c.month)
        assertEquals(today, c.focused)
    }

    @Test fun startsOnSelectionMonth() {
        val c = cal(selection = DateSelection.Single(d("2027-03-09")))
        assertEquals(d("2027-03-01"), c.month)
        assertEquals(d("2027-03-09"), c.focused)
    }

    @Test fun mismatchedSelectionIsDropped() {
        assertEquals(DateSelection.Empty, cal(selection = DateSelection.Multiple(listOf(today))).selection)
    }

    @Test fun singleSelect() {
        val log = Log()
        val c = cal(log = log)
        assertTrue(c.select(d("2026-10-20")))
        assertEquals(DateSelection.Single(d("2026-10-20")), c.selection)
        assertFalse(c.select(d("2026-10-20")), "not deselectable")
        assertTrue(c.select(d("2026-10-21")))
        assertEquals(listOf(DateValueReason.ItemPress, DateValueReason.ItemPress), log.values.map { it.second })
    }

    @Test fun singleDeselectable() {
        val c = cal(CalendarConfig(deselectable = true, today = today), DateSelection.Single(d("2026-10-20")))
        assertTrue(c.select(d("2026-10-20")))
        assertEquals(DateSelection.Empty, c.selection)
    }

    @Test fun multipleToggles() {
        val c = cal(CalendarConfig(mode = CalendarMode.Multiple, today = today))
        c.select(d("2026-10-20"))
        c.select(d("2026-10-18"))
        assertEquals(DateSelection.Multiple(listOf(d("2026-10-18"), d("2026-10-20"))), c.selection)
        c.select(d("2026-10-18"))
        c.select(d("2026-10-20"))
        assertEquals(DateSelection.Empty, c.selection)
    }

    @Test fun disabledUnavailableAndBoundsAreNotSelectable() {
        val c = cal(
            CalendarConfig(
                min = d("2026-10-05"), max = d("2026-10-25"), today = today,
                unavailable = DateMatcher.Weekdays(setOf(0, 6)),
            ),
        )
        assertFalse(c.select(d("2026-10-04")))
        assertFalse(c.select(d("2026-10-26")))
        assertFalse(c.select(d("2026-10-17")), "Saturday")
        assertTrue(c.isUnavailable(d("2026-10-17")))
        assertTrue(c.isDisabled(d("2026-10-04")))
        assertTrue(c.select(d("2026-10-16")))
    }

    @Test fun readOnlyAndDisabledBlockSelection() {
        assertFalse(cal(CalendarConfig(readOnly = true, today = today)).select(today))
        assertFalse(cal(CalendarConfig(disabled = true, today = today)).select(today))
    }

    @Test fun canceledValueChangeKeepsState() {
        val log = Log().also { it.cancelValue = true }
        val c = cal(log = log)
        assertFalse(c.select(d("2026-10-20")))
        assertEquals(DateSelection.Empty, c.selection)
    }

    @Test fun rangeAnchorThenComplete() {
        val log = Log()
        val c = cal(CalendarConfig(mode = CalendarMode.Range, today = today), log = log)
        assertTrue(c.select(d("2026-10-20")))
        assertEquals(d("2026-10-20"), c.anchor)
        assertEquals(DateSelection.Empty, c.selection)
        assertTrue(c.select(d("2026-10-16")))
        assertNull(c.anchor)
        assertEquals(DateSelection.Span(DateRange(d("2026-10-16"), d("2026-10-20"))), c.selection)
        assertEquals(listOf<Pair<IsoDate?, AnchorReason>>(d("2026-10-20") to AnchorReason.ItemPress, null to AnchorReason.ItemPress), log.anchors)
    }

    @Test fun rangePreviewFollowsHoverOrFocus() {
        val c = cal(CalendarConfig(mode = CalendarMode.Range, today = today))
        c.select(d("2026-10-10"))
        c.hover(d("2026-10-13"))
        assertEquals(DateRange(d("2026-10-10"), d("2026-10-13")), c.previewRange)
        c.hover(null)
        c.focus(d("2026-10-08"))
        assertEquals(DateRange(d("2026-10-08"), d("2026-10-10")), c.previewRange)
        val month = c.monthAt()
        val day = month.weeks.flatten().first { it.date == d("2026-10-09") }
        assertTrue(day.preview)
        assertFalse(day.selected)
    }

    @Test fun escapeCancelsAnchor() {
        val log = Log()
        val c = cal(CalendarConfig(mode = CalendarMode.Range, today = today), log = log)
        assertFalse(c.onKey(CalendarKey.Escape), "nothing to cancel")
        c.select(d("2026-10-10"))
        assertTrue(c.onKey(CalendarKey.Escape))
        assertNull(c.anchor)
        assertEquals(AnchorReason.EscapeKey, log.anchors.last().second)
    }

    @Test fun rangeMinMaxDays() {
        val c = cal(CalendarConfig(mode = CalendarMode.Range, today = today, minDays = 3, maxDays = 5))
        c.select(d("2026-10-10"))
        assertFalse(c.select(d("2026-10-11")), "2 days < min")
        assertEquals(d("2026-10-10"), c.anchor, "anchor stays")
        assertFalse(c.select(d("2026-10-16")), "7 days > max")
        assertTrue(c.select(d("2026-10-12")))
        assertEquals(3, (c.selection as DateSelection.Span).range.days)
    }

    @Test fun rangeAcrossUnavailable() {
        val un = DateMatcher.Dates(setOf(d("2026-10-12")))
        val strict = cal(CalendarConfig(mode = CalendarMode.Range, today = today, unavailable = un))
        strict.select(d("2026-10-10"))
        assertFalse(strict.select(d("2026-10-14")))
        val lenient = cal(CalendarConfig(mode = CalendarMode.Range, today = today, unavailable = un, allowUnavailable = true))
        lenient.select(d("2026-10-10"))
        assertTrue(lenient.select(d("2026-10-14")))
    }

    @Test fun rangeSingleDayAndDeselect() {
        val c = cal(CalendarConfig(mode = CalendarMode.Range, today = today, deselectable = true))
        c.select(d("2026-10-10"))
        c.select(d("2026-10-10"))
        assertEquals(DateSelection.Span(DateRange(d("2026-10-10"), d("2026-10-10"))), c.selection)
        c.select(d("2026-10-10"))
        assertEquals(DateSelection.Empty, c.selection)
    }

    @Test fun rangeDayStates() {
        val c = cal(
            CalendarConfig(mode = CalendarMode.Range, today = today),
            DateSelection.Span(DateRange(d("2026-10-10"), d("2026-10-12"))),
        )
        val days = c.monthAt().weeks.flatten().associateBy { it.date }
        assertTrue(days.getValue(d("2026-10-10")).rangeStart)
        assertTrue(days.getValue(d("2026-10-11")).inRange)
        assertTrue(days.getValue(d("2026-10-11")).rangeMiddle)
        assertTrue(days.getValue(d("2026-10-12")).rangeEnd)
        assertTrue(days.getValue(d("2026-10-12")).selected)
        assertFalse(days.getValue(d("2026-10-13")).selected)
        assertTrue(days.getValue(d("2026-10-10")).inRange)
        assertFalse(days.getValue(d("2026-10-10")).rangeMiddle)
    }

    @Test fun pendingRangeFlagsAndDisabledDays() {
        val c = cal(
            CalendarConfig(mode = CalendarMode.Range, today = today, maxDays = 3, unavailable = DateMatcher.Dates(setOf(d("2026-10-08")))),
        )
        c.select(d("2026-10-10"))
        fun day(date: String) = c.monthAt().weeks.flatten().first { it.date == d(date) }
        assertTrue(day("2026-10-10").rangeStart)
        assertTrue(day("2026-10-10").rangeEnd)
        assertTrue(day("2026-10-10").inRange)
        assertTrue(day("2026-10-08").disabled)
        assertTrue(day("2026-10-20").disabled)
        assertFalse(day("2026-10-11").disabled)
    }

    @Test fun monthNavigation() {
        val log = Log()
        val c = cal(log = log)
        assertTrue(c.goNext())
        assertEquals(d("2026-11-01"), c.month)
        assertTrue(c.goPrevious())
        assertTrue(c.goPrevious())
        assertEquals(d("2026-09-01"), c.month)
        assertEquals(listOf(MonthChangeReason.NextPress, MonthChangeReason.PreviousPress, MonthChangeReason.PreviousPress), log.months.map { it.second })
        assertTrue(c.selectMonth(2))
        assertEquals(d("2026-02-01"), c.month)
        assertTrue(c.selectYear(2030))
        assertEquals(d("2030-02-01"), c.month)
        assertFalse(c.selectMonth(13))
        assertEquals(MonthChangeReason.SelectChange, log.months.last().second)
    }

    @Test fun navigationLimitedByMinMax() {
        val c = cal(CalendarConfig(min = d("2026-10-03"), max = d("2026-11-20"), today = today))
        assertFalse(c.canGoPrevious)
        assertFalse(c.goPrevious())
        assertTrue(c.goNext())
        assertFalse(c.canGoNext)
        assertFalse(c.goNext())
    }

    @Test fun pagedNavigationMovesByVisibleMonths() {
        val c = cal(CalendarConfig(months = 2, pageBy = PageBy.Page, today = today))
        assertEquals(listOf(d("2026-10-01"), d("2026-11-01")), c.visibleMonths)
        c.goNext()
        assertEquals(d("2026-12-01"), c.month)
        val m = cal(CalendarConfig(months = 2, pageBy = PageBy.Month, today = today))
        m.goNext()
        assertEquals(d("2026-11-01"), m.month)
        assertEquals(d("2026-12-01"), m.monthAt(1).month)
    }

    @Test fun keyboardMovesFocusByDayWeekAndPage() {
        val c = cal()
        c.onKey(CalendarKey.ArrowRight)
        assertEquals(d("2026-10-16"), c.focused)
        c.onKey(CalendarKey.ArrowLeft)
        c.onKey(CalendarKey.ArrowLeft)
        assertEquals(d("2026-10-14"), c.focused)
        c.onKey(CalendarKey.ArrowDown)
        assertEquals(d("2026-10-21"), c.focused)
        c.onKey(CalendarKey.ArrowUp)
        c.onKey(CalendarKey.ArrowUp)
        assertEquals(d("2026-10-07"), c.focused)
        c.onKey(CalendarKey.Home)
        assertEquals(d("2026-10-04"), c.focused, "Sunday start")
        c.onKey(CalendarKey.End)
        assertEquals(d("2026-10-10"), c.focused)
        c.onKey(CalendarKey.PageDown)
        assertEquals(d("2026-11-10"), c.focused)
        assertEquals(d("2026-11-01"), c.month)
        c.onKey(CalendarKey.PageUp, shift = true)
        assertEquals(d("2025-11-10"), c.focused)
        assertEquals(d("2025-11-01"), c.month)
        c.onKey(CalendarKey.PageDown, shift = true)
        assertEquals(d("2026-11-10"), c.focused)
    }

    @Test fun pageKeysClampDay() {
        val c = cal(CalendarConfig(today = d("2026-01-31")))
        c.onKey(CalendarKey.PageDown)
        assertEquals(d("2026-02-28"), c.focused)
    }

    @Test fun homeEndFollowWeekStart() {
        val c = cal(CalendarConfig(today = today, weekStartsOn = 1))
        c.onKey(CalendarKey.Home)
        assertEquals(d("2026-10-12"), c.focused)
        c.onKey(CalendarKey.End)
        assertEquals(d("2026-10-18"), c.focused)
    }

    @Test fun rtlFlipsHorizontalArrows() {
        val c = cal(layout = StepLayout.Rtl)
        c.onKey(CalendarKey.ArrowRight)
        assertEquals(d("2026-10-14"), c.focused)
    }

    @Test fun focusIsClampedToBounds() {
        val c = cal(CalendarConfig(min = d("2026-10-14"), max = d("2026-10-16"), today = today))
        c.onKey(CalendarKey.ArrowUp)
        assertEquals(d("2026-10-14"), c.focused)
        c.onKey(CalendarKey.ArrowDown)
        c.onKey(CalendarKey.ArrowDown)
        assertEquals(d("2026-10-16"), c.focused)
        c.onKey(CalendarKey.PageDown)
        assertEquals(d("2026-10-16"), c.focused)
    }

    @Test fun enterAndSpaceSelectFocused() {
        val log = Log()
        val c = cal(log = log)
        assertTrue(c.onKey(CalendarKey.Enter))
        assertEquals(DateSelection.Single(today), c.selection)
        c.onKey(CalendarKey.ArrowRight)
        c.onKey(CalendarKey.Space)
        assertEquals(DateSelection.Single(d("2026-10-16")), c.selection)
    }

    @Test fun focusReportsAndScrollsMonth() {
        val log = Log()
        val c = cal(log = log)
        c.focus(d("2027-01-05"))
        assertEquals(d("2027-01-01"), c.month)
        assertEquals(listOf(d("2027-01-05")), log.focus)
        assertEquals(MonthChangeReason.FocusChange, log.months.last().second)
        val two = cal(CalendarConfig(months = 2, today = today))
        two.focus(d("2026-11-30"))
        assertEquals(d("2026-10-01"), two.month, "still visible in the second month")
        two.focus(d("2026-12-01"))
        assertEquals(d("2026-11-01"), two.month)
    }

    @Test fun dayCellsExposeState() {
        val c = cal(
            CalendarConfig(today = today, min = d("2026-10-02"), unavailable = DateMatcher.Dates(setOf(d("2026-10-20")))),
            DateSelection.Single(d("2026-10-10")),
        )
        val m = c.monthAt()
        assertEquals(6, m.weeks.size)
        assertEquals(6, m.weekNumbers.size)
        assertEquals(40, m.weekNumbers[0], "Sunday-start week containing Oct 1 2026; week 1 holds Jan 1")
        val days = m.weeks.flatten().associateBy { it.date }
        assertTrue(days.getValue(d("2026-10-15")).today)
        assertTrue(days.getValue(d("2026-10-10")).focused, "focus starts on the selection")
        assertTrue(days.getValue(d("2026-10-10")).selected)
        assertTrue(days.getValue(d("2026-10-01")).disabled)
        assertTrue(days.getValue(d("2026-10-20")).unavailable)
        assertTrue(days.getValue(d("2026-09-30")).outside)
        assertFalse(days.getValue(d("2026-10-30")).outside)
        assertEquals("15", days.getValue(d("2026-10-15")).label)
    }

    @Test fun isoWeekNumbersWhenMondayStart() {
        val c = cal(CalendarConfig(today = today, weekStartsOn = 1, fixedWeeks = false))
        assertEquals(listOf(40, 41, 42, 43, 44), c.monthAt().weekNumbers)
    }

    @Test fun weekdayHeadersFollowWeekStart() {
        assertEquals(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), cal(CalendarConfig(weekStartsOn = 1)).weekdayLabels())
    }

    @Test fun clearAndSetSelection() {
        val log = Log()
        val c = cal(selection = DateSelection.Single(today), log = log)
        assertTrue(c.clear())
        assertEquals(DateValueReason.ClearPress, log.values.last().second)
        assertTrue(c.setSelection(DateSelection.Single(today), DateValueReason.Reset))
        assertEquals(DateValueReason.Reset, log.values.last().second)
        assertFalse(c.setSelection(DateSelection.Single(today)))
    }

    @Test fun syncControlledValues() {
        val log = Log()
        val c = cal(log = log)
        c.syncSelection(DateSelection.Single(d("2026-10-01")))
        c.syncMonth(d("2027-05-20"))
        assertEquals(d("2027-05-01"), c.month)
        assertEquals(DateSelection.Single(d("2026-10-01")), c.selection)
        assertTrue(log.values.isEmpty())
    }

    @Test fun showMonth() {
        val c = cal()
        assertTrue(c.showMonth(d("2030-01-15")))
        assertEquals(d("2030-01-01"), c.month)
        assertFalse(c.showMonth(d("2030-01-02")))
    }
}
