package com.mikepenz.uisdk.core.viewport

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.drag.DragOptions
import com.mikepenz.uisdk.core.drag.DragSession
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.drag.bindDrag
import com.mikepenz.uisdk.core.geometry.Insets
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.toChangeSource
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.exp
import kotlin.math.round

/** A pan and zoom: ([x], [y]) is the pan in screen pixels, measured as [ViewportOrigin] says, and a [zoom] of 1 is the surface's normal size. */
public data class Viewport(val x: Double = 0.0, val y: Double = 0.0, val zoom: Double = 1.0)

/** Where a frame holds the surface's (0, 0) while the pan is 0. */
public enum class ViewportOrigin {
    /** A point of the surface is at `frame's top left + point * zoom + pan` (ui-sdk). */
    TopLeft,

    /** A point of the surface is at `frame's center + point * zoom + pan`: a pan of 0 keeps (0, 0) in the middle at any zoom and frame size. */
    Center,
}

/** Why the viewport changed (ui-sdk `ViewportReason`). */
public enum class ViewportReason(override val id: String) : ChangeReason {
    /** A pointer dragged the frame. */
    Drag("drag"),

    /** The wheel or a trackpad scrolled or zoomed. */
    Wheel("wheel"),

    /** Two fingers pinched. */
    Pinch("pinch"),

    /** `+`, `-` or `0` was pressed. */
    ZoomKey("zoom-key"),

    /** `reveal` brought an item into view. */
    FocusIn("focus-in"),

    /** The browser scrolled to a find in page match. */
    FindInPage("find-in-page"),

    /** Your code called a method. */
    Imperative("imperative"),

    /** The frame changed size and the pan no longer kept it covered ([ViewportOptions.coverFrame]). */
    Resize("resize"),
}

/** Options of [ViewportState.fit]: the [padding] left around the rectangle (32 on every side) and the [maxZoom] (100%) fit stops zooming in at. */
public data class FitOptions(val padding: Insets = Insets.all(32.0), val maxZoom: Double = 1.0)

/** A wheel or trackpad event: the scroll amounts, the modifiers and where the pointer is in client coordinates. */
public data class WheelInput(
    val deltaX: Double,
    val deltaY: Double,
    val clientX: Double,
    val clientY: Double,
    val ctrl: Boolean = false,
    val meta: Boolean = false,
)

/**
 * The options of [ViewportState] (ui-sdk `createViewport` options).
 *
 * @param set asks for a new viewport. Return the viewport to keep (adjusted, to keep the surface inside the frame) or null to refuse.
 * @param minZoom the zoom range's smallest value.
 * @param maxZoom the zoom range's largest value.
 * @param message what screen readers hear after a zoom key, given the zoom.
 * @param announce receives each announcement.
 * @param origin where the frame holds the surface's (0, 0) while the pan is 0.
 * @param coverFrame whether the surface, taken to be the frame's size at 100%, has to keep covering the frame. On each axis
 * the pan then has `size * (zoom - 1)` of travel (with [ViewportOrigin.Center] `size / 2 * (zoom - 1)` to either side), so
 * there is nothing to pan at 100%, and below 100% the surface is held centered. It applies to every change, and at once
 * when the frame is resized (reason [ViewportReason.Resize]).
 * @param wheelPans whether the wheel without Control or Command pans. With false it is not taken at any zoom, and the wheel
 * that zooms counts as handled even at the end of the zoom range.
 * @param dragAtRest whether a one-pointer drag pans while [ViewportState.atRest]. With false such a press is not taken, so
 * what is around the frame can have the drag.
 */
public class ViewportOptions(
    public val set: (Viewport, ChangeDetails<ViewportReason>) -> Viewport? = { v, _ -> v },
    public val minZoom: () -> Double = { 0.1 },
    public val maxZoom: () -> Double = { 4.0 },
    public val message: (Double) -> String = { "Zoom ${round(it * 100).toLong()}%" },
    public val announce: (String) -> Unit = {},
    public val origin: () -> ViewportOrigin = { ViewportOrigin.TopLeft },
    public val coverFrame: () -> Boolean = { false },
    public val wheelPans: () -> Boolean = { true },
    public val dragAtRest: () -> Boolean = { true },
)

/**
 * Pans and zooms a surface that is bigger than its frame (ui-sdk `createViewport`): pan math, zoom toward a point,
 * limits, fit and reveal. Tell it where the frame is with [setFrame]; points given as client coordinates are
 * converted relative to it.
 */
public class ViewportState internal constructor(initial: Viewport = Viewport(), private val options: ViewportOptions = ViewportOptions()) {
    /** The viewport now (ui-sdk `get()`). */
    public var viewport: Viewport = initial
        private set

    /** The frame in client coordinates, set by the host as layout changes. */
    public var frame: Rect = Rect.Zero
        private set

    /** Whether a drag pans the frame or Space is held (ui-sdk `data-panning`). */
    public val isPanning: Boolean get() = dragPanning || spaceHeld

    private var dragPanning = false
    private var spaceHeld = false
    private var session: DragSession? = null
    private var pinchStart: PinchStart? = null

    private class PinchStart(val distance: Double, val mid: Point, val viewport: Viewport)

    /** Where the pan is measured from: [ViewportOptions.origin]. */
    public val origin: ViewportOrigin get() = options.origin()

    /** Whether the zoom is at the smallest of its range, or below it. */
    public val atRest: Boolean get() = viewport.zoom <= options.minZoom() + ZOOM_TOLERANCE

    /** Tells the viewport where its frame is, in client coordinates. With [ViewportOptions.coverFrame] a new size moves the pan back in range. */
    public fun setFrame(rect: Rect) {
        val resized = rect.width != frame.width || rect.height != frame.height
        frame = rect
        if (resized && options.coverFrame()) commit(viewport, ViewportReason.Resize, ChangeSource.Programmatic)
    }

    /** Tells the viewport whether Space is held, which lets a drag pan from anywhere. */
    public fun setSpaceHeld(held: Boolean) {
        spaceHeld = held
    }

    private fun commit(next: Viewport, reason: ViewportReason, source: ChangeSource): Boolean {
        val zoom = next.zoom.coerceIn(options.minZoom(), options.maxZoom())
        val candidate = covered(next.copy(zoom = zoom))
        if (candidate == viewport) return false
        val kept = options.set(candidate, ChangeDetails(reason, source)) ?: return false
        if (kept == viewport) return false
        viewport = kept
        return true
    }

    private fun covered(next: Viewport): Viewport {
        if (!options.coverFrame() || frame.width <= 0.0 || frame.height <= 0.0) return next
        fun held(pan: Double, size: Double): Double {
            val overflow = size * (next.zoom - 1)
            val middle = if (origin == ViewportOrigin.Center) 0.0 else -overflow / 2
            val reach = overflow.coerceAtLeast(0.0) / 2
            // Adding 0.0 turns -0.0, which a data class tells apart from 0.0, into 0.0.
            return pan.coerceIn(middle - reach, middle + reach) + 0.0
        }
        return next.copy(x = held(next.x, frame.width), y = held(next.y, frame.height))
    }

    /** Moves straight to a position and zoom (ui-sdk `setViewport`). Returns whether the viewport changed. */
    public fun setViewport(next: Viewport): Boolean = commit(next, ViewportReason.Imperative, ChangeSource.Programmatic)

    /** Pans by screen pixels (ui-sdk `panBy`). */
    public fun panBy(dx: Double, dy: Double): Boolean =
        commit(viewport.copy(x = viewport.x + dx, y = viewport.y + dy), ViewportReason.Imperative, ChangeSource.Programmatic)

    /** Where the pan is measured from, from the frame's top left. */
    private val originX: Double get() = if (origin == ViewportOrigin.Center) frame.width / 2 else 0.0
    private val originY: Double get() = if (origin == ViewportOrigin.Center) frame.height / 2 else 0.0

    private fun relative(client: Point?): Point {
        val x = client?.let { it.x - frame.left } ?: (frame.width / 2)
        val y = client?.let { it.y - frame.top } ?: (frame.height / 2)
        return Point(x - originX, y - originY)
    }

    private fun zoomed(zoom: Double, around: Point): Viewport {
        val z = zoom.coerceIn(options.minZoom(), options.maxZoom())
        val k = z / viewport.zoom
        return Viewport(around.x - (around.x - viewport.x) * k, around.y - (around.y - viewport.y) * k, z)
    }

    /** Zooms to a scale, toward a client point or the frame's center (ui-sdk `zoomTo`). */
    public fun zoomTo(zoom: Double, at: Point? = null): Boolean =
        commit(zoomed(zoom, relative(at)), ViewportReason.Imperative, ChangeSource.Programmatic)

    /** Zooms by a factor, like 1.25 in and 0.8 out, toward a client point or the frame's center (ui-sdk `zoomBy`). */
    public fun zoomBy(factor: Double, at: Point? = null): Boolean = zoomTo(viewport.zoom * factor, at)

    /** Shows [rect] (in the surface's units) whole and centered, zooming out as far as needed and in only up to [FitOptions.maxZoom] (ui-sdk `fit`). */
    public fun fit(rect: Rect, options: FitOptions = FitOptions()): Boolean {
        val pad = options.padding
        val availW = (frame.width - pad.horizontal).coerceAtLeast(1.0)
        val availH = (frame.height - pad.vertical).coerceAtLeast(1.0)
        val wanted = minOf(if (rect.width > 0) availW / rect.width else Double.MAX_VALUE, if (rect.height > 0) availH / rect.height else Double.MAX_VALUE, options.maxZoom)
        val zoom = wanted.coerceIn(this.options.minZoom(), this.options.maxZoom())
        val x = pad.left + (availW - rect.width * zoom) / 2 - rect.left * zoom - originX
        val y = pad.top + (availH - rect.height * zoom) / 2 - rect.top * zoom - originY
        return commit(Viewport(x, y, zoom), ViewportReason.Imperative, ChangeSource.Programmatic)
    }

    /** Pans the least distance that brings [rect] (in the surface's units) into view, keeping [padding] from the frame's edges (ui-sdk `reveal`). */
    public fun reveal(rect: Rect, padding: Insets = Insets.Zero): Boolean {
        val z = viewport.zoom
        fun shift(start: Double, end: Double, low: Double, high: Double): Double = when {
            end - start > high - low -> low - start
            start < low -> low - start
            end > high -> high - end
            else -> 0.0
        }
        val x = originX + viewport.x
        val y = originY + viewport.y
        val dx = shift(rect.left * z + x, rect.right * z + x, padding.left, frame.width - padding.right)
        val dy = shift(rect.top * z + y, rect.bottom * z + y, padding.top, frame.height - padding.bottom)
        return commit(viewport.copy(x = viewport.x + dx, y = viewport.y + dy), ViewportReason.FocusIn, ChangeSource.Programmatic)
    }

    /** Converts a client point on screen to the surface's units (ui-sdk `toCanvas`). */
    public fun toCanvas(clientX: Double, clientY: Double): Point = Point(
        (clientX - frame.left - originX - viewport.x) / viewport.zoom,
        (clientY - frame.top - originY - viewport.y) / viewport.zoom,
    )

    /** Converts a point on the surface to client pixels (ui-sdk `toScreen`). */
    public fun toScreen(point: Point): Point = Point(
        frame.left + originX + viewport.x + point.x * viewport.zoom,
        frame.top + originY + viewport.y + point.y * viewport.zoom,
    )

    /** The rectangle of the surface in view right now, in the surface's units (ui-sdk `visible`). */
    public fun visible(): Rect {
        val x = originX + viewport.x
        val y = originY + viewport.y
        return Rect((0.0 - x) / viewport.zoom, (0.0 - y) / viewport.zoom, (frame.width - x) / viewport.zoom, (frame.height - y) / viewport.zoom)
    }

    /** A pan the browser made by scrolling (find in page, `scrollIntoView`), as a pan by screen pixels. */
    public fun scrolledBy(dx: Double, dy: Double): Boolean =
        commit(viewport.copy(x = viewport.x - dx, y = viewport.y - dy), ViewportReason.FindInPage, ChangeSource.Programmatic)

    /**
     * The wheel or a trackpad: the wheel with Control or Command (a trackpad pinch arrives that way) zooms toward the
     * pointer, anything else pans unless [ViewportOptions.wheelPans] is false. Returns whether the viewport took the
     * event: it changed, or it is a zooming wheel while `wheelPans` is false.
     */
    public fun wheel(event: WheelInput): Boolean {
        if (event.ctrl || event.meta) {
            val factor = exp(-event.deltaY * 0.01)
            val changed = commit(zoomed(viewport.zoom * factor, relative(Point(event.clientX, event.clientY))), ViewportReason.Wheel, ChangeSource.Mouse)
            return changed || !options.wheelPans()
        }
        if (!options.wheelPans()) return false
        return commit(viewport.copy(x = viewport.x - event.deltaX, y = viewport.y - event.deltaY), ViewportReason.Wheel, ChangeSource.Mouse)
    }

    /**
     * A press on the frame pans while the pointer drags. With [onEmpty] false (the press landed on an item) it only pans
     * from the middle button or while Space is held ([setSpaceHeld]). It pans once the pointer has moved [threshold]
     * pixels along either axis. Returns the [DragSession] to feed, or null when the press doesn't pan, which includes every
     * press [atRest] while [ViewportOptions.dragAtRest] is false. A press that panned must not click: ask the session's
     * `consumeClick()`.
     */
    public fun pointerDown(down: PointerInput, onEmpty: Boolean = true, threshold: Double = 0.0): DragSession? {
        if (atRest && !options.dragAtRest()) return null
        val anywhere = down.button == 1 || (down.button == 0 && spaceHeld)
        if (!(onEmpty && down.button == 0) && !anywhere) return null
        session?.stop()
        val source = down.kind.toChangeSource()
        val s = bindDrag(
            down,
            DragOptions(
                threshold = threshold,
                onStart = {
                    dragPanning = true
                    true
                },
                onMove = { sample ->
                    commit(viewport.copy(x = viewport.x + sample.movementX, y = viewport.y + sample.movementY), ViewportReason.Drag, source)
                },
                onEnd = { _, _ ->
                    dragPanning = false
                    session = null
                },
            ),
        )
        session = s
        return s
    }

    /** Two fingers touched down at [a] and [b] (client points): starts a pinch. */
    public fun pinchStart(a: Point, b: Point) {
        session?.stop()
        session = null
        dragPanning = false
        pinchStart = PinchStart(a.distanceTo(b).coerceAtLeast(1.0), Point((a.x + b.x) / 2, (a.y + b.y) / 2), viewport)
    }

    /** The fingers moved: zooms by how the distance changed, toward the midpoint, and pans with the midpoint. */
    public fun pinchMove(a: Point, b: Point): Boolean {
        val start = pinchStart ?: return false
        val mid = Point((a.x + b.x) / 2, (a.y + b.y) / 2)
        val factor = a.distanceTo(b) / start.distance
        val z = (start.viewport.zoom * factor).coerceIn(options.minZoom(), options.maxZoom())
        val k = z / start.viewport.zoom
        val origin = relative(start.mid)
        val moved = Point(mid.x - start.mid.x, mid.y - start.mid.y)
        val next = Viewport(
            origin.x - (origin.x - start.viewport.x) * k + moved.x,
            origin.y - (origin.y - start.viewport.y) * k + moved.y,
            z,
        )
        return commit(next, ViewportReason.Pinch, ChangeSource.Touch)
    }

    /** The pinch ended. */
    public fun pinchEnd() {
        pinchStart = null
    }

    /**
     * `+` or `=` zooms in, `-` zooms out, `0` goes back to 100%, around the frame's center, and screen readers hear the new
     * zoom. Keys with Alt, Control or Meta pass through. Returns whether it handled the key.
     */
    public fun keydown(input: KeyInput): Boolean {
        if (input.hasShortcutModifier) return false
        val changed = when (input.key) {
            "+", "=" -> commit(zoomed(viewport.zoom * ZOOM_STEP, relative(null)), ViewportReason.ZoomKey, ChangeSource.Keyboard)
            "-" -> commit(zoomed(viewport.zoom / ZOOM_STEP, relative(null)), ViewportReason.ZoomKey, ChangeSource.Keyboard)
            "0" -> commit(zoomed(1.0, relative(null)), ViewportReason.ZoomKey, ChangeSource.Keyboard)
            else -> return false
        }
        if (changed) options.announce(options.message(viewport.zoom))
        return true
    }

    /** Stops any pan, for when the owner is destroyed. */
    public fun dispose() {
        session?.stop()
        session = null
        dragPanning = false
        pinchStart = null
    }

    private companion object {
        const val ZOOM_STEP = 1.25

        /** What zooming out to the smallest zoom may leave behind. */
        const val ZOOM_TOLERANCE = 1e-6
    }
}

/** Creates a [ViewportState] (ui-sdk `createViewport`). */
public fun createViewport(initial: Viewport = Viewport(), options: ViewportOptions = ViewportOptions()): ViewportState = ViewportState(initial, options)
