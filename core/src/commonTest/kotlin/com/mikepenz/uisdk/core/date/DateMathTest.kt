package com.mikepenz.uisdk.core.date

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun d(s: String): IsoDate = IsoDate.parse(s) ?: error("bad $s")

class DateMathTest {
    @Test fun validationAndParsing() {
        assertEquals(IsoDate(2026, 2, 28), isoDate(2026, 2, 28))
        assertNull(isoDate(2026, 2, 30))
        assertNull(isoDate(2026, 13, 1))
        assertNull(isoDate(2026, 0, 1))
        assertNull(isoDate(2026, 4, 31))
        assertTrue(isISODate("2028-02-29"))
        assertFalse(isISODate("2026-02-30"))
        assertFalse(isISODate("2026-2-3"))
        assertFalse(isISODate("20260101"))
        assertFalse(isISODate("2026-01-0a"))
        assertFailsWith<IllegalArgumentException> { IsoDate(2026, 2, 30) }
    }

    @Test fun toStringSortsAsText() {
        assertEquals("2026-01-05", IsoDate(2026, 1, 5).toString())
        assertEquals("0987-12-31", IsoDate(987, 12, 31).toString())
        assertTrue(d("2026-01-31") < d("2026-02-01"))
        assertEquals(listOf(d("2025-12-31"), d("2026-01-01")), listOf(d("2026-01-01"), d("2025-12-31")).sorted())
    }

    @Test fun leapYears() {
        assertTrue(isLeapYear(2028))
        assertFalse(isLeapYear(2100))
        assertTrue(isLeapYear(2000))
        assertEquals(29, daysInMonth(2028, 2))
        assertEquals(28, daysInMonth(2026, 2))
        assertEquals(0, daysInMonth(2026, 13))
    }

    @Test fun epochDayRoundTripsAcrossRange() {
        assertEquals(0, d("1970-01-01").toEpochDay())
        assertEquals(-1, d("1969-12-31").toEpochDay())
        assertEquals(19723, d("2024-01-01").toEpochDay())
        for (day in -800_000..800_000 step 997) {
            assertEquals(day, IsoDate.fromEpochDay(day).toEpochDay())
        }
        assertEquals(d("2000-02-29"), IsoDate.fromEpochDay(d("2000-02-29").toEpochDay()))
    }

    @Test fun weekdays() {
        assertEquals(4, weekday(d("2026-12-24")))
        assertEquals(4, weekday(d("1970-01-01")))
        assertEquals(0, weekday(d("2026-12-27")))
        assertEquals(6, weekday(d("2026-12-26")))
        assertEquals(7, d("2026-12-27").isoWeekday)
        assertEquals(1, d("2026-12-21").isoWeekday)
        assertEquals(365, d("2026-12-31").dayOfYear)
        assertEquals(366, d("2028-12-31").dayOfYear)
    }

    @Test fun addAndBetweenDays() {
        assertEquals(d("2027-01-02"), addDays(d("2026-12-24"), 9))
        assertEquals(d("2026-12-20"), addDays(d("2026-12-24"), -4))
        assertEquals(d("2028-02-29"), addDays(d("2028-02-28"), 1))
        assertEquals(3, daysBetween(d("2026-12-24"), d("2026-12-27")))
        assertEquals(-3, daysBetween(d("2026-12-27"), d("2026-12-24")))
        assertEquals(365, daysBetween(d("2026-01-01"), d("2027-01-01")))
    }

    @Test fun clampDates() {
        assertEquals(d("2026-11-01"), clampDate(d("2026-10-20"), d("2026-11-01"), d("2027-01-31")))
        assertEquals(d("2027-01-31"), clampDate(d("2027-06-01"), d("2026-11-01"), d("2027-01-31")))
        assertEquals(d("2026-12-01"), clampDate(d("2026-12-01"), d("2026-11-01"), d("2027-01-31")))
        assertEquals(d("2026-12-01"), clampDate(d("2026-12-01"), null, null))
    }

    @Test fun addMonthsClampsDay() {
        assertEquals(d("2026-02-28"), addMonths(d("2026-01-31"), 1))
        assertEquals(d("2028-02-29"), addMonths(d("2028-01-31"), 1))
        assertEquals(d("2027-01-15"), addMonths(d("2026-12-15"), 1))
        assertEquals(d("2025-12-15"), addMonths(d("2026-01-15"), -1))
        assertEquals(d("2024-12-15"), addMonths(d("2026-01-15"), -13))
        assertEquals(d("2029-02-28"), addYears(d("2028-02-29"), 1))
        assertEquals(d("2024-02-29"), addYears(d("2028-02-29"), -4))
    }

    @Test fun weekBoundaries() {
        assertEquals(d("2026-10-12"), startOfWeek(d("2026-10-16"), 1))
        assertEquals(d("2026-10-11"), startOfWeek(d("2026-10-16"), 0))
        assertEquals(d("2026-10-10"), startOfWeek(d("2026-10-16"), 6))
        assertEquals(d("2026-10-18"), endOfWeek(d("2026-10-16"), 1))
        assertEquals(d("2026-10-17"), endOfWeek(d("2026-10-16"), 0))
        assertEquals(d("2026-10-11"), startOfWeek(d("2026-10-11"), 0))
    }

    @Test fun monthBoundaries() {
        assertEquals(d("2026-02-28"), endOfMonth(d("2026-02-10")))
        assertEquals(d("2028-02-29"), endOfMonth(d("2028-02-10")))
        assertEquals(d("2026-02-01"), startOfMonth(d("2026-02-10")))
        assertTrue(isSameMonth(d("2026-02-01"), d("2026-02-28")))
        assertFalse(isSameMonth(d("2025-02-01"), d("2026-02-01")))
        assertEquals(14, monthsBetween(d("2025-01-31"), d("2026-03-01")))
    }

    @Test fun monthGridFixedAndFlexible() {
        assertEquals(6, monthGrid(d("2026-02-01")).size)
        assertEquals(4, monthGrid(d("2026-02-01"), MonthGridOptions(weekStartsOn = 0, fixedWeeks = false)).size)
        assertEquals(5, monthGrid(d("2026-02-01"), MonthGridOptions(weekStartsOn = 1, fixedWeeks = false)).size)
        assertEquals(6, monthGrid(d("2026-08-01"), MonthGridOptions(weekStartsOn = 0, fixedWeeks = false)).size)
    }

    @Test fun monthGridContentsRespectWeekStart() {
        val sunday = monthGrid(d("2026-10-15"))
        assertEquals(d("2026-09-27"), sunday[0][0])
        assertEquals(d("2026-10-01"), sunday[0][4])
        assertTrue(sunday.all { it.size == 7 })
        val monday = monthGrid(d("2026-10-15"), MonthGridOptions(weekStartsOn = 1))
        assertEquals(d("2026-09-28"), monday[0][0])
        assertEquals(d("2026-11-08"), monday[5][6])
        val consecutive = monday.flatten()
        assertTrue(consecutive.zipWithNext().all { (a, b) -> daysBetween(a, b) == 1 })
    }

    @Test fun monthGridStartingOnWeekStartHasNoLeadingDays() {
        val grid = monthGrid(d("2026-02-01"), MonthGridOptions(weekStartsOn = 0, fixedWeeks = false))
        assertEquals(d("2026-02-01"), grid[0][0])
        assertEquals(d("2026-02-28"), grid.last().last())
    }

    @Test fun isoWeekNumbers() {
        assertEquals(WeekOfYear(2026, 1), isoWeek(d("2026-01-01")))
        assertEquals(WeekOfYear(2020, 53), isoWeek(d("2021-01-01")))
        assertEquals(WeekOfYear(2026, 52), isoWeek(d("2026-12-27")))
        assertEquals(WeekOfYear(2026, 53), isoWeek(d("2026-12-31")))
        assertEquals(WeekOfYear(2019, 1), isoWeek(d("2018-12-31")))
        assertEquals(WeekOfYear(2026, 42), isoWeek(d("2026-10-12")))
    }

    @Test fun usWeekNumbers() {
        assertEquals(WeekOfYear(2026, 1), weekOfYear(d("2026-01-01"), 0, 1))
        assertEquals(WeekOfYear(2027, 1), weekOfYear(d("2026-12-31"), 0, 1))
        assertEquals(WeekOfYear(2027, 1), weekOfYear(d("2027-01-01"), 0, 1))
        assertEquals(WeekOfYear(2026, 2), weekOfYear(d("2026-01-04"), 0, 1))
    }

    @Test fun datesBetweenAndRanges() {
        assertEquals(3, datesBetween(d("2026-01-01"), d("2026-01-03")).size)
        assertTrue(datesBetween(d("2026-01-03"), d("2026-01-01")).isEmpty())
        val r = DateRange.ordered(d("2026-01-05"), d("2026-01-01"))
        assertEquals(d("2026-01-01"), r.start)
        assertEquals(5, r.days)
        assertTrue(d("2026-01-05") in r)
        assertFalse(d("2026-01-06") in r)
        assertFailsWith<IllegalArgumentException> { DateRange(d("2026-01-05"), d("2026-01-01")) }
    }

    @Test fun matchers() {
        val weekend = DateMatcher.Weekdays(setOf(0, 6))
        assertTrue(weekend.matches(d("2026-12-26")))
        assertFalse(weekend.matches(d("2026-12-24")))
        assertTrue(DateMatcher.Dates(setOf(d("2026-12-24"))).matches(d("2026-12-24")))
        val range = DateMatcher.Range(d("2026-12-20"), d("2026-12-22"))
        assertTrue(range.matches(d("2026-12-22")))
        assertFalse(range.matches(d("2026-12-23")))
        assertTrue(DateMatcher.Range(null, d("2026-12-22")).matches(d("2000-01-01")))
        assertTrue(DateMatcher.Range(d("2026-12-20"), null).matches(d("2100-01-01")))
        assertTrue(DateMatcher.Before(d("2026-12-20")).matches(d("2026-12-19")))
        assertFalse(DateMatcher.Before(d("2026-12-20")).matches(d("2026-12-20")))
        assertTrue(DateMatcher.After(d("2026-12-20")).matches(d("2026-12-21")))
        assertFalse(DateMatcher.After(d("2026-12-20")).matches(d("2026-12-20")))
        assertTrue(DateMatcher.Predicate { it.day == 13 }.matches(d("2026-02-13")))
        assertTrue(DateMatcher.AnyOf(listOf(weekend, DateMatcher.Predicate { it.day == 1 })).matches(d("2026-12-01")))
    }
}
