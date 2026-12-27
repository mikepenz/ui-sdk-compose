package com.mikepenz.uisdk.compose.interaction

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.traverseAncestors
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import com.mikepenz.uisdk.compose.keys.toPointerKind
import com.mikepenz.uisdk.core.interaction.InteractionEvent
import com.mikepenz.uisdk.core.interaction.PointerKind
import com.mikepenz.uisdk.core.interaction.PressPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long a touch has to stay down inside a scrollable container before it shows as pressed (foundation's `clickable`). */
internal expect val tapIndicationDelayMillis: Long

/** Whether something outside Compose that scrolls hosts this composition (an Android `ScrollView`, a `RecyclerView`). */
internal expect fun CompositionLocalConsumerModifierNode.isInScrollingHost(): Boolean

/** How long a tap that was over before [tapIndicationDelayMillis] shows as pressed (Android's pressed state duration). */
private const val TAP_PRESSED_MILLIS = 64L

/**
 * The traverse key of the node behind `Modifier.nestedScroll`, which every scrollable container has. Foundation's own
 * test is internal. Were the key renamed, touch presses would show at once; a test covers that.
 */
private const val NESTED_SCROLL_KEY = "androidx.compose.ui.input.nestedscroll.NestedScrollNode"

/** The pointer half of [interactionTracking]: hover and press. It consumes nothing. */
internal data class PressTrackingElement(private val state: InteractionHandle) : ModifierNodeElement<PressTrackingNode>() {
    override fun create(): PressTrackingNode = PressTrackingNode(state)

    override fun update(node: PressTrackingNode) {
        node.track(state)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "pressTracking"
        properties["state"] = state
    }
}

internal class PressTrackingNode(private var state: InteractionHandle) :
    Modifier.Node(),
    PointerInputModifierNode,
    CompositionLocalConsumerModifierNode {
    /** The pointer whose press is shown or waiting to be. */
    private var pointer: PointerId? = null

    /** A touch press that is not shown yet, and the wait for it. */
    private var waitingDown: InteractionEvent.PointerDown? = null
    private var waiting: Job? = null

    /** The end of a tap that was shorter than the wait. */
    private var releasing: Job? = null

    /** Whether this element or one inside it had consumed the current event, as opposed to one around it. */
    private var consumedHere = false

    fun track(next: InteractionHandle) {
        if (next === state) return
        abandon()
        state = next
    }

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        when (pass) {
            PointerEventPass.Initial -> observe(pointerEvent)
            PointerEventPass.Main -> consumedHere = tracked(pointerEvent)?.isConsumed == true
            // A scroll or swipe around the element claims the pointer by consuming its movement.
            PointerEventPass.Final -> if (!consumedHere && tracked(pointerEvent)?.isMoveTaken() == true) takeAway()
        }
    }

    private fun tracked(event: PointerEvent): PointerInputChange? = pointer?.let { id -> event.changes.firstOrNull { it.id == id } }

    private fun PointerInputChange.isMoveTaken(): Boolean = isConsumed && pressed && previousPressed

    private fun observe(event: PointerEvent) {
        val change = event.changes.firstOrNull()
        val kind = change?.type?.toPointerKind() ?: PointerKind.Mouse
        if (tracked(event)?.isMoveTaken() == true) takeAway()
        when (event.type) {
            PointerEventType.Enter -> state.send(InteractionEvent.PointerEnter(kind))
            // A finger leaves as it lifts, which must not cut a quick tap short: touch never hovers.
            PointerEventType.Exit -> if (kind != PointerKind.Touch || releasing?.isActive != true) {
                drop()
                state.send(InteractionEvent.PointerExit(kind))
            }
            PointerEventType.Press -> press(event.changes.firstOrNull { it.changedToDownIgnoreConsumed() } ?: change, kind)
            PointerEventType.Release -> release(kind)
        }
    }

    private fun press(change: PointerInputChange?, kind: PointerKind) {
        // Something around the element took the down itself: a touch that stops a fling.
        if (change?.isConsumed == true) return
        finishTap()
        drop()
        pointer = change?.id
        val down = InteractionEvent.PointerDown(kind, change?.position?.let { PressPoint(it.x, it.y) })
        if (kind == PointerKind.Touch && isScrollable()) {
            waitingDown = down
            waiting = coroutineScope.launch {
                delay(tapIndicationDelayMillis)
                drop()
                state.send(down)
            }
        } else {
            state.send(down)
        }
    }

    private fun release(kind: PointerKind) {
        pointer = null
        val tap = waitingDown
        drop()
        if (tap == null) {
            state.send(InteractionEvent.PointerUp(kind))
            return
        }
        state.send(tap)
        releasing = coroutineScope.launch {
            delay(TAP_PRESSED_MILLIS)
            releasing = null
            state.send(InteractionEvent.PointerUp(kind))
        }
    }

    /** Forgets a press that is still waiting. */
    private fun drop() {
        waiting?.cancel()
        waiting = null
        waitingDown = null
    }

    /** Ends a quick tap's pressed time early. */
    private fun finishTap() {
        val job = releasing ?: return
        releasing = null
        job.cancel()
        state.send(InteractionEvent.PointerUp(PointerKind.Touch))
    }

    private fun takeAway() {
        pointer = null
        if (waitingDown != null) drop() else state.send(InteractionEvent.PointerCancel)
    }

    /** Leaves no press of this element's behind in [state]. */
    private fun abandon() {
        val shown = (pointer != null && waitingDown == null) || releasing != null
        pointer = null
        drop()
        releasing?.cancel()
        releasing = null
        if (shown) state.send(InteractionEvent.PointerCancel)
    }

    override fun onCancelPointerInput() {
        if (pointer != null) takeAway()
    }

    override fun onDetach() {
        abandon()
    }

    private fun isScrollable(): Boolean {
        var scrollable = false
        traverseAncestors(NESTED_SCROLL_KEY) {
            scrollable = true
            false
        }
        return scrollable || isInScrollingHost()
    }
}
