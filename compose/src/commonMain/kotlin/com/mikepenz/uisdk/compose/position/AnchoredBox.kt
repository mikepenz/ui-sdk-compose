package com.mikepenz.uisdk.compose.position

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.mikepenz.uisdk.core.geometry.Size
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.PositionOptions
import com.mikepenz.uisdk.core.position.PositionResult
import com.mikepenz.uisdk.core.position.Side
import com.mikepenz.uisdk.core.position.computePosition
import kotlin.math.roundToInt
import com.mikepenz.uisdk.core.geometry.Rect as CoreRect

/**
 * Places [content] beside [anchor] inside this box (ui-sdk `position`): on [side], flipped to the opposite side when that
 * overflows less, then shifted along the anchor to stay inside the box minus [collisionPadding]; the arrow (when
 * [arrowSize] is set) is reported in [onPlaced] as `arrowPosition`/`arrowOffset`. [anchor] is a rectangle in root (window)
 * pixels, null hides the content. This is the layout used by `PopupContent`, available for custom overlays; the box
 * fills the space it is given, so give it the size of the area the content may use.
 *
 * [onPlaced] receives every placement (root coordinates: `x`, `y`, the chosen `side`, `availableWidth`/`availableHeight`,
 * anchor size, transform origin, arrow geometry). [onAnchorHidden] runs once each time the anchor has scrolled or
 * moved wholly out of the box, the usual moment to close what hangs on it (ui-sdk `onAnchorHidden`).
 */
@Composable
public fun AnchoredBox(
    anchor: Rect?,
    modifier: Modifier = Modifier,
    side: Side = Side.Bottom,
    align: Align = Align.Center,
    sideOffset: Dp = 4.dp,
    alignOffset: Dp = 0.dp,
    collisionPadding: Dp = 8.dp,
    arrowSize: DpSize? = null,
    arrowPadding: Dp = 6.dp,
    onPlaced: (PositionResult) -> Unit = {},
    onAnchorHidden: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    val latestAnchor by rememberUpdatedState(anchor)
    val latestHidden by rememberUpdatedState(onAnchorHidden)
    if (onAnchorHidden != null) {
        LaunchedEffect(Unit) {
            snapshotFlow {
                val a = latestAnchor
                val view = Rect(origin, area.toSize())
                a != null &&
                    area != IntSize.Zero &&
                    (a.right < view.left || a.left > view.right || a.bottom < view.top || a.top > view.bottom)
            }.collect { hidden -> if (hidden) latestHidden?.invoke() }
        }
    }
    Layout(
        content = content,
        modifier = modifier.onGloballyPositioned {
            origin = it.positionInRoot()
            area = it.size
        },
    ) { measurables, constraints ->
        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
        val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
        val placeable = measurables.firstOrNull()?.measure(Constraints(0, maxW, 0, maxH))
        layout(maxW, maxH) {
            if (placeable == null || anchor == null) return@layout
            val viewport = CoreRect(origin.x.toDouble(), origin.y.toDouble(), (origin.x + maxW).toDouble(), (origin.y + maxH).toDouble())
            val options = PositionOptions(
                side = side,
                align = align,
                sideOffset = sideOffset.toPx().toDouble(),
                alignOffset = alignOffset.toPx().toDouble(),
                collisionPadding = collisionPadding.toPx().toDouble(),
                arrow = arrowSize?.let { Size(it.width.toPx().toDouble(), it.height.toPx().toDouble()) },
                arrowPadding = arrowPadding.toPx().toDouble(),
            )
            val result = computePosition(
                anchor = CoreRect(anchor.left.toDouble(), anchor.top.toDouble(), anchor.right.toDouble(), anchor.bottom.toDouble()),
                element = Size(placeable.width.toDouble(), placeable.height.toDouble()),
                viewport = viewport,
                options = options,
                rtl = layoutDirection == LayoutDirection.Rtl,
            )
            onPlaced(result)
            placeable.place((result.x - origin.x).roundToInt(), (result.y - origin.y).roundToInt())
        }
    }
}
