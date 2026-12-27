package com.mikepenz.uisdk.core.typeahead

import com.mikepenz.uisdk.core.platform.monotonicMillis
import com.mikepenz.uisdk.core.text.fold
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Default pause (ms) after which a typeahead query starts over. */
public val DEFAULT_TYPEAHEAD_DELAY: Duration = 500.milliseconds

/**
 * Whether a key press types a character (ui-sdk `isTypeaheadKey`), judged on the Unicode [codePoint] of the produced
 * character. Control characters, surrogate halves and presses with Ctrl/Meta/Alt held (shortcuts) are not typeahead
 * keys; neither are presses during IME composition ([isComposing]). Space is a character; use
 * [Typeahead.accepts] to apply the "Space only continues an active query" rule.
 */
public fun isTypeaheadKey(
    codePoint: Int,
    ctrl: Boolean = false,
    meta: Boolean = false,
    alt: Boolean = false,
    isComposing: Boolean = false,
): Boolean {
    if (isComposing || ctrl || meta || alt) return false
    if (codePoint < 0x20 || codePoint in 0x7F..0x9F) return false
    if (codePoint in 0xD800..0xDFFF || codePoint > 0x10FFFF) return false
    return true
}

private fun codePointString(cp: Int): String = if (cp < 0x10000) {
    cp.toChar().toString()
} else {
    val v = cp - 0x10000
    charArrayOf((0xD800 + (v shr 10)).toChar(), (0xDC00 + (v and 0x3FF)).toChar()).concatToString()
}

/**
 * Type-to-select buffer (ui-sdk `createTypeahead`). Characters typed within [delay] of each other form one query;
 * after a longer pause the query starts over. The clock is injected so tests are deterministic.
 *
 * Matching is a case- and accent-insensitive prefix match over the item labels, starting at the current item for
 * multi-character queries. A single character (or the same character repeated, `"aa"`) cycles: it starts *after* the
 * current item and wraps, so pressing `P` repeatedly steps through every item starting with "p". Disabled items are
 * skipped.
 */
public class Typeahead(
    private val delay: Duration = DEFAULT_TYPEAHEAD_DELAY,
    private val clock: () -> Long = ::monotonicMillis,
) {
    private var buffer: String = ""
    private var lastAt: Long = 0
    private var hasBuffer = false

    /** The current query (empty when none is active). */
    public val query: String get() = if (isExpired()) "" else buffer

    private fun isExpired(): Boolean = !hasBuffer || clock() - lastAt >= delay.inWholeMilliseconds

    /** Whether a query is in progress (a character was typed less than the delay ago). */
    public fun active(): Boolean = !isExpired() && buffer.isNotEmpty()

    /** Clears the query immediately (e.g. on Escape). */
    public fun reset() {
        buffer = ""
        hasBuffer = false
    }

    /**
     * Whether a key press should be fed to [type]: a typeahead key, and for Space only while a query is active
     * (otherwise Space activates the current item).
     */
    public fun accepts(
        codePoint: Int,
        ctrl: Boolean = false,
        meta: Boolean = false,
        alt: Boolean = false,
        isComposing: Boolean = false,
    ): Boolean = isTypeaheadKey(codePoint, ctrl, meta, alt, isComposing) && (codePoint != ' '.code || active())

    /**
     * Types the character [codePoint] and returns the index of the matching item, or `-1` when nothing matches (the
     * query is kept so the next character can still match). [labels] are the item labels, [currentIndex] the current
     * item (`-1` for none). Presses during composition are ignored and return `-1`.
     */
    public fun type(
        codePoint: Int,
        labels: List<String>,
        currentIndex: Int,
        isDisabled: (Int) -> Boolean = { false },
        isComposing: Boolean = false,
    ): Int {
        if (isComposing || !isTypeaheadKey(codePoint)) return -1
        val now = clock()
        if (!hasBuffer || now - lastAt >= delay.inWholeMilliseconds) buffer = ""
        buffer += codePointString(codePoint)
        hasBuffer = true
        lastAt = now
        if (labels.isEmpty()) return -1

        val q = fold(buffer)
        val first = q.substring(0, if (q.isNotEmpty() && q[0].isHighSurrogate() && q.length > 1) 2 else 1)
        val repeated = q.length > first.length && q.chunked(first.length).all { it == first }
        val cycling = repeated || q.length == first.length
        val needle = if (repeated) first else q
        val start = if (cycling) currentIndex + 1 else currentIndex.coerceAtLeast(0)
        val n = labels.size
        for (step in 0 until n) {
            val i = ((start + step) % n + n) % n
            if (isDisabled(i)) continue
            if (fold(labels[i]).startsWith(needle)) return i
        }
        return -1
    }

    /** Alias of [type] mirroring the `typeahead(key, labels, currentIndex)` call shape. */
    public operator fun invoke(
        codePoint: Int,
        labels: List<String>,
        currentIndex: Int,
        isDisabled: (Int) -> Boolean = { false },
        isComposing: Boolean = false,
    ): Int = type(codePoint, labels, currentIndex, isDisabled, isComposing)
}

/** Creates a [Typeahead] with an optional [delay] (default 500) and injected [clock] (ui-sdk `createTypeahead`). */
public fun createTypeahead(
    delay: Duration = DEFAULT_TYPEAHEAD_DELAY,
    clock: () -> Long = ::monotonicMillis,
): Typeahead = Typeahead(delay, clock)
