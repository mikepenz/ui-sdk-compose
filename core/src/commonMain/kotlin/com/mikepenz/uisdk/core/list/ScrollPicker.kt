package com.mikepenz.uisdk.core.list

import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** An option's box along the picker's scroll axis (content coordinates, i.e. the same space as the scroll offset). */
public class PickerOption(public val start: Double, public val size: Double, public val disabled: Boolean = false) {
    /** Center of the option. */
    public val center: Double get() = start + size / 2.0
}

/** What moved an option to the center (ui-sdk `ScrollPickerSelectDetails.event`). */
public enum class ScrollPickerReason : ChangeReason {
    Scroll,
    Drag,
    PageKey,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/**
 * Math of `bindScrollPicker`: a scrolling listbox becomes a wheel, the option at the center is the selected value.
 *
 * All positions are along the scroll axis (vertical or horizontal alike). The picker selects nothing itself: [onSelect]
 * runs when a scroll, drag or Page Up/Down brings another *enabled* option to the center; [index] counts all options
 * including disabled ones. Disabled options are passed over while scrolling and a stop on one [settleOffset]s to the
 * nearest enabled option. Selection driven from outside (click, arrow keys, code) is reported with [sync] and glides
 * via [glideOffset]; the user's own scroll takes priority ([beginUserScroll]/[endUserScroll]).
 */
public class ScrollPickerState internal constructor(
    private val options: () -> List<PickerOption>,
    private val viewportSize: () -> Double,
    private val onSelect: ((Int, ScrollPickerReason) -> Unit)? = null,
) {
    /** The index selected last (by the picker or by [sync]), or `-1`. */
    public var selectedIndex: Int = -1
        private set

    private var userScrolling = false

    /** Index of the option whose center is closest to the viewport center at scroll [offset], or `-1` when empty. */
    public fun centerIndex(offset: Double): Int {
        val list = options()
        if (list.isEmpty()) return -1
        val pos = offset + viewportSize() / 2.0
        var best = 0
        var bestDistance = Double.MAX_VALUE
        list.forEachIndexed { i, o ->
            val d = abs(o.center - pos)
            if (d < bestDistance) {
                best = i
                bestDistance = d
            }
        }
        return best
    }

    /** The enabled option nearest to viewport-center position [pos], or `-1` when all are disabled. */
    private fun nearestEnabledTo(pos: Double): Int {
        var best = -1
        var bestDistance = Double.MAX_VALUE
        options().forEachIndexed { i, o ->
            if (!o.disabled) {
                val d = abs(o.center - pos)
                if (d < bestDistance) {
                    best = i
                    bestDistance = d
                }
            }
        }
        return best
    }

    /** Scroll offset that centers option [index] (clamped to the first/last option's centered offsets). */
    public fun offsetFor(index: Int): Double {
        val list = options()
        if (list.isEmpty()) return 0.0
        val half = viewportSize() / 2.0
        val lo = list.first().center - half
        val hi = list.last().center - half
        return (list[index.coerceIn(0, list.size - 1)].center - half).coerceIn(min(lo, hi), max(lo, hi))
    }

    /** A scroll/drag reached [offset]: selects the centered option if it is enabled and new. Returns its index or `-1`. */
    public fun scroll(offset: Double, reason: ScrollPickerReason = ScrollPickerReason.Scroll): Int {
        val i = centerIndex(offset)
        if (i < 0 || options()[i].disabled || i == selectedIndex) return -1
        selectedIndex = i
        onSelect?.invoke(i, reason)
        return i
    }

    /** The offset to settle on when scrolling stops at [offset]: centers the nearest enabled option. */
    public fun settleOffset(offset: Double): Double {
        val i = nearestEnabledTo(offset + viewportSize() / 2.0)
        return if (i < 0) offset else offsetFor(i)
    }

    /** Marks the user as scrolling or dragging (their scroll takes priority over [glideOffset]). */
    public fun beginUserScroll() {
        userScrolling = true
    }

    /** The user's scroll/drag ended. */
    public fun endUserScroll() {
        userScrolling = false
    }

    /**
     * The listbox selected [index] from outside (click, key, code): records it without calling [onSelect] and returns
     * the offset to glide to, or `null` while the user is scrolling or the index is invalid.
     */
    public fun sync(index: Int): Double? {
        if (index !in options().indices) return null
        selectedIndex = index
        return if (userScrolling) null else offsetFor(index)
    }

    /** Offset of option [index] to glide to without selecting the options passed on the way. */
    public fun glideOffset(index: Int): Double = offsetFor(index)

    /**
     * `--picker-offset` of every option at scroll [offset]: its distance from the center measured in options
     * (`0` centered, `1` the next one, `-2` two before); fractional while moving between options.
     */
    public fun pickerOffsets(offset: Double): List<Double> {
        val list = options()
        if (list.isEmpty()) return emptyList()
        val pos = offset + viewportSize() / 2.0
        val f = fractionalIndex(list, pos)
        return list.indices.map { it - f }
    }

    private fun fractionalIndex(list: List<PickerOption>, pos: Double): Double {
        val first = list.first()
        val last = list.last()
        if (pos <= first.center) return (pos - first.center) / first.size
        if (pos >= last.center) return list.size - 1 + (pos - last.center) / last.size
        var j = 0
        while (j + 1 < list.size && list[j + 1].center <= pos) j++
        val a = list[j]
        val b = list[min(j + 1, list.size - 1)]
        val span = b.center - a.center
        return if (span <= 0.0) j.toDouble() else j + (pos - a.center) / span
    }

    /** Options moved by Page Up/Down: one screenful minus one option (at least one). */
    public fun pageStep(): Int {
        val list = options()
        if (list.isEmpty()) return 1
        val average = list.sumOf { it.size } / list.size
        return if (average <= 0.0) 1 else max(1, (viewportSize() / average).toInt() - 1)
    }

    /**
     * Page Up/Down: moves from the selected option by [pageStep], stops at the ends, skips disabled options and reports
     * the result through [onSelect] (reason [ScrollPickerReason.PageKey]). Returns the new index or `-1`.
     */
    public fun page(direction: Int): Int {
        val list = options()
        if (list.isEmpty()) return -1
        val from = if (selectedIndex in list.indices) selectedIndex else centerIndex(0.0)
        var target = (from + direction * pageStep()).coerceIn(0, list.size - 1)
        while (target != from && list[target].disabled) target -= direction
        if (target == from) return -1
        selectedIndex = target
        onSelect?.invoke(target, ScrollPickerReason.PageKey)
        return target
    }

    /** Handles Page Up/Page Down (a `defaultPrevented` event keeps the wheel still). Returns `true` if handled. */
    public fun keydown(event: NavEvent): Boolean {
        if (event.defaultPrevented || event.alt || event.primary) return false
        return when (event.key) {
            NavKey.PageUp -> {
                page(-1)
                true
            }
            NavKey.PageDown -> {
                page(1)
                true
            }
            else -> false
        }
    }
}

/** Kotlin equivalent of `bindScrollPicker(...)`: the picker's pure math/state holder. */
public fun bindScrollPicker(
    options: () -> List<PickerOption>,
    viewportSize: () -> Double,
    onSelect: ((Int, ScrollPickerReason) -> Unit)? = null,
): ScrollPickerState = ScrollPickerState(options, viewportSize, onSelect)

/** A new [ScrollPickerState]; the parameters are those it documents. */
public fun createScrollPicker(
    options: () -> List<PickerOption>,
    viewportSize: () -> Double,
    onSelect: ((Int, ScrollPickerReason) -> Unit)? = null,
): ScrollPickerState = ScrollPickerState(options, viewportSize, onSelect)
