package com.mikepenz.uisdk.core.date

/** Kind of a [DatePart]. */
public enum class DatePartType { Year, Month, Day, Weekday, Literal }

/** One piece of a formatted date. */
public data class DatePart(val type: DatePartType, val value: String)

/**
 * Formats [date] by a pattern (ui-sdk `formatDateToParts`). Letters: `y`/`yyyy` year, `yy` two-digit year;
 * `M` `MM` numeric month, `MMM` short name, `MMMM` full name; `d` `dd` day; `E`/`EEE` short weekday, `EEEE` full
 * weekday, `EEEEE` narrow; text in `'quotes'` and every other character is literal.
 */
public fun formatDateToParts(date: IsoDate, pattern: String = "EEEE, MMMM d, yyyy", names: DateNames = DateNames.English): List<DatePart> {
    val parts = ArrayList<DatePart>()
    fun literal(text: String) {
        if (text.isEmpty()) return
        val last = parts.lastOrNull()
        if (last != null && last.type == DatePartType.Literal) parts[parts.lastIndex] = DatePart(DatePartType.Literal, last.value + text) else parts += DatePart(DatePartType.Literal, text)
    }
    var i = 0
    while (i < pattern.length) {
        val c = pattern[i]
        if (c == '\'') {
            val end = pattern.indexOf('\'', i + 1)
            if (end < 0) {
                literal(pattern.substring(i + 1))
                break
            }
            literal(if (end == i + 1) "'" else pattern.substring(i + 1, end))
            i = end + 1
            continue
        }
        if (c !in "yMdE") {
            literal(c.toString())
            i++
            continue
        }
        var j = i
        while (j < pattern.length && pattern[j] == c) j++
        val n = j - i
        when (c) {
            'y' -> parts += DatePart(DatePartType.Year, if (n == 2) (date.year.mod(100)).toString().padStart(2, '0') else date.year.toString().padStart(n.coerceAtLeast(1), '0'))
            'M' -> parts += DatePart(
                DatePartType.Month,
                when {
                    n >= 4 -> names.months[date.month - 1]
                    n == 3 -> names.monthsShort[date.month - 1]
                    n == 2 -> date.month.toString().padStart(2, '0')
                    else -> date.month.toString()
                },
            )
            'd' -> parts += DatePart(DatePartType.Day, if (n >= 2) date.day.toString().padStart(2, '0') else date.day.toString())
            else -> parts += DatePart(
                DatePartType.Weekday,
                when {
                    n >= 5 -> names.weekdaysNarrow[date.weekday]
                    n == 4 -> names.weekdays[date.weekday]
                    else -> names.weekdaysShort[date.weekday]
                },
            )
        }
        i = j
    }
    return parts
}

/** Formats [date] by [pattern] (see [formatDateToParts]); the default is `Thursday, December 24, 2026`. */
public fun formatDate(date: IsoDate, pattern: String = "EEEE, MMMM d, yyyy", names: DateNames = DateNames.English): String =
    formatDateToParts(date, pattern, names).joinToString("") { it.value }

/**
 * Formats a range with shared parts written once: `Oct 16 – 20, 2026` (same month), `Oct 16 – Nov 2, 2026` (same
 * year), `Oct 16, 2026 – Jan 2, 2027`. Equal dates give one date. Uses English-style month-day-year order.
 */
public fun formatDateRange(a: IsoDate, b: IsoDate, names: DateNames = DateNames.English): String {
    val (start, end) = if (a <= b) a to b else b to a
    val sm = names.monthsShort[start.month - 1]
    val em = names.monthsShort[end.month - 1]
    return when {
        start == end -> "$sm ${start.day}, ${start.year}"
        start.year == end.year && start.month == end.month -> "$sm ${start.day} \u2013 ${end.day}, ${end.year}"
        start.year == end.year -> "$sm ${start.day} \u2013 $em ${end.day}, ${end.year}"
        else -> "$sm ${start.day}, ${start.year} \u2013 $em ${end.day}, ${end.year}"
    }
}
