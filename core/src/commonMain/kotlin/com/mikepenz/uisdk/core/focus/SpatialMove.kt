package com.mikepenz.uisdk.core.focus

import kotlin.math.abs

/** An item box used by [nearestInDirection]. */
public class SpatialCandidate<K>(public val key: K, public val rect: SpatialRect)

/** Screen directions for [nearestInDirection]; `(dx, dy)` with larger `y` lower on screen. */
public enum class SpatialDirection(public val dx: Int, public val dy: Int) {
    Right(1, 0),
    Left(-1, 0),
    Up(0, -1),
    Down(0, 1),
}

/**
 * Picks the candidate nearest to [from] in [direction], comparing box centers (a box with equal edges is a point).
 *
 * A candidate must lie strictly ahead (positive distance along the direction). Items within 45 degrees of the
 * direction beat items outside the cone; within a group the cost is `along + 2 * sideways`, so sideways distance counts
 * double. Ties go to the earliest candidate. Returns `null` when nothing lies that way.
 */
public fun <K> nearestInDirection(from: SpatialRect, candidates: List<SpatialCandidate<K>>, direction: SpatialDirection): K? {
    var best: K? = null
    var bestInCone = false
    var bestCost = Double.MAX_VALUE
    for (c in candidates) {
        val dx = c.rect.centerX - from.centerX
        val dy = c.rect.centerY - from.centerY
        val along = dx * direction.dx + dy * direction.dy
        if (along <= 0.0) continue
        val across = abs(dx * direction.dy - dy * direction.dx)
        val inCone = across <= along
        val cost = along + 2.0 * across
        val better = when {
            best == null -> true
            inCone != bestInCone -> inCone
            else -> cost < bestCost
        }
        if (better) {
            best = c.key
            bestInCone = inCone
            bestCost = cost
        }
    }
    return best
}

/**
 * `spatialMove`: a [RovingFocusState] `move` function that goes to the nearest item on screen in the arrow's direction.
 *
 * [rect] supplies each item's box (all in the same units). Directions follow the screen even in RTL. Home/End go to
 * the first/last item; Alt/Ctrl/Cmd presses are ignored. Returns `null` (unhandled) when nothing lies in the direction.
 */
public fun <K : Any> spatialMove(rect: (K) -> SpatialRect): (NavEvent, RovingMoveContext<K>) -> K? = { event, ctx ->
    spatialTarget(ctx.items, ctx.from, event, rect)
}

/** Pure form of [spatialMove] over a list of [items]. */
public fun <K : Any> spatialTarget(items: List<K>, from: K?, event: NavEvent, rect: (K) -> SpatialRect): K? {
    if (items.isEmpty() || event.alt || event.primary) return null
    val direction = when (event.key) {
        NavKey.Home -> return items.first()
        NavKey.End -> return items.last()
        NavKey.ArrowRight -> SpatialDirection.Right
        NavKey.ArrowLeft -> SpatialDirection.Left
        NavKey.ArrowUp -> SpatialDirection.Up
        NavKey.ArrowDown -> SpatialDirection.Down
        else -> return null
    }
    if (from == null) return items.first()
    val origin = rect(from)
    val others = items.filter { it != from }.map { SpatialCandidate(it, rect(it)) }
    return nearestInDirection(origin, others, direction)
}
