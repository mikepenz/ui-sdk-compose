package com.mikepenz.uisdk.core.list

import kotlin.math.max
import kotlin.math.min

/** Where `scrollToIndex` puts the row (`auto` scrolls only as far as needed). */
public enum class ScrollAlign { Start, Center, End, Auto }

/** One row to render: its [index], stable [key], [start] offset along the scroller (without scroll margin) and [size]. */
public data class VirtualItem(public val index: Int, public val key: String, public val start: Double, public val size: Double)

/**
 * Kotlin equivalent of `createVirtualizer`: windowing math for lists whose rows are rendered on demand.
 *
 * Feed it the scroller geometry with [updateViewport]; read the rows to render with [items] and the spacer length with
 * [totalSize]. Sizes start at [estimate] and become exact after [measure]; measured sizes follow their row through
 * sort/filter because they are stored per [key]. All numbers are in one unit (pixels) along the scroll axis, which is
 * horizontal when [horizontal] (the math is identical).
 *
 * - [overscan] rows are rendered beyond each edge; [keep] indexes are always rendered (e.g. the focused row).
 * - [gap] separates rows; [paddingStart]/[paddingEnd] pad the content; [scrollMargin] is the length of the scroller
 *   before the first row (e.g. a sticky header).
 * - [onEnd] fires once per `count` when the rendered rows come within [endThreshold] rows of the last row.
 */
public class VirtualizerState internal constructor(
    private val count: () -> Int,
    private val estimate: (Int) -> Double,
    private val key: ((Int) -> String)? = null,
    private val overscan: Int = 4,
    public val horizontal: Boolean = false,
    private val gap: Double = 0.0,
    private val paddingStart: Double = 0.0,
    private val paddingEnd: Double = 0.0,
    private val scrollMargin: Double = 0.0,
    private val keep: () -> List<Int> = { emptyList() },
    private val onEnd: (() -> Unit)? = null,
    private val endThreshold: Int = 10,
) {
    private val measured = HashMap<String, Double>()
    private val listeners = ArrayList<() -> Unit>()
    private var starts = DoubleArray(0)
    private var sizes = DoubleArray(0)
    private var total = 0.0
    private var dirty = true
    private var builtCount = -1
    private var cached: List<VirtualItem> = emptyList()
    private var endFiredFor = -1

    /** Current scroll position of the scroller. */
    public var scrollOffset: Double = 0.0
        private set

    /** Current visible length of the scroller. */
    public var viewportSize: Double = 0.0
        private set

    /** Stable key of row [index] (the `key` option, else the index as string). */
    public fun keyOf(index: Int): String = key?.invoke(index) ?: index.toString()

    /** Reports the scroller's position and size (call on every scroll and resize). */
    public fun updateViewport(scrollOffset: Double, viewportSize: Double) {
        this.scrollOffset = max(0.0, scrollOffset)
        this.viewportSize = max(0.0, viewportSize)
        changed()
    }

    private fun rebuild() {
        val n = max(0, count())
        if (!dirty && n == builtCount) return
        starts = DoubleArray(n)
        sizes = DoubleArray(n)
        var pos = paddingStart
        for (i in 0 until n) {
            val s = measured[keyOf(i)] ?: estimate(i)
            starts[i] = pos
            sizes[i] = s
            pos += s + gap
        }
        total = if (n == 0) paddingStart + paddingEnd else pos - gap + paddingEnd
        builtCount = n
        dirty = false
    }

    /** Start offset of row [index] along the scroller, not counting the scroll margin. */
    public fun startOf(index: Int): Double {
        rebuild()
        return starts[index]
    }

    /** Current size (measured, else estimated) of row [index]. */
    public fun sizeOf(index: Int): Double {
        rebuild()
        return sizes[index]
    }

    /** Total length of all rows including gaps and paddings (the spacer box size). */
    public fun totalSize(): Double {
        rebuild()
        return total
    }

    /** The index range that intersects the viewport (without overscan), or `null` when there are no rows. */
    public fun visibleRange(): IntRange? {
        rebuild()
        val n = builtCount
        if (n == 0) return null
        val lo = scrollOffset - scrollMargin
        val hi = lo + viewportSize
        val first = firstEndingAfter(lo)
        var last = first
        while (last + 1 < n && starts[last + 1] < hi) last++
        return first..last
    }

    private fun firstEndingAfter(offset: Double): Int {
        var l = 0
        var h = builtCount - 1
        while (l < h) {
            val mid = (l + h) ushr 1
            if (starts[mid] + sizes[mid] > offset) h = mid else l = mid + 1
        }
        return l
    }

    /** The rows to render now, in order; the same list instance is returned until its contents change. */
    public fun items(): List<VirtualItem> {
        rebuild()
        val n = builtCount
        val range = visibleRange()
        val indexes = HashSet<Int>()
        if (range != null) {
            for (i in max(0, range.first - overscan)..min(n - 1, range.last + overscan)) indexes.add(i)
        }
        for (k in keep()) if (k in 0 until n) indexes.add(k)
        val next = indexes.sorted().map { VirtualItem(it, keyOf(it), starts[it], sizes[it]) }
        if (next != cached) cached = next
        return cached
    }

    /**
     * Records the measured [size] of row [index]. Returns the scroll adjustment the scroller must apply so the list
     * stays in place when a row above the viewport changed size (`0.0` otherwise); it is already applied to
     * [scrollOffset].
     */
    public fun measure(index: Int, size: Double): Double {
        rebuild()
        if (index !in 0 until builtCount) return 0.0
        val old = sizes[index]
        if (old == size) return 0.0
        val above = scrollMargin + starts[index] < scrollOffset
        measured[keyOf(index)] = size
        dirty = true
        val delta = if (above) size - old else 0.0
        if (delta != 0.0) scrollOffset = max(0.0, scrollOffset + delta)
        changed()
        return delta
    }

    /** Forgets all measured sizes (e.g. after a text size change). */
    public fun reset() {
        measured.clear()
        dirty = true
        changed()
    }

    /** Re-reads the list after rows changed without a scroll. */
    public fun refresh() {
        dirty = true
        changed()
    }

    /**
     * The scroll offset that brings row [index] into view with [align] (`Auto` scrolls only as far as needed and
     * keeps [from] when the row is fully visible). Clamped to the scrollable range.
     */
    public fun scrollOffsetFor(index: Int, align: ScrollAlign = ScrollAlign.Auto, from: Double = scrollOffset): Double {
        rebuild()
        if (builtCount == 0) return 0.0
        val i = index.coerceIn(0, builtCount - 1)
        val itemStart = scrollMargin + starts[i]
        val itemEnd = itemStart + sizes[i]
        val effective = if (align != ScrollAlign.Auto) {
            align
        } else {
            when {
                itemStart < from -> ScrollAlign.Start
                itemEnd > from + viewportSize -> ScrollAlign.End
                else -> return from.coerceIn(0.0, maxScroll())
            }
        }
        val target = when (effective) {
            ScrollAlign.Start, ScrollAlign.Auto -> itemStart
            ScrollAlign.End -> itemEnd - viewportSize
            ScrollAlign.Center -> itemStart + sizes[i] / 2.0 - viewportSize / 2.0
        }
        return target.coerceIn(0.0, maxScroll())
    }

    /** Scrolls to [index] ([scrollOffsetFor]) and returns the new offset the scroller should be set to. */
    public fun scrollToIndex(index: Int, align: ScrollAlign = ScrollAlign.Auto): Double {
        val target = scrollOffsetFor(index, align)
        updateViewport(target, viewportSize)
        return target
    }

    private fun maxScroll(): Double = max(0.0, scrollMargin + total - viewportSize)

    /** Calls [listener] whenever [items] may have changed; returns an unsubscribe function. */
    public fun subscribe(listener: () -> Unit): () -> Unit {
        listeners.add(listener)
        return { listeners.remove(listener) }
    }

    private fun changed() {
        rebuild()
        val n = builtCount
        if (n != endFiredFor && onEnd != null && n > 0) {
            val last = visibleRange()?.last?.plus(overscan)?.let { min(it, n - 1) } ?: -1
            if (last >= n - 1 - endThreshold) {
                endFiredFor = n
                onEnd.invoke()
            }
        }
        listeners.toList().forEach { it() }
    }
}

/** Kotlin equivalent of `createVirtualizer(...)`. */
public fun createVirtualizer(
    count: () -> Int,
    estimate: (Int) -> Double,
    key: ((Int) -> String)? = null,
    overscan: Int = 4,
    horizontal: Boolean = false,
    gap: Double = 0.0,
    paddingStart: Double = 0.0,
    paddingEnd: Double = 0.0,
    scrollMargin: Double = 0.0,
    keep: () -> List<Int> = { emptyList() },
    onEnd: (() -> Unit)? = null,
    endThreshold: Int = 10,
): VirtualizerState =
    VirtualizerState(count, estimate, key, overscan, horizontal, gap, paddingStart, paddingEnd, scrollMargin, keep, onEnd, endThreshold)
