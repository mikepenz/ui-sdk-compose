package com.mikepenz.uisdk.core.date

private val H12_REGIONS = setOf("US", "CA", "AU", "NZ", "IN", "PH", "PK", "BD", "EG", "SA", "MX", "CO", "MY", "KR")
private val H12_LANGUAGES = setOf("en", "ko", "ar", "hi", "bn", "ur")

/**
 * The clock of a BCP 47 [locale] (small built-in table): `en`, `en-US`, `ko-KR` or `ar-EG` use a 12-hour clock, `en-GB`,
 * `de-DE` or `ja-JP` a 24-hour one. Unknown locales use 24 hours.
 */
public fun localeHourCycle(locale: String): HourCycle {
    val tags = locale.replace('_', '-').split('-').filter { it.isNotEmpty() }
    val lang = tags.firstOrNull()?.lowercase() ?: return HourCycle.H24
    val region = tags.drop(1).firstOrNull { it.length == 2 && it.all(Char::isLetter) }?.uppercase()
    val twelve = when {
        lang == "fr" -> false
        region == null -> lang in H12_LANGUAGES
        lang == "zh" -> region == "TW"
        else -> region in H12_REGIONS
    }
    return if (twelve) HourCycle.H12 else HourCycle.H24
}
