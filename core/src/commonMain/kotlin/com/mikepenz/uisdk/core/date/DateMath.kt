package com.mikepenz.uisdk.core.date

/** [date] plus [n] whole days (negative goes backward). */
public fun addDays(date: IsoDate, n: Int): IsoDate = IsoDate.fromEpochDay(date.toEpochDay() + n)

/** Whole days from [a] to [b] (`daysBetween(2026-12-24, 2026-12-27) == 3`; negative when [b] is earlier). */
public fun daysBetween(a: IsoDate, b: IsoDate): Int = b.toEpochDay() - a.toEpochDay()

/** Keeps [date] within `[min, max]`; either bound may be `null`. */
public fun clampDate(date: IsoDate, min: IsoDate?, max: IsoDate?): IsoDate = when {
    min != null && date < min -> min
    max != null && date > max -> max
    else -> date
}

/** Weekday 0 (Sunday) .. 6 (Saturday). */
public fun weekday(date: IsoDate): Int = date.weekday

/** Adds [n] months keeping the day when possible, else clamping to the month's last day (`01-31` + 1 -> `02-28`). */
public fun addMonths(date: IsoDate, n: Int): IsoDate {
    val index = date.year * 12 + (date.month - 1) + n
    val year = index.floorDiv(12)
    val month = index.mod(12) + 1
    return IsoDate(year, month, minOf(date.day, daysInMonth(year, month)))
}

/** Adds [n] years like [addMonths] (`2028-02-29` + 1 -> `2029-02-28`). */
public fun addYears(date: IsoDate, n: Int): IsoDate = addMonths(date, n * 12)

/** First day of the week containing [date]; [firstDay] 0 (Sunday) .. 6. */
public fun startOfWeek(date: IsoDate, firstDay: Int = 0): IsoDate = addDays(date, -(date.weekday - firstDay).mod(7))

/** Last day of the week containing [date]. */
public fun endOfWeek(date: IsoDate, firstDay: Int = 0): IsoDate = addDays(startOfWeek(date, firstDay), 6)

/** First day of [date]'s month. */
public fun startOfMonth(date: IsoDate): IsoDate = IsoDate(date.year, date.month, 1)

/** Last day of [date]'s month. */
public fun endOfMonth(date: IsoDate): IsoDate = IsoDate(date.year, date.month, daysInMonth(date.year, date.month))

/** Whether both dates are in the same month of the same year. */
public fun isSameMonth(a: IsoDate, b: IsoDate): Boolean = a.year == b.year && a.month == b.month

/** Months from [a]'s month to [b]'s month (ignores days). */
public fun monthsBetween(a: IsoDate, b: IsoDate): Int = (b.year - a.year) * 12 + (b.month - a.month)

/** A week number together with the year the week belongs to (the two differ around New Year). */
public data class WeekOfYear(val weekYear: Int, val week: Int)

private fun firstWeekStart(year: Int, firstDay: Int, minimalDays: Int): IsoDate {
    val jan1 = IsoDate(year, 1, 1)
    val start = startOfWeek(jan1, firstDay)
    val daysInYear = 7 - daysBetween(start, jan1)
    return if (daysInYear >= minimalDays) start else addDays(start, 7)
}

/**
 * Week number of [date] where weeks start on [firstDay] and week 1 is the first week with at least [minimalDays] days
 * in the year. The defaults (`1`, `4`) are ISO 8601 weeks; US-style numbering is `(0, 1)`.
 */
public fun weekOfYear(date: IsoDate, firstDay: Int = 1, minimalDays: Int = 4): WeekOfYear {
    var year = date.year
    if (date >= firstWeekStart(year + 1, firstDay, minimalDays)) {
        year += 1
    } else if (date < firstWeekStart(year, firstDay, minimalDays)) {
        year -= 1
    }
    val week = daysBetween(firstWeekStart(year, firstDay, minimalDays), date) / 7 + 1
    return WeekOfYear(year, week)
}

/** ISO 8601 week number (`weekOfYear` with Monday start and 4-day rule). */
public fun isoWeek(date: IsoDate): WeekOfYear = weekOfYear(date, 1, 4)

/** Options for [monthGrid]. */
public data class MonthGridOptions(
    /** First weekday 0 (Sunday) .. 6. */
    val weekStartsOn: Int = 0,
    /** `true` always gives 6 weeks; `false` only the weeks the month needs. */
    val fixedWeeks: Boolean = true,
)

/**
 * Rows of seven dates for the month containing [month], with neighbouring-month days filling the edges.
 * `monthGrid(2026-02-01).size == 6`; with `fixedWeeks = false` it is `4`.
 */
public fun monthGrid(month: IsoDate, options: MonthGridOptions = MonthGridOptions()): List<List<IsoDate>> {
    val first = startOfMonth(month)
    val offset = (first.weekday - options.weekStartsOn).mod(7)
    val weeks = if (options.fixedWeeks) 6 else (offset + daysInMonth(month.year, month.month) + 6) / 7
    val start = addDays(first, -offset)
    return List(weeks) { w -> List(7) { d -> addDays(start, w * 7 + d) } }
}

/** Dates from [start] to [end] inclusive (empty when `end < start`). */
public fun datesBetween(start: IsoDate, end: IsoDate): List<IsoDate> =
    if (end < start) emptyList() else List(daysBetween(start, end) + 1) { addDays(start, it) }
