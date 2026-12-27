package com.mikepenz.uisdk.compose.move

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Constraints
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.change.reportValue
import com.mikepenz.uisdk.compose.drag.PointerFrame
import com.mikepenz.uisdk.compose.drag.sessionGestures
import com.mikepenz.uisdk.compose.drag.toKeyInput
import com.mikepenz.uisdk.compose.drag.trackFrame
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.withChangeEvent
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Size
import com.mikepenz.uisdk.core.move.ResizeBox
import com.mikepenz.uisdk.core.move.ResizeDraft
import com.mikepenz.uisdk.core.move.ResizeEdge
import com.mikepenz.uisdk.core.move.ResizeMessage
import com.mikepenz.uisdk.core.move.ResizeOptions
import com.mikepenz.uisdk.core.move.ResizeReason
import com.mikepenz.uisdk.core.move.ResizeSnapContext
import com.mikepenz.uisdk.core.move.ResizeSnapResult
import com.mikepenz.uisdk.core.move.ResizeState
import com.mikepenz.uisdk.core.move.createResize
import com.mikepenz.uisdk.core.platform.Politeness
import kotlin.math.roundToInt
import com.mikepenz.uisdk.core.geometry.Rect as CoreRect

/**
 * The Compose side of ui-sdk `createResize`: boxes that resize from their edges and corners and move as a whole, by
 * pointer or keyboard. [box] includes an ongoing drag. Apply [resizable] to the box element and [resizeHandle] to its
 * edge elements.
 */
@Stable
public class ResizeHandle internal constructor() {
    internal lateinit var core: ResizeState
    private val obs = Observable()
    internal val handleBounds = mutableStateMapOf<Pair<String, ResizeEdge>, Rect>()
    internal var scale: Double = 1.0

    internal fun touch() = obs.touch()

    internal fun sync() = obs.touchIfChanged { listOf(core.draft, core.boxes) }

    internal fun <T> track(block: () -> T): T = obs.track(block)

    private fun <T> observe(block: () -> T): T = obs.observe(block)

    /** The committed boxes in position units. Observable. */
    public val boxes: Map<String, ResizeBox> get() = observe { core.boxes }

    /** The drag in progress, or null. Observable. */
    public val draft: ResizeDraft? get() = observe { core.draft }

    /** The box of [key] as it shows now, including a drag. Observable. */
    public fun box(key: String): ResizeBox? = observe { core.box(key) }

    /** The edge being dragged on [key], or null. Observable. */
    public fun dragging(key: String): ResizeEdge? = observe { core.dragging(key) }

    /** Sets a box as is with reason `imperative`. */
    public fun resizeTo(key: String, box: ResizeBox): Boolean = track { core.resizeTo(key, box) }

    /** Pulls [edge] of [key] by an offset within the limits with reason `imperative`. */
    public fun resizeBy(key: String, edge: ResizeEdge, dx: Double, dy: Double): Boolean = track { core.resizeBy(key, edge, dx, dy) }

    /** Ends a drag in progress and puts the box back. */
    public fun cancel() {
        track { core.cancel() }
    }
}

/**
 * Creates the resize behavior (ui-sdk `createResize`). Controlled when [value] is non-null: [onValueChange] hears all
 * boxes once on drop or key press (`drag`, `resize-key`, `imperative`; `details.cancel()` refuses). [min]/[max]/[bounds]/
 * [aspect] limit a box, [grid] is what a dropped box snaps to (whole units by default, `0` for none), [step] is the
 * arrow-key distance (one grid cell unless given; [largeStep] with Shift or Page keys, default ten steps), [scale] is pixels per unit, [snap] adjusts the box on every step. Changes are announced through [announce].
 * [onDraftChange] follows a drag from outside, ending with `null` before the drop commits (ui-sdk `onDraftChange`).
 */
@Composable
public fun rememberResize(
    value: Map<String, ResizeBox>? = null,
    defaultValue: Map<String, ResizeBox> = emptyMap(),
    onValueChange: ((Map<String, ResizeBox>, ChangeDetails<ResizeReason>) -> Unit)? = null,
    min: (String) -> Size = { Size(1.0, 1.0) },
    max: (String) -> Size? = { null },
    bounds: (String) -> CoreRect? = { null },
    aspect: (String) -> Double? = { null },
    grid: Double = 1.0,
    step: Double = if (grid > 0.0) grid else 1.0,
    largeStep: Double? = null,
    scale: Double = 1.0,
    snap: ((ResizeBox, ResizeSnapContext) -> ResizeSnapResult)? = null,
    disabled: (String) -> Boolean = { false },
    label: (String) -> String? = { null },
    message: ((ResizeMessage) -> String)? = null,
    announce: ((String) -> Unit)? = null,
    onDraftChange: ((ResizeDraft?) -> Unit)? = null,
): ResizeHandle {
    val announcer = LocalAnnouncer.current
    val latestChange by rememberUpdatedState(onValueChange)
    val latestMin by rememberUpdatedState(min)
    val latestMax by rememberUpdatedState(max)
    val latestBounds by rememberUpdatedState(bounds)
    val latestAspect by rememberUpdatedState(aspect)
    val latestGrid by rememberUpdatedState(grid)
    val latestStep by rememberUpdatedState(step)
    val latestLarge by rememberUpdatedState(largeStep)
    val latestScale by rememberUpdatedState(scale)
    val latestSnap by rememberUpdatedState(snap)
    val latestDisabled by rememberUpdatedState(disabled)
    val latestLabel by rememberUpdatedState(label)
    val latestMessage by rememberUpdatedState(message ?: LocalScreenReaderStrings.current.resizeMessage)
    val latestAnnounce by rememberUpdatedState(announce ?: announcer?.let { a -> { text: String -> a.announce(text, Politeness.Assertive); Unit } })
    val latestDraft by rememberUpdatedState(onDraftChange)
    val reporter = rememberChangeReporter()
    val controlled by rememberUpdatedState(value != null)
    val handle = remember {
        val created = ResizeHandle()
        created.core = createResize(
            value ?: defaultValue,
            ResizeOptions(
                set = { next, details ->
                    latestChange?.invoke(next, details)
                    if (!details.canceled) {
                        reporter.reportValue(
                            next = next,
                            current = { created.core.boxes },
                            details = details,
                            ask = { restored, again -> latestChange?.invoke(restored, again) },
                            write = { restored -> if (!controlled) created.track { created.core.updateBoxes(restored) } },
                        )
                    }
                    !details.canceled
                },
                min = { latestMin(it) },
                max = { latestMax(it) },
                bounds = { latestBounds(it) },
                aspect = { latestAspect(it) },
                grid = { latestGrid },
                step = { latestStep },
                largeStep = { latestLarge ?: (latestStep * 10) },
                scale = { latestScale },
                snap = { box, ctx -> latestSnap?.invoke(box, ctx) ?: ResizeSnapResult(box) },
                onDraftChange = { draft, _ ->
                    created.sync()
                    latestDraft?.invoke(draft)
                },
                disabled = { latestDisabled(it) },
                label = { latestLabel(it) },
                message = { latestMessage(it) },
                announce = { text -> latestAnnounce?.invoke(text) },
            ),
        )
        created
    }
    SideEffect { handle.scale = scale }
    if (value != null) {
        SideEffect { if (handle.core.boxes != value) handle.track { handle.core.updateBoxes(value) } }
    }
    DisposableEffect(handle) { onDispose { handle.core.dispose() } }
    return handle
}

/**
 * Makes this element the box [key] (ui-sdk `resize.box`): sized and placed from [ResizeHandle.box] times the scale
 * (pass `applyBox = false` to lay it out yourself) and, with [movable], a press on it (but not on one of its
 * [resizeHandle]s) drags the whole box (edge `Move`; Shift is not needed). Keyboard moves go through the handles.
 */
public fun Modifier.resizable(
    handle: ResizeHandle,
    key: String,
    disabled: Boolean = false,
    movable: Boolean = true,
    applyBox: Boolean = true,
): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    Modifier
        .then(
            if (applyBox) {
                Modifier.layout { measurable, _ ->
                    val box = handle.box(key) ?: ResizeBox(0.0, 0.0, 0.0, 0.0)
                    val w = (box.width * handle.scale).roundToInt().coerceAtLeast(0)
                    val h = (box.height * handle.scale).roundToInt().coerceAtLeast(0)
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(w + (box.x * handle.scale).roundToInt().coerceAtLeast(0), h + (box.y * handle.scale).roundToInt().coerceAtLeast(0)) {
                        placeable.place((box.x * handle.scale).roundToInt(), (box.y * handle.scale).roundToInt())
                    }
                }
            } else {
                Modifier
            },
        )
        .trackFrame(frame)
        .then(
            if (movable && !disabled) {
                Modifier.pointerInput(handle, key, host) {
                    sessionGestures(
                        frame,
                        host,
                        begin = { down ->
                            val point = Offset(down.x.toFloat(), down.y.toFloat())
                            val onHandle = handle.handleBounds.entries.any { it.key.first == key && it.value.contains(point) }
                            if (onHandle) null else handle.core.pointerDown(down, key, ResizeEdge.Move)
                        },
                        afterEvent = handle::sync,
                    )
                }
            } else {
                Modifier
            },
        )
}

/** The cursor shown over a resize handle: a hand for `Move`, a crosshair for edges and corners (platform resize cursors aren't in common Compose; pass [cursor] to use your own). */
public fun defaultResizeCursor(edge: ResizeEdge): PointerIcon =
    if (edge == ResizeEdge.Move) PointerIcon.Hand else PointerIcon.Crosshair

/**
 * Makes this element the handle for [edge] of box [key] (ui-sdk `resize.handle`): a primary press pulls that edge or corner
 * (Shift on a corner keeps the ratio; Escape puts the box back; events are consumed once the drag started), arrows
 * on the focused handle move the edge by a step (Shift or Page keys by a large step), it is focusable, and the
 * pointer shows [cursor] over it.
 */
public fun Modifier.resizeHandle(
    handle: ResizeHandle,
    key: String,
    edge: ResizeEdge,
    disabled: Boolean = false,
    cursor: PointerIcon = defaultResizeCursor(edge),
): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    DisposableEffect(handle, key, edge) { onDispose { handle.handleBounds.remove(key to edge) } }
    Modifier
        .trackFrame(frame)
        .onGloballyPositioned { handle.handleBounds[key to edge] = it.boundsInRoot() }
        .pointerInput(handle, key, edge, host, !disabled) {
            if (disabled) return@pointerInput
            sessionGestures(frame, host, begin = { handle.core.pointerDown(it, key, edge) }, afterEvent = handle::sync)
        }
        .onPreviewKeyEvent { event ->
            if (disabled || event.type != KeyEventType.KeyDown) {
                false
            } else {
                withChangeEvent(event) { handle.track { handle.core.keydown(event.toKeyInput(), key, edge) } }
            }
        }
        .focusable(!disabled)
        .pointerHoverIcon(if (!disabled) cursor else PointerIcon.Default)
}

/**
 * Makes this element the empty surface boxes can be drawn on (ui-sdk `resize.surfacePointerdown`): a primary drag that
 * starts outside every box and edge pulls out a new box under the key [newKey] returns (Shift keeps it square; a plain
 * click draws nothing). [newKey] runs once per press and may return `null` to draw nothing. Positions are measured from
 * this element's top left, so place the boxes inside it, and show one for [ResizeHandle.draft] while it is drawn.
 */
public fun Modifier.resizeSurface(handle: ResizeHandle, disabled: Boolean = false, newKey: () -> String?): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    val latestKey by rememberUpdatedState(newKey)
    Modifier
        .trackFrame(frame)
        .pointerInput(handle, host, !disabled) {
            if (disabled) return@pointerInput
            sessionGestures(
                frame,
                host,
                begin = { down ->
                    val origin = frame.origin()
                    val x = (down.x - origin.x) / handle.scale
                    val y = (down.y - origin.y) / handle.scale
                    val onBox = handle.core.boxes.values.any { x >= it.x && x <= it.x + it.width && y >= it.y && y <= it.y + it.height }
                    val onHandle = handle.handleBounds.values.any { it.contains(Offset(down.x.toFloat(), down.y.toFloat())) }
                    val key = if (onBox || onHandle) null else latestKey()
                    key?.let { handle.core.surfacePointerDown(down, it, Point(x, y)) }
                },
                afterEvent = handle::sync,
            )
        }
}
