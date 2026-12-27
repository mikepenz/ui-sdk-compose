package com.mikepenz.uisdk.components.resizable

import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSize
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/** Any object with `getItem` and `setItem`, like the web's `Storage` (ui-sdk `ResizableStorage`). */
public interface ResizableStorage {
    /** The saved text for [key], or `null`. */
    public fun getItem(key: String): String?

    /** Saves [value] under [key]. */
    public fun setItem(key: String, value: String)
}

/** A [ResizableStorage] that keeps values in memory (tests, previews, or as a base for your own persistence). */
public class InMemoryResizableStorage : ResizableStorage {
    private val items = LinkedHashMap<String, String>()

    override fun getItem(key: String): String? = items[key]

    override fun setItem(key: String, value: String) {
        items[key] = value
    }
}

/** The storage key for a group with `autoSaveId` [id] (ui-sdk `resizableStorageKey`). */
public fun resizableStorageKey(id: String): String = "ui-sdk:resizable:$id"

private fun number(value: Double): String {
    val rounded = kotlin.math.round(value * 1e6) / 1e6
    return if (rounded == kotlin.math.floor(rounded)) rounded.toLong().toString() else rounded.toString()
}

/** Writes a layout as `[30,70]`; a panel in [dp] (by index) keeps that width and is written as `"240px"`. */
internal fun encodeLayout(layout: List<Double>, dp: Map<Int, Double> = emptyMap()): String =
    layout.indices.joinToString(prefix = "[", postfix = "]", separator = ",") { i ->
        dp[i]?.let { "\"${number(it)}px\"" } ?: number(layout[i])
    }

/** Reads a layout written by [encodeLayout]; `null` when malformed. */
internal fun decodeLayout(text: String?): List<UiSize>? {
    val t = text?.trim() ?: return null
    if (!t.startsWith("[") || !t.endsWith("]")) return null
    val body = t.substring(1, t.length - 1).trim()
    if (body.isEmpty()) return null
    return body.split(',').map { parseSize(it.trim().removeSurrounding("\"")) ?: return null }
}

/** One panel's declaration. */
internal data class PanelSpec(
    val id: String,
    val defaultSize: UiSize?,
    val minSize: UiSize?,
    val maxSize: UiSize?,
    val collapsible: Boolean,
    val collapsedSize: UiSize,
    /** Whether the panel keeps its dp width as the group resizes. */
    val keepsWidth: Boolean = false,
    /** The width in dp the app controls, or `null`. */
    val size: Double? = null,
)

/** A panel's limits in percent of the shared space. */
internal data class PanelBounds(val min: Double, val max: Double, val collapsed: Double, val collapsible: Boolean)

internal const val EPSILON = 1e-6

/** Reads a stored size: `40`, `40%`, `240px` or `15rem`; `null` for anything else. */
internal fun parseSize(text: String): UiSize? {
    val t = text.trim()
    fun number(unit: String): Double? = t.removeSuffix(unit).trim().toDoubleOrNull()
    return when {
        t.endsWith("px") -> number("px")?.let { UiSize.Dp(it.dp) }
        t.endsWith("rem") -> number("rem")?.let { UiSize.Dp((it * REM_DP).dp) }
        else -> number("%")?.let { UiSize.Fraction(it / 100.0) }
    }
}

private const val REM_DP = 16.0

/**
 * The pure math of a resizable group: panels share 100 percent. Bounds given in dp are resolved against
 * [groupPx], the space the panels share (the group minus its handles) in device-independent pixels.
 */
internal class ResizableModel(val specs: List<PanelSpec>, val groupPx: Double) {
    val count: Int get() = specs.size

    fun percentOf(size: UiSize?, fallback: Double): Double = when (size) {
        null -> fallback
        // Rounded so that 0.3 is 30, not 30.000000000000004.
        is UiSize.Fraction -> round(size.value * 1e11) / 1e9
        is UiSize.Dp -> if (groupPx > 0.0) size.value.value / groupPx * 100.0 else fallback
        UiSize.Content -> throw IllegalArgumentException("A resizable panel size is a Fraction or a Dp")
    }

    val bounds: List<PanelBounds> = specs.map { s ->
        val collapsed = percentOf(s.collapsedSize, 0.0).coerceIn(0.0, 100.0)
        val lo = percentOf(s.minSize, 0.0).coerceIn(collapsed, 100.0)
        val hi = percentOf(s.maxSize, 100.0).coerceIn(lo, 100.0)
        PanelBounds(lo, hi, collapsed, s.collapsible)
    }

    /** Whether panel [index] sits at its collapsed size in [layout]. */
    fun isCollapsed(layout: List<Double>, index: Int): Boolean {
        val b = bounds[index]
        return b.collapsible && layout[index] <= b.collapsed + EPSILON
    }

    /** The starting layout: `defaultSize` where given, the rest share what is left evenly; then fitted to the bounds. */
    fun initialLayout(): List<Double> {
        if (count == 0) return emptyList()
        val given = specs.map { it.defaultSize?.let { s -> percentOf(s, 0.0) } }
        val used = given.filterNotNull().sum()
        val free = given.count { it == null }
        val share = if (free > 0) max(0.0, 100.0 - used) / free else 0.0
        return fit(given.map { it ?: share })
    }

    /**
     * Clamps each panel to its bounds (a collapsible panel may also sit at its collapsed size) and distributes what is
     * missing from or above 100 over the panels that still have room, proportionally to that room. The [held] panels
     * take part only once the others have no room left.
     */
    fun fit(layout: List<Double>, held: Set<Int> = emptySet()): List<Double> {
        if (count == 0) return emptyList()
        val sizes = layout.mapIndexed { i, v ->
            val b = bounds[i]
            val raw = if (v.isNaN()) 0.0 else v
            if (b.collapsible && raw <= b.collapsed + (b.min - b.collapsed) / 2.0) b.collapsed else raw.coerceIn(b.min, b.max)
        }.toMutableList()
        var locked = held
        repeat(count * 2 + 4) {
            val diff = 100.0 - sizes.sum()
            if (abs(diff) <= EPSILON) return sizes
            val room = sizes.mapIndexed { i, s ->
                val b = bounds[i]
                if (i in locked || (b.collapsible && s <= b.collapsed + EPSILON)) 0.0 else if (diff > 0) b.max - s else s - b.min
            }
            val total = room.sum()
            if (total <= EPSILON) {
                if (locked.isEmpty()) return sizes
                locked = emptySet()
                return@repeat
            }
            val apply = if (diff > 0) min(diff, total) else -min(-diff, total)
            for (i in sizes.indices) sizes[i] += apply * room[i] / total
        }
        return sizes
    }

    /**
     * Moves handle [handle] (between panel `handle` and `handle + 1`) by [delta] percent from the layout [start] (positive grows the
     * earlier panel). The panels on the far side shrink in order and pass what a panel at its minimum cannot give on to the next; a
     * collapsible panel collapses once the move passes half way between its minimum and its collapsed size, and reopens at its
     * minimum once the move reaches back past that point. A boundary in [fixed] (a disabled handle's) stops the cascade.
     * Returns [start] when nothing can move.
     */
    fun move(start: List<Double>, handle: Int, delta: Double, fixed: Set<Int> = emptySet()): List<Double> {
        if (count < 2 || handle !in 0 until count - 1 || abs(delta) <= EPSILON) return start
        val grow = if (delta > 0) handle else handle + 1
        val shrinkOrder = if (delta > 0) {
            (handle + 1 until count).takeWhile { it == handle + 1 || it - 1 !in fixed }
        } else {
            (handle downTo 0).takeWhile { it == handle || it !in fixed }
        }
        var amount = abs(delta)
        val g = bounds[grow]
        val growStart = start[grow]
        val reopening = g.collapsible && growStart <= g.collapsed + EPSILON && g.min > g.collapsed + EPSILON
        if (reopening) {
            val jump = g.min - g.collapsed
            if (amount < jump / 2.0) return start
            amount = max(amount, jump)
        }
        amount = min(amount, max(0.0, g.max - growStart))
        if (amount <= EPSILON) return start
        val result = start.toMutableList()
        var remaining = amount
        var taken = 0.0
        for (p in shrinkOrder) {
            if (remaining <= EPSILON) break
            val s = result[p]
            val b = bounds[p]
            if (b.collapsible && s <= b.collapsed + EPSILON) continue
            val room = max(0.0, s - b.min)
            if (remaining <= room + EPSILON) {
                result[p] = s - min(remaining, room)
                taken += min(remaining, room)
                remaining = 0.0
            } else if (b.collapsible) {
                val need = remaining - room
                if (need >= (b.min - b.collapsed) / 2.0) {
                    val take = s - b.collapsed
                    result[p] = b.collapsed
                    taken += take
                    remaining -= take
                } else {
                    result[p] = s - room
                    taken += room
                    remaining = 0.0
                }
            } else {
                result[p] = s - room
                taken += room
                remaining -= room
            }
        }
        if (taken <= EPSILON) return start
        if (growStart + taken > g.max + EPSILON) return start
        if (reopening && taken < g.min - g.collapsed - EPSILON) return start
        result[grow] = growStart + taken
        return result
    }

    /** The handle next to panel [index] that moves it, and the sign that grows it: the handle after it, or before it for the last panel. */
    private fun handleFor(index: Int): Pair<Int, Int> = if (index < count - 1) index to 1 else (index - 1) to -1

    /** Resizes panel [index] to [size] percent; the neighbours (in order) absorb the difference. */
    fun resizePanel(layout: List<Double>, index: Int, size: Double): List<Double> {
        if (count < 2 || index !in 0 until count) return layout
        val (handle, sign) = handleFor(index)
        return move(layout, handle, sign * (size - layout[index]))
    }

    /** Collapses collapsible panel [index]; `null` when it is not collapsible, already collapsed or cannot collapse. */
    fun collapse(layout: List<Double>, index: Int): List<Double>? {
        val b = bounds.getOrNull(index) ?: return null
        if (!b.collapsible || isCollapsed(layout, index)) return null
        val (handle, sign) = handleFor(index)
        val next = move(layout, handle, sign * (b.collapsed - layout[index]))
        return if (next == layout) null else next
    }

    /** Restores collapsed panel [index] to [target] (at least its minimum); `null` when it is not collapsed or cannot open. */
    fun expand(layout: List<Double>, index: Int, target: Double?): List<Double>? {
        val b = bounds.getOrNull(index) ?: return null
        if (!isCollapsed(layout, index)) return null
        val size = max(target ?: b.min, b.min)
        val (handle, sign) = handleFor(index)
        val next = move(layout, handle, sign * (size - layout[index]))
        return if (next == layout) null else next
    }
}
