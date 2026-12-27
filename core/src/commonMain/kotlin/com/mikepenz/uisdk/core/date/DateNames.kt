package com.mikepenz.uisdk.core.date

/** Width of a month or weekday name. */
public enum class NameStyle { Long, Short, Narrow }

/**
 * Localized names (Gregorian). Lists have 12 months (January first) and 7 weekdays (Sunday first). Supply your own
 * for other locales; [English] is the default.
 */
public class DateNames(
    public val months: List<String>,
    public val monthsShort: List<String>,
    public val weekdays: List<String>,
    public val weekdaysShort: List<String>,
    public val weekdaysNarrow: List<String>,
) {
    init {
        require(months.size == 12 && monthsShort.size == 12) { "12 month names required" }
        require(weekdays.size == 7 && weekdaysShort.size == 7 && weekdaysNarrow.size == 7) { "7 weekday names required" }
    }

    public companion object {
        /** English names. */
        public val English: DateNames = DateNames(
            months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"),
            monthsShort = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"),
            weekdays = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"),
            weekdaysShort = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"),
            weekdaysNarrow = listOf("S", "M", "T", "W", "T", "F", "S"),
        )
    }
}

/** The 12 month names in [style]. */
public fun monthNames(names: DateNames = DateNames.English, style: NameStyle = NameStyle.Long): List<String> =
    if (style == NameStyle.Long) names.months else names.monthsShort

/** The 7 weekday names in grid order starting at [firstDay] (0 = Sunday). */
public fun weekdayNames(names: DateNames = DateNames.English, style: NameStyle = NameStyle.Short, firstDay: Int = 0): List<String> {
    val list = when (style) {
        NameStyle.Long -> names.weekdays
        NameStyle.Short -> names.weekdaysShort
        NameStyle.Narrow -> names.weekdaysNarrow
    }
    return List(7) { list[(firstDay + it).mod(7)] }
}

private val SUNDAY_FIRST = setOf(
    "AG", "AS", "BD", "BR", "BS", "BT", "BW", "BZ", "CA", "CO", "DM", "DO", "ET", "GT", "GU", "HK", "HN", "ID", "IL", "IN", "JM", "JP", "KE",
    "KH", "KR", "LA", "MH", "MM", "MO", "MT", "MX", "MZ", "NI", "NP", "PA", "PE", "PH", "PK", "PR", "PT", "PY", "SA", "SG", "SV", "TH", "TT",
    "TW", "UM", "US", "VE", "VI", "WS", "YE", "ZA", "ZW",
)
private val SATURDAY_FIRST = setOf("AE", "AF", "BH", "DJ", "DZ", "EG", "IQ", "IR", "JO", "KW", "LY", "OM", "QA", "SD", "SY")
private val FW_NAMES = listOf("sun", "mon", "tue", "wed", "thu", "fri", "sat")
private val LANGUAGE_REGION = mapOf("en" to "US", "ja" to "JP", "ko" to "KR", "he" to "IL", "ar" to "EG", "fa" to "IR", "th" to "TH", "hi" to "IN", "pt" to "BR")

private fun subtags(locale: String): List<String> = locale.replace('_', '-').split('-').filter { it.isNotEmpty() }

/**
 * First weekday (0 = Sunday .. 6) of a BCP 47 [locale]: an explicit `-u-fw-mon` extension wins, then the region
 * (`en-US` 0, `de-DE` 1, `ar-EG` 6), then the language's usual region; otherwise Monday.
 */
public fun firstDayOfWeek(locale: String): Int {
    val tags = subtags(locale)
    val u = tags.indexOf("u")
    if (u >= 0) {
        val fw = tags.indexOf("fw")
        if (fw > u && fw + 1 < tags.size) {
            val index = FW_NAMES.indexOf(tags[fw + 1].lowercase())
            if (index >= 0) return index
        }
    }
    val region = tags.drop(1).firstOrNull { it.length == 2 && it.all(Char::isLetter) }?.uppercase()
        ?: tags.firstOrNull()?.lowercase()?.let { LANGUAGE_REGION[it] }
    return when (region) {
        null -> 1
        in SUNDAY_FIRST -> 0
        in SATURDAY_FIRST -> 6
        else -> 1
    }
}
