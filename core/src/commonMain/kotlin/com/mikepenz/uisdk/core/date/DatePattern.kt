package com.mikepenz.uisdk.core.date

/** A numeric date field. */
public enum class DateField { Day, Month, Year }

/**
 * The numeric field order and separator of a locale (ui-sdk `datePattern`): `de` is `day.month.year`.
 */
public data class DatePattern(val fields: List<DateField>, val separator: String) {
    init {
        require(fields.toSet() == DateField.entries.toSet() && fields.size == 3) { "pattern needs day, month and year once" }
    }

    /** Placeholder text such as `DD/MM/YYYY`; pass localized [labels] (`TT`, `MM`, `JJJJ`) for other languages. */
    public fun placeholder(labels: Map<DateField, String> = DEFAULT_LABELS): String =
        fields.joinToString(separator) { labels[it] ?: DEFAULT_LABELS.getValue(it) }

    /** [date] written numerically in this pattern (`16.10.2026`, `10/16/2026`, `2026-10-16`). */
    public fun format(date: IsoDate): String = fields.joinToString(separator) {
        when (it) {
            DateField.Day -> date.day.toString().padStart(2, '0')
            DateField.Month -> date.month.toString().padStart(2, '0')
            DateField.Year -> date.year.toString().padStart(4, '0')
        }
    }

    /** December 31 of [year] written in this pattern, a typical example for a hint. */
    public fun example(year: Int): String = format(IsoDate(year, 12, 31))

    public companion object {
        /** Default placeholder labels. */
        public val DEFAULT_LABELS: Map<DateField, String> = mapOf(DateField.Day to "DD", DateField.Month to "MM", DateField.Year to "YYYY")

        /** `2026-10-16` */
        public val Iso: DatePattern = DatePattern(listOf(DateField.Year, DateField.Month, DateField.Day), "-")

        /** `10/16/2026` */
        public val MonthDayYear: DatePattern = DatePattern(listOf(DateField.Month, DateField.Day, DateField.Year), "/")

        /** `16/10/2026` */
        public val DayMonthYear: DatePattern = DatePattern(listOf(DateField.Day, DateField.Month, DateField.Year), "/")

        /** `16.10.2026` */
        public val DayMonthYearDots: DatePattern = DatePattern(listOf(DateField.Day, DateField.Month, DateField.Year), ".")
    }
}

private val DOT_DMY = setOf("de", "ru", "pl", "cs", "sk", "tr", "fi", "nb", "no", "nn", "da", "uk", "ro", "bg", "hr", "sl", "sr", "et", "lv", "is")
private val SLASH_YMD = setOf("ja", "zh", "ko")
private val ISO_LIKE = setOf("sv", "lt", "fr-CA", "en-CA")

/** Numeric pattern of a BCP 47 [locale] (small built-in table; unknown locales use `day/month/year`). */
public fun datePattern(locale: String): DatePattern {
    val tags = locale.replace('_', '-').split('-').filter { it.isNotEmpty() }
    val lang = tags.firstOrNull()?.lowercase() ?: return DatePattern.DayMonthYear
    val region = tags.drop(1).firstOrNull { it.length == 2 && it.all(Char::isLetter) }?.uppercase()
    return when {
        "$lang-$region" in ISO_LIKE || lang in ISO_LIKE -> DatePattern.Iso
        lang in SLASH_YMD -> DatePattern(listOf(DateField.Year, DateField.Month, DateField.Day), "/")
        lang == "hu" -> DatePattern(listOf(DateField.Year, DateField.Month, DateField.Day), ". ")
        lang == "nl" -> DatePattern(listOf(DateField.Day, DateField.Month, DateField.Year), "-")
        lang == "en" && (region == null || region == "US") -> DatePattern.MonthDayYear
        lang in DOT_DMY -> DatePattern.DayMonthYearDots
        else -> DatePattern.DayMonthYear
    }
}
