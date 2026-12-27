package com.mikepenz.uisdk.compose.move

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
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
import com.mikepenz.uisdk.core.move.MoveBounds
import com.mikepenz.uisdk.core.move.MoveDraft
import com.mikepenz.uisdk.core.move.MoveKeys
import com.mikepenz.uisdk.core.move.MoveMessage
import com.mikepenz.uisdk.core.move.MoveOptions
import com.mikepenz.uisdk.core.move.MoveReason
import com.mikepenz.uisdk.core.move.MoveSnapContext
import com.mikepenz.uisdk.core.move.MoveSnapResult
import com.mikepenz.uisdk.core.move.MoveState
import com.mikepenz.uisdk.core.move.createMove
import com.mikepenz.uisdk.core.platform.Politeness
import kotlin.math.roundToInt

/**
 * The Compose side of ui-sdk `createMove`: free positions for a set of items, moved by pointer drag or with the arrow
 * keys (with Alt, or plain where [movable] says so; Shift for a large step). [positionOf] includes an ongoing drag, so an element placed with it follows the
 * pointer; the owner hears the new positions once, on drop.
 */
@Stable
public class MoveHandle internal constructor() {
    internal lateinit var core: MoveState
    private val obs = Observable()

    internal fun touch() = obs.touch()

    internal fun sync() = obs.touchIfChanged { listOf(core.draft, core.positions) }

    internal fun <T> track(block: () -> T): T = obs.track(block)

    private fun <T> observe(block: () -> T): T = obs.observe(block)

    /** The committed positions in position units. Observable. */
    public val positions: Map<String, Offset> get() = observe { core.positions.mapValues { Offset(it.value.x.toFloat(), it.value.y.toFloat()) } }

    /** The drag in progress, or null. Observable. */
    public val draft: MoveDraft? get() = observe { core.draft }

    /** The position of [key] as it shows now (committed plus the drag offset), in position units. Observable. */
    public fun positionOf(key: String): Offset? = observe { core.positionOf(key)?.let { Offset(it.x.toFloat(), it.y.toFloat()) } }

    /** Whether [key] is being dragged. Observable. */
    public fun dragging(key: String): Boolean = observe { core.dragging(key) }

    /** Moves [key] to [position] with reason `imperative`. */
    public fun moveTo(key: String, position: Offset): Boolean = track { core.moveTo(key, Point(position.x.toDouble(), position.y.toDouble())) }

    /** Moves [keys] by an offset in one change with reason `imperative`. */
    public fun moveBy(keys: List<String>, dx: Double, dy: Double): Boolean = track { core.moveBy(keys, dx, dy) }

    /** Ends a drag in progress and puts every item back. */
    public fun cancel() {
        track { core.cancel() }
    }

    internal var scale: Double = 1.0
}

/**
 * Creates the move behavior (ui-sdk `createMove`). Controlled when [value] is non-null: [onValueChange] hears all
 * positions once on drop or nudge with the reason (`drag`, `move-key`, `imperative`; `details.cancel()` refuses).
 * [scale] is how many pixels one position unit takes (a zoomed surface); [grid] is what a dropped position snaps to
 * (whole units by default, `0` for none) and [step] how far an arrow key nudges (one grid cell unless given);
 * [largeStep] defaults to ten steps; [bounds] keeps an item's top-left corner in a box; [snap]
 * pulls a drag onto things nearby and returns guides to draw. Moves are announced through [announce] (default: the
 * assertive region of the nearest `AnnouncerHost`). [onDraftChange] follows a drag from outside: as it starts, on every
 * step and with `null` when it ends, before the drop commits (ui-sdk `onDraftChange`).
 */
@Composable
public fun rememberMove(
    value: Map<String, Offset>? = null,
    defaultValue: Map<String, Offset> = emptyMap(),
    onValueChange: ((Map<String, Offset>, ChangeDetails<MoveReason>) -> Unit)? = null,
    group: (String) -> List<String> = { listOf(it) },
    grid: Double = 1.0,
    step: Double = if (grid > 0.0) grid else 1.0,
    largeStep: Double? = null,
    scale: Double = 1.0,
    bounds: (String) -> MoveBounds? = { null },
    snap: ((dx: Double, dy: Double, MoveSnapContext) -> MoveSnapResult)? = null,
    disabled: (String) -> Boolean = { false },
    label: (String) -> String? = { null },
    message: ((MoveMessage) -> String)? = null,
    announce: ((String) -> Unit)? = null,
    onDraftChange: ((MoveDraft?) -> Unit)? = null,
): MoveHandle {
    val announcer = LocalAnnouncer.current
    val latestChange by rememberUpdatedState(onValueChange)
    val latestGroup by rememberUpdatedState(group)
    val latestGrid by rememberUpdatedState(grid)
    val latestStep by rememberUpdatedState(step)
    val latestLarge by rememberUpdatedState(largeStep)
    val latestScale by rememberUpdatedState(scale)
    val latestBounds by rememberUpdatedState(bounds)
    val latestSnap by rememberUpdatedState(snap)
    val latestDisabled by rememberUpdatedState(disabled)
    val latestLabel by rememberUpdatedState(label)
    val latestMessage by rememberUpdatedState(message ?: LocalScreenReaderStrings.current.moveMessage)
    val latestAnnounce by rememberUpdatedState(announce ?: announcer?.let { a -> { text: String -> a.announce(text, Politeness.Assertive); Unit } })
    val latestDraft by rememberUpdatedState(onDraftChange)
    val reporter = rememberChangeReporter()
    val controlled by rememberUpdatedState(value != null)
    val handle = remember {
        val created = MoveHandle()
        created.core = createMove(
            (value ?: defaultValue).mapValues { Point(it.value.x.toDouble(), it.value.y.toDouble()) },
            MoveOptions(
                set = { next, details ->
                    fun offsets(points: Map<String, Point>) = points.mapValues { Offset(it.value.x.toFloat(), it.value.y.toFloat()) }
                    latestChange?.invoke(offsets(next), details)
                    if (!details.canceled) {
                        reporter.reportValue(
                            next = offsets(next),
                            current = { offsets(created.core.positions) },
                            details = details,
                            ask = { restored, again -> latestChange?.invoke(restored, again) },
                            write = { restored ->
                                if (!controlled) {
                                    val points = restored.mapValues { Point(it.value.x.toDouble(), it.value.y.toDouble()) }
                                    created.track { created.core.updatePositions(points) }
                                }
                            },
                        )
                    }
                    !details.canceled
                },
                group = { latestGroup(it) },
                grid = { latestGrid },
                step = { latestStep },
                largeStep = { latestLarge ?: (latestStep * 10) },
                scale = { latestScale },
                bounds = { latestBounds(it) },
                snap = { dx, dy, ctx -> latestSnap?.invoke(dx, dy, ctx) ?: MoveSnapResult(dx, dy) },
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
        SideEffect {
            val next = value.mapValues { Point(it.value.x.toDouble(), it.value.y.toDouble()) }
            if (handle.core.positions != next) handle.track { handle.core.updatePositions(next) }
        }
    }
    DisposableEffect(handle) { onDispose { handle.core.dispose() } }
    return handle
}

/**
 * Makes this element the movable item [key] (ui-sdk `move.item`): a primary press drags it after 3 px (events consumed
 * once started, Escape puts it back), [keys] nudge it (Shift for the large step), it is focusable and shows a hand
 * cursor on hover. With the default [MoveKeys.AltArrows] plain arrows are left alone and Alt+arrows are taken ahead of
 * the item's content. With [MoveKeys.Arrows] (a focused divider) plain arrows nudge it and Alt+arrows are left alone:
 * content of the item that uses the arrows gets them first, and an axis the item's bounds lock is not consumed. With [applyPosition] it is also placed at [MoveHandle.positionOf] times
 * the scale, so it follows the pointer; pass `false` to place it yourself.
 */
public fun Modifier.movable(
    handle: MoveHandle,
    key: String,
    disabled: Boolean = false,
    applyPosition: Boolean = true,
    keys: MoveKeys = MoveKeys.AltArrows,
): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    fun nudge(event: KeyEvent): Boolean {
        if (disabled || event.type != KeyEventType.KeyDown) return false
        return withChangeEvent(event) { handle.track { handle.core.keydown(event.toKeyInput(), key, keys) } }
    }
    Modifier
        .then(
            if (applyPosition) {
                Modifier.offset {
                    val p = handle.positionOf(key) ?: Offset.Zero
                    IntOffset((p.x * handle.scale).roundToInt(), (p.y * handle.scale).roundToInt())
                }
            } else {
                Modifier
            },
        )
        .trackFrame(frame)
        .pointerInput(handle, key, host, !disabled) {
            if (disabled) return@pointerInput
            sessionGestures(frame, host, begin = { handle.core.pointerDown(it, key) }, afterEvent = handle::sync)
        }
        .then(
            // Alt+arrows are taken on the way down; plain arrows only once the content has had them.
            if (keys == MoveKeys.AltArrows) {
                Modifier.onPreviewKeyEvent { nudge(it) }
            } else {
                Modifier.onKeyEvent { nudge(it) }
            },
        )
        .focusable(!disabled)
        .pointerHoverIcon(if (!disabled) PointerIcon.Hand else PointerIcon.Default)
}
