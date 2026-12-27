package com.mikepenz.uisdk.core.geometry

import kotlin.math.hypot

/** A point in a two dimensional space, in the units of the surface it lives on (usually pixels). */
public data class Point(val x: Double, val y: Double) {
    /** This point moved by [other]. */
    public operator fun plus(other: Point): Point = Point(x + other.x, y + other.y)

    /** The offset from [other] to this point. */
    public operator fun minus(other: Point): Point = Point(x - other.x, y - other.y)

    /** The straight line distance to [other]. */
    public fun distanceTo(other: Point): Double = hypot(x - other.x, y - other.y)

    public companion object {
        /** The origin. */
        public val Zero: Point = Point(0.0, 0.0)
    }
}

/** A width and a height. */
public data class Size(val width: Double, val height: Double) {
    public companion object {
        /** An empty size. */
        public val Zero: Size = Size(0.0, 0.0)
    }
}

/** Space reserved on each side of a box. */
public data class Insets(
    val left: Double = 0.0,
    val top: Double = 0.0,
    val right: Double = 0.0,
    val bottom: Double = 0.0,
) {
    /** The combined left and right space. */
    val horizontal: Double get() = left + right

    /** The combined top and bottom space. */
    val vertical: Double get() = top + bottom

    public companion object {
        /** No space on any side. */
        public val Zero: Insets = Insets()

        /** The same [value] on every side. */
        public fun all(value: Double): Insets = Insets(value, value, value, value)
    }
}

/** An axis aligned rectangle given by its four edges. [right] and [bottom] are exclusive edges. */
public data class Rect(val left: Double, val top: Double, val right: Double, val bottom: Double) {
    /** The horizontal extent. */
    val width: Double get() = right - left

    /** The vertical extent. */
    val height: Double get() = bottom - top

    /** The horizontal middle. */
    val centerX: Double get() = (left + right) / 2

    /** The vertical middle. */
    val centerY: Double get() = (top + bottom) / 2

    /** The middle point. */
    val center: Point get() = Point(centerX, centerY)

    /** The [width] and [height] together. */
    val size: Size get() = Size(width, height)

    /** Whether the rectangle covers no area. */
    val isEmpty: Boolean get() = width <= 0.0 || height <= 0.0

    /** Whether the point ([x], [y]) is inside, edges on the left and top included. */
    public fun contains(x: Double, y: Double): Boolean = x >= left && x < right && y >= top && y < bottom

    /** Whether [point] is inside. */
    public fun contains(point: Point): Boolean = contains(point.x, point.y)

    /** Whether this rectangle overlaps [other] by more than an edge. */
    public fun intersects(other: Rect): Boolean =
        left < other.right && other.left < right && top < other.bottom && other.top < bottom

    /** The overlap with [other], or an empty rectangle at this one's origin when they don't overlap. */
    public fun intersect(other: Rect): Rect {
        val l = maxOf(left, other.left)
        val t = maxOf(top, other.top)
        val r = minOf(right, other.right)
        val b = minOf(bottom, other.bottom)
        return if (r > l && b > t) Rect(l, t, r, b) else Rect(left, top, left, top)
    }

    /** This rectangle moved by ([dx], [dy]). */
    public fun translate(dx: Double, dy: Double): Rect = Rect(left + dx, top + dy, right + dx, bottom + dy)

    /** This rectangle shrunk by [insets] on every side. */
    public fun deflate(insets: Insets): Rect = Rect(left + insets.left, top + insets.top, right - insets.right, bottom - insets.bottom)

    /** This rectangle grown by [insets] on every side. */
    public fun inflate(insets: Insets): Rect = Rect(left - insets.left, top - insets.top, right + insets.right, bottom + insets.bottom)

    /** The distance from [point] to the nearest edge of this rectangle, 0 when the point is inside. */
    public fun distanceTo(point: Point): Double {
        val dx = maxOf(left - point.x, 0.0, point.x - right)
        val dy = maxOf(top - point.y, 0.0, point.y - bottom)
        return hypot(dx, dy)
    }

    public companion object {
        /** An empty rectangle at the origin. */
        public val Zero: Rect = Rect(0.0, 0.0, 0.0, 0.0)

        /** A rectangle from its top left corner and its [width] and [height]. */
        public fun fromLTWH(left: Double, top: Double, width: Double, height: Double): Rect =
            Rect(left, top, left + width, top + height)

        /** A zero sized rectangle at [point], the anchor of a point anchored popup. */
        public fun ofPoint(point: Point): Rect = Rect(point.x, point.y, point.x, point.y)
    }
}

/** Restricts [value] to `min..max` without throwing when `min > max` (then [min] wins). */
internal fun clampTo(value: Double, min: Double, max: Double): Double = if (max < min) min else if (value < min) min else if (value > max) max else value

/** Formats a number for announcements: whole numbers without a decimal part, others trimmed to 2 places. */
internal fun formatNumber(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return value.toString()
    val rounded = kotlin.math.round(value * 100.0) / 100.0
    return if (rounded == kotlin.math.floor(rounded) && kotlin.math.abs(rounded) < 1e15) rounded.toLong().toString() else rounded.toString()
}
