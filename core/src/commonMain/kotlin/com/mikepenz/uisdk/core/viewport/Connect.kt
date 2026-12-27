package com.mikepenz.uisdk.core.viewport

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.drag.DragOptions
import com.mikepenz.uisdk.core.drag.DragSession
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.drag.bindDrag
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.toChangeSource
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.abs

/** The connection being drawn (ui-sdk `ConnectDraft`): the port it starts [from], the port it would land [to] (or null), its loose end ([x], [y]) and whether the [keyboard] started it. */
public data class ConnectDraft(val from: String, val to: String?, val x: Double, val y: Double, val keyboard: Boolean)

/** Why a connection was made (ui-sdk `ConnectReason`). */
public enum class ConnectReason(override val id: String) : ChangeReason {
    /** A pointer let go on a port. */
    Drag("drag"),

    /** Enter or Space connected it, or your code called [ConnectState.commit] without one. */
    ConnectKey("connect-key"),
}

/** A port's part in the line being drawn, for styling. */
public enum class PortRole { Source, Target, Candidate }

/** The step an announcement is about. */
public enum class ConnectMessageType { Start, Target, Connect, Cancel }

/** What [ConnectOptions.message] receives. [to] is null for [ConnectMessageType.Start] and [ConnectMessageType.Cancel]. */
public data class ConnectMessage(val type: ConnectMessageType, val from: String, val to: String?)

/** The default English sentence for a step (ui-sdk `connectMessage`), like "Connected Prompt to Answer.". */
public fun connectMessage(message: ConnectMessage, label: (String) -> String): String = when (message.type) {
    ConnectMessageType.Start -> "Connecting from ${label(message.from)}. Arrows choose a port, Enter connects, Escape cancels."
    ConnectMessageType.Target -> "To ${message.to?.let(label) ?: ""}."
    ConnectMessageType.Connect -> "Connected ${label(message.from)} to ${message.to?.let(label) ?: ""}."
    ConnectMessageType.Cancel -> "Canceled."
}

/**
 * The options of [ConnectState] (ui-sdk `createConnect` options).
 *
 * @param connect makes the connection and returns whether it went through.
 * @param ports measures the ports' rectangles in client coordinates; read once when a connection starts.
 * @param canConnect whether `from` can connect to `to`. Defaults to any other port.
 * @param point turns a client point into your units, like a viewport's `toCanvas`. Defaults to client pixels.
 * @param radius how near, in screen pixels, the pointer must come to a port's middle to snap to it.
 * @param label a port's readable name. Defaults to its key.
 * @param message what screen readers hear.
 * @param announce receives each announcement.
 */
public class ConnectOptions(
    public val connect: (String, String, ChangeDetails<ConnectReason>) -> Boolean,
    public val ports: () -> Map<String, Rect>,
    public val canConnect: (String, String) -> Boolean = { _, _ -> true },
    public val point: (Double, Double) -> Point = { x, y -> Point(x, y) },
    public val radius: () -> Double = { 28.0 },
    public val label: (String) -> String = { it },
    public val message: (ConnectMessage, (String) -> String) -> String = ::connectMessage,
    public val announce: (String) -> Unit = {},
)

/**
 * Draws connections between ports with the pointer or the keyboard, like wires between nodes (ui-sdk `createConnect`).
 * A drag pulls a loose line out of a port; near a port that can take it the end snaps on and letting go connects.
 */
public class ConnectState internal constructor(private val options: ConnectOptions) {
    /** The connection being drawn, or null. */
    public var draft: ConnectDraft? = null
        private set

    private var snapshot: Map<String, Rect> = emptyMap()
    private var session: DragSession? = null
    private var pointerSource = ChangeSource.Mouse

    /** Whether a connection is being drawn (ui-sdk `active()`). */
    public fun active(): Boolean = draft != null

    private fun candidates(from: String): List<String> =
        snapshot.keys.filter { it != from && options.canConnect(from, it) }

    /** The port's part in the line being drawn: source, target, candidate, or null for a port that can't take it (ui-sdk `role`). */
    public fun role(key: String): PortRole? {
        val d = draft ?: return null
        return when {
            key == d.from -> PortRole.Source
            key == d.to -> PortRole.Target
            key in candidates(d.from) -> PortRole.Candidate
            else -> null
        }
    }

    private fun say(type: ConnectMessageType, from: String, to: String?) {
        options.announce(options.message(ConnectMessage(type, from, to), options.label))
    }

    /**
     * A press on the port [from]: draws a line out of it that follows the pointer. Letting go near a port that can take it
     * connects; Escape lets go without connecting. Ports are measured once, now. Returns the [DragSession] to feed.
     */
    public fun pointerDown(down: PointerInput, from: String): DragSession? {
        if (down.button != 0 || down.defaultPrevented) return null
        session?.stop()
        snapshot = options.ports()
        pointerSource = down.kind.toChangeSource()
        val start = options.point(down.x, down.y)
        draft = ConnectDraft(from, null, start.x, start.y, keyboard = false)
        val s = bindDrag(
            down,
            DragOptions(
                cancelOnEscape = true,
                onMove = { sample ->
                    val target = nearest(from, sample.x, sample.y)
                    val end = options.point(sample.x, sample.y)
                    draft = ConnectDraft(from, target, end.x, end.y, keyboard = false)
                },
                onEnd = { _, canceled ->
                    session = null
                    val d = draft
                    if (canceled || d?.to == null) {
                        draft = null
                    } else {
                        commit(ConnectReason.Drag)
                    }
                },
            ),
        )
        session = s
        return s
    }

    private fun nearest(from: String, x: Double, y: Double): String? {
        val at = Point(x, y)
        val radius = options.radius()
        return candidates(from)
            .map { it to (snapshot.getValue(it).center.distanceTo(at)) }
            .filter { it.second <= radius }
            .minByOrNull { it.second }
            ?.first
    }

    /** Starts a connection from [from] for the keyboard. Returns false when no port can take a line from it. */
    public fun start(from: String): Boolean {
        snapshot = options.ports()
        if (from !in snapshot || candidates(from).isEmpty()) return false
        session?.stop()
        session = null
        val center = options.point(snapshot.getValue(from).centerX, snapshot.getValue(from).centerY)
        draft = ConnectDraft(from, null, center.x, center.y, keyboard = true)
        say(ConnectMessageType.Start, from, null)
        return true
    }

    /** Points the line at a port, or at none with null. Returns false for a port that can't take it or when nothing is drawn. */
    public fun target(to: String?): Boolean {
        val d = draft ?: return false
        if (to == null) {
            val center = options.point(snapshot[d.from]?.centerX ?: d.x, snapshot[d.from]?.centerY ?: d.y)
            draft = d.copy(to = null, x = center.x, y = center.y)
            return true
        }
        if (to !in candidates(d.from)) return false
        val end = options.point(snapshot.getValue(to).centerX, snapshot.getValue(to).centerY)
        draft = d.copy(to = to, x = end.x, y = end.y)
        say(ConnectMessageType.Target, d.from, to)
        return true
    }

    /** Makes the connection the line points at and ends it. Returns whether it went through; the draft is cleared either way. */
    public fun commit(reason: ConnectReason = ConnectReason.ConnectKey): Boolean {
        val d = draft ?: return false
        val to = d.to
        draft = null
        session = null
        if (to == null) return false
        val source = if (reason == ConnectReason.ConnectKey) ChangeSource.Keyboard else pointerSource
        val details = ChangeDetails(reason, source)
        val ok = options.connect(d.from, to, details) && !details.canceled
        if (ok) say(ConnectMessageType.Connect, d.from, to)
        return ok
    }

    /** Ends the connection without making it. Announces "Canceled." for a keyboard connection. */
    public fun cancel() {
        val d = draft ?: return
        session?.stop()
        session = null
        draft = null
        if (d.keyboard) say(ConnectMessageType.Cancel, d.from, null)
    }

    /**
     * Keys while a keyboard connection is drawn: arrows point the line at the nearest port that can take it in their
     * direction, Enter or Space connects, Escape cancels, Tab cancels and returns false so focus moves on. Returns whether
     * it handled the key.
     */
    public fun keydown(input: KeyInput): Boolean {
        val d = draft ?: return false
        if (!d.keyboard) return false
        when (input.key) {
            "Enter", " " -> commit(ConnectReason.ConnectKey)
            "Escape" -> cancel()
            "Tab" -> {
                cancel()
                return false
            }
            "ArrowLeft" -> move(d, -1.0, 0.0)
            "ArrowRight" -> move(d, 1.0, 0.0)
            "ArrowUp" -> move(d, 0.0, -1.0)
            "ArrowDown" -> move(d, 0.0, 1.0)
            else -> return false
        }
        return true
    }

    private fun move(d: ConnectDraft, dirX: Double, dirY: Double) {
        val reference = (d.to ?: d.from).let { snapshot[it] }?.center ?: return
        val best = candidates(d.from)
            .filter { it != d.to }
            .mapNotNull { key ->
                val c = snapshot.getValue(key).center
                val vx = c.x - reference.x
                val vy = c.y - reference.y
                val along = vx * dirX + vy * dirY
                if (along <= 0.0) return@mapNotNull null
                val across = abs(vx * dirY - vy * dirX)
                key to (along + 2 * across)
            }
            .minByOrNull { it.second }
            ?.first
        if (best != null) target(best)
    }

    /** Stops any drag, for when the owner is destroyed. */
    public fun dispose() {
        session?.stop()
        session = null
        draft = null
    }
}

/** Creates a [ConnectState] (ui-sdk `createConnect`). */
public fun createConnect(options: ConnectOptions): ConnectState = ConnectState(options)
