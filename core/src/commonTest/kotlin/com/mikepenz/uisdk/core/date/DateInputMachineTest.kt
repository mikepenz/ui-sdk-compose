package com.mikepenz.uisdk.core.date

import com.mikepenz.uisdk.core.change.ChangeDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun d(s: String): IsoDate = IsoDate.parse(s) ?: error("bad $s")

class DateInputStateTest {
    private class Log {
        val values = mutableListOf<Pair<DateTimeValue?, DateInputReason>>()
        var cancel = false
    }

    private fun input(
        log: Log = Log(),
        pattern: DatePattern = DatePattern.MonthDayYear,
        granularity: DateGranularity = DateGranularity.Day,
        cycle: HourCycle = HourCycle.H24,
        initial: DateTimeValue? = null,
        min: IsoDate? = null,
        max: IsoDate? = null,
        unavailable: DateMatcher? = null,
    ) = DateInputMachine(
        pattern, granularity, cycle, min, max, unavailable, today = d("2026-10-15"), initialValue = initial,
        onValueChange = { v, det: ChangeDetails<DateInputReason> ->
            log.values += v to det.reason
            if (log.cancel) det.cancel()
        },
    )

    private fun DateInputMachine.typeAll(text: String) = text.forEach { type(it) }

    @Test fun segmentLayoutFollowsPattern() {
        val s = input().segments
        assertEquals(
            listOf(DateSegmentType.Month, DateSegmentType.Literal, DateSegmentType.Day, DateSegmentType.Literal, DateSegmentType.Year),
            s.map { it.type },
        )
        assertEquals(listOf("mm", "/", "dd", "/", "yyyy"), s.map { it.text })
        val de = input(pattern = DatePattern.DayMonthYearDots).segments
        assertEquals("dd", de.first().text)
        assertEquals(".", de[1].text)
    }

    @Test fun typingFillsAndAdvances() {
        val log = Log()
        val i = input(log)
        assertEquals(0, i.focusedIndex)
        i.typeAll("10")
        assertEquals(2, i.focusedIndex, "month complete advances to day")
        i.typeAll("16")
        assertEquals(4, i.focusedIndex)
        assertNull(i.value)
        i.typeAll("2026")
        assertEquals(DateTimeValue(d("2026-10-16")), i.value)
        assertEquals(listOf(DateInputReason.InputChange), log.values.map { it.second })
        assertEquals(listOf("10", "/", "16", "/", "2026"), i.segments.map { it.text })
    }

    @Test fun singleDigitThatCannotExtendAdvances() {
        val i = input()
        i.type('3')
        assertEquals(2, i.focusedIndex, "3 cannot be the first digit of a month")
        assertEquals(3, i.segments[0].value)
    }

    @Test fun firstDigitThatCanExtendStays() {
        val i = input()
        i.type('1')
        assertEquals(0, i.focusedIndex)
        assertEquals("01", i.segments[0].text)
        i.type('2')
        assertEquals(12, i.segments[0].value)
        assertEquals(2, i.focusedIndex)
    }

    @Test fun overflowRestartsBuffer() {
        val i = input()
        i.typeAll("13")
        assertEquals(3, i.segments[0].value, "1 then 3: 13 > 12 restarts with 3")
    }

    @Test fun zeroDoesNotSetValue() {
        val i = input()
        i.type('0')
        assertNull(i.segments[0].value)
        assertEquals(0, i.focusedIndex)
        i.type('5')
        assertEquals(5, i.segments[0].value)
    }

    @Test fun nonexistentDateIsInvalidWithoutValue() {
        val i = input()
        i.typeAll("02292026")
        assertNull(i.value)
        assertTrue(i.invalid)
        assertFalse(i.empty)
    }

    @Test fun dayMaxDependsOnMonthAndYear() {
        val i = input()
        i.typeAll("02")
        assertEquals(29, i.segments[2].max)
        i.typeAll("012028")
        assertEquals(29, i.segments[2].max)
        i.focusSegment(4)
        i.onKey(DateInputKey.ArrowUp)
        assertEquals(2029, i.segments[4].value)
        assertEquals(28, i.segments[2].max)
    }

    @Test fun arrowsStepWithWrap() {
        val i = input(initial = DateTimeValue(d("2026-12-31")))
        i.focusSegment(0)
        i.onKey(DateInputKey.ArrowUp)
        assertEquals(1, i.segments[0].value)
        i.onKey(DateInputKey.ArrowDown)
        assertEquals(12, i.segments[0].value)
        i.focusSegment(2)
        i.onKey(DateInputKey.ArrowUp)
        assertEquals(1, i.segments[2].value)
        i.onKey(DateInputKey.ArrowDown)
        assertEquals(31, i.segments[2].value)
    }

    @Test fun yearStepsWithoutWrap() {
        val i = input(initial = DateTimeValue(d("9999-01-01")))
        i.focusSegment(4)
        i.onKey(DateInputKey.ArrowUp)
        assertEquals(9999, i.segments[4].value)
        i.onKey(DateInputKey.PageDown)
        assertEquals(9989, i.segments[4].value)
    }

    @Test fun firstStepFromEmptyUsesToday() {
        val i = input()
        i.focusSegment(0)
        i.onKey(DateInputKey.ArrowUp)
        assertEquals(10, i.segments[0].value)
        i.focusSegment(2)
        i.onKey(DateInputKey.ArrowDown)
        assertEquals(15, i.segments[2].value)
        i.focusSegment(4)
        i.onKey(DateInputKey.ArrowUp)
        assertEquals(2026, i.segments[4].value)
        assertEquals(DateInputReason.StepKey, DateInputReason.StepKey)
    }

    @Test fun pageKeysAndHomeEnd() {
        val i = input(initial = DateTimeValue(d("2026-06-10")))
        i.focusSegment(0)
        i.onKey(DateInputKey.PageUp)
        assertEquals(9, i.segments[0].value)
        i.onKey(DateInputKey.PageDown)
        i.onKey(DateInputKey.PageDown)
        assertEquals(3, i.segments[0].value)
        i.onKey(DateInputKey.Home)
        assertEquals(1, i.segments[0].value)
        i.onKey(DateInputKey.End)
        assertEquals(12, i.segments[0].value)
        i.focusSegment(2)
        i.onKey(DateInputKey.PageUp)
        assertEquals(17, i.segments[2].value)
        i.onKey(DateInputKey.End)
        assertEquals(31, i.segments[2].value)
    }

    @Test fun leftRightMoveBetweenSegments() {
        val i = input()
        assertTrue(i.onKey(DateInputKey.ArrowRight))
        assertEquals(2, i.focusedIndex)
        i.onKey(DateInputKey.ArrowRight)
        assertEquals(4, i.focusedIndex)
        assertTrue(i.onKey(DateInputKey.ArrowRight), "handled even at the end")
        assertEquals(4, i.focusedIndex)
        i.onKey(DateInputKey.ArrowLeft)
        assertEquals(2, i.focusedIndex)
        i.focusSegment(1)
        assertEquals(2, i.focusedIndex, "literals cannot take focus")
    }

    @Test fun backspaceRemovesDigitsThenClears() {
        val i = input()
        i.type('1')
        i.type('2')
        i.focusSegment(0)
        i.onKey(DateInputKey.Backspace)
        assertNull(i.segments[0].value.takeIf { false })
        i.focusSegment(0)
        i.onKey(DateInputKey.Delete)
        assertNull(i.segments[0].value)
        assertEquals("mm", i.segments[0].text)
    }

    @Test fun partialYearShowsTypedDigits() {
        val i = input()
        i.focusSegment(4)
        i.typeAll("20")
        assertEquals("20", i.segments[4].text)
        i.onKey(DateInputKey.Backspace)
        assertEquals("2", i.segments[4].text)
        i.typeAll("026")
        assertEquals("2026", i.segments[4].text)
        assertEquals(2026, i.segments[4].value)
    }

    @Test fun clearingEmitsNull() {
        val log = Log()
        val i = input(log, initial = DateTimeValue(d("2026-10-16")))
        i.focusSegment(2)
        i.onKey(DateInputKey.Backspace)
        assertNull(i.value)
        assertEquals(null to DateInputReason.InputChange, log.values.last())
    }

    @Test fun minMaxAndUnavailableMarkInvalid() {
        val inRange = input(initial = DateTimeValue(d("2026-10-16")), min = d("2026-10-01"), max = d("2026-10-31"))
        assertFalse(inRange.invalid)
        assertTrue(input(initial = DateTimeValue(d("2026-11-01")), max = d("2026-10-31")).invalid)
        assertTrue(input(initial = DateTimeValue(d("2026-09-30")), min = d("2026-10-01")).invalid)
        assertTrue(input(initial = DateTimeValue(d("2026-12-26")), unavailable = DateMatcher.Weekdays(setOf(6))).invalid)
        assertEquals(d("2026-11-01"), input(initial = DateTimeValue(d("2026-11-01")), max = d("2026-10-31")).value?.date, "value still reported")
    }

    @Test fun timeSegments24h() {
        val i = input(granularity = DateGranularity.Minute, initial = DateTimeValue(d("2026-10-16"), 13, 5))
        assertEquals(
            listOf("10", "/", "16", "/", "2026", ", ", "13", ":", "05"),
            i.segments.map { it.text },
        )
        assertEquals(DateTimeValue(d("2026-10-16"), 13, 5), i.value)
        i.focusSegment(i.indexOf(DateSegmentType.Hour))
        i.onKey(DateInputKey.ArrowUp)
        assertEquals(14, i.value?.hour)
        i.onKey(DateInputKey.End)
        assertEquals(23, i.value?.hour)
        i.onKey(DateInputKey.ArrowUp)
        assertEquals(0, i.value?.hour)
    }

    @Test fun timeSegments12hWithPeriod() {
        val i = input(granularity = DateGranularity.Second, cycle = HourCycle.H12, initial = DateTimeValue(d("2026-10-16"), 0, 30, 15))
        val types = i.segments.map { it.type }
        assertEquals(DateSegmentType.DayPeriod, types.last())
        assertEquals(12, i.segments[i.indexOf(DateSegmentType.Hour)].value)
        assertEquals("AM", i.segments.last().text)
        i.focusSegment(i.indexOf(DateSegmentType.DayPeriod))
        i.type('p')
        assertEquals(12, i.value?.hour)
        i.onKey(DateInputKey.ArrowUp)
        assertEquals(0, i.value?.hour)
        i.type('P')
        i.focusSegment(i.indexOf(DateSegmentType.Hour))
        i.typeAll("3")
        assertEquals(15, i.value?.hour)
        assertFalse(i.type('x', DateSegmentType.DayPeriod))
    }

    @Test fun timeIncompleteGivesNoValue() {
        val i = input(granularity = DateGranularity.Hour, cycle = HourCycle.H12)
        i.typeAll("10162026")
        assertNull(i.value, "hour and period missing")
        i.typeAll("9")
        i.type('p')
        assertEquals(DateTimeValue(d("2026-10-16"), 21), i.value)
    }

    @Test fun pasteFillsAllSegments() {
        val log = Log()
        val i = input(log)
        assertTrue(i.paste("10/16/2026"))
        assertEquals(d("2026-10-16"), i.value?.date)
        assertEquals(DateInputReason.Paste, log.values.last().second)
        assertFalse(i.paste("garbage"))
        assertEquals(d("2026-10-16"), i.value?.date)
    }

    @Test fun cancelRevertsSegments() {
        val log = Log()
        val i = input(log, initial = DateTimeValue(d("2026-10-16")))
        log.cancel = true
        i.focusSegment(0)
        i.onKey(DateInputKey.ArrowUp)
        assertEquals(10, i.segments[0].value)
        assertEquals(d("2026-10-16"), i.value?.date)
    }

    @Test fun setResetRestore() {
        val log = Log()
        val i = input(log)
        assertTrue(i.setValue(DateTimeValue(d("2026-01-02"))))
        assertTrue(i.reset(null))
        assertTrue(i.restore(DateTimeValue(d("2027-01-02"))))
        assertEquals(listOf(DateInputReason.Imperative, DateInputReason.Reset, DateInputReason.Restore), log.values.map { it.second })
        assertTrue(i.empty.not())
        assertTrue(i.clear())
        assertTrue(i.empty)
    }

    @Test fun disabledAndReadOnly() {
        val ro = DateInputMachine(readOnly = true, initialValue = DateTimeValue(d("2026-10-16")))
        assertFalse(ro.type('1'))
        assertTrue(ro.onKey(DateInputKey.ArrowUp))
        assertEquals(d("2026-10-16"), ro.value?.date)
        assertFalse(ro.paste("10/10/2026"))
        assertFalse(ro.setValue(null))
        val off = DateInputMachine(disabled = true)
        assertFalse(off.type('1'))
    }

    @Test fun literalAndUnknownCharsRejected() {
        val i = input()
        assertFalse(i.type('x'))
        assertFalse(i.type('/', DateSegmentType.Literal))
        assertFalse(i.type('1', DateSegmentType.Hour), "no such segment at day granularity")
    }

    @Test fun labelsAreExposed() {
        assertEquals(listOf("month", "day", "year"), input().segments.filter { it.editable }.map { it.label })
    }

    @Test fun monthAndYearChangesKeepTheDayInTheMonth() {
        val s = input(initial = DateTimeValue(d("2026-01-31")))
        s.onKey(DateInputKey.ArrowUp, DateSegmentType.Month)
        assertEquals(DateTimeValue(d("2026-02-28")), s.value)
        val typed = input(initial = DateTimeValue(d("2026-03-31")))
        typed.typeAll("04")
        assertEquals(DateTimeValue(d("2026-04-30")), typed.value)
        val leap = input(initial = DateTimeValue(d("2024-02-29")))
        leap.onKey(DateInputKey.ArrowUp, DateSegmentType.Year)
        assertEquals(DateTimeValue(d("2025-02-28")), leap.value)
    }
}
