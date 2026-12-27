package com.mikepenz.uisdk.core.date

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private fun d(s: String): IsoDate = IsoDate.parse(s) ?: error("bad $s")

class DateFormatParseTest {
    private val ref = d("2026-06-15")

    @Test fun formatPatterns() {
        val date = d("2026-10-05")
        assertEquals("Monday, October 5, 2026", formatDate(date))
        assertEquals("Mon, Oct 5, 2026", formatDate(date, "EEE, MMM d, yyyy"))
        assertEquals("05/10/26", formatDate(date, "dd/MM/yy"))
        assertEquals("2026-10-05", formatDate(date, "yyyy-MM-dd"))
        assertEquals("M", formatDate(date, "EEEEE"))
        assertEquals("Day 5 of 'Oct'", formatDate(date, "'Day' d 'of' ''MMM''"))
        assertEquals("10", formatDate(date, "M"))
    }

    @Test fun formatParts() {
        val parts = formatDateToParts(d("2026-10-05"), "MMM d, yyyy")
        assertEquals(
            listOf(DatePartType.Month, DatePartType.Literal, DatePartType.Day, DatePartType.Literal, DatePartType.Year),
            parts.map { it.type },
        )
        assertEquals("Oct", parts.first().value)
        assertEquals(", ", parts[3].value)
    }

    @Test fun formatRanges() {
        assertEquals("Oct 16 \u2013 20, 2026", formatDateRange(d("2026-10-16"), d("2026-10-20")))
        assertEquals("Oct 16 \u2013 Nov 2, 2026", formatDateRange(d("2026-10-16"), d("2026-11-02")))
        assertEquals("Dec 30, 2026 \u2013 Jan 2, 2027", formatDateRange(d("2026-12-30"), d("2027-01-02")))
        assertEquals("Oct 16, 2026", formatDateRange(d("2026-10-16"), d("2026-10-16")))
        assertEquals("Oct 16 \u2013 20, 2026", formatDateRange(d("2026-10-20"), d("2026-10-16")))
    }

    @Test fun names() {
        assertEquals("January", monthNames().first())
        assertEquals("Dec", monthNames(style = NameStyle.Short).last())
        assertEquals(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), weekdayNames(firstDay = 1))
        assertEquals("S", weekdayNames(style = NameStyle.Narrow).first())
        assertEquals("Saturday", weekdayNames(style = NameStyle.Long, firstDay = 6).first())
    }

    @Test fun firstDayOfWeekByLocale() {
        assertEquals(0, firstDayOfWeek("en-US"))
        assertEquals(0, firstDayOfWeek("en"))
        assertEquals(1, firstDayOfWeek("de-DE"))
        assertEquals(1, firstDayOfWeek("en-GB"))
        assertEquals(6, firstDayOfWeek("ar-EG"))
        assertEquals(1, firstDayOfWeek("en-US-u-fw-mon"))
        assertEquals(3, firstDayOfWeek("de-DE-u-ca-gregory-fw-wed"))
        assertEquals(0, firstDayOfWeek("pt_BR"))
        assertEquals(1, firstDayOfWeek("fr"))
        assertEquals(1, firstDayOfWeek(""))
    }

    @Test fun patterns() {
        assertEquals(listOf(DateField.Day, DateField.Month, DateField.Year), datePattern("de-DE").fields)
        assertEquals(".", datePattern("de-DE").separator)
        assertEquals("DD.MM.YYYY", datePattern("de-DE").placeholder())
        assertEquals("TT.MM.JJJJ", datePattern("de-DE").placeholder(mapOf(DateField.Day to "TT", DateField.Month to "MM", DateField.Year to "JJJJ")))
        assertEquals("MM/DD/YYYY", datePattern("en-US").placeholder())
        assertEquals(DatePattern.DayMonthYear, datePattern("en-GB"))
        assertEquals(DatePattern.Iso, datePattern("sv-SE"))
        assertEquals("31.12.2026", datePattern("de").example(2026))
        assertEquals("12/31/2026", datePattern("en").example(2026))
        assertEquals("16/10/2026", datePattern("es").format(d("2026-10-16")))
        assertEquals("2026/10/16", datePattern("ja-JP").format(d("2026-10-16")))
    }

    @Test fun parseIsoAlwaysWorks() {
        assertEquals(d("2026-10-16"), parseDate("2026-10-16", datePattern("de")))
        assertNull(parseDate("2026-02-30", datePattern("de")))
    }

    @Test fun parseByPatternOrder() {
        val de = DatePattern.DayMonthYearDots
        assertEquals(d("2026-10-16"), parseDate("16.10.2026", de, referenceDate = ref))
        assertEquals(d("2026-10-16"), parseDate("16/10/2026", de, referenceDate = ref))
        assertEquals(d("2026-10-16"), parseDate("16 10 2026", de, referenceDate = ref))
        assertEquals(d("2026-10-16"), parseDate("16-10-2026", de, referenceDate = ref))
        assertEquals(d("2026-10-16"), parseDate("10/16/2026", DatePattern.MonthDayYear, referenceDate = ref))
        assertEquals(d("2026-10-16"), parseDate("2026/10/16", DatePattern(listOf(DateField.Year, DateField.Month, DateField.Day), "/"), referenceDate = ref))
    }

    @Test fun parseDigitsWithoutSeparators() {
        val de = DatePattern.DayMonthYearDots
        assertEquals(d("2026-10-16"), parseDate("16102026", de, referenceDate = ref))
        assertEquals(d("2026-10-16"), parseDate("161026", de, referenceDate = ref))
        assertEquals(d("2026-10-16"), parseDate("1610", de, referenceDate = ref))
        assertEquals(d("2026-10-16"), parseDate("10162026", DatePattern.MonthDayYear))
        assertNull(parseDate("16102", de, referenceDate = ref))
        assertNull(parseDate("32102026", de, referenceDate = ref))
    }

    @Test fun parseMissingYearUsesReference() {
        assertEquals(d("2026-10-16"), parseDate("10/16", DatePattern.MonthDayYear, referenceDate = ref))
        assertEquals(d("2026-10-16"), parseDate("16.10.", DatePattern.DayMonthYearDots, referenceDate = ref))
        assertEquals(d("2026-10-16"), parseDate("Oct 16", referenceDate = ref))
    }

    @Test fun parseTwoDigitYearWindow() {
        val de = DatePattern.DayMonthYearDots
        assertEquals(d("1970-10-16"), parseDate("16.10.70", de, referenceDate = d("2026-01-01")))
        assertEquals(d("2070-10-16"), parseDate("16.10.70", de, referenceDate = d("2060-01-01")))
        assertEquals(d("2046-10-16"), parseDate("16.10.46", de, referenceDate = d("2026-01-01")))
        assertEquals(d("1947-10-16"), parseDate("16.10.47", de, referenceDate = d("2026-01-01")))
        assertEquals(1970, expandTwoDigitYear(70, 2026))
        assertEquals(2000, expandTwoDigitYear(0, 2026))
    }

    @Test fun parseMonthNames() {
        assertEquals(d("2026-02-16"), parseDate("Feb 16 2026"))
        assertEquals(d("2026-02-16"), parseDate("February 16, 2026"))
        assertEquals(d("2026-09-16"), parseDate("sept 16 2026"))
        assertEquals(d("2026-02-16"), parseDate("16 feb 2026", DatePattern.DayMonthYear))
        assertEquals(d("2026-02-16"), parseDate("2026 Feb 16"))
        assertEquals(d("2026-10-16"), parseDate("Oct. 16, 2026"))
        assertNull(parseDate("Feb 30", referenceDate = ref))
        assertNull(parseDate("Foo 16 2026"))
        assertNull(parseDate("Feb", referenceDate = ref))
    }

    @Test fun parseLocaleDigitsAndJunk() {
        assertEquals(d("2026-10-16"), parseDate("\u0661\u0666.\u0661\u0660.\u0662\u0660\u0662\u0666", DatePattern.DayMonthYearDots))
        assertNull(parseDate(""))
        assertNull(parseDate("   "))
        assertNull(parseDate("hello"))
        assertNull(parseDate("13/45/2026"))
        assertNull(parseDate("1/2/3/4"))
        assertNull(parseDate("10/16/0000", referenceDate = ref))
        assertNull(parseDate("16"))
    }
}
