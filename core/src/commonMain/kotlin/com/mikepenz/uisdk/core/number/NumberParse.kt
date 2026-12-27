package com.mikepenz.uisdk.core.number

private val MINUS_CHARS = setOf('-', '\u2212', '\u2012', '\u2013', '\u2010', '\u2011', '\uFE63', '\uFF0D')

private fun isSpaceLike(text: String): Boolean = text.isNotEmpty() && text.all { it == ' ' || it == '\u00A0' || it == '\u202F' || it == '\u2009' }

/** Maps Arabic-Indic, Extended Arabic-Indic, Devanagari and full-width digits to ASCII. */
private fun normalizeDigit(c: Char): Char = when (c) {
    in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
    in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
    in '\u0966'..'\u096F' -> '0' + (c - '\u0966')
    in '\uFF10'..'\uFF19' -> '0' + (c - '\uFF10')
    else -> c
}

private class Cleaned(val body: String, val negative: Boolean, val percent: Boolean, val compactPower: Int)

private fun clean(text: String, symbols: NumberSymbols, options: NumberFormatOptions): Cleaned {
    var s = text.trim().map(::normalizeDigit).joinToString("")
    var negative = false
    var percent = false
    var compactPower = 0
    fun strip(affix: String) {
        if (affix.isNotEmpty() && s.contains(affix)) s = s.replace(affix, "")
    }
    if (options.style == NumberStyle.Currency) strip(options.currency)
    if (options.style == NumberStyle.Unit) strip(options.unit.trim())
    if (options.style == NumberStyle.Percent) {
        percent = true
        strip(symbols.percent)
    }
    if (options.compact) {
        for ((i, suffix) in symbols.compact.withIndex()) {
            if (suffix.isNotEmpty() && s.trimEnd().endsWith(suffix, ignoreCase = true)) {
                s = s.trimEnd().dropLast(suffix.length)
                compactPower = 3 * (i + 1)
                break
            }
        }
    }
    s = s.trim()
    val leading = s.firstOrNull()
    if (leading != null && (leading in MINUS_CHARS || (symbols.minus.length == 1 && leading == symbols.minus[0]))) {
        negative = true
        s = s.substring(1).trim()
    } else if (s.startsWith(symbols.minus) && symbols.minus.isNotEmpty()) {
        negative = true
        s = s.removePrefix(symbols.minus).trim()
    } else if (leading == '+') {
        s = s.substring(1).trim()
    }
    return Cleaned(s, negative, percent, compactPower)
}

private fun stripGroups(body: String, symbols: NumberSymbols): String {
    var s = body
    if (isSpaceLike(symbols.group)) {
        s = s.filter { it != ' ' && it != '\u00A0' && it != '\u202F' && it != '\u2009' }
    } else if (symbols.group.isNotEmpty()) {
        s = s.replace(symbols.group, "")
    }
    return s
}

/**
 * Reads [text] written in the format of [symbols]: locale digits (Arabic-Indic and others), group and decimal
 * separators, minus signs, and currency/percent/unit/compact text of [options]. Percent style divides by 100.
 * Returns `null` for text that is not a number.
 */
public fun parseNumber(
    text: String,
    symbols: NumberSymbols = NumberSymbols.Default,
    options: NumberFormatOptions = NumberFormatOptions(),
): Double? {
    val cleaned = clean(text, symbols, options)
    val grouped = stripGroups(cleaned.body, symbols)
    val body = if (symbols.decimal == ".") grouped else grouped.replace(symbols.decimal, ".")
    if (body.isEmpty()) return null
    var dots = 0
    var digits = 0
    for (c in body) {
        when {
            c in '0'..'9' -> digits++
            c == '.' -> dots++
            else -> return null
        }
    }
    if (digits == 0 || dots > 1) return null
    var value = (if (body.startsWith(".")) "0$body" else body).removeSuffix(".").toDouble()
    if (cleaned.compactPower != 0) value = Decimal.of(value).shifted(cleaned.compactPower).toDouble()
    if (cleaned.percent) value = Decimal.of(value).shifted(-2).toDouble()
    return if (cleaned.negative) -value else value
}

/**
 * True for text that could still become a number (`""`, `"-"`, `"."`, `"1."`, `"-0,"`): a field can wait on it
 * instead of rejecting the keystroke.
 */
public fun isPartialNumber(
    text: String,
    symbols: NumberSymbols = NumberSymbols.Default,
    options: NumberFormatOptions = NumberFormatOptions(),
): Boolean {
    val cleaned = clean(text, symbols, options)
    val body = stripGroups(cleaned.body, symbols).replace(symbols.decimal, ".")
    var dots = 0
    for (c in body) {
        when {
            c in '0'..'9' -> Unit
            c == '.' -> dots++
            else -> return false
        }
    }
    return dots <= 1
}
