package com.mikepenz.uisdk.core.position

import com.mikepenz.uisdk.core.geometry.Insets
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.geometry.Size
import com.mikepenz.uisdk.core.geometry.clampTo

/** Which side of the anchor the element opens on. [Start] and [End] are left and right, swapped in right to left layouts. */
public enum class Side { Top, Bottom, Left, Right, Start, End }

/** How the element lines up with the anchor along its side. Along top and bottom, start and end follow the reading direction. */
public enum class Align { Start, Center, End }

/**
 * Placement options (ui-sdk `position` options).
 *
 * @param side the side of the anchor to open on. Flips when there isn't room.
 * @param align how it lines up with the anchor along that side.
 * @param sideOffset the gap from the anchor.
 * @param alignOffset a shift along the anchor, positive toward the inline end (right in left to right layouts, down along left and right sides).
 * @param collisionPadding space to keep from the viewport's edges.
 * @param arrow the size of an arrow element inside that points at the anchor, if there is one.
 * @param arrowPadding space to keep between the arrow and the element's corners.
 */
public data class PositionOptions(
    val side: Side = Side.Bottom,
    val align: Align = Align.Start,
    val sideOffset: Double = 4.0,
    val alignOffset: Double = 0.0,
    val collisionPadding: Double = 8.0,
    val arrow: Size? = null,
    val arrowPadding: Double = 6.0,
)

/** The outcome of [computePosition]: where the element goes and the values ui-sdk writes as attributes and variables. */
public data class PositionResult(
    /** The left edge of the element, in viewport coordinates. */
    val x: Double,
    /** The top edge of the element, in viewport coordinates. */
    val y: Double,
    /** The side it ended up on after any flip: only [Side.Top], [Side.Bottom], [Side.Left] or [Side.Right]. */
    val side: Side,
    /** The alignment it was asked for (`data-align`). */
    val align: Align,
    /** The room left on the chosen side, inside the collision padding (`--available-width`). */
    val availableWidth: Double,
    /** The room left on the chosen side, inside the collision padding (`--available-height`). */
    val availableHeight: Double,
    /** The anchor's width (`--anchor-width`). */
    val anchorWidth: Double,
    /** The anchor's height (`--anchor-height`). */
    val anchorHeight: Double,
    /** The origin of an entrance animation, on the element's edge facing the anchor (`--transform-origin`), relative to the element. */
    val transformOrigin: Point,
    /** Where the anchor's center falls along the edge facing it, relative to the element (`--arrow-offset`). */
    val arrowOffset: Double,
    /** The arrow's start along the edge facing the anchor, relative to the element, or null without an arrow. */
    val arrowPosition: Double?,
    /** Whether the arrow stopped short of the anchor's center (`data-arrow-clamped`). */
    val arrowClamped: Boolean,
) {
    /** The placed element as a rectangle of the given [size]. */
    public fun rect(size: Size): Rect = Rect.fromLTWH(x, y, size.width, size.height)
}

private fun Side.physical(rtl: Boolean): Side = when (this) {
    Side.Start -> if (rtl) Side.Right else Side.Left
    Side.End -> if (rtl) Side.Left else Side.Right
    else -> this
}

private fun Side.opposite(): Side = when (this) {
    Side.Top -> Side.Bottom
    Side.Bottom -> Side.Top
    Side.Left -> Side.Right
    Side.Right -> Side.Left
    Side.Start -> Side.End
    Side.End -> Side.Start
}

private fun Side.isVertical(): Boolean = this == Side.Top || this == Side.Bottom

/**
 * Places an element of [element] size beside [anchor] inside [viewport] (ui-sdk `position`): on the requested side,
 * flipped to the other side when that overflows less, then shifted along the anchor to stay on screen. Shifting never
 * moves the element past the anchor's far edge, so an element whose anchor scrolled away leaves with it. An anchor at
 * least as big as the element with room on neither side gets the element inside it, on screen.
 *
 * A point anchor is a zero sized rectangle ([Rect.ofPoint]). All coordinates are viewport coordinates.
 */
public fun computePosition(
    anchor: Rect,
    element: Size,
    viewport: Rect,
    options: PositionOptions = PositionOptions(),
    rtl: Boolean = false,
): PositionResult {
    val bounds = viewport.deflate(Insets.all(options.collisionPadding))
    val requested = options.side.physical(rtl)

    fun room(side: Side): Double = when (side) {
        Side.Bottom -> bounds.bottom - (anchor.bottom + options.sideOffset)
        Side.Top -> (anchor.top - options.sideOffset) - bounds.top
        Side.Right -> bounds.right - (anchor.right + options.sideOffset)
        else -> (anchor.left - options.sideOffset) - bounds.left
    }

    fun needed(side: Side): Double = if (side.isVertical()) element.height else element.width

    fun overflow(side: Side): Double = maxOf(0.0, needed(side) - room(side))

    var side = requested
    val preferredOverflow = overflow(requested)
    var inside = false
    if (preferredOverflow > 0.0) {
        val flipped = requested.opposite()
        val flippedOverflow = overflow(flipped)
        if (flippedOverflow < preferredOverflow) {
            side = flipped
        }
        val mainAnchor = if (side.isVertical()) anchor.height else anchor.width
        val mainElement = needed(side)
        if (overflow(side) > 0.0 && overflow(side.opposite()) > 0.0 && mainAnchor >= mainElement) {
            inside = true
        }
    }

    val rawMain = when (side) {
        Side.Bottom -> anchor.bottom + options.sideOffset
        Side.Top -> anchor.top - options.sideOffset - element.height
        Side.Right -> anchor.right + options.sideOffset
        else -> anchor.left - options.sideOffset - element.width
    }
    var main = rawMain
    if (inside) {
        main = if (side.isVertical()) {
            clampTo(rawMain, anchor.top, anchor.bottom - element.height).let { clampTo(it, bounds.top, bounds.bottom - element.height) }
        } else {
            clampTo(rawMain, anchor.left, anchor.right - element.width).let { clampTo(it, bounds.left, bounds.right - element.width) }
        }
    }

    // Cross axis. `inlineEnd` is +1 when the inline direction runs toward larger coordinates.
    val horizontalCross = side.isVertical()
    val dir = if (horizontalCross && rtl) -1.0 else 1.0
    val anchorStart = if (horizontalCross) anchor.left else anchor.top
    val anchorEnd = if (horizontalCross) anchor.right else anchor.bottom
    val anchorSize = anchorEnd - anchorStart
    val elementSize = if (horizontalCross) element.width else element.height
    val physicalStartAligned = (options.align == Align.Start) != (dir < 0)
    val crossBase = when (options.align) {
        Align.Center -> anchorStart + (anchorSize - elementSize) / 2
        else -> if (physicalStartAligned) anchorStart else anchorEnd - elementSize
    }
    var cross = crossBase + options.alignOffset * dir

    val boundsStart = if (horizontalCross) bounds.left else bounds.top
    val boundsEnd = if (horizontalCross) bounds.right else bounds.bottom
    // Shifting may carry the element along the anchor but never past its far edge, so it leaves with a scrolled away anchor.
    val limitLow = anchorStart - elementSize
    val limitHigh = anchorEnd
    val onScreen = clampTo(cross, boundsStart, boundsEnd - elementSize)
    cross = clampTo(onScreen, limitLow, limitHigh)

    val x = if (horizontalCross) cross else main
    val y = if (horizontalCross) main else cross

    val sideRoom = maxOf(0.0, room(side))
    val availableWidth = if (side.isVertical()) bounds.width else sideRoom
    val availableHeight = if (side.isVertical()) sideRoom else bounds.height

    val anchorRef = when (options.align) {
        Align.Center -> anchorStart + anchorSize / 2
        else -> if (physicalStartAligned) anchorStart else anchorEnd
    }
    val alongOrigin = (anchorRef - cross).coerceIn(0.0, elementSize)
    val origin = when (side) {
        Side.Bottom -> Point(alongOrigin, 0.0)
        Side.Top -> Point(alongOrigin, element.height)
        Side.Right -> Point(0.0, alongOrigin)
        else -> Point(element.width, alongOrigin)
    }

    val anchorCenter = anchorStart + anchorSize / 2
    val arrowOffset = anchorCenter - cross
    val arrowSize = options.arrow?.let { if (horizontalCross) it.width else it.height }
    var arrowPosition: Double? = null
    var clamped = false
    if (arrowSize != null) {
        val desired = arrowOffset - arrowSize / 2
        val low = options.arrowPadding
        val high = elementSize - arrowSize - options.arrowPadding
        val placed = clampTo(desired, low, high)
        arrowPosition = placed
        clamped = placed != desired
    }

    return PositionResult(
        x = x,
        y = y,
        side = side,
        align = options.align,
        availableWidth = availableWidth,
        availableHeight = availableHeight,
        anchorWidth = anchor.width,
        anchorHeight = anchor.height,
        transformOrigin = origin,
        arrowOffset = arrowOffset,
        arrowPosition = arrowPosition,
        arrowClamped = clamped,
    )
}

/**
 * Follows an anchor like ui-sdk's `position` does while an element is open: the first placement is flagged as not
 * animating, later ones animate, and an anchor that stops rendering is reported once each time (`onAnchorHidden`).
 */
public class Positioner(private val onAnchorHidden: () -> Unit = {}) {
    private var hidden = false

    /** The last result, or null before the first placement. */
    public var result: PositionResult? = null
        private set

    /** Whether the last placement was the first one, which must not animate from a corner. */
    public var isFirstPlacement: Boolean = true
        private set

    /** Places the element and records the result. [anchor] is null (or empty with [anchorRendered] false) when the anchor stopped rendering. */
    public fun place(
        anchor: Rect?,
        element: Size,
        viewport: Rect,
        options: PositionOptions = PositionOptions(),
        rtl: Boolean = false,
        anchorRendered: Boolean = true,
    ): PositionResult? {
        if (anchor == null || !anchorRendered) {
            if (!hidden) {
                hidden = true
                onAnchorHidden()
            }
            return result
        }
        hidden = false
        isFirstPlacement = result == null
        return computePosition(anchor, element, viewport, options, rtl).also { result = it }
    }

    /** Forgets the last placement so the next one counts as a first placement (ui-sdk `place()`). */
    public fun reset() {
        result = null
        isFirstPlacement = true
        hidden = false
    }
}
