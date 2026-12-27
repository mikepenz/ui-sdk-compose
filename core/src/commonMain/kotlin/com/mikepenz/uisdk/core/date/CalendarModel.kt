package com.mikepenz.uisdk.core.date

import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.layer.ChangeReason

/** Selection mode of a calendar. */
public enum class CalendarMode { Single, Multiple, Range }

/** How previous/next move: by one month, or by the number of displayed months (a page). */
public enum class PageBy { Month, Page }

/** The selected value of a calendar; the variant matches the [CalendarMode]. */
public sealed interface DateSelection {
    /** No date selected at all, in any mode. */
    public data object Empty : DateSelection

    /** One date. */
    public data class Single(val date: IsoDate) : DateSelection

    /** Any number of dates in ascending order. */
    public data class Multiple(val dates: List<IsoDate>) : DateSelection

    /** A completed range. */
    public data class Span(val range: DateRange) : DateSelection

    /** Whether [date] is part of the selection. */
    public fun contains(date: IsoDate): Boolean = when (this) {
        Empty -> false
        is Single -> this.date == date
        is Multiple -> date in dates
        is Span -> date in range
    }
}

/** Why a calendar/date-picker value changed. */
public enum class DateValueReason : ChangeReason {
    ItemPress,
    InputCommit,
    PresetPress,
    ClearPress,
    Reset,
    Restore,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** Why the visible month changed. */
public enum class MonthChangeReason : ChangeReason {
    PreviousPress,
    NextPress,
    SelectChange,
    KeyboardNavigation,
    FocusChange,
    Imperative,

    /** Selecting a day of another month turned to it. */
    ItemPress,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** Why the focused date changed (ui-sdk `CalendarFocusedChangeReason`). */
public enum class FocusedDateReason : ChangeReason {
    /** A day was selected. */
    ItemPress,

    /** A key moved focus. */
    ListNavigation,

    /** Code asked for it. */
    Imperative,

    /** A day cell took focus by itself. */
    FocusIn,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** Why the range anchor changed. */
public enum class AnchorReason : ChangeReason {
    ItemPress,
    EscapeKey,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** Configuration of a [CalendarState] (the non-interactive props of the Calendar). */
public data class CalendarConfig(
    val mode: CalendarMode = CalendarMode.Single,
    val min: IsoDate? = null,
    val max: IsoDate? = null,
    /** Visible but not selectable dates. */
    val unavailable: DateMatcher? = null,
    val disabled: Boolean = false,
    val readOnly: Boolean = false,
    /** Pressing the selected date clears it (single mode) or the single-day range (range mode). */
    val deselectable: Boolean = false,
    /** Number of months displayed side by side. */
    val months: Int = 1,
    val pageBy: PageBy = PageBy.Month,
    /** First weekday 0 (Sunday) .. 6. */
    val weekStartsOn: Int = 0,
    val fixedWeeks: Boolean = true,
    val showOutsideDays: Boolean = true,
    val today: IsoDate = IsoDate(1970, 1, 1),
    /** Range mode: fewest days (ends included) a range must cover. */
    val minDays: Int? = null,
    /** Range mode: most days (ends included) a range may cover. */
    val maxDays: Int? = null,
    /** Range mode: allow ranges that contain unavailable dates. */
    val allowUnavailable: Boolean = false,
) {
    init {
        require(months >= 1) { "months must be >= 1" }
        require(weekStartsOn in 0..6) { "weekStartsOn must be 0..6" }
    }
}

/** Everything a day cell needs to render and expose styling state. */
public data class CalendarDay(
    val date: IsoDate,
    /** Day of month as text. */
    val label: String,
    val selected: Boolean,
    val today: Boolean,
    /** Belongs to a neighbouring month of the displayed month. */
    val outside: Boolean,
    /** Cannot be picked: out of `min`/`max`, unavailable, or it cannot end the range being picked. */
    val disabled: Boolean,
    val unavailable: Boolean,
    val focused: Boolean,
    val rangeStart: Boolean,
    val rangeEnd: Boolean,
    /** In the range, ends included. While one is picked, the range from the anchor to the hovered or focused date. */
    val inRange: Boolean,
    /** Part of the preview range (anchor to hovered/focused date). */
    val preview: Boolean,
) {
    /** `data-range-middle`. */
    val rangeMiddle: Boolean get() = inRange && !rangeStart && !rangeEnd
}

/** One displayed month: its first day, its weeks and weekday columns. */
public data class CalendarMonth(
    val month: IsoDate,
    val weeks: List<List<CalendarDay>>,
    /** Week number per row: ISO 8601 when weeks start on Monday, else week 1 contains January 1. */
    val weekNumbers: List<Int>,
)

/** Keys the calendar grid handles. */
public enum class CalendarKey { ArrowLeft, ArrowRight, ArrowUp, ArrowDown, Home, End, PageUp, PageDown, Enter, Space, Escape }
