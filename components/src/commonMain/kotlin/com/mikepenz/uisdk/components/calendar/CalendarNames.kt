package com.mikepenz.uisdk.components.calendar

import com.mikepenz.uisdk.core.date.DateNames
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.NameStyle

/** Width of the weekday header labels (ui-sdk `weekdayFormat`). */
public enum class WeekdayFormat {
    /** `Monday`. */
    Long,

    /** `M`. */
    Narrow,

    /** `Mon`. */
    Short,

    /** `Mo`; falls back to [Short] when two letters would not tell the weekdays apart. */
    TwoLetter,
}

/** The label of weekday [weekday] (0 = Sunday) in [format]. */
internal fun weekdayLabel(names: DateNames, format: WeekdayFormat, weekday: Int): String = when (format) {
    WeekdayFormat.Long -> names.weekdays[weekday]
    WeekdayFormat.Short -> names.weekdaysShort[weekday]
    WeekdayFormat.Narrow -> names.weekdaysNarrow[weekday]
    WeekdayFormat.TwoLetter -> {
        val two = names.weekdaysShort.map { it.take(2) }
        if (two.toSet().size == 7) two[weekday] else names.weekdaysShort[weekday]
    }
}

/** The name of [month] (1..12) in [style]; `Narrow` is the first letter. */
internal fun monthLabel(names: DateNames, style: NameStyle, month: Int): String = when (style) {
    NameStyle.Long -> names.months[month - 1]
    NameStyle.Short -> names.monthsShort[month - 1]
    NameStyle.Narrow -> names.months[month - 1].take(1)
}

/** `October 2026`. */
internal fun monthYearLabel(names: DateNames, style: NameStyle, date: IsoDate): String =
    "${monthLabel(names, style, date.month)} ${date.year}"

/** `October 2026`, `October – November 2026` or `December 2026 – January 2027` for the months shown. */
internal fun headingLabel(names: DateNames, style: NameStyle, first: IsoDate, last: IsoDate): String = when {
    first.year == last.year && first.month == last.month -> monthYearLabel(names, style, first)
    first.year == last.year -> "${monthLabel(names, style, first.month)} \u2013 ${monthLabel(names, style, last.month)} ${first.year}"
    else -> "${monthYearLabel(names, style, first)} \u2013 ${monthYearLabel(names, style, last)}"
}
