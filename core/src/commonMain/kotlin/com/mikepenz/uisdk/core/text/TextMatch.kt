package com.mikepenz.uisdk.core.text

/** A half-open range `[start, end)` into the original text, as `String.substring` takes it. */
public data class MatchRange(val start: Int, val end: Int)

/** A slice of the original text and whether it is part of a match. */
public data class MatchSegment(val text: String, val match: Boolean)

/** How [matchRanges] looks for the query. */
public enum class MatchMode {
    /** The first occurrence of the query. */
    Contains,

    /** The query at the start, ignoring leading whitespace. */
    StartsWith,

    /** The whole query if present (preferring a word start), otherwise its letters in order. */
    Fuzzy,
}

/** Positions (folded indices) of the tightest in-order match of [q] in [t], or `null` if [q] is not a subsequence. */
private fun tightestSubsequence(t: Folded, q: String): IntArray? {
    var best: IntArray? = null
    var bestWindow = Int.MAX_VALUE
    var bestWordStart = false
    for (start in t.text.indices) {
        if (t.text[start] != q[0]) continue
        val positions = IntArray(q.length)
        positions[0] = start
        var next = start + 1
        var ok = true
        for (k in 1 until q.length) {
            val idx = t.text.indexOf(q[k], next)
            if (idx < 0) {
                ok = false
                break
            }
            positions[k] = idx
            next = idx + 1
        }
        if (!ok) break // later starts cannot match either
        val window = positions.last() - start + 1
        val wordStart = t.isWordStart(start)
        if (window < bestWindow || (window == bestWindow && wordStart && !bestWordStart)) {
            best = positions
            bestWindow = window
            bestWordStart = wordStart
        }
    }
    return best
}

private fun strip(q: String): String = q.filterNot { it.isWhitespace() }

/** First index of [q] in [t], preferring one at a word start. */
private fun findPreferWordStart(t: Folded, q: String): Int {
    var first = -1
    var from = 0
    while (true) {
        val idx = t.text.indexOf(q, from)
        if (idx < 0) return first
        if (first < 0) first = idx
        if (t.isWordStart(idx)) return idx
        from = idx + 1
    }
}

/**
 * Ranks how well [query] matches [text], from `0` (no match) to `1` (exact).
 *
 * Case and common Latin accents are ignored (`"resume"` finds `"Résumé"`). Tiers, best first: exact match `1`;
 * prefix `0.9..0.99`; occurrence at a word start `0.75..0.85`; occurrence anywhere `0.6..0.7`; letters in order
 * (`"gp"` finds `"Git push"`) below `0.6`, tighter matches scoring higher. Within a tier a longer query relative to the
 * text scores higher. An empty query scores `1` for every text. Keep results above `0` and sort descending.
 */
public fun fuzzyScore(text: String, query: String): Double {
    if (query.isEmpty()) return 1.0
    val t = Folded(text)
    val q = fold(query).trim()
    if (q.isEmpty()) return 1.0
    if (t.text == q) return 1.0
    val ratio = q.length.toDouble() / t.text.length
    if (t.text.startsWith(q)) return 0.9 + 0.09 * ratio
    val idx = findPreferWordStart(t, q)
    if (idx >= 0) return if (t.isWordStart(idx)) 0.75 + 0.1 * ratio else 0.6 + 0.1 * ratio
    val letters = strip(q)
    if (letters.isEmpty()) return 0.0
    val positions = tightestSubsequence(t, letters) ?: return 0.0
    val window = positions.last() - positions.first() + 1
    val density = letters.length.toDouble() / window
    val bonus = if (t.isWordStart(positions.first())) 0.1 else 0.0
    return (0.02 + 0.38 * density + bonus).coerceAtMost(0.59)
}

/**
 * Finds where [query] matches in [text] according to [mode]; ranges index the original [text] (not its folded form).
 * Returns an empty list when there is no match or the query is empty. In [MatchMode.Fuzzy], matches found letter by
 * letter yield one range per run of adjacent letters.
 */
public fun matchRanges(text: String, query: String, mode: MatchMode = MatchMode.Contains): List<MatchRange> {
    if (query.isEmpty()) return emptyList()
    val t = Folded(text)
    val q = fold(query)
    return when (mode) {
        MatchMode.Contains -> t.text.indexOf(q).takeIf { it >= 0 }?.let { listOf(t.toOriginal(it, it + q.length)) } ?: emptyList()
        MatchMode.StartsWith -> {
            val offset = t.text.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) t.text.length else it }
            if (t.text.startsWith(q, offset)) listOf(t.toOriginal(offset, offset + q.length)) else emptyList()
        }
        MatchMode.Fuzzy -> {
            val whole = findPreferWordStart(t, q)
            if (whole >= 0) return listOf(t.toOriginal(whole, whole + q.length))
            val letters = strip(q)
            if (letters.isEmpty()) return emptyList()
            val positions = tightestSubsequence(t, letters) ?: return emptyList()
            val runs = ArrayList<MatchRange>()
            var runStart = positions[0]
            var prev = positions[0]
            for (k in 1 until positions.size) {
                if (positions[k] != prev + 1) {
                    runs.add(t.toOriginal(runStart, prev + 1))
                    runStart = positions[k]
                }
                prev = positions[k]
            }
            runs.add(t.toOriginal(runStart, prev + 1))
            runs
        }
    }
}

/**
 * Splits [text] into alternating [MatchSegment]s using [ranges]. Ranges may be unsorted, overlapping or out of bounds;
 * they are clamped and merged. Concatenating the segments' text always yields the original [text].
 */
public fun matchSegments(text: String, ranges: List<MatchRange>): List<MatchSegment> {
    val merged = ArrayList<MatchRange>()
    for (r in ranges.map { MatchRange(it.start.coerceIn(0, text.length), it.end.coerceIn(0, text.length)) }
        .filter { it.end > it.start }.sortedBy { it.start }) {
        val last = merged.lastOrNull()
        if (last != null && r.start <= last.end) {
            merged[merged.lastIndex] = MatchRange(last.start, maxOf(last.end, r.end))
        } else {
            merged.add(r)
        }
    }
    val out = ArrayList<MatchSegment>()
    var cursor = 0
    for (r in merged) {
        if (r.start > cursor) out.add(MatchSegment(text.substring(cursor, r.start), false))
        out.add(MatchSegment(text.substring(r.start, r.end), true))
        cursor = r.end
    }
    if (cursor < text.length) out.add(MatchSegment(text.substring(cursor), false))
    return out
}
