package com.mikepenz.uisdk.compose.move

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import com.mikepenz.uisdk.compose.change.rememberChangeReporter
import com.mikepenz.uisdk.compose.drag.AutoScrollHolder
import com.mikepenz.uisdk.compose.drag.PointerFrame
import com.mikepenz.uisdk.compose.drag.ReorderAutoScroll
import com.mikepenz.uisdk.compose.drag.scrollContainer
import com.mikepenz.uisdk.compose.drag.sessionGestures
import com.mikepenz.uisdk.compose.drag.toCore
import com.mikepenz.uisdk.compose.drag.toKeyInput
import com.mikepenz.uisdk.compose.drag.trackFrame
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.core.change.withChangeEvent
import com.mikepenz.uisdk.core.drag.AutoScrollOptions
import com.mikepenz.uisdk.core.move.SpanAction
import com.mikepenz.uisdk.core.move.SpanAdapter
import com.mikepenz.uisdk.core.move.SpanEdge
import com.mikepenz.uisdk.core.move.SpanPatch
import com.mikepenz.uisdk.core.move.SpansAxis
import com.mikepenz.uisdk.core.move.SpansChange
import com.mikepenz.uisdk.core.move.SpansDraft
import com.mikepenz.uisdk.core.move.SpansMessage
import com.mikepenz.uisdk.core.move.SpansOptions
import com.mikepenz.uisdk.core.move.SpansState
import com.mikepenz.uisdk.core.move.createSpans
import com.mikepenz.uisdk.core.platform.Politeness
import kotlinx.coroutines.flow.collectLatest

/**
 * The Compose side of ui-sdk `createSpans`: ranges on tracks (calendar events, timeline clips) drawn, moved and resized
 * by pointer or keyboard. [spans] includes an ongoing drag; mark tracks with [spanTrack] and ranges with [spanItem].
 */
@Stable
public class SpansHandle<S> internal constructor() {
    internal lateinit var core: SpansState<S>
    private val obs = Observable()

    internal fun touch() = obs.touch()

    internal fun sync() {
        obs.touchIfChanged { listOf(core.draft, core.spans) }
        pointerEvents++
    }

    internal var holder: AutoScrollHolder? = null

    /** Restarts the auto-scroll loop: it stops whenever nothing scrolls, and a pointer move may start it again. */
    internal var pointerEvents by mutableIntStateOf(0)

    internal fun <T> track(block: () -> T): T = obs.track(block)

    private fun <T> observe(block: () -> T): T = obs.observe(block)

    /** The spans to render, including the one mid-drag. Observable. */
    public val spans: List<S> get() = observe { core.spans() }

    /** The committed spans. Observable. */
    public val value: List<S> get() = observe { core.spans }

    /** The drag in progress, or null. Observable. */
    public val draft: SpansDraft<S>? get() = observe { core.draft }

    /** One track's spans as they show now. Observable. */
    public fun spansOn(track: String): List<S> = observe { core.spansOn(track) }

    /** What a pointer is doing to the span [key]: draw, move or resize, or null. Observable. */
    public fun action(key: String): SpanAction? = observe { core.action(key) }

    /** The snapped value at a root-coordinates point of [track], or null when the track isn't known. */
    public fun valueAt(track: String, x: Double, y: Double): Double? = core.valueAt(track, x, y)

    /** Changes a span from code with reason `imperative`. */
    public fun update(key: String, patch: SpanPatch): Boolean = track { core.update(key, patch) }

    /** Removes a span with reason `imperative`. */
    public fun remove(key: String): Boolean = track { core.remove(key) }
}

/**
 * Creates the spans behavior (ui-sdk `createSpans`). Controlled when [value] is non-null: [onValueChange] hears the
 * new spans once per change with a [SpansChange] (key, action, reason; `change.details.cancel()` refuses). The other
 * parameters are those of [SpansOptions]. [autoScroll] scrolls the [spansContainer] while a drag is near its edges
 * (null turns it off).
 */
@Composable
public fun <S> rememberSpans(
    adapter: SpanAdapter<S>,
    value: List<S>? = null,
    defaultValue: List<S> = emptyList(),
    onValueChange: ((List<S>, SpansChange) -> Unit)? = null,
    min: Double = 0.0,
    max: Double = Double.POSITIVE_INFINITY,
    step: Double = 1.0,
    minSize: Double? = null,
    maxSize: Double? = null,
    axis: SpansAxis = SpansAxis.Y,
    tracks: (() -> List<String>)? = null,
    overlap: Boolean = true,
    create: ((track: String, start: Double, end: Double) -> S?)? = null,
    size: Double? = null,
    disabled: (S) -> Boolean = { false },
    label: ((S) -> String)? = null,
    message: ((SpansMessage<S>) -> String)? = null,
    announce: ((String) -> Unit)? = null,
    autoScroll: ReorderAutoScroll? = ReorderAutoScroll(),
): SpansHandle<S> {
    val announcer = LocalAnnouncer.current
    val latestChange by rememberUpdatedState(onValueChange)
    val latestDisabled by rememberUpdatedState(disabled)
    val latestLabel by rememberUpdatedState(label)
    val latestMessage by rememberUpdatedState(message ?: LocalScreenReaderStrings.current.spansMessage)
    val latestCreate by rememberUpdatedState(create)
    val latestAnnounce by rememberUpdatedState(announce ?: announcer?.let { a -> { text: String -> a.announce(text, Politeness.Assertive); Unit } })
    val reporter = rememberChangeReporter()
    val handle = remember {
        val created = SpansHandle<S>()
        created.holder = autoScroll?.let { auto ->
            AutoScrollHolder(AutoScrollOptions(auto.edge, auto.speed, auto.inset)) { dx, dy ->
                created.core.shiftTracks(dx, dy)
                created.core.retarget()
                created.touch()
            }
        }
        created.core = createSpans(
            value ?: defaultValue,
            SpansOptions(
                adapter = adapter,
                set = { next, change ->
                    latestChange?.invoke(next, change)
                    reporter.report(next, created.core.spans, change.details)
                    !change.details.canceled
                },
                min = { min },
                max = { max },
                step = { step },
                minSize = minSize?.let { v -> { v } },
                maxSize = maxSize?.let { v -> { v } },
                axis = axis,
                tracks = tracks,
                overlap = overlap,
                create = if (create != null) { t, s, e -> latestCreate?.invoke(t, s, e) } else null,
                size = { size },
                disabled = { latestDisabled(it) },
                label = latestLabel?.let { l -> { span -> latestLabel?.invoke(span) ?: l(span) } },
                message = { latestMessage(it) },
                announce = { text -> latestAnnounce?.invoke(text) },
                autoScroll = created.holder?.autoScroll,
            ),
        )
        created
    }
    if (autoScroll != null) {
        LaunchedEffect(handle) {
            snapshotFlow { handle.pointerEvents }.collectLatest {
                do {
                    withFrameNanos { }
                } while (handle.holder?.autoScroll?.tick() == true)
                if (handle.draft == null) handle.holder?.reset()
            }
        }
    }
    if (value != null) {
        SideEffect { if (handle.core.spans != value) handle.track { handle.core.updateSpans(value) } }
    }
    DisposableEffect(handle) { onDispose { handle.core.dispose() } }
    return handle
}

/** Marks this element as the track [track]: its bounds convert pointer positions to values, and a primary press draws a new span there when `create` is set. */
public fun <S> Modifier.spanTrack(handle: SpansHandle<S>, track: String, disabled: Boolean = false): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    DisposableEffect(handle, track) { onDispose { handle.core.unbindTrack(track) } }
    Modifier
        .trackFrame(frame)
        .onGloballyPositioned {
            // The whole track, also what a scrolling parent clips off: positions map along its full length.
            handle.core.bindTrack(track, Rect(it.positionInRoot(), it.size.toSize()).toCore())
        }
        .pointerInput(handle, track, host, !disabled) {
            if (disabled) return@pointerInput
            sessionGestures(frame, host, begin = { handle.core.trackPointerDown(it, track) }, afterEvent = handle::sync)
        }
}

/**
 * Makes this element the span [key]: a press moves it, a press on an [edge] element (apply it to a handle inside)
 * resizes that end; arrows move it, Shift+arrows move its end, Up/Down change track, Delete or Backspace removes it.
 * It is focusable.
 */
public fun <S> Modifier.spanItem(handle: SpansHandle<S>, key: String, edge: SpanEdge? = null, disabled: Boolean = false): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    Modifier
        .trackFrame(frame)
        .pointerInput(handle, key, edge, host, !disabled) {
            if (disabled) return@pointerInput
            sessionGestures(frame, host, begin = { handle.core.spanPointerDown(it, key, edge) }, afterEvent = handle::sync)
        }
        .onPreviewKeyEvent { event ->
            if (disabled || event.type != KeyEventType.KeyDown) {
                false
            } else {
                withChangeEvent(event) { handle.track { handle.core.keydown(event.toKeyInput(), key) } }
            }
        }
        .focusable(!disabled)
}

/**
 * Marks the scrolling container of the tracks: its bounds are the auto-scroll area and [scrollState] is what scrolls,
 * along [orientation], while a span is dragged near its edges (ui-sdk `createAutoScroll`).
 */
public fun <S> Modifier.spansContainer(handle: SpansHandle<S>, scrollState: ScrollableState, orientation: Orientation = Orientation.Vertical): Modifier =
    scrollContainer({ handle.holder }, scrollState, orientation == Orientation.Vertical)
