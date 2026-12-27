package com.mikepenz.uisdk.compose.viewport

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.mikepenz.uisdk.compose.drag.PointerFrame
import com.mikepenz.uisdk.compose.drag.sessionGestures
import com.mikepenz.uisdk.compose.drag.toCore
import com.mikepenz.uisdk.compose.drag.toKeyInput
import com.mikepenz.uisdk.compose.drag.trackFrame
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.move.Observable
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.withChangeEvent
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.platform.Politeness
import com.mikepenz.uisdk.core.viewport.ConnectDraft
import com.mikepenz.uisdk.core.viewport.ConnectMessage
import com.mikepenz.uisdk.core.viewport.ConnectOptions
import com.mikepenz.uisdk.core.viewport.ConnectReason
import com.mikepenz.uisdk.core.viewport.ConnectState
import com.mikepenz.uisdk.core.viewport.PortRole
import com.mikepenz.uisdk.core.viewport.connectMessage
import com.mikepenz.uisdk.core.viewport.createConnect

/**
 * The Compose side of ui-sdk `createConnect`: draws connections between ports, like wires between nodes. Mark ports with
 * [connectPort] and the drawing area with [connectSurface], then draw your wires from [portCenter] and [draft].
 */
@Stable
public class ConnectHandle internal constructor() {
    internal lateinit var core: ConnectState
    private val obs = Observable()
    internal val ports = mutableStateMapOf<String, Rect>()
    internal var surfaceOrigin by mutableStateOf(Offset.Zero)
    internal var toUnits: (Offset) -> Offset = { it - surfaceOrigin }

    internal fun sync() = obs.touchIfChanged { core.draft }

    private fun <T> track(block: () -> T): T = obs.track(block)

    /** The connection being drawn, its loose end in surface coordinates (or what `point` returns), or `null`. Observable. */
    public val draft: ConnectDraft? get() = obs.observe { core.draft }

    /** Whether a connection is being drawn. Observable. */
    public val isActive: Boolean get() = draft != null

    /** The port's part in the line being drawn, for styling. Observable. */
    public fun role(key: String): PortRole? = obs.observe { core.role(key) }

    /** The middle of the port [key] in the same coordinates as [draft], for drawing wires, or `null`. Observable. */
    public fun portCenter(key: String): Offset? = ports[key]?.let { toUnits(it.center) }

    /** Starts a connection from [from] without a pointer; `false` when no port can take a line from it. */
    public fun start(from: String): Boolean = track { core.start(from) }

    /** Points the line at the port [to], or at none with `null`. */
    public fun target(to: String?): Boolean = track { core.target(to) }

    /** Makes the connection the line points at. */
    public fun commit(): Boolean = track { core.commit() }

    /** Ends the connection without making it. */
    public fun cancel() {
        track { core.cancel() }
    }
}

/**
 * Creates the connect behavior (ui-sdk `createConnect`). [connect] makes the connection from one port to another and
 * returns whether it went through (`details.cancel()` also refuses). [canConnect] filters targets, [radius] is how near
 * a pointer must come to snap, [label] names a port for screen readers, which hear [message] through [announce] (default:
 * the nearest `AnnouncerHost`). [point] turns a root position into your units, like a viewport's `toCanvas`; by default
 * they are pixels from the [connectSurface]'s top left.
 */
@Composable
public fun rememberConnect(
    connect: (from: String, to: String, details: ChangeDetails<ConnectReason>) -> Boolean,
    canConnect: (from: String, to: String) -> Boolean = { _, _ -> true },
    point: ((Offset) -> Offset)? = null,
    radius: Dp = 28.dp,
    label: (String) -> String = { it },
    message: (ConnectMessage, (String) -> String) -> String = ::connectMessage,
    announce: ((String) -> Unit)? = null,
): ConnectHandle {
    val announcer = LocalAnnouncer.current
    val latestConnect by rememberUpdatedState(connect)
    val latestCan by rememberUpdatedState(canConnect)
    val latestPoint by rememberUpdatedState(point)
    val latestRadius by rememberUpdatedState(with(LocalDensity.current) { radius.toPx().toDouble() })
    val latestLabel by rememberUpdatedState(label)
    val latestMessage by rememberUpdatedState(message)
    val latestAnnounce by rememberUpdatedState(announce ?: announcer?.let { a -> { text: String -> a.announce(text, Politeness.Assertive); Unit } })
    val handle = remember {
        val created = ConnectHandle()
        created.toUnits = { latestPoint?.invoke(it) ?: (it - created.surfaceOrigin) }
        created.core = createConnect(
            ConnectOptions(
                connect = { from, to, details -> latestConnect(from, to, details) },
                ports = { created.ports.mapValues { it.value.toCore() } },
                canConnect = { from, to -> latestCan(from, to) },
                point = { x, y ->
                    val at = created.toUnits(Offset(x.toFloat(), y.toFloat()))
                    Point(at.x.toDouble(), at.y.toDouble())
                },
                radius = { latestRadius },
                label = { latestLabel(it) },
                message = { m, names -> latestMessage(m, names) },
                announce = { text -> latestAnnounce?.invoke(text) },
            ),
        )
        created
    }
    DisposableEffect(handle) { onDispose { handle.core.dispose() } }
    return handle
}

/** Marks this element as the area wires are drawn in: positions are measured from its top left. */
public fun Modifier.connectSurface(handle: ConnectHandle): Modifier =
    onGloballyPositioned { handle.surfaceOrigin = it.positionInRoot() }

/**
 * Makes this element the port [key]: a drag pulls a wire out of it that snaps to ports that can take it; with the
 * keyboard Enter or Space starts one, arrows choose a port, Enter connects and Escape cancels. A click action (for
 * accessibility and agents) starts a wire on one port and connects it on the next. It makes the element focusable, so
 * don't add `focusable()` yourself.
 */
public fun Modifier.connectPort(handle: ConnectHandle, key: String, disabled: Boolean = false): Modifier = composed {
    val frame = remember { PointerFrame() }
    val host = LocalLayerHost.current
    DisposableEffect(handle, key) { onDispose { handle.ports.remove(key) } }
    val role = handle.role(key)
    val strings = LocalScreenReaderStrings.current
    var hadFocus by remember { mutableStateOf(false) }
    Modifier
        .trackFrame(frame)
        .onGloballyPositioned { handle.ports[key] = Rect(it.positionInRoot(), it.size.toSize()) }
        .pointerInput(handle, key, host, !disabled) {
            if (disabled) return@pointerInput
            sessionGestures(frame, host, begin = { handle.core.pointerDown(it, key) }, afterEvent = handle::sync)
        }
        .onPreviewKeyEvent { event ->
            if (disabled || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val input = event.toKeyInput()
            val drawn = handle.core.draft
            withChangeEvent(event) {
                when {
                    drawn?.keyboard == true -> handle.core.keydown(input).also { handle.sync() }
                    input.isActivation && !input.hasShortcutModifier -> handle.start(key)
                    else -> false
                }
            }
        }
        // Moving focus away, with Tab or a click elsewhere, ends a keyboard wire from this port.
        .onFocusChanged {
            val drawn = handle.core.draft
            if (!it.hasFocus && drawn?.keyboard == true && drawn.from == key && hadFocus) handle.cancel()
            hadFocus = it.hasFocus
        }
        .focusable(!disabled)
        .semantics {
            when (role) {
                PortRole.Source -> stateDescription = strings.connecting
                PortRole.Target -> stateDescription = strings.connectHere
                PortRole.Candidate -> stateDescription = strings.canConnect
                null -> {}
            }
            if (!disabled) {
                onClick {
                    val drawn = handle.core.draft
                    when {
                        drawn == null -> handle.start(key)
                        drawn.from == key -> {
                            handle.cancel()
                            true
                        }
                        else -> handle.target(key) && handle.commit()
                    }
                }
            }
        }
}
