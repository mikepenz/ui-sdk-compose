package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * A transparent layer that takes every press outside [handle]'s triggers and anchor, so a press outside an open popup
 * only closes it and does not reach the element behind it (ui-sdk `modal="pointer"`). Pass it as (part of) the
 * `backdrop` of [PopupContent]; dismissal itself still follows the popup's preset. The triggers and the anchor stay
 * uncovered, so pressing them works as usual; so does [uncovered] (root coordinates), like the bar a menu belongs to.
 * [onSecondaryPress] hears a right press the layer took, with its place in root coordinates, so a context menu can move
 * there.
 */
@Composable
public fun PopupPressBlocker(
    handle: PopupHandle,
    uncovered: Rect? = null,
    onSecondaryPress: ((Offset) -> Unit)? = null,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val rects = handle.triggerBounds.values + listOfNotNull(handle.anchorElement, uncovered)
    val secondary by rememberUpdatedState(onSecondaryPress)
    val hole = rects.reduceOrNull { a, b -> Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)) }
    Layout(
        content = {
            repeat(4) {
                var position by remember { mutableStateOf(Offset.Zero) }
                Box(
                    Modifier.fillMaxSize().onGloballyPositioned { position = it.positionInRoot() }.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                    event.changes.firstOrNull()?.let { secondary?.invoke(position + it.position) }
                                }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    },
                )
            }
        },
        modifier = Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() },
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val l = hole?.let { (it.left - origin.x).roundToInt().coerceIn(0, w) } ?: 0
        val t = hole?.let { (it.top - origin.y).roundToInt().coerceIn(0, h) } ?: 0
        val r = hole?.let { (it.right - origin.x).roundToInt().coerceIn(l, w) } ?: 0
        val b = hole?.let { (it.bottom - origin.y).roundToInt().coerceIn(t, h) } ?: 0
        // Above, below, left and right of the hole.
        val areas = listOf(
            intArrayOf(0, 0, w, t),
            intArrayOf(0, b, w, h - b),
            intArrayOf(0, t, l, b - t),
            intArrayOf(r, t, w - r, b - t),
        )
        val placeables = measurables.mapIndexed { i, m -> m.measure(Constraints.fixed(areas[i][2], areas[i][3])) }
        layout(w, h) { placeables.forEachIndexed { i, p -> p.place(areas[i][0], areas[i][1]) } }
    }
}
