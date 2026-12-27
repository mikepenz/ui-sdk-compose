package com.mikepenz.uisdk.components.waterfall

import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

/** One span of a waterfall (ui-sdk `WaterfallData`): [start] and [duration] in ms on a shared clock; [children] nest spans.
 * An [agentHidden] span, with its children, is never told to the agent bridge. */
public data class WaterfallItem(
    public val value: String,
    public val label: String,
    public val start: Double,
    public val duration: Double,
    public val children: List<WaterfallItem>? = null,
    public val agentHidden: Boolean = false,
)

/** A visible row (ui-sdk `visibleWaterfallRows`): [level] is 1 at the top, [index] the 0-based visible position. */
public data class WaterfallVisibleRow(
    public val item: WaterfallItem,
    public val parent: String?,
    public val level: Int,
    public val index: Int,
)

/** The visible time window in ms. */
public data class WaterfallRange(public val start: Double, public val end: Double) {
    /** Length of the window. */
    public val length: Double get() = end - start
}

/** A tick or mark on the axis: [position] is 0..100 (percent of the window), [outside] when it lies beyond the window. */
public data class WaterfallTickData(public val time: Double, public val label: String, public val position: Double, public val outside: Boolean)

/** Where a bar sits inside the window, in percent; [size] is 0 for a span entirely outside the window (ui-sdk `--waterfall-start/size`). */
public data class WaterfallBarMetrics(public val start: Double, public val size: Double, public val outside: Boolean)

/** Flattens [items] into the rows shown with the [expanded] spans open (ui-sdk `visibleWaterfallRows`). */
public fun visibleWaterfallRows(items: List<WaterfallItem>, expanded: Collection<String>): List<WaterfallVisibleRow> {
    val out = ArrayList<WaterfallVisibleRow>()
    fun walk(list: List<WaterfallItem>, parent: String?, level: Int) {
        for (item in list) {
            out += WaterfallVisibleRow(item, parent, level, out.size)
            val children = item.children
            if (!children.isNullOrEmpty() && item.value in expanded) walk(children, item.value, level + 1)
        }
    }
    walk(items, null, 1)
    return out
}

/** The earliest start to the latest end of all [items] (nested ones included); `0..0` for no items. */
public fun waterfallExtent(items: List<WaterfallItem>): WaterfallRange {
    var lo = Double.POSITIVE_INFINITY
    var hi = Double.NEGATIVE_INFINITY
    fun walk(list: List<WaterfallItem>) {
        for (item in list) {
            lo = min(lo, item.start)
            hi = max(hi, item.start + item.duration)
            item.children?.let(::walk)
        }
    }
    walk(items)
    return if (lo > hi) WaterfallRange(0.0, 0.0) else WaterfallRange(lo, hi)
}

/** Percent position of the bar of [item] in [range]: start clamped to the window, size the share it covers there. */
public fun waterfallBar(item: WaterfallItem, range: WaterfallRange): WaterfallBarMetrics {
    val length = range.length
    if (length <= 0.0) return WaterfallBarMetrics(0.0, 0.0, true)
    val from = max(item.start, range.start)
    val to = min(item.start + item.duration, range.end)
    val outside = item.start + item.duration < range.start || item.start > range.end
    val start = ((from - range.start) / length * 100.0).coerceIn(0.0, 100.0)
    val size = if (outside) 0.0 else (max(0.0, to - from) / length * 100.0).coerceIn(0.0, 100.0 - start)
    return WaterfallBarMetrics(start, size, outside)
}

/** Percent position of a time (0..100 inside the window, beyond it outside) for marks and ticks. */
public fun waterfallPosition(time: Double, range: WaterfallRange): Double =
    if (range.length <= 0.0) 0.0 else (time - range.start) / range.length * 100.0

/**
 * Round tick times in [range]: at most [maxTicks] ticks on a 1/2/5 x 10^n step, the first at a multiple of the step.
 * Fewer may show; an empty window has one tick at its start.
 */
public fun waterfallTicks(range: WaterfallRange, maxTicks: Int = 6, format: (Double) -> String = ::defaultWaterfallFormat): List<WaterfallTickData> {
    val limit = max(1, maxTicks)
    if (range.length <= 0.0) return listOf(WaterfallTickData(range.start, format(range.start), 0.0, false))
    val step = niceStep(range.length, limit)
    val first = ceilTo(range.start, step)
    val out = ArrayList<WaterfallTickData>()
    var t = first
    var guard = 0
    while (t <= range.end + step * EPS && guard++ < MAX_TICKS) {
        out += WaterfallTickData(t, format(t), waterfallPosition(t, range).coerceIn(0.0, 100.0), false)
        t += step
    }
    return out
}

private fun ceilTo(v: Double, step: Double): Double = (kotlin.math.ceil(v / step - EPS) * step).let { if (it == 0.0) 0.0 else it }

private fun niceStep(length: Double, maxTicks: Int): Double {
    val raw = length / max(1, maxTicks - 1).coerceAtLeast(1)
    val exp = floor(log10(raw))
    val base = 10.0.pow(exp)
    var step = base
    for (m in listOf(1.0, 2.0, 5.0, 10.0)) {
        step = m * base
        if (step >= raw) break
    }
    // The first tick may sit up to one step after the start: make sure no more than maxTicks fit.
    while (floor(length / step) + 1 > maxTicks) step *= 2.0
    return step
}

/** Default time label: ms below one second, seconds (up to two decimals) above. */
public fun defaultWaterfallFormat(ms: Double): String {
    val abs = abs(ms)
    return if (abs < 1000.0) "${trim(ms)} ms" else "${trim(ms / 1000.0)} s"
}

private fun trim(v: Double): String {
    val r = (v * 100.0).roundToLong() / 100.0
    val s = r.toString()
    return if (s.endsWith(".0")) s.dropLast(2) else s
}

/** Default accessible text of a bar. */
public fun defaultWaterfallBarLabel(item: WaterfallItem, format: (Double) -> String = ::defaultWaterfallFormat): String =
    "Starts at ${format(item.start)}, lasts ${format(item.duration)}"

/** A focus target of the treegrid: [cell] `-1` is the row itself, `0..` its grid cells. */
public data class WaterfallPosition(public val row: String, public val cell: Int)

/** The outcome of a key press in the waterfall treegrid. */
public data class WaterfallKeyResult(
    public val handled: Boolean,
    public val focus: WaterfallPosition? = null,
    public val expand: String? = null,
    public val collapse: String? = null,
    public val select: String? = null,
)

/**
 * Treegrid keyboard rules (ui-sdk Waterfall). Up/Down move between rows keeping the cell; Right expands a collapsed span
 * or moves into the first cell, then right across cells; Left moves back across the cells, then to the row, where it
 * collapses an open span or goes to the parent; Home/End first/last row (first/last cell inside a row); Ctrl/Cmd+Home/End
 * first/last row keeping the cell; PageUp/PageDown move [pageSize] rows; Enter/Space select the row. [rtl] swaps Left and
 * Right. Nothing wraps. Typeahead is up to the caller.
 */
public fun waterfallKey(
    event: NavEvent,
    from: WaterfallPosition,
    rows: List<WaterfallVisibleRow>,
    expanded: Collection<String>,
    cellCount: Int,
    rtl: Boolean = false,
    pageSize: Int = 10,
): WaterfallKeyResult {
    if (event.alt || event.defaultPrevented || rows.isEmpty()) return WaterfallKeyResult(false)
    val index = rows.indexOfFirst { it.item.value == from.row }
    if (index < 0) return WaterfallKeyResult(false)
    val row = rows[index]
    val cells = max(0, cellCount)
    fun rowAt(i: Int, cell: Int = from.cell): WaterfallKeyResult {
        val target = rows[i.coerceIn(0, rows.lastIndex)]
        return WaterfallKeyResult(true, WaterfallPosition(target.item.value, cell.coerceIn(-1, cells - 1)))
    }
    val branch = !row.item.children.isNullOrEmpty()
    val open = branch && row.item.value in expanded
    val right = if (rtl) NavKey.ArrowLeft else NavKey.ArrowRight
    val left = if (rtl) NavKey.ArrowRight else NavKey.ArrowLeft
    return when {
        event.key == NavKey.ArrowDown && !event.primary -> rowAt(index + 1)
        event.key == NavKey.ArrowUp && !event.primary -> rowAt(index - 1)
        event.key == NavKey.PageDown && !event.primary -> rowAt(index + pageSize)
        event.key == NavKey.PageUp && !event.primary -> rowAt(index - pageSize)
        event.key == NavKey.Home && event.primary -> rowAt(0)
        event.key == NavKey.End && event.primary -> rowAt(rows.lastIndex)
        event.key == NavKey.Home -> if (from.cell >= 0) rowAt(index, 0) else rowAt(0, -1)
        event.key == NavKey.End -> if (from.cell >= 0) rowAt(index, cells - 1) else rowAt(rows.lastIndex, -1)
        event.key == right && !event.primary -> when {
            from.cell < 0 && branch && !open -> WaterfallKeyResult(true, expand = row.item.value)
            from.cell < 0 -> if (cells > 0) rowAt(index, 0) else WaterfallKeyResult(true)
            from.cell < cells - 1 -> rowAt(index, from.cell + 1)
            else -> WaterfallKeyResult(true)
        }
        event.key == left && !event.primary -> when {
            from.cell > 0 -> rowAt(index, from.cell - 1)
            from.cell == 0 -> rowAt(index, -1)
            open -> WaterfallKeyResult(true, collapse = row.item.value)
            row.parent != null -> WaterfallKeyResult(true, WaterfallPosition(row.parent, -1))
            else -> WaterfallKeyResult(true)
        }
        (event.key == NavKey.Enter || event.key == NavKey.Space) && !event.primary -> WaterfallKeyResult(true, select = row.item.value)
        else -> WaterfallKeyResult(false)
    }
}

private const val EPS = 1e-9
private const val MAX_TICKS = 1000
