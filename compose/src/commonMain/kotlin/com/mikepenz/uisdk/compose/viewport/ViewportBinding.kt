package com.mikepenz.uisdk.compose.viewport

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.mikepenz.uisdk.compose.drag.PointerFrame
import com.mikepenz.uisdk.compose.drag.sessionGestures
import com.mikepenz.uisdk.compose.drag.toCore
import com.mikepenz.uisdk.compose.drag.toKeyInput
import com.mikepenz.uisdk.compose.drag.trackFrame
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.move.Observable
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.geometry.Insets
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.platform.Politeness
import com.mikepenz.uisdk.core.viewport.FitOptions
import com.mikepenz.uisdk.core.viewport.Viewport
import com.mikepenz.uisdk.core.viewport.ViewportOptions
import com.mikepenz.uisdk.core.viewport.ViewportOrigin
import com.mikepenz.uisdk.core.viewport.ViewportReason
import com.mikepenz.uisdk.core.viewport.ViewportState
import com.mikepenz.uisdk.core.viewport.WheelInput
import com.mikepenz.uisdk.core.viewport.createViewport
import kotlin.math.abs
import kotlin.math.round

/**
 * The Compose side of ui-sdk `createViewport`: pan and zoom of a surface bigger than its frame, by wheel, trackpad
 * pinch (Ctrl/Meta+wheel), drag, two-finger pinch and the `+`/`-`/`0` keys. [viewport] is observable; place the content
 * with [viewportTransform]. Apply [viewport] (the Modifier) to the frame.
 */
@Stable
public class ViewportHandle internal constructor() {
    internal lateinit var core: ViewportState
    private val obs = Observable()
    internal val itemBounds = mutableMapOf<Any, androidx.compose.ui.geometry.Rect>()
    internal var dragAtRest: () -> Boolean = { true }

    internal fun touch() = obs.touch()

    internal fun sync() = obs.touchIfChanged { listOf(core.viewport, core.isPanning, core.frame.width, core.frame.height) }

    internal fun <T> track(block: () -> T): T = obs.track(block)

    private fun <T> observe(block: () -> T): T = obs.observe(block)

    /** The pan (screen pixels) and zoom now. Observable. */
    public val viewport: Viewport get() = observe { core.viewport }

    /** Whether a drag pans or Space is held (`data-panning`). Observable. */
    public val isPanning: Boolean get() = observe { core.isPanning }

    /** Whether the zoom is at the smallest of its range. Observable. */
    public val atRest: Boolean get() = observe { core.atRest }

    /** Moves straight to a position and zoom. */
    public fun setViewport(next: Viewport): Boolean = track { core.setViewport(next) }

    /** Pans by screen pixels. */
    public fun panBy(dx: Double, dy: Double): Boolean = track { core.panBy(dx, dy) }

    /** Zooms to a scale around a root point or the frame's center. */
    public fun zoomTo(zoom: Double, at: Offset? = null): Boolean = track { core.zoomTo(zoom, at?.let { Point(it.x.toDouble(), it.y.toDouble()) }) }

    /** Zooms by a factor around a root point or the frame's center. */
    public fun zoomBy(factor: Double, at: Offset? = null): Boolean = track { core.zoomBy(factor, at?.let { Point(it.x.toDouble(), it.y.toDouble()) }) }

    /** Shows [rect] (surface units) whole and centered. */
    public fun fit(rect: Rect, options: FitOptions = FitOptions()): Boolean = track { core.fit(rect, options) }

    /** Pans the least distance that brings [rect] (surface units) into view. */
    public fun reveal(rect: Rect, padding: Insets = Insets.Zero): Boolean = track { core.reveal(rect, padding) }

    /** Converts a root-coordinates point to surface units. */
    public fun toCanvas(rootX: Double, rootY: Double): Point = core.toCanvas(rootX, rootY)

    /** Converts a surface point to root coordinates. */
    public fun toScreen(point: Point): Point = core.toScreen(point)

    /** The part of the surface in view, in surface units. Observable. */
    public fun visible(): Rect = observe { core.visible() }
}

/**
 * Creates the viewport behavior (ui-sdk `createViewport`). Controlled when [value] is non-null: [onValueChange]
 * receives the requested viewport and the reason (`drag`, `wheel`, `pinch`, `zoom-key`, `focus-in`, `imperative`, and
 * `resize` under [coverFrame]) and returns the viewport to keep (adjusted to keep the surface in the frame) or null to
 * refuse. Zoom is limited to [minZoom]..[maxZoom] (a new range applies from the next change); zoom keys are announced as
 * "Zoom 125%" through [announce]. [message] words the announcement and defaults to
 * [com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings.zoom], which also words the frame's state text.
 *
 * [origin], [coverFrame], [wheelPans] and [dragAtRest] are those of [ViewportOptions]. A surface the size of its frame,
 * inside a page that scrolls, takes `minZoom = 1.0`, `origin = ViewportOrigin.Center`, `coverFrame = true`,
 * `wheelPans = false` and `dragAtRest = false`.
 */
@Composable
public fun rememberViewport(
    value: Viewport? = null,
    defaultValue: Viewport = Viewport(),
    onValueChange: ((Viewport, ChangeDetails<ViewportReason>) -> Viewport?)? = null,
    minZoom: Double = 0.1,
    maxZoom: Double = 4.0,
    message: (Double) -> String = zoomMessage(LocalScreenReaderStrings.current),
    announce: ((String) -> Unit)? = null,
    origin: ViewportOrigin = ViewportOrigin.TopLeft,
    coverFrame: Boolean = false,
    wheelPans: Boolean = true,
    dragAtRest: Boolean = true,
): ViewportHandle {
    val announcer = LocalAnnouncer.current
    val latestChange by rememberUpdatedState(onValueChange)
    val latestMinZoom by rememberUpdatedState(minZoom)
    val latestMaxZoom by rememberUpdatedState(maxZoom)
    val latestOrigin by rememberUpdatedState(origin)
    val latestCoverFrame by rememberUpdatedState(coverFrame)
    val latestWheelPans by rememberUpdatedState(wheelPans)
    val latestDragAtRest by rememberUpdatedState(dragAtRest)
    val latestMessage by rememberUpdatedState(message)
    val latestAnnounce by rememberUpdatedState(announce ?: announcer?.let { a -> { text: String -> a.announce(text, Politeness.Assertive); Unit } })
    val handle = remember {
        val created = ViewportHandle()
        created.dragAtRest = { latestDragAtRest }
        created.core = createViewport(
            value ?: defaultValue,
            ViewportOptions(
                set = { next, details ->
                    val kept = latestChange?.invoke(next, details) ?: if (latestChange == null) next else null
                    kept?.also { created.touch() }
                },
                minZoom = { latestMinZoom },
                maxZoom = { latestMaxZoom },
                message = { latestMessage(it) },
                announce = { text -> latestAnnounce?.invoke(text) },
                origin = { latestOrigin },
                coverFrame = { latestCoverFrame },
                wheelPans = { latestWheelPans },
                dragAtRest = { latestDragAtRest },
            ),
        )
        created
    }
    if (value != null) {
        SideEffect { if (handle.core.viewport != value) handle.track { handle.core.setViewport(value) } }
    }
    DisposableEffect(handle) { onDispose { handle.core.dispose() } }
    return handle
}

/**
 * Makes this element the frame of [handle] (ui-sdk `viewport.frame`):
 * - **Wheel/trackpad**: the wheel pans (not with `wheelPans` false); with Ctrl or Command it zooms toward the pointer
 *   (consumed).
 * - **Drag**: a primary press on empty space pans (a press on a [viewportItem] doesn't), the middle button pans from anywhere;
 *   once started the events are consumed so an item underneath doesn't also receive them. With `dragAtRest` false no drag
 *   is taken at the smallest zoom, and above it a drag pans once past the touch slop.
 * - **Pinch**: two fingers zoom toward their midpoint and pan with it.
 * - **Keys** while focused: `+`/`=` zoom in, `-` out, `0` back to 100% (announced); the frame is focusable.
 * Semantics carry the zoom as `stateDescription`, worded by
 * [com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings.zoom].
 *
 * The `wheelPans` and `dragAtRest` of [rememberViewport] say what the frame leaves to the content around it at any zoom
 * and at its smallest zoom. [passAtRest] is narrower and is about 100%: with it, a frame at 100% zoom does not take what
 * would scroll the content around it: a wheel without Ctrl or Command and a one-finger (touch or pen) drag are left
 * alone, so a surface embedded in a scrolling page does not trap the page. Pinch, Ctrl/Command+wheel, mouse drags and the
 * zoom keys stay (a mouse drag scrolls no Compose content, so it takes nothing from the page), and once zoomed in or out
 * everything does.
 */
public fun Modifier.viewport(handle: ViewportHandle, disabled: Boolean = false, passAtRest: Boolean = false): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    val zoomText = LocalScreenReaderStrings.current.zoom(percent(handle.viewport.zoom))
    Modifier
        .trackFrame(frame)
        .onGloballyPositioned {
            // Unclipped: a frame partly scrolled out of its parent keeps its size and origin.
            handle.core.setFrame(it.findRootCoordinates().localBoundingBoxOf(it, clipBounds = false).toCore())
            handle.sync()
        }
        .pointerInput(handle, !disabled, passAtRest) {
            if (disabled) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type != PointerEventType.Scroll) continue
                    val zooms = event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isMetaPressed
                    if (passAtRest && handle.atFullSize && !zooms) continue
                    val change = event.changes.firstOrNull() ?: continue
                    val root = frame.toRoot(change.position)
                    // Compose reports the wheel in "lines"; ui-sdk's deltas are pixels.
                    val delta = change.scrollDelta * WHEEL_PIXELS
                    val moved = handle.track {
                        handle.core.wheel(
                            WheelInput(
                                deltaX = delta.x.toDouble(),
                                deltaY = delta.y.toDouble(),
                                clientX = root.x.toDouble(),
                                clientY = root.y.toDouble(),
                                ctrl = event.keyboardModifiers.isCtrlPressed,
                                meta = event.keyboardModifiers.isMetaPressed,
                            ),
                        )
                    }
                    if (moved) change.consume()
                }
            }
        }
        .pointerInput(handle, host, !disabled, passAtRest) {
            if (disabled) return@pointerInput
            sessionGestures(
                frame,
                host,
                begin = { down ->
                    if (passAtRest && handle.atFullSize && down.kind != PointerKind.Mouse) return@sessionGestures null
                    val point = Offset(down.x.toFloat(), down.y.toFloat())
                    val onEmpty = handle.itemBounds.values.none { it.contains(point) }
                    // A frame that passes drags on also leaves a tap alone, so it waits for the slop.
                    handle.core.pointerDown(down, onEmpty, if (handle.dragAtRest()) 0.0 else viewConfiguration.touchSlop.toDouble())
                },
                afterEvent = handle::sync,
            )
        }
        .pointerInput(handle, !disabled) {
            if (disabled) return@pointerInput
            pinchGestures(frame, handle)
        }
        .onPreviewKeyEvent { event ->
            if (disabled) {
                false
            } else if (event.key == Key.Spacebar) {
                handle.core.setSpaceHeld(event.type == KeyEventType.KeyDown)
                handle.sync()
                false
            } else if (event.type == KeyEventType.KeyDown) {
                handle.track { handle.core.keydown(event.toKeyInput()) }
            } else {
                false
            }
        }
        .focusable(!disabled)
        .semantics { stateDescription = zoomText }
}

private const val WHEEL_PIXELS = 40f

private fun percent(zoom: Double): Int = round(zoom * 100).toInt()

private fun zoomMessage(strings: ScreenReaderStrings): (Double) -> String = { strings.zoom(percent(it)) }

/** At 100% zoom, give or take what zooming in and out again leaves behind. */
private val ViewportHandle.atFullSize: Boolean get() = abs(core.viewport.zoom - 1.0) < 1e-6

private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.pinchGestures(frame: PointerFrame, handle: ViewportHandle) {
    awaitPointerEventScope {
        var pinching = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pressed = event.changes.filter { it.pressed }
            if (pressed.size >= 2) {
                val a = frame.toRoot(pressed[0].position)
                val b = frame.toRoot(pressed[1].position)
                val pa = Point(a.x.toDouble(), a.y.toDouble())
                val pb = Point(b.x.toDouble(), b.y.toDouble())
                if (!pinching) {
                    pinching = true
                    handle.core.pinchStart(pa, pb)
                } else {
                    handle.core.pinchMove(pa, pb)
                }
                pressed.forEach { it.consume() }
                handle.sync()
            } else if (pinching) {
                pinching = false
                handle.core.pinchEnd()
                handle.sync()
            }
        }
    }
}

/** Marks an element on the surface: a primary press on it doesn't pan the frame (the item handles it), a middle-button press or Space still does. [id] identifies it. */
public fun Modifier.viewportItem(handle: ViewportHandle, id: Any): Modifier = composed {
    DisposableEffect(handle, id) { onDispose { handle.itemBounds.remove(id) } }
    Modifier.onGloballyPositioned { handle.itemBounds[id] = it.boundsInRoot() }
}

/**
 * Applies the pan and zoom to the surface content: scaled by the zoom around its top left corner (with
 * [ViewportOrigin.Center] around its center) and translated by the pan. Put it on the container of the content, inside
 * the frame. With [ViewportOrigin.Center] the content's center is the surface's (0, 0), so make it fill the frame or
 * align it to the frame's center.
 */
public fun Modifier.viewportTransform(handle: ViewportHandle): Modifier = graphicsLayer {
    val v = handle.viewport
    transformOrigin = if (handle.core.origin == ViewportOrigin.Center) TransformOrigin.Center else TransformOrigin(0f, 0f)
    translationX = v.x.toFloat()
    translationY = v.y.toFloat()
    scaleX = v.zoom.toFloat()
    scaleY = v.zoom.toFloat()
}
