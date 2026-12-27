package com.mikepenz.uisdk.core.text

private val foldTable: Map<Char, Char> = buildMap {
    val groups = mapOf(
        'a' to "àáâãäåāăąǎ", 'c' to "çćĉċč", 'd' to "ďđ", 'e' to "èéêëēĕėęě", 'g' to "ĝğġģ", 'h' to "ĥħ",
        'i' to "ìíîïĩīĭįıǐ", 'j' to "ĵ", 'k' to "ķ", 'l' to "ĺļľŀł", 'n' to "ñńņňŉ", 'o' to "òóôõöøōŏőǒ",
        'r' to "ŕŗř", 's' to "śŝşšß", 't' to "ţťŧ", 'u' to "ùúûüũūŭůűųǔ", 'w' to "ŵ", 'y' to "ýÿŷ", 'z' to "źżž",
    )
    for ((base, variants) in groups) for (v in variants) put(v, base)
}

/**
 * Case- and accent-insensitive view of a string. Every folded char maps back to the original range it came from, so
 * match positions can be reported against the untouched text.
 */
internal class Folded(original: String) {
    val text: String
    private val starts: IntArray
    private val ends: IntArray

    init {
        val sb = StringBuilder()
        val st = ArrayList<Int>()
        val en = ArrayList<Int>()
        for ((i, raw) in original.withIndex()) {
            if (raw.code in 0x300..0x36F && en.isNotEmpty()) {
                en[en.lastIndex] = i + 1
                continue
            }
            val lower = raw.lowercaseChar()
            sb.append(foldTable[lower] ?: lower)
            st.add(i)
            en.add(i + 1)
        }
        text = sb.toString()
        starts = st.toIntArray()
        ends = en.toIntArray()
    }

    /** Maps the folded range `[from, to)` to the original range. */
    fun toOriginal(from: Int, to: Int): MatchRange = MatchRange(starts[from], ends[to - 1])

    /** Whether folded index [i] starts a word (start of text or preceded by a non-letter/digit). */
    fun isWordStart(i: Int): Boolean = i == 0 || !text[i - 1].isLetterOrDigit()
}

internal fun fold(s: String): String = Folded(s).text
