package com.mikepenz.uisdk.components.drawer

import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.common.agentNumberOrNull
import com.mikepenz.uisdk.core.InternalUiSdkApi
import com.mikepenz.uisdk.core.gesture.SheetPhysics
import com.mikepenz.uisdk.core.gesture.projectDistance
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.abs

/** Why a drawer's snap point changed (ui-sdk snap point reasons). */
public enum class DrawerSnapReason(override val id: String) : ChangeReason {
    /** The handle was pressed: next larger snap point, wrapping to the smallest. */
    HandlePress("handle-press"),

    /** Arrow keys, Home or End on the handle. */
    HandleKey("handle-key"),

    /** A drag or fling settled on it. */
    Swipe("swipe"),

    /** The back gesture moved it to a smaller point. */
    Back("back"),

    /** Code (a controller or `snapPoint`) moved it. */
    Imperative("imperative"),

    /** The content or screen was resized, so the point moved to the nearest one. */
    ContentResize("content-resize"),
}

/** A snap point as an agent writes it, in ui-sdk's notation: `content`, a number, `320px`, `50%`, `20rem`. */
internal fun agentSnapPointOrNull(value: String): UiSize? {
    fun number(unit: String): Double? = agentNumberOrNull(value.removeSuffix(unit))
    return when {
        value == "content" -> UiSize.Content
        value.endsWith("px") -> number("px")?.let { UiSize.Dp(it.dp) }
        value.endsWith("%") -> number("%")?.let { UiSize.Fraction(it / 100.0) }
        value.endsWith("rem") -> number("rem")?.let { UiSize.Dp((it * DRAWER_REM_PX).dp) }
        // ui-sdk's numeric form: up to 1 is a fraction, above it pixels.
        else -> agentNumberOrNull(value)?.let { if (it <= 1.0) UiSize.Fraction(it) else UiSize.Dp(it.dp) }
    }
}

/** The root font size an agent's `rem` multiplies. */
@InternalUiSdkApi
public const val DRAWER_REM_PX: Double = 16.0

/** Pixels of [point] for a [viewport] and sheet [content] size along the axis, clamped to `0..content`. */
public fun resolveSnapPoint(point: UiSize, viewport: Double, content: Double): Double {
    val raw = when (point) {
        UiSize.Content -> content
        is UiSize.Fraction -> point.value * viewport
        is UiSize.Dp -> point.value.value.toDouble()
    }
    return raw.coerceIn(0.0, maxOf(0.0, content))
}

/** The pixel sizes of [points], one per point in the given order (not sorted, so indices match). */
public fun resolveSnapPoints(points: List<UiSize>, viewport: Double, content: Double): List<Double> =
    points.map { resolveSnapPoint(it, viewport, content) }

/** What releasing a drag does. */
public sealed interface DrawerRelease {
    /** The drag dismissed the drawer (reason `swipe`). */
    public data object Dismiss : DrawerRelease

    /** The drag settles on the snap point at [index] of the sizes handed to [resolveRelease]. */
    public data class Snap(val index: Int) : DrawerRelease
}

/**
 * Decides what a drag does when released (ui-sdk's iOS-like model). [sizes] are the resolved snap sizes, in any order;
 * [visible] is how much of the sheet showed when the pointer lifted; [openVelocity] is the release speed per ms, positive
 * when the sheet was growing. Lengths are in the unit of [physics] (dp in [Drawer]).
 *
 * The rest positions are the snap sizes and the closed state (size 0). Slower than [SheetPhysics.minFlingVelocity] the
 * sheet settles on the one nearest to it: a drag well past the smallest point dismisses. Faster, it is thrown to where its
 * momentum would take it and settles nearest to there, passing snap points only with [SheetPhysics.skipSnapPoints]; a short
 * fast flick toward closing from the smallest point dismisses too.
 */
public fun resolveRelease(
    sizes: List<Double>,
    visible: Double,
    openVelocity: Double,
    physics: SheetPhysics = SheetPhysics(),
): DrawerRelease {
    if (sizes.isEmpty()) return DrawerRelease.Dismiss
    val order = sizes.indices.sortedBy { sizes[it] }
    val smallest = order.first()
    // Rest positions from closed (null) to the largest.
    val rests: List<Int?> = listOf<Int?>(null) + order
    fun size(rest: Int?): Double = if (rest == null) 0.0 else sizes[rest]
    val fling = abs(openVelocity) >= physics.minFlingVelocity
    val aim = if (fling) visible + projectDistance(openVelocity, physics.projectionRate) else visible
    var best = rests.indices.minByOrNull { abs(aim - size(rests[it])) } ?: 0
    // Ties go to the open sheet.
    if (best == 0 && abs(aim - size(rests[1])) <= abs(aim)) best = 1
    if (fling && !physics.skipSnapPoints) {
        best = if (openVelocity > 0) {
            val next = rests.indices.firstOrNull { size(rests[it]) > visible } ?: rests.lastIndex
            minOf(best, next)
        } else {
            val next = rests.indices.lastOrNull { size(rests[it]) < visible } ?: 0
            maxOf(best, next)
        }
    }
    val rest = rests[best] ?: return DrawerRelease.Dismiss
    val flickOut = fling && openVelocity < 0 && rest == smallest && visible < sizes[smallest]
    return if (flickOut) DrawerRelease.Dismiss else DrawerRelease.Snap(rest)
}

/**
 * Index of the snap point to move to from [current] (an index into [sizes]) for the handle's keyboard: [next] wraps to
 * the smallest after the largest (Enter/Space); [step] moves one larger (+1) or smaller (-1) without wrapping (arrows);
 * [smallest] and [largest] are Home and End. Indices refer to the order of [sizes]; ties and unsorted input are handled by
 * sorting by size.
 */
public object DrawerSnapSteps {
    private fun order(sizes: List<Double>): List<Int> = sizes.indices.sortedBy { sizes[it] }

    /** Enter/Space on the handle. */
    public fun next(sizes: List<Double>, current: Int): Int {
        val o = order(sizes)
        val pos = o.indexOf(current)
        if (pos < 0) return o.firstOrNull() ?: current
        return o[(pos + 1) % o.size]
    }

    /** Arrow keys on the handle: [direction] +1 for larger, -1 for smaller, stopping at the ends. */
    public fun step(sizes: List<Double>, current: Int, direction: Int): Int {
        val o = order(sizes)
        val pos = o.indexOf(current)
        if (pos < 0) return o.firstOrNull() ?: current
        return o[(pos + direction).coerceIn(0, o.size - 1)]
    }

    /** Home on the handle. */
    public fun smallest(sizes: List<Double>): Int = order(sizes).firstOrNull() ?: 0

    /** End on the handle. */
    public fun largest(sizes: List<Double>): Int = order(sizes).lastOrNull() ?: 0

    /** The index whose size is nearest to [value] (used after a resize, `content-resize`). */
    public fun nearest(sizes: List<Double>, value: Double): Int = sizes.indices.minByOrNull { abs(sizes[it] - value) } ?: 0
}
