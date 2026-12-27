package com.mikepenz.uisdk.core.date

private fun normalizeDigit(c: Char): Char = when (c) {
    in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
    in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
    in '\u0966'..'\u096F' -> '0' + (c - '\u0966')
    in '\uFF10'..'\uFF19' -> '0' + (c - '\uFF10')
    else -> c
}

/**
 * Year for a two-digit [yy] in the 100-year window that ends 20 years after [referenceYear]
 * (reference 2026: `70` -> 1970, `46` -> 2046; reference 2060: `70` -> 2070).
 */
public fun expandTwoDigitYear(yy: Int, referenceYear: Int): Int {
    val end = referenceYear + 20
    return end - (end - yy).mod(100)
}

private sealed interface Token {
    data class Number(val text: String) : Token
    data class Word(val text: String) : Token
}

private fun tokenize(text: String): List<Token> {
    val tokens = ArrayList<Token>()
    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            c in '0'..'9' -> {
                var j = i
                while (j < text.length && text[j] in '0'..'9') j++
                tokens += Token.Number(text.substring(i, j))
                i = j
            }
            c.isLetter() -> {
                var j = i
                while (j < text.length && (text[j].isLetter() || text[j] == '.' && j + 1 < text.length && text[j + 1] == ' ')) j++
                tokens += Token.Word(text.substring(i, j).trimEnd('.'))
                i = j
            }
            else -> i++
        }
    }
    return tokens
}

private fun monthIndex(word: String, names: DateNames): Int? {
    val w = word.lowercase().trimEnd('.')
    if (w.length < 3) return null
    for (m in 0 until 12) {
        val long = names.months[m].lowercase()
        val short = names.monthsShort[m].lowercase().trimEnd('.')
        if (w == long || w == short || (w.length >= 3 && long.startsWith(w)) || (w == "sept" && m == 8)) return m + 1
    }
    return null
}

/**
 * Reads typed [text] into a date, or `null` for incomplete or invalid input (`"Feb 30"` is invalid).
 *
 * Understands the day/month/year order of [pattern], separators of dots, slashes, dashes or spaces, ISO dates,
 * month names from [names], locale digits, and digits without separators (`16102026` in a day-first pattern).
 * A missing year is taken from [referenceDate]; two-digit years use [expandTwoDigitYear].
 */
public fun parseDate(
    text: String,
    pattern: DatePattern = DatePattern.MonthDayYear,
    names: DateNames = DateNames.English,
    referenceDate: IsoDate = IsoDate(1970, 1, 1),
): IsoDate? {
    val normalized = text.trim().map(::normalizeDigit).joinToString("")
    if (normalized.isEmpty()) return null
    IsoDate.parse(normalized)?.let { return it }
    val tokens = tokenize(normalized)
    if (tokens.isEmpty()) return null
    val numbers = tokens.filterIsInstance<Token.Number>().map { it.text }
    val words = tokens.filterIsInstance<Token.Word>().map { it.text }
    if (words.size > 1) return null

    var day: Int? = null
    var month: Int? = null
    var yearText: String? = null
    val order = pattern.fields

    if (words.size == 1) {
        month = monthIndex(words[0], names) ?: return null
        val others = order.filter { it != DateField.Month }
        when (numbers.size) {
            1 -> {
                val n = numbers[0]
                // A lone number next to a month name is the day (or a year when it has four digits).
                if (n.length >= 3) yearText = n else day = n.toInt()
            }
            2 -> {
                for ((field, n) in others.zip(numbers)) {
                    if (field == DateField.Day) day = n.toInt() else yearText = n
                }
                // Month-name inputs with a four-digit first number are year-first (`2026 Oct 16`).
                if (numbers[0].length >= 3 && others.first() != DateField.Year) {
                    yearText = numbers[0]
                    day = numbers[1].toInt()
                }
            }
            else -> return null
        }
    } else if (numbers.size == 1 && tokens.size == 1) {
        val digits = numbers[0]
        val widths = when (digits.length) {
            8 -> order.map { if (it == DateField.Year) 4 else 2 }
            6 -> order.map { 2 }
            4 -> order.filter { it != DateField.Year }.map { 2 }
            else -> return null
        }
        val fields = if (digits.length == 4) order.filter { it != DateField.Year } else order
        var at = 0
        for ((field, width) in fields.zip(widths)) {
            val chunk = digits.substring(at, at + width)
            at += width
            when (field) {
                DateField.Day -> day = chunk.toInt()
                DateField.Month -> month = chunk.toInt()
                DateField.Year -> yearText = chunk
            }
        }
    } else {
        val fields = when (numbers.size) {
            3 -> order
            2 -> order.filter { it != DateField.Year }
            else -> return null
        }
        for ((field, n) in fields.zip(numbers)) {
            when (field) {
                DateField.Day -> day = n.toInt()
                DateField.Month -> month = n.toInt()
                DateField.Year -> yearText = n
            }
        }
    }
    val y = yearText
    val year = when {
        y == null -> referenceDate.year
        y.length <= 2 -> expandTwoDigitYear(y.toInt(), referenceDate.year)
        else -> y.toInt()
    }
    if (year < 1 || day == null || month == null) return null
    return isoDate(year, month, day)
}
