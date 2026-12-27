package com.mikepenz.uisdk.components.drawer

import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Velocity
import com.mikepenz.uisdk.compose.keys.toChangeSource
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.gesture.VelocityTracker
import kotlinx.coroutines.delay

/** What moves a [Drawer]'s sheet (ui-sdk `driver`). */
public enum class DrawerDriver {
    /** A drag with any pointer moves the sheet. */
    Pointer,

    /**
     * The sheet moves like a scrollable that snaps: finger and pen drags with the platform's fling, the wheel and the
     * trackpad. Bottom drawers only; another edge falls back to [Pointer].
     */
    ScrollSnap,

    /** [ScrollSnap] for a bottom drawer opened by touch, without `modalAbove` and with `expandOnScroll`; else [Pointer]. */
    Auto,
}

/** How long the wheel has to be quiet before the sheet settles. */
private const val WHEEL_SETTLE_MS = 150L

/** What the pointers on the sheet are doing. */
private class Pointers(private val drawer: DrawerContext) {
    /** A finger or pen is down on the sheet. */
    var touching = false

    /** The last input was the wheel, which has no release. */
    var wheel = false

    /** What the settle reports. */
    var source = ChangeSource.Touch

    /** Counts wheel steps, to tell when it stops. */
    var steps by mutableIntStateOf(0)

    /** Moves the sheet by [closing] px toward its edge. */
    fun move(closing: Double) {
        drawer.grab()
        drawer.dragClose += closing
        if (wheel) steps++
    }
}

/**
 * The gestures of the sheet: the [DrawerContext.driver]'s drag, the hand over from scrollable content (ui-sdk
 * `expandOnScroll`) and, after a gesture, the settle of [DrawerContext.release].
 */
internal fun Modifier.drawerGestures(drawer: DrawerContext): Modifier = composed {
    val pointers = remember(drawer) { Pointers(drawer) }
    LaunchedEffect(pointers, pointers.steps) {
        if (pointers.steps == 0) return@LaunchedEffect
        delay(WHEEL_SETTLE_MS)
        if (pointers.wheel) drawer.release(0.0, completed = true, pointers.source)
    }
    val connection = remember(pointers) { ScrollHandOver(drawer, pointers) }
    val scrolls = drawer.driver == DrawerDriver.ScrollSnap
    val drag = if (scrolls) Modifier.scrollSnap(drawer, pointers) else Modifier.pointerDrag(drawer)
    pointerInput(pointers) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Scroll) {
                    pointers.wheel = true
                    pointers.source = ChangeSource.Mouse
                } else {
                    val down = event.changes.firstOrNull { it.pressed }
                    pointers.touching = down != null && down.type != PointerType.Mouse
                    if (event.type == PointerEventType.Press && down != null) {
                        pointers.wheel = false
                        pointers.source = down.type.toChangeSource()
                    }
                }
            }
        }
    }
        .then(drag)
        // Inside the drag, so that content hands over here before anything outside takes it.
        .nestedScroll(connection)
}

/** ui-sdk's scroll-snap driver: a scrollable whose fling is the sheet's release. */
private fun Modifier.scrollSnap(drawer: DrawerContext, pointers: Pointers): Modifier = composed {
    val state = rememberScrollableState { delta ->
        pointers.move(delta.toDouble())
        delta
    }
    val fling = remember(drawer, pointers) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                if (!pointers.wheel) drawer.release(-initialVelocity / 1000.0, completed = true, pointers.source)
                return 0f
            }
        }
    }
    scrollable(state, Orientation.Vertical, flingBehavior = fling)
}

/** ui-sdk's pointer driver: a drag along the drawer's axis, after the platform's touch slop. */
private fun Modifier.pointerDrag(drawer: DrawerContext): Modifier = composed {
    val frame = remember(drawer) { arrayOfNulls<LayoutCoordinates>(1) }
    onGloballyPositioned { frame[0] = it }.pointerInput(drawer) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val vertical = drawer.vertical
            val sign = drawer.edge.closeSign()

            // In root coordinates: the sheet moves under the pointer.
            fun axis(change: PointerInputChange): Double {
                val root = frame[0]?.takeIf { it.isAttached }?.localToRoot(change.position) ?: change.position
                return (if (vertical) root.y else root.x).toDouble()
            }
            val tracker = VelocityTracker(horizon = drawer.physics.velocityHorizon)
            val start = axis(down)
            tracker.add(down.uptimeMillis.toDouble(), 0.0)
            val slop = if (vertical) {
                awaitVerticalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
            } else {
                awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
            } ?: return@awaitEachGesture
            drawer.grab()
            var last = slop
            val onDrag: (PointerInputChange) -> Unit = { change ->
                val moved = (axis(change) - start) * sign
                tracker.add(change.uptimeMillis.toDouble(), -moved)
                drawer.dragClose = moved
                change.consume()
                last = change
            }
            var completed = false
            try {
                onDrag(slop)
                completed = if (vertical) verticalDrag(slop.id, onDrag) else horizontalDrag(slop.id, onDrag)
            } finally {
                val velocity = if (completed) tracker.velocity(last.uptimeMillis.toDouble()) else 0.0
                drawer.release(velocity, completed, down.type.toChangeSource())
            }
        }
    }
}

/** +1 when the drawer closes by moving toward positive x/y, -1 toward negative. */
private fun DrawerEdge.closeSign(): Double = when (this) {
    DrawerEdge.Bottom, DrawerEdge.Right -> 1.0
    DrawerEdge.Top, DrawerEdge.Left -> -1.0
}

/**
 * What scrollable content in the sheet leaves to the drawer: toward a larger snap point the sheet grows first
 * (`expandOnScroll`), and what the content cannot scroll toward closing moves the sheet. The pointer driver takes this from
 * fingers and pens only, so a wheel scrolls the content and nothing else.
 */
private class ScrollHandOver(private val drawer: DrawerContext, private val pointers: Pointers) : NestedScrollConnection {
    private fun takes(source: NestedScrollSource): Boolean =
        source == NestedScrollSource.UserInput && (pointers.touching || drawer.driver == DrawerDriver.ScrollSnap)

    private fun closing(x: Float, y: Float): Double = (if (drawer.vertical) y else x) * drawer.edge.closeSign()

    private fun offset(closing: Double): Offset {
        val value = (closing * drawer.edge.closeSign()).toFloat()
        return if (drawer.vertical) Offset(0f, value) else Offset(value, 0f)
    }

    private val largest: Double get() = drawer.sizes.maxOrNull() ?: drawer.full

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!drawer.expandOnScroll || !takes(source)) return Offset.Zero
        val opening = -closing(available.x, available.y)
        val room = largest - drawer.visible
        if (opening <= 0.0 || room < 0.5) return Offset.Zero
        val taken = minOf(opening, room)
        pointers.move(-taken)
        return offset(-taken)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (!takes(source)) return Offset.Zero
        val left = closing(available.x, available.y)
        if (left <= 0.0) return Offset.Zero
        pointers.move(left)
        return offset(left)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!drawer.dragging || pointers.wheel) return Velocity.Zero
        // A sheet that is fully grown leaves the momentum to the content.
        val grown = drawer.visible >= largest - 0.5
        drawer.release(-closing(available.x, available.y) / 1000.0, completed = true, pointers.source)
        return if (grown) Velocity.Zero else available
    }
}
