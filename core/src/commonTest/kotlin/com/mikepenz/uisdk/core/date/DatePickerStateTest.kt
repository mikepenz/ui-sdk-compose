package com.mikepenz.uisdk.core.date

import com.mikepenz.uisdk.core.change.ChangeDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private fun d(s: String): IsoDate = IsoDate.parse(s) ?: error("bad $s")

class DatePickerStateTest {
    private val today = d("2026-10-15")

    private class Log {
        val values = mutableListOf<Pair<DateSelection, DateValueReason>>()
        val opens = mutableListOf<Pair<Boolean, DatePickerOpenReason>>()
        var cancelOpen = false
    }

    private fun picker(
        mode: CalendarMode = CalendarMode.Single,
        log: Log = Log(),
        selection: DateSelection = DateSelection.Empty,
        closeOnSelect: Boolean = true,
        config: CalendarConfig = CalendarConfig(mode = mode, today = today),
        pattern: DatePattern = DatePattern.MonthDayYear,
    ) = DatePickerState(
        config.copy(mode = mode), pattern, closeOnSelect = closeOnSelect, initialSelection = selection,
        onValueChange = { v, det: ChangeDetails<DateValueReason> -> log.values += v to det.reason },
        onOpenChange = { o, det -> log.opens += o to det.reason; if (log.cancelOpen) det.cancel() },
    )

    @Test fun togglingOpensAndFocusesTodayOrSelection() {
        val p = picker()
        assertTrue(p.toggle())
        assertTrue(p.open)
        assertEquals(today, p.calendar.focused)
        p.toggle()
        assertFalse(p.open)
        val s = picker(selection = DateSelection.Single(d("2027-02-03")))
        s.toggle()
        assertEquals(d("2027-02-03"), s.calendar.focused)
        assertEquals(d("2027-02-01"), s.calendar.month)
    }

    @Test fun selectingClosesWhenCloseOnSelect() {
        val log = Log()
        val p = picker(log = log)
        p.toggle()
        assertTrue(p.selectDate(d("2026-10-20")))
        assertFalse(p.open)
        assertEquals(DateSelection.Single(d("2026-10-20")), p.selection)
        assertEquals(DatePickerOpenReason.SelectionComplete, log.opens.last().second)
        assertEquals(DateValueReason.ItemPress, log.values.last().second)
    }

    @Test fun closeOnSelectFalseStaysOpen() {
        val p = picker(closeOnSelect = false)
        p.toggle()
        p.selectDate(d("2026-10-20"))
        assertTrue(p.open)
    }

    @Test fun rangeClosesOnlyAfterSecondDate() {
        val p = picker(CalendarMode.Range)
        p.open()
        p.selectDate(d("2026-10-10"))
        assertTrue(p.open)
        p.selectDate(d("2026-10-12"))
        assertFalse(p.open)
        assertEquals(DateSelection.Span(DateRange(d("2026-10-10"), d("2026-10-12"))), p.selection)
    }

    @Test fun escapeCancelsRangeThenCloses() {
        val log = Log()
        val p = picker(CalendarMode.Range, log)
        p.open()
        p.selectDate(d("2026-10-10"))
        assertTrue(p.escape())
        assertTrue(p.open, "only the unfinished range was cancelled")
        assertEquals(null, p.calendar.anchor)
        assertTrue(p.escape())
        assertFalse(p.open)
        assertEquals(DatePickerOpenReason.EscapeKey, log.opens.last().second)
        assertFalse(p.escape(), "already closed")
    }

    @Test fun keyboardOpen() {
        val log = Log()
        val p = picker(log = log)
        assertTrue(p.openFromKeyboard())
        assertEquals(DatePickerOpenReason.KeyboardShortcut, log.opens.last().second)
        assertFalse(p.openFromKeyboard())
    }

    @Test fun canceledOpenKeepsClosed() {
        val log = Log().also { it.cancelOpen = true }
        val p = picker(log = log)
        assertFalse(p.toggle())
        assertFalse(p.open)
    }

    @Test fun disabledDoesNotOpenReadOnlyDoes() {
        assertFalse(picker(config = CalendarConfig(disabled = true, today = today)).toggle())
        assertTrue(picker(config = CalendarConfig(readOnly = true, today = today)).toggle())
    }

    @Test fun commitInputParsesWithPattern() {
        val log = Log()
        val p = picker(log = log, pattern = DatePattern.DayMonthYearDots)
        assertTrue(p.commitInput("16.10.2026"))
        assertEquals(DateSelection.Single(d("2026-10-16")), p.selection)
        assertEquals("16.10.2026", p.text())
        assertEquals(DateValueReason.InputCommit, log.values.last().second)
        assertFalse(p.invalid)
    }

    @Test fun commitInputInvalidKeepsValue() {
        val p = picker(selection = DateSelection.Single(d("2026-10-16")), config = CalendarConfig(max = d("2026-12-31"), today = today))
        assertFalse(p.commitInput("garbage"))
        assertTrue(p.invalid)
        assertEquals(DateSelection.Single(d("2026-10-16")), p.selection)
        assertFalse(p.commitInput("01/01/2027"), "after max")
        assertTrue(p.invalid)
        assertTrue(p.commitInput("11/01/2026"))
        assertFalse(p.invalid)
    }

    @Test fun commitEmptyClearsSingleOnly() {
        val p = picker(selection = DateSelection.Single(d("2026-10-16")))
        assertTrue(p.commitInput(""))
        assertEquals(DateSelection.Empty, p.selection)
        val r = picker(CalendarMode.Range, selection = DateSelection.Span(DateRange(d("2026-10-10"), d("2026-10-12"))))
        assertFalse(r.commitInput(" "))
        assertTrue(r.selection is DateSelection.Span)
    }

    @Test fun rangeInputsStartAndEnd() {
        val p = picker(CalendarMode.Range)
        assertTrue(p.commitInput("10/10/2026"))
        assertEquals(DateSelection.Span(DateRange(d("2026-10-10"), d("2026-10-10"))), p.selection)
        assertTrue(p.commitInput("10/14/2026", end = true))
        assertEquals("10/10/2026", p.text())
        assertEquals("10/14/2026", p.text(end = true))
        assertTrue(p.commitInput("10/20/2026"), "start after end flips")
        assertEquals(DateSelection.Span(DateRange(d("2026-10-14"), d("2026-10-20"))), p.selection)
    }

    @Test fun rangeInputRespectsMaxDays() {
        val p = picker(CalendarMode.Range, config = CalendarConfig(maxDays = 3, today = today), selection = DateSelection.Span(DateRange(d("2026-10-10"), d("2026-10-11"))))
        assertFalse(p.commitInput("10/20/2026", end = true))
        assertTrue(p.invalid)
    }

    @Test fun presetsAndClear() {
        val log = Log()
        val p = picker(log = log)
        assertTrue(p.applyPreset(DateSelection.Single(today)))
        assertEquals(DateValueReason.PresetPress, log.values.last().second)
        assertTrue(p.clear())
        assertEquals(DateValueReason.ClearPress, log.values.last().second)
        assertEquals(DateSelection.Empty, p.selection)
        assertEquals("", p.text())
    }

    @Test fun multipleModeIsRejected() {
        var failed = false
        try {
            picker(CalendarMode.Multiple)
        } catch (_: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }
}
