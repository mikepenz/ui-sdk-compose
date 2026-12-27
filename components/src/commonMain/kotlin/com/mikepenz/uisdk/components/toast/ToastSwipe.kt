package com.mikepenz.uisdk.components.toast

import com.mikepenz.uisdk.core.InternalUiSdkApi
import com.mikepenz.uisdk.core.position.Align
import kotlin.math.abs

/** The direction a toast was swiped in (`data-swipe-direction`). */
public enum class ToastSwipeDirection { Up, Down, Left, Right }

/** Where a toast region sits vertically (ui-sdk `side`). */
public enum class ToastSide { Top, Bottom }

/** The least distance (px) a swipe must travel to dismiss, whatever the toast's size. */
@InternalUiSdkApi
public const val TOAST_SWIPE_MIN_DISTANCE: Double = 40.0

/** The share of the toast's size along the swipe a drag must cover to dismiss. */
@InternalUiSdkApi
public const val TOAST_SWIPE_FRACTION: Double = 0.35

/** The release speed (px/ms) from which a short flick dismisses. */
@InternalUiSdkApi
public const val TOAST_SWIPE_FLICK_VELOCITY: Double = 0.5

/** The directions that dismiss a toast of a region on [side] aligned at [align]: toward the side and toward an aligned edge. */
public fun dismissingDirections(side: ToastSide, align: Align, rtl: Boolean): Set<ToastSwipeDirection> {
    val vertical = if (side == ToastSide.Top) ToastSwipeDirection.Up else ToastSwipeDirection.Down
    val startIsLeft = !rtl
    val horizontal = when (align) {
        Align.Center -> null
        Align.Start -> if (startIsLeft) ToastSwipeDirection.Left else ToastSwipeDirection.Right
        Align.End -> if (startIsLeft) ToastSwipeDirection.Right else ToastSwipeDirection.Left
    }
    return setOfNotNull(vertical, horizontal)
}

/**
 * Decides whether a swipe that moved ([dx], [dy]) px with release velocity ([vx], [vy]) px/ms dismisses a toast of size
 * ([width], [height]): only toward a direction of [dismissingDirections] (swiping away from the side never dismisses), and
 * only when it traveled far enough ([TOAST_SWIPE_FRACTION] of the toast, at least [TOAST_SWIPE_MIN_DISTANCE]) or was a
 * flick. Returns the direction, or null for a swipe that snaps back.
 */
public fun resolveToastSwipe(
    dx: Double,
    dy: Double,
    vx: Double,
    vy: Double,
    width: Double,
    height: Double,
    side: ToastSide,
    align: Align,
    rtl: Boolean,
): ToastSwipeDirection? {
    val allowed = dismissingDirections(side, align, rtl)
    var best: ToastSwipeDirection? = null
    var bestScore = 0.0
    for (direction in allowed) {
        val (distance, velocity, size) = when (direction) {
            ToastSwipeDirection.Up -> Triple(-dy, -vy, height)
            ToastSwipeDirection.Down -> Triple(dy, vy, height)
            ToastSwipeDirection.Left -> Triple(-dx, -vx, width)
            ToastSwipeDirection.Right -> Triple(dx, vx, width)
        }
        val far = distance >= maxOf(TOAST_SWIPE_MIN_DISTANCE, TOAST_SWIPE_FRACTION * size)
        val flick = velocity >= TOAST_SWIPE_FLICK_VELOCITY && distance >= 10.0
        if ((far || flick) && abs(distance) > bestScore) {
            best = direction
            bestScore = abs(distance)
        }
    }
    return best
}
