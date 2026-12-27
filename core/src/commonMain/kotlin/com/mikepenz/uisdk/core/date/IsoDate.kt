package com.mikepenz.uisdk.core.date

/**
 * A calendar date without time zone (proleptic Gregorian), the Kotlin form of ui-sdk's `YYYY-MM-DD` strings.
 * [toString] writes the ISO form, which sorts in date order. Months are 1..12; see [weekday] for weekday numbering.
 *
 * Use [isoDate] or [parse] for input that may be invalid; the constructor throws for dates that do not exist.
 */
public data class IsoDate(val year: Int, val month: Int, val day: Int) : Comparable<IsoDate> {
    init {
        require(month in 1..12 && day in 1..daysInMonth(year, month)) { "invalid date $year-$month-$day" }
    }

    override fun compareTo(other: IsoDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    /** Days since 1970-01-01 (negative before). */
    public fun toEpochDay(): Int {
        val y = if (month <= 2) year - 1 else year
        val era = y.floorDiv(400)
        val yoe = y - era * 400
        val doy = (153 * (month + (if (month > 2) -3 else 9)) + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    /** Weekday 0 (Sunday) .. 6 (Saturday), as ui-sdk `weekday`. */
    public val weekday: Int get() = (toEpochDay() + 4).mod(7)

    /** ISO weekday 1 (Monday) .. 7 (Sunday). */
    public val isoWeekday: Int get() = if (weekday == 0) 7 else weekday

    /** Day of the year, 1..366. */
    public val dayOfYear: Int get() = toEpochDay() - IsoDate(year, 1, 1).toEpochDay() + 1

    /** `YYYY-MM-DD` (years outside 0..9999 are written with a sign and at least four digits). */
    override fun toString(): String {
        val y = if (year in 0..9999) year.toString().padStart(4, '0') else (if (year < 0) "-" else "+") + kotlin.math.abs(year).toString().padStart(4, '0')
        return "$y-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"
    }

    public companion object {
        /** The date `days` since 1970-01-01. */
        public fun fromEpochDay(days: Int): IsoDate {
            val z = days + 719468
            val era = z.floorDiv(146097)
            val doe = z - era * 146097
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
            val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
            val mp = (5 * doy + 2) / 153
            val d = doy - (153 * mp + 2) / 5 + 1
            val m = if (mp < 10) mp + 3 else mp - 9
            val y = yoe + era * 400 + if (m <= 2) 1 else 0
            return IsoDate(y, m, d)
        }

        /** Reads `YYYY-MM-DD`; `null` when malformed or the date does not exist (`2026-02-30`). */
        public fun parse(text: String): IsoDate? {
            val parts = text.split('-')
            if (parts.size != 3) return null
            val (y, m, d) = parts
            if (y.length != 4 || m.length != 2 || d.length != 2) return null
            if (!(y + m + d).all { it in '0'..'9' }) return null
            return isoDate(y.toInt(), m.toInt(), d.toInt())
        }
    }
}

/** Whether [year] is a leap year. */
public fun isLeapYear(year: Int): Boolean = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0

/** Number of days in [month] (1..12) of [year]; 0 for an invalid month. */
public fun daysInMonth(year: Int, month: Int): Int = when (month) {
    1, 3, 5, 7, 8, 10, 12 -> 31
    4, 6, 9, 11 -> 30
    2 -> if (isLeapYear(year)) 29 else 28
    else -> 0
}

/** The date, or `null` if it does not exist (`isoDate(2026, 2, 30)`). */
public fun isoDate(year: Int, month: Int, day: Int): IsoDate? =
    if (month in 1..12 && day in 1..daysInMonth(year, month)) IsoDate(year, month, day) else null

/** Whether [value] is a valid `YYYY-MM-DD` date (`"2026-02-30"` is not). */
public fun isISODate(value: String): Boolean = IsoDate.parse(value) != null

/** An inclusive date range with `start <= end`. */
public data class DateRange(val start: IsoDate, val end: IsoDate) {
    init {
        require(start <= end) { "start must not be after end" }
    }

    /** Whether [date] lies inside, ends included. */
    public operator fun contains(date: IsoDate): Boolean = date >= start && date <= end

    /** Number of days covered, ends included. */
    public val days: Int get() = daysBetween(start, end) + 1

    public companion object {
        /** A range from two dates in any order. */
        public fun ordered(a: IsoDate, b: IsoDate): DateRange = if (a <= b) DateRange(a, b) else DateRange(b, a)
    }
}
