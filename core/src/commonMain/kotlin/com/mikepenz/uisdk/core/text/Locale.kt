package com.mikepenz.uisdk.core.text

/** Text direction of a locale. */
public enum class TextDirection { Ltr, Rtl }

/**
 * Normalizes a locale tag for `Intl`-style use (ui-sdk `toLocale`): `"en_US"` -> `"en-US"`,
 * `"de_DE.UTF-8"` -> `"de-DE"`. Language is lower-cased, script Title-cased, region upper-cased. Returns `null` for
 * tags that are not well-formed (`"??"`, `"C"`, `"POSIX"`, empty).
 */
public fun toLocale(tag: String?): String? {
    if (tag == null) return null
    val cleaned = tag.trim().substringBefore('.').substringBefore('@').replace('_', '-')
    if (cleaned.isEmpty() || cleaned.equals("C", true) || cleaned.equals("POSIX", true)) return null
    val parts = cleaned.split('-')
    if (parts.any { it.isEmpty() || it.length > 8 || !it.all { c -> c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' } }) return null
    val language = parts[0]
    if (language.length !in 2..3 && language.length !in 5..8 || !language.all { it.isLetter() }) return null
    return parts.mapIndexed { i, p ->
        when {
            i == 0 -> p.lowercase()
            p.length == 4 && p.all { it.isLetter() } -> p.lowercase().replaceFirstChar { it.uppercaseChar() }
            p.length == 2 && p.all { it.isLetter() } || p.length == 3 && p.all { it.isDigit() } -> p.uppercase()
            else -> p.lowercase()
        }
    }.joinToString("-")
}

/**
 * Picks the page locale (ui-sdk `pageLocale`): the nearest `lang` ([elementLang]), then the document's
 * ([documentLang]), then the user's preferred ([userLocale]). The first well-formed candidate wins; the result is
 * normalized with [toLocale]. `null` means "use the runtime default".
 */
public fun pageLocale(elementLang: String? = null, documentLang: String? = null, userLocale: String? = null): String? =
    toLocale(elementLang) ?: toLocale(documentLang) ?: toLocale(userLocale)

private val rtlLanguages = setOf("ar", "arc", "ckb", "dv", "fa", "he", "iw", "ks", "ps", "sd", "ug", "ur", "yi", "prs", "azb", "mzn", "lrc", "glk", "bqi")
private val rtlScripts = setOf("Arab", "Hebr", "Thaa", "Syrc", "Nkoo", "Adlm", "Rohg", "Mand", "Samr")

/** The writing direction for a locale [tag]. A script subtag wins over the language default; unknown tags are LTR. */
public fun textDirectionOf(tag: String?): TextDirection {
    val normalized = toLocale(tag) ?: return TextDirection.Ltr
    val parts = normalized.split('-')
    val script = parts.drop(1).firstOrNull { it.length == 4 }
    if (script != null) return if (script in rtlScripts) TextDirection.Rtl else TextDirection.Ltr
    return if (parts[0] in rtlLanguages) TextDirection.Rtl else TextDirection.Ltr
}

/** Whether the locale [tag] is written right-to-left (pure counterpart of ui-sdk `isRTL`). */
public fun isRTL(tag: String?): Boolean = textDirectionOf(tag) == TextDirection.Rtl

/**
 * Whether an input method is composing text (ui-sdk `isComposing`): the event's `isComposing` flag, or key code `229`
 * (Safari ends composition before the final Enter arrives).
 */
public fun isComposing(isComposing: Boolean, keyCode: Int = 0): Boolean = isComposing || keyCode == 229
