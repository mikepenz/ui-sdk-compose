package com.mikepenz.uisdk.compose.drag

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.mikepenz.uisdk.compose.keys.toPointerKind
import com.mikepenz.uisdk.compose.layer.LayerHost
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.layer.bindEscape
import com.mikepenz.uisdk.compose.layer.toGestureKind
import com.mikepenz.uisdk.compose.number.awaitSliderPress
import com.mikepenz.uisdk.core.drag.DragOptions
import com.mikepenz.uisdk.core.drag.DragSession
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.drag.PointerSample
import com.mikepenz.uisdk.core.drag.bindDrag
import com.mikepenz.uisdk.core.interaction.PointerKind

/** Tracks the element's coordinates so pointer positions can be reported in root (window) coordinates. */
internal class PointerFrame {
    var coordinates: LayoutCoordinates? = null

    fun toRoot(local: Offset): Offset = coordinates?.takeIf { it.isAttached }?.localToRoot(local) ?: local

    fun origin(): Offset = coordinates?.takeIf { it.isAttached }?.positionInRoot() ?: Offset.Zero
}

internal fun Modifier.trackFrame(frame: PointerFrame): Modifier = onGloballyPositioned { frame.coordinates = it }

private fun PointerEvent.button(): Int = when {
    buttons.isTertiaryPressed -> 1
    buttons.isSecondaryPressed -> 2
    else -> 0
}

internal fun PointerEvent.toInput(change: PointerInputChange, frame: PointerFrame, downConsumed: Boolean = false): PointerInput {
    val root = frame.toRoot(change.position)
    return PointerInput(
        x = root.x.toDouble(),
        y = root.y.toDouble(),
        pointerId = change.id.value.toInt(),
        kind = change.type.toGestureKind(),
        timeStamp = change.uptimeMillis.toDouble(),
        button = button(),
        shift = keyboardModifiers.isShiftPressed,
        alt = keyboardModifiers.isAltPressed,
        ctrl = keyboardModifiers.isCtrlPressed,
        meta = keyboardModifiers.isMetaPressed,
        defaultPrevented = downConsumed,
    )
}

/**
 * Runs one pointer gesture at a time: waits for a press (initial pass, so inner handlers see consumed events once the
 * drag started), asks [begin] for the core [DragSession] and feeds it every event of that pointer. After the session
 * started, its events are consumed so scrolling parents and clickable children let go. Escape cancels through [host].
 *
 * With [deferTouch] a finger or pen may be scrolling: [begin] runs, with the down, only once it goes past the touch slop
 * (either way) or lifts from a tap, see [awaitSliderPress]. A mouse is as without.
 */
internal suspend fun androidx.compose.ui.input.pointer.PointerInputScope.sessionGestures(
    frame: PointerFrame,
    host: LayerHost?,
    begin: (PointerInput) -> DragSession?,
    afterEvent: () -> Unit = {},
    deferTouch: Boolean = false,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val input = currentEvent.toInput(down, frame, down.isConsumed)
        val deferred = deferTouch && down.type.toPointerKind() != PointerKind.Mouse
        // The change that made the press the element's, still to be fed to the session.
        var claim = if (deferred) awaitSliderPress(down) { null }?.second ?: return@awaitEachGesture else null
        val session = begin(input) ?: return@awaitEachGesture
        afterEvent()
        var leave: (() -> Unit)? = null
        try {
            while (session.isActive) {
                val claimed = claim
                claim = null
                val event = if (claimed != null) currentEvent else awaitPointerEvent(PointerEventPass.Initial)
                val change = claimed ?: event.changes.firstOrNull { it.id == down.id } ?: break
                val next = event.toInput(change, frame)
                // As a slider does, a finger or pen that is taken away mid-drag ends it like a lift.
                if (if (deferred) change.changedToUpIgnoreConsumed() else change.changedToUp()) {
                    session.up(next)
                    if (session.hasStarted || deferred) change.consume()
                    afterEvent()
                    break
                }
                session.move(next)
                if (session.hasStarted) {
                    change.consume()
                    if (leave == null && host != null) leave = host.bindEscape { session.escape(); afterEvent() }
                }
                afterEvent()
            }
        } finally {
            if (session.isActive) {
                session.cancel()
                afterEvent()
            }
            leave?.invoke()
        }
    }
}

/**
 * Makes this element a drag source (ui-sdk `bindDrag`): a primary-button press follows the pointer through core
 * [bindDrag]. [onStart] runs once on the first move past [threshold] pixels (return false to stop following), [onMove]
 * with the latest [PointerSample] in root coordinates, [onEnd] when the pointer lifts or the drag is canceled (Escape
 * through the nearest `PopupHost`, a lost pointer). Once started the gesture's events are consumed, so a scrolling
 * parent doesn't also scroll and an inner clickable doesn't also click.
 */
public fun Modifier.dragSource(
    disabled: Boolean = false,
    threshold: Double = com.mikepenz.uisdk.core.drag.dragThreshold,
    cancelOnEscape: Boolean = true,
    onStart: (PointerInput) -> Boolean = { true },
    onMove: (PointerSample) -> Unit = {},
    onEnd: (PointerInput, Boolean) -> Unit = { _, _ -> },
): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    val latestStart by rememberUpdatedState(onStart)
    val latestMove by rememberUpdatedState(onMove)
    val latestEnd by rememberUpdatedState(onEnd)
    Modifier
        .trackFrame(frame)
        .then(
            if (!disabled) {
                Modifier.pointerInput(host, threshold, cancelOnEscape) {
                    sessionGestures(frame, host, begin = { down ->
                        if (down.button != 0 || down.defaultPrevented) {
                            null
                        } else {
                            bindDrag(
                                down,
                                DragOptions(
                                    threshold = threshold,
                                    cancelOnEscape = cancelOnEscape,
                                    onStart = { latestStart(it) },
                                    onMove = { latestMove(it) },
                                    onEnd = { e, canceled -> latestEnd(e, canceled) },
                                ),
                            )
                        }
                    })
                }
            } else {
                Modifier
            },
        )
}
