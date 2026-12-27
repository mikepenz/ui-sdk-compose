package com.mikepenz.uisdk.core.number

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln

/** Limits [value] to `[min, max]`. If the bounds are inverted, [min] wins. */
public fun clamp(value: Double, min: Double, max: Double): Double = when {
    value < min -> min
    value > max -> if (max < min) min else max
    else -> value
}

/** Rounds [value] half away from zero to [digits] decimal places (negative [digits] round to tens, hundreds...). */
public fun roundTo(value: Double, digits: Int): Double {
    if (!value.isFinite()) return value
    return Decimal.of(value).roundedTo(digits).toDouble()
}

/** How many decimals [n] has when written in its shortest form (`0.25` -> 2, `1e-7` -> 7, `3.0` -> 0). */
public fun decimalsOf(n: Double): Int = if (n.isFinite()) Decimal.of(n).decimals else 0

private fun gridBase(range: NumberRange): Double = if (range.min.isFinite()) range.min else 0.0

private fun gridPrecision(range: NumberRange): Int = maxOf(decimalsOf(range.step), decimalsOf(gridBase(range)))

/** The highest value on the grid of [range] (equals `max` when there is no grid). */
public fun maxOnGrid(range: NumberRange): Double {
    if (range.step <= 0.0 || !range.min.isFinite() || !range.max.isFinite()) return range.max
    val count = floor((range.max - range.min) / range.step + GRID_EPSILON)
    return roundTo(range.min + count * range.step, gridPrecision(range))
}

private const val GRID_EPSILON = 1e-9

private fun snapToGrid(value: Double, range: NumberRange): Double {
    val clamped = clamp(value, range.min, range.max)
    if (range.step <= 0.0) return clamped
    val base = gridBase(range)
    val n = floor((clamped - base) / range.step + 0.5)
    val onGrid = roundTo(base + n * range.step, gridPrecision(range))
    return clamp(onGrid, range.min, maxOnGrid(range))
}

private fun nearestPoint(value: Double, snap: SnapPoints?): Double? {
    if (snap == null) return null
    var best: Double? = null
    var bestDistance = Double.POSITIVE_INFINITY
    for (p in snap.points) {
        val d = abs(value - p)
        if (d <= snap.threshold && d < bestDistance) {
            best = p
            bestDistance = d
        }
    }
    return best
}

/** Default ease curve of [scrubTo]: linear in closeness (0 at the threshold, 1 at the point). */
public val LinearEase: (Double) -> Double = { it }

/**
 * Puts [value] on the step grid inside the bounds of [range], dropping floating point noise (`0.1 + 0.2` -> `0.3`).
 * When it is within the snap threshold of a snap point it lands there and [ScrubResult.point] names the point.
 *
 * @param snap `false` ignores snap points but still snaps to the grid (Cmd held, typed numbers).
 * @param ease non-null moves a value near a point *toward* it instead of jumping: no move at the threshold, faster the
 *   closer, reaching the point at the end. The function maps closeness (0 at the threshold, 1 at the point) to the
 *   fraction of the distance covered. The point is still reported, so commit `point ?: value` on release.
 */
public fun scrubTo(
    value: Double,
    range: NumberRange,
    snap: Boolean = true,
    ease: ((Double) -> Double)? = null,
): ScrubResult {
    if (value.isNaN()) return ScrubResult(clamp(0.0, range.min, range.max))
    val bounded = clamp(value, range.min, range.max)
    val points = range.snap
    val point = if (snap) nearestPoint(bounded, points) else null
    if (point != null && points != null) {
        if (ease == null) return ScrubResult(point, point)
        val closeness = if (points.threshold == 0.0) 1.0 else 1.0 - abs(bounded - point) / points.threshold
        val pull = clamp(ease(clamp(closeness, 0.0, 1.0)), 0.0, 1.0)
        return ScrubResult(bounded + (point - bounded) * pull, point)
    }
    return ScrubResult(snapToGrid(bounded, range))
}

/** Moves [value] by [steps] grid steps (snapping onto the grid first when it is off-grid), staying in bounds. */
public fun stepValue(value: Double, steps: Int, range: NumberRange): Double {
    val start = snapToGrid(value, range)
    if (range.step <= 0.0) return start
    return snapToGrid(roundTo(start + steps * range.step, gridPrecision(range)), range)
}

/**
 * Keeps [value] in the loop `[min, max)`: values past [max] wrap to the start, values below [min] wrap to the end.
 * Useful for hues, angles, clocks and carousels.
 */
public fun wrap(value: Double, min: Double, max: Double): Double {
    val size = max - min
    if (size <= 0.0 || !value.isFinite()) return min
    val shifted = value - min
    val mod = shifted - floor(shifted / size) * size
    val precision = maxOf(decimalsOf(value), decimalsOf(min), decimalsOf(max))
    val result = roundTo(min + mod, precision)
    return if (result >= max) min else result
}

/** Integer wrap into `[0, count)`; returns 0 for an empty loop. */
public fun wrapIndex(index: Int, count: Int): Int = if (count <= 0) 0 else ((index % count) + count) % count

/** Position of [value] between the bounds of [range], 0..1 (values outside sit at an end; equal bounds give 0). */
public fun fractionOf(value: Double, range: NumberRange, scale: NumberScale = NumberScale.Linear): Double {
    val min = range.min
    val max = range.max
    if (!(max > min)) return 0.0
    val v = clamp(value, min, max)
    return when (scale) {
        NumberScale.Linear -> (v - min) / (max - min)
        NumberScale.Log -> {
            require(min > 0.0) { "log scale requires a positive min" }
            ln(v / min) / ln(max / min)
        }
        is NumberScale.Custom -> {
            val a = scale.to(min)
            val b = scale.to(max)
            if (b == a) 0.0 else (scale.to(v) - a) / (b - a)
        }
    }.coerceIn(0.0, 1.0)
}

/** The value at position [fraction] (0..1, clamped) of [range]; inverse of [fractionOf]. */
public fun valueAt(fraction: Double, range: NumberRange, scale: NumberScale = NumberScale.Linear): Double {
    val f = if (fraction.isNaN()) 0.0 else fraction.coerceIn(0.0, 1.0)
    val min = range.min
    val max = range.max
    if (!(max > min)) return min
    return when (scale) {
        NumberScale.Linear -> min + f * (max - min)
        NumberScale.Log -> {
            require(min > 0.0) { "log scale requires a positive min" }
            min * exp(f * ln(max / min))
        }
        is NumberScale.Custom -> {
            val a = scale.to(min)
            val b = scale.to(max)
            scale.from(a + f * (b - a))
        }
    }
}
