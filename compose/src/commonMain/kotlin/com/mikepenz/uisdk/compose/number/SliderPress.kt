package com.mikepenz.uisdk.compose.number

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import com.mikepenz.uisdk.compose.keys.toPointerKind
import com.mikepenz.uisdk.core.interaction.PointerKind
import kotlin.math.abs

/**
 * Waits for the press a slider takes. A mouse press is taken as it goes down. A finger or pen may be scrolling, so it is
 * waited for, consuming nothing, until it goes past the touch slop along [axis] (either way when `null`) or lifts from a
 * tap. Returns the press and the change to take it with, still pressed for a drag and lifted for a tap, or `null` when
 * it is not the slider's: it stopped a fling, something around took it, or it went astray and lifted.
 */
internal suspend fun AwaitPointerEventScope.awaitSliderPress(axis: () -> Orientation?): Pair<PointerInputChange, PointerInputChange>? =
    awaitSliderPress(awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial), axis)

/** [awaitSliderPress] for a [first] down the caller has just awaited itself, in the initial pass. */
internal suspend fun AwaitPointerEventScope.awaitSliderPress(
    first: PointerInputChange,
    axis: () -> Orientation?,
): Pair<PointerInputChange, PointerInputChange>? {
    // Something around the element has the down already in the initial pass: a list stopping its fling.
    val taken = first.isConsumed
    val down = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.id == first.id } ?: return null
    if (down.type.toPointerKind() == PointerKind.Mouse) return down to down
    if (taken) return null
    var strayed = false
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.id == down.id } ?: return null
        // A consumed release is how a canceled pointer arrives (a scrolling host view).
        if (change.isConsumed) return null
        val moved = change.position - down.position
        val far = moved.getDistance() > viewConfiguration.touchSlop
        if (change.changedToUpIgnoreConsumed()) return if (strayed || far) null else down to change
        val along = when (axis()) {
            Orientation.Horizontal -> abs(moved.x)
            Orientation.Vertical -> abs(moved.y)
            null -> moved.getDistance()
        }
        if (along > viewConfiguration.touchSlop) return down to change
        if (far) strayed = true
        // A scroll around the element claims the pointer after the element has seen the event.
        val after = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: return null
        if (after.isConsumed) return null
    }
}
