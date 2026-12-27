package com.mikepenz.uisdk.components.roving

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/** The direction of the last selection change as seen on screen (ui-sdk `data-activation-direction`). */
public enum class ActivationDirection { None, Left, Right, Up, Down }

/**
 * Position and size of the selected item inside its container, in pixels (ui-sdk `--active-tab-*` /
 * `--segmented-control-indicator-*` variables): [left]/[top] are distances from the container's left/top edge,
 * [right]/[bottom] from its right/bottom edge.
 */
@Immutable
public data class IndicatorBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val width: Int,
    val height: Int,
)

/** Remembers the direction between successive selected indexes; deterministic for a given index sequence. */
internal class DirectionTracker {
    private var last = -1
    var direction: ActivationDirection = ActivationDirection.None
        private set

    fun update(index: Int, vertical: Boolean, rtl: Boolean): ActivationDirection {
        if (index != last) {
            if (last >= 0 && index >= 0) {
                direction = when {
                    vertical -> if (index > last) ActivationDirection.Down else ActivationDirection.Up
                    (index > last) != rtl -> ActivationDirection.Right
                    else -> ActivationDirection.Left
                }
            }
            last = index
        }
        return direction
    }
}

/** Bounds of [entry] relative to [root] (both in root coordinates), or `null` while unplaced. */
internal fun indicatorBounds(root: Rect?, entry: ItemEntry?): IndicatorBounds? {
    val b = entry?.bounds ?: return null
    val r = root ?: return null
    val left = (b.left - r.left).toInt()
    val top = (b.top - r.top).toInt()
    val width = b.width.toInt()
    val height = b.height.toInt()
    return IndicatorBounds(left, top, (r.width - (left + width)).toInt(), (r.height - (top + height)).toInt(), width, height)
}

/**
 * Places an element at [bounds] inside its parent without taking layout space (an overlay): it is measured at the
 * item's size, reports a zero size and is positioned at the item's offset. Without bounds nothing is shown.
 *
 * [container] is the element the bounds are relative to. With it the overlay is placed right wherever it lies inside,
 * such as in content that the app's own element of the container pads.
 */
internal fun Modifier.indicatorPlacement(
    bounds: IndicatorBounds?,
    container: () -> LayoutCoordinates? = { null },
): Modifier = layout { measurable, _ ->
    if (bounds == null) {
        layout(0, 0) {}
    } else {
        val placeable = measurable.measure(Constraints.fixed(bounds.width.coerceAtLeast(0), bounds.height.coerceAtLeast(0)))
        layout(0, 0) {
            val inside = container()?.takeIf { it.isAttached }?.let { outer -> coordinates?.let { outer.localPositionOf(it, Offset.Zero) } }
                ?: Offset.Zero
            placeable.place(bounds.left - inside.x.roundToInt(), bounds.top - inside.y.roundToInt())
        }
    }
}
