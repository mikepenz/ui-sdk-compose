package com.mikepenz.uisdk.core.number

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NumberFormatTest {
    private val de = NumberSymbols.CommaDecimal

    @Test fun decimalGroupingAndDigits() {
        assertEquals("1,234,567.891", formatNumber(1234567.891))
        assertEquals("1,234,567.892", formatNumber(1234567.8915))
        assertEquals("0.3", formatNumber(0.1 + 0.2))
        assertEquals("1.005", formatNumber(1.005))
        assertEquals("1,000", formatNumber(999.9996))
        assertEquals("-12", formatNumber(-12.0))
        assertEquals("0", formatNumber(0.0))
        assertEquals("1e21".toDouble().let { formatNumber(it) }, "1,000,000,000,000,000,000,000")
        assertEquals("0.00001", formatNumber(0.00001, options = NumberFormatOptions(maximumFractionDigits = 5)))
    }

    @Test fun nullAndNonFiniteAreEmpty() {
        assertEquals("", formatNumber(null))
        assertEquals("", formatNumber(Double.NaN))
        assertEquals("", formatNumber(Double.POSITIVE_INFINITY))
        assertEquals("", formatNumber(null) { "x" })
        assertEquals("<5>", formatNumber(5.0) { "<${it.toInt()}>" })
    }

    @Test fun fractionDigitOptions() {
        val o = NumberFormatOptions(minimumFractionDigits = 2, maximumFractionDigits = 2)
        assertEquals("5.00", formatNumber(5.0, options = o))
        assertEquals("5.13", formatNumber(5.125, options = o))
        assertEquals("1,234.50", formatNumber(1234.5, options = o))
        assertEquals("5.5", formatNumber(5.5, options = NumberFormatOptions(minimumFractionDigits = 1)))
        assertEquals("007", formatNumber(7.0, options = NumberFormatOptions(minimumIntegerDigits = 3)))
        assertEquals("1234567", formatNumber(1234567.0, options = NumberFormatOptions(useGrouping = false)))
    }

    @Test fun localeSymbols() {
        assertEquals("1.234.567,89", formatNumber(1234567.89, de))
        assertEquals("1\u202F234,5", formatNumber(1234.5, NumberSymbols.SpaceGrouped))
    }

    @Test fun percent() {
        val o = NumberFormatOptions(style = NumberStyle.Percent)
        assertEquals("26%", formatNumber(0.256, options = o))
        assertEquals("25.6%", formatNumber(0.256, options = o.copy(maximumFractionDigits = 1)))
        assertEquals("100%", formatNumber(1.0, options = o))
        assertEquals("-5%", formatNumber(-0.05, options = o))
    }

    @Test fun currencyAndUnit() {
        val usd = NumberFormatOptions(style = NumberStyle.Currency, currency = "$")
        assertEquals("$1,234.50", formatNumber(1234.5, options = usd))
        assertEquals("-$3.00", formatNumber(-3.0, options = usd))
        assertEquals("1.234,50\u00A0€", formatNumber(1234.5, de, NumberFormatOptions(style = NumberStyle.Currency, currency = "€", currencyAfter = true)))
        assertEquals("12 km", formatNumber(12.0, options = NumberFormatOptions(style = NumberStyle.Unit, unit = "km")))
        assertEquals("12km", formatNumber(12.0, options = NumberFormatOptions(style = NumberStyle.Unit, unit = "km", unitSeparator = "")))
    }

    @Test fun signDisplay() {
        assertEquals("+5", formatNumber(5.0, options = NumberFormatOptions(signDisplay = SignDisplay.Always)))
        assertEquals("+0", formatNumber(0.0, options = NumberFormatOptions(signDisplay = SignDisplay.Always)))
        assertEquals("0", formatNumber(0.0, options = NumberFormatOptions(signDisplay = SignDisplay.ExceptZero)))
        assertEquals("+5", formatNumber(5.0, options = NumberFormatOptions(signDisplay = SignDisplay.ExceptZero)))
        assertEquals("5", formatNumber(-5.0, options = NumberFormatOptions(signDisplay = SignDisplay.Never)))
    }

    @Test fun compact() {
        val o = NumberFormatOptions(compact = true)
        assertEquals("999", formatNumber(999.0, options = o))
        assertEquals("1.2K", formatNumber(1234.0, options = o))
        assertEquals("12K", formatNumber(12345.0, options = o))
        assertEquals("123K", formatNumber(123456.0, options = o))
        assertEquals("1M", formatNumber(999999.0, options = o))
        assertEquals("1.5M", formatNumber(1_500_000.0, options = o))
        assertEquals("2.5B", formatNumber(2.5e9, options = o))
        assertEquals("-1.2K", formatNumber(-1234.0, options = o))
    }

    @Test fun parts() {
        val parts = formatNumberToParts(-1234.5, options = NumberFormatOptions(style = NumberStyle.Currency, currency = "$"))
        assertEquals(
            listOf(
                NumberPartType.MinusSign, NumberPartType.Currency, NumberPartType.Integer, NumberPartType.Group,
                NumberPartType.Integer, NumberPartType.Decimal, NumberPartType.Fraction,
            ),
            parts.map { it.type },
        )
        assertEquals("-$1,234.50", parts.joinToString("") { it.value })
        assertTrue(formatNumberToParts(null).isEmpty())
    }

    @Test fun range() {
        val pct = NumberFormatOptions(style = NumberStyle.Percent)
        assertEquals("3\u20135%", formatNumberRange(0.03, 0.05, options = pct))
        assertEquals("3\u20135 km", formatNumberRange(3.0, 5.0, options = NumberFormatOptions(style = NumberStyle.Unit, unit = "km")))
        assertEquals("$3.00 \u2013 $5.00", formatNumberRange(3.0, 5.0, options = NumberFormatOptions(style = NumberStyle.Currency, currency = "$")))
        assertEquals("1\u201310", formatNumberRange(1.0, 10.0))
        assertEquals("~3", formatNumberRange(3.0, 3.0))
        assertEquals("", formatNumberRange(null, 3.0))
    }

    @Test fun parseBasic() {
        assertEquals(1234.5, parseNumber("1,234.5"))
        assertEquals(-12.0, parseNumber("-12"))
        assertEquals(-12.0, parseNumber("\u221212"))
        assertEquals(0.5, parseNumber(".5"))
        assertEquals(5.0, parseNumber("5."))
        assertEquals(7.0, parseNumber("+7"))
        assertEquals(1234.5, parseNumber("1.234,5", de))
        assertEquals(1234.5, parseNumber("1\u202F234,5", NumberSymbols.SpaceGrouped))
        assertEquals(1234.5, parseNumber("1 234,5", NumberSymbols.SpaceGrouped))
    }

    @Test fun parseRejectsJunk() {
        assertNull(parseNumber(""))
        assertNull(parseNumber("-"))
        assertNull(parseNumber("abc"))
        assertNull(parseNumber("1.2.3"))
        assertNull(parseNumber("1e5"))
        assertNull(parseNumber("."))
    }

    @Test fun parseLocaleDigits() {
        assertEquals(123.0, parseNumber("\u0661\u0662\u0663"))
        assertEquals(12.5, parseNumber("\u06F1\u06F2.\u06F5"))
        assertEquals(45.0, parseNumber("\uFF14\uFF15"))
    }

    @Test fun parseAffixes() {
        assertEquals(0.5, parseNumber("50%", options = NumberFormatOptions(style = NumberStyle.Percent)))
        assertEquals(0.5, parseNumber("50", options = NumberFormatOptions(style = NumberStyle.Percent)))
        assertEquals(1234.5, parseNumber("$1,234.50", options = NumberFormatOptions(style = NumberStyle.Currency, currency = "$")))
        assertEquals(-3.0, parseNumber("-$3", options = NumberFormatOptions(style = NumberStyle.Currency, currency = "$")))
        assertEquals(12.0, parseNumber("12 km", options = NumberFormatOptions(style = NumberStyle.Unit, unit = "km")))
        assertEquals(1500.0, parseNumber("1.5K", options = NumberFormatOptions(compact = true)))
        assertEquals(2_000_000.0, parseNumber("2M", options = NumberFormatOptions(compact = true)))
    }

    @Test fun partialNumbers() {
        for (ok in listOf("", "-", "+", ".", "1.", "-0.", "12,3")) assertTrue(isPartialNumber(ok), "'$ok' is partial")
        assertTrue(isPartialNumber("1,", de))
        for (bad in listOf("a", "1..", "1-", "--")) assertEquals(false, isPartialNumber(bad), "'$bad' is not")
    }

    @Test fun roundTrip() {
        for (v in listOf(0.0, 1.0, -1.5, 1234567.891, 0.001)) {
            assertEquals(v, parseNumber(formatNumber(v)))
            assertEquals(v, parseNumber(formatNumber(v, de), de))
        }
    }
}
