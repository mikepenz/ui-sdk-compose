package com.mikepenz.uisdk.core.date

/**
 * Matches dates, for `unavailable`, `disabled` and similar props (ui-sdk accepts dates, `{from,to}`,
 * `{weekday}`, `{before}`, `{after}` and predicates).
 */
public sealed interface DateMatcher {
    /** Whether [date] matches. */
    public fun matches(date: IsoDate): Boolean

    /** A fixed set of dates. */
    public class Dates(public val dates: Set<IsoDate>) : DateMatcher {
        override fun matches(date: IsoDate): Boolean = date in dates
    }

    /** An inclusive range; a `null` end is open. */
    public class Range(public val from: IsoDate?, public val to: IsoDate?) : DateMatcher {
        override fun matches(date: IsoDate): Boolean = (from == null || date >= from) && (to == null || date <= to)
    }

    /** Weekdays 0 (Sunday) .. 6, e.g. `setOf(0, 6)` for weekends. */
    public class Weekdays(public val days: Set<Int>) : DateMatcher {
        override fun matches(date: IsoDate): Boolean = date.weekday in days
    }

    /** Every date strictly before [date]. */
    public class Before(public val date: IsoDate) : DateMatcher {
        override fun matches(date: IsoDate): Boolean = date < this.date
    }

    /** Every date strictly after [date]. */
    public class After(public val date: IsoDate) : DateMatcher {
        override fun matches(date: IsoDate): Boolean = date > this.date
    }

    /** An arbitrary predicate. */
    public class Predicate(private val test: (IsoDate) -> Boolean) : DateMatcher {
        override fun matches(date: IsoDate): Boolean = test(date)
    }

    /** Matches when any of [matchers] does. */
    public class AnyOf(public val matchers: List<DateMatcher>) : DateMatcher {
        override fun matches(date: IsoDate): Boolean = matchers.any { it.matches(date) }
    }
}
