package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.drag.AutoScroll
import com.mikepenz.uisdk.core.drag.DragOptions
import com.mikepenz.uisdk.core.drag.DragSession
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.drag.bindDrag
import com.mikepenz.uisdk.core.drag.dragThreshold
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.geometry.clampTo
import com.mikepenz.uisdk.core.geometry.formatNumber
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.gesture.toChangeSource
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.round

/** How [SpansState] reads and writes your span type: spans sit on a [track] between a [start] and an [end]. */
public interface SpanAdapter<S> {
    /** The span's unique key. */
    public fun key(span: S): String

    /** The track the span sits on. */
    public fun track(span: S): String

    /** Where the span starts, in your units. */
    public fun start(span: S): Double

    /** Where the span ends, in your units. */
    public fun end(span: S): Double

    /** A copy of [span] with a new track and range, keeping every other field of yours. */
    public fun with(span: S, track: String, start: Double, end: Double): S
}

/** The plain span: `id`, `track`, `start` and `end`. */
public data class SimpleSpan(val id: String, val track: String, val start: Double, val end: Double)

/** The [SpanAdapter] of [SimpleSpan]. */
public object SimpleSpanAdapter : SpanAdapter<SimpleSpan> {
    override fun key(span: SimpleSpan): String = span.id
    override fun track(span: SimpleSpan): String = span.track
    override fun start(span: SimpleSpan): Double = span.start
    override fun end(span: SimpleSpan): Double = span.end
    override fun with(span: SimpleSpan, track: String, start: Double, end: Double): SimpleSpan = span.copy(track = track, start = start, end = end)
}

/** What a change did to a span. */
public enum class SpanAction { Draw, Move, Resize, Delete }

/** Which end of a span a press pulls. */
public enum class SpanEdge { Start, End }

/** The direction tracks run: [X] across, like a Gantt chart's rows, or [Y] down, like a calendar's days. */
public enum class SpansAxis { X, Y }

/** Why spans changed (ui-sdk `SpansReason`). */
public enum class SpansReason(override val id: String) : ChangeReason {
    /** A pointer drew, moved or resized a span. */
    Drag("drag"),

    /** An arrow key moved or resized it. */
    MoveKey("move-key"),

    /** Delete or Backspace removed it. */
    RemovePress("remove-press"),

    /** Your code called [SpansState.update] or [SpansState.remove]. */
    Imperative("imperative"),
}

/** What `set` learns: the changed span's [key] and the [action], with `cancel()` on [details]. */
public class SpansChange(
    /** The reason and source. */
    public val details: ChangeDetails<SpansReason>,
    /** The span that changed. */
    public val key: String,
    /** What happened to it. */
    public val action: SpanAction,
)

/** The drag in progress: the [span] as it looks now and the [action] a pointer is doing to it. */
public data class SpansDraft<S>(val span: S, val action: SpanAction)

/** The kind of announcement. */
public enum class SpansMessageType { Draw, Move, Resize, Delete, Cancel }

/** What [SpansOptions.message] receives: the change [type], the [span] and its [label]. */
public data class SpansMessage<S>(val type: SpansMessageType, val span: S, val label: String)

/** The default English wording (ui-sdk `spansMessage`), like "Added Standup, Atlas, 9:30 to 11:00.". */
public fun <S> spansMessage(message: SpansMessage<S>): String = when (message.type) {
    SpansMessageType.Draw -> "Added ${message.label}."
    SpansMessageType.Move -> "Moved ${message.label}."
    SpansMessageType.Resize -> "Resized ${message.label}."
    SpansMessageType.Delete -> "Removed ${message.label}."
    SpansMessageType.Cancel -> "Canceled. ${message.label} is back where it was."
}

/** A span's lane when overlapping spans share a track: [lane] of [lanes], from 0. */
public data class SpanLane(val lane: Int, val lanes: Int)

/** A partial change for [SpansState.update]: leave a field null to keep it. */
public data class SpanPatch(val track: String? = null, val start: Double? = null, val end: Double? = null)

/**
 * The options of [SpansState] (ui-sdk `createSpans` options).
 *
 * @param adapter reads and writes your span type.
 * @param set asks for the new spans and returns whether they went through.
 * @param min where tracks start, in your units.
 * @param max where tracks end. When infinite, pointer positions map to the track's length in pixels.
 * @param step what every start and end snaps to, and what arrows move by.
 * @param minSize the shortest span. Defaults to one step.
 * @param maxSize the longest span.
 * @param axis the direction tracks run.
 * @param tracks the tracks in the order arrows across them go through. Defaults to the bound tracks in the order bound.
 * @param overlap whether spans on one track can overlap. When they can't, a drag stops where it would.
 * @param create makes the span a press on a track draws, or returns null to not draw. Without it nothing is drawn.
 * @param size how long a span a click on an empty track makes. Without it a click makes none.
 * @param disabled whether a span can't change.
 * @param label what screen readers call a span. Defaults to its track and range.
 * @param message the text screen readers hear for each change.
 * @param announce receives each announcement.
 * @param rtl whether the layout runs right to left, swapping Left and Right.
 * @param autoScroll scrolls while a drag nears an edge: the drag feeds it the pointer, the host ticks it every frame and
 * reports what scrolled through [SpansState.shiftTracks] and [SpansState.retarget].
 */
public class SpansOptions<S>(
    public val adapter: SpanAdapter<S>,
    public val set: (List<S>, SpansChange) -> Boolean,
    public val min: () -> Double = { 0.0 },
    public val max: () -> Double = { Double.POSITIVE_INFINITY },
    public val step: () -> Double = { 1.0 },
    public val minSize: (() -> Double)? = null,
    public val maxSize: (() -> Double)? = null,
    public val axis: SpansAxis = SpansAxis.Y,
    public val tracks: (() -> List<String>)? = null,
    public val overlap: Boolean = true,
    public val create: ((track: String, start: Double, end: Double) -> S?)? = null,
    public val size: () -> Double? = { null },
    public val disabled: (S) -> Boolean = { false },
    public val label: ((S) -> String)? = null,
    public val message: (SpansMessage<S>) -> String = { spansMessage(it) },
    public val announce: (String) -> Unit = {},
    public val rtl: () -> Boolean = { false },
    public val autoScroll: AutoScroll? = null,
)

private fun overlaps(aStart: Double, aEnd: Double, bStart: Double, bEnd: Double): Boolean = aStart < bEnd && bStart < aEnd

/** Whether the range `start..end` on [track] is clear of the other spans on that track, ignoring the one with [ignoreKey] (ui-sdk `isSpanFree`). */
public fun <S> isSpanFree(spans: List<S>, adapter: SpanAdapter<S>, track: String, start: Double, end: Double, ignoreKey: String? = null): Boolean =
    spans.none { adapter.track(it) == track && adapter.key(it) != ignoreKey && overlaps(start, end, adapter.start(it), adapter.end(it)) }

/** Whether [proposed] is clear of the other spans on its track (ui-sdk `isSpanFree`). */
public fun isSpanFree(spans: List<SimpleSpan>, proposed: SimpleSpan): Boolean =
    isSpanFree(spans, SimpleSpanAdapter, proposed.track, proposed.start, proposed.end, proposed.id)

/** Gives overlapping spans their lanes so they sit side by side; spans that overlap nothing get the whole track (ui-sdk `stackSpans`). */
public fun <S> stackSpans(spans: List<S>, adapter: SpanAdapter<S>): Map<String, SpanLane> {
    val result = LinkedHashMap<String, SpanLane>()
    spans.groupBy { adapter.track(it) }.values.forEach { onTrack ->
        val sorted = onTrack.sortedWith(compareBy({ adapter.start(it) }, { adapter.end(it) }))
        var cluster = mutableListOf<S>()
        var clusterEnd = Double.NEGATIVE_INFINITY
        fun flush() {
            if (cluster.isEmpty()) return
            val laneEnds = mutableListOf<Double>()
            val assigned = cluster.map { span ->
                val lane = laneEnds.indexOfFirst { it <= adapter.start(span) }.let { if (it < 0) laneEnds.size else it }
                if (lane == laneEnds.size) laneEnds += adapter.end(span) else laneEnds[lane] = adapter.end(span)
                adapter.key(span) to lane
            }
            assigned.forEach { (key, lane) -> result[key] = SpanLane(lane, laneEnds.size) }
            cluster = mutableListOf()
        }
        for (span in sorted) {
            if (cluster.isNotEmpty() && adapter.start(span) >= clusterEnd) flush()
            cluster += span
            clusterEnd = maxOf(clusterEnd, adapter.end(span))
        }
        flush()
    }
    return result
}

/** Gives overlapping [SimpleSpan]s their lanes (ui-sdk `stackSpans`). */
public fun stackSpans(spans: List<SimpleSpan>): Map<String, SpanLane> = stackSpans(spans, SimpleSpanAdapter)

/**
 * Draws, moves and resizes ranges on tracks, like events on a calendar or clips on a timeline (ui-sdk `createSpans`).
 * Hosts register each track's rectangle with [bindTrack] so pointer positions convert to values.
 */
public class SpansState<S> internal constructor(initial: List<S>, private val options: SpansOptions<S>) {
    private val a = options.adapter

    /** The committed spans. */
    public var spans: List<S> = initial
        private set

    /** The drag in progress, or null. */
    public var draft: SpansDraft<S>? = null
        private set

    private val trackRects = LinkedHashMap<String, Rect>()
    private var session: DragSession? = null
    private var pointerKind = PointerKind.Mouse
    private var pointer: Point? = null
    private var follow: ((Double, Double) -> Unit)? = null

    private fun drag(x: Double, y: Double, move: (Double, Double) -> Unit) {
        pointer = Point(x, y)
        follow = move
        options.autoScroll?.update(x, y)
        move(x, y)
    }

    /** Applies the drag at the last pointer position again, after the tracks scrolled under it. */
    public fun retarget() {
        val at = pointer ?: return
        follow?.invoke(at.x, at.y)
    }

    /** Moves every track by the distance its content scrolled ([dx], [dy] in pixels), before the host measures again. */
    public fun shiftTracks(dx: Double, dy: Double) {
        for ((track, r) in trackRects.toMap()) trackRects[track] = Rect(r.left - dx, r.top - dy, r.right - dx, r.bottom - dy)
    }

    /** Registers a track's rectangle in viewport coordinates, updated by the host as layout changes. */
    public fun bindTrack(track: String, rect: Rect) {
        trackRects[track] = rect
    }

    /** Removes a track. */
    public fun unbindTrack(track: String) {
        trackRects.remove(track)
    }

    /** Replaces the committed spans. */
    public fun updateSpans(next: List<S>) {
        spans = next
    }

    private fun trackOrder(): List<String> = options.tracks?.invoke() ?: trackRects.keys.toList()

    /** The spans to render, including one that's mid-drag (ui-sdk `spans.spans`). */
    public fun spans(): List<S> {
        val d = draft ?: return spans
        return when (d.action) {
            SpanAction.Draw -> spans + d.span
            else -> spans.map { if (a.key(it) == a.key(d.span)) d.span else it }
        }
    }

    /** One track's spans, as they show now. */
    public fun spansOn(track: String): List<S> = spans().filter { a.track(it) == track }

    /** What a pointer is doing to a span: draw, move or resize, or null. */
    public fun action(key: String): SpanAction? = draft?.takeIf { a.key(it.span) == key }?.action

    private fun labelOf(span: S): String =
        options.label?.invoke(span) ?: "${a.track(span)}, ${formatNumber(a.start(span))} to ${formatNumber(a.end(span))}"

    private fun snapValue(v: Double): Double {
        val step = options.step()
        val lo = options.min()
        val snapped = if (step > 0.0) lo + round((v - lo) / step) * step else v
        return clampTo(snapped, lo, options.max())
    }

    private fun rawAt(track: String, x: Double, y: Double): Double? {
        val rect = trackRects[track] ?: return null
        val frac = if (options.axis == SpansAxis.X) (x - rect.left) / rect.width else (y - rect.top) / rect.height
        val length = if (options.axis == SpansAxis.X) rect.width else rect.height
        val lo = options.min()
        val hi = options.max()
        return if (hi.isInfinite()) lo + frac * length else lo + frac * (hi - lo)
    }

    /** The value under a point on a track, snapped to the step (ui-sdk `valueAt`), or null for an unknown track. */
    public fun valueAt(track: String, x: Double, y: Double): Double? = rawAt(track, x, y)?.let { snapValue(it) }

    private fun trackAt(x: Double, y: Double, fallback: String): String {
        val vertical = options.axis == SpansAxis.X
        return trackRects.entries.firstOrNull { (_, r) -> if (vertical) y >= r.top && y < r.bottom else x >= r.left && x < r.right }?.key ?: fallback
    }

    private val minLength: Double get() = options.minSize?.invoke() ?: options.step()

    /** The free gap `lo..hi` on [track] around [at], ignoring [ignoreKey]; null when [at] is inside another span. */
    private fun gap(track: String, ignoreKey: String?, at: Double): Pair<Double, Double>? {
        var lo = options.min()
        var hi = options.max()
        for (n in spans) {
            if (a.track(n) != track || a.key(n) == ignoreKey) continue
            val s = a.start(n)
            val e = a.end(n)
            if (s < at && at < e) return null
            if (e <= at) lo = maxOf(lo, e)
            if (s >= at) hi = minOf(hi, s)
        }
        return lo to hi
    }

    private fun commit(next: List<S>, key: String, action: SpanAction, reason: SpansReason, source: ChangeSource, span: S): Boolean {
        val details = ChangeDetails(reason, source)
        if (!options.set(next, SpansChange(details, key, action)) || details.canceled) return false
        spans = next
        val type = when (action) {
            SpanAction.Draw -> SpansMessageType.Draw
            SpanAction.Move -> SpansMessageType.Move
            SpanAction.Resize -> SpansMessageType.Resize
            SpanAction.Delete -> SpansMessageType.Delete
        }
        options.announce(options.message(SpansMessage(type, span, labelOf(span))))
        return true
    }

    private fun finishDrag(canceled: Boolean, source: ChangeSource) {
        val d = draft
        draft = null
        session = null
        pointer = null
        follow = null
        options.autoScroll?.stop()
        if (d == null) return
        val key = a.key(d.span)
        if (canceled) {
            val original = spans.firstOrNull { a.key(it) == key } ?: d.span
            options.announce(options.message(SpansMessage(SpansMessageType.Cancel, original, labelOf(original))))
            return
        }
        val next = if (d.action == SpanAction.Draw) spans + d.span else spans.map { if (a.key(it) == key) d.span else it }
        if (next != spans) commit(next, key, d.action, SpansReason.Drag, source, d.span)
    }

    /** Ends a drag and puts its span back, like when the window loses focus mid-drag (ui-sdk `spans.cancel`). */
    public fun cancel() {
        session?.cancel()
    }

    // ---- pointer ----------------------------------------------------------------------------------------------

    /**
     * A press on empty space of [track]: a drag draws a new span, a click makes one of `size` when set. Returns the
     * [DragSession] to feed the pointer's later events to, or null when nothing can be drawn (no `create`, `create` returned null,
     * or not the primary button). `create` runs once per press and the span it makes keeps its identity while the range is dragged out.
     */
    public fun trackPointerDown(down: PointerInput, track: String): DragSession? {
        val create = options.create ?: return null
        if (down.button != 0 || down.defaultPrevented) return null
        val anchor = valueAt(track, down.x, down.y) ?: return null
        val base = create(track, anchor, anchor + minLength) ?: return null
        session?.stop()
        pointerKind = down.kind
        var started = false
        val s = bindDrag(
            down,
            DragOptions(
                threshold = dragThreshold,
                cancelOnEscape = true,
                onStart = {
                    started = true
                    true
                },
                onMove = { sample -> drag(sample.x, sample.y) { x, y -> drawTo(track, anchor, base, x, y) } },
                onEnd = { _, canceled ->
                    if (!started && !canceled) {
                        val length = options.size()
                        if (length != null) {
                            val start = minOf(anchor, options.max() - length).coerceAtLeast(options.min())
                            val end = start + length
                            if (options.overlap || isSpanFree(spans, a, track, start, end)) {
                                draft = SpansDraft(a.with(base, track, start, end), SpanAction.Draw)
                            }
                        }
                    }
                    finishDrag(canceled, pointerKind.toChangeSource())
                },
            ),
        )
        session = s
        return s
    }

    private fun drawTo(track: String, anchor: Double, base: S, x: Double, y: Double) {
        val cur = valueAt(track, x, y) ?: anchor
        var start = minOf(anchor, cur)
        var end = maxOf(anchor, cur)
        if (end - start < minLength) {
            if (cur >= anchor) end = start + minLength else start = end - minLength
        }
        options.maxSize?.invoke()?.let { limit ->
            if (end - start > limit) {
                if (cur >= anchor) end = start + limit else start = end - limit
            }
        }
        if (!options.overlap) {
            val g = gap(track, null, if (cur >= anchor) start else end)
            if (g != null) {
                start = maxOf(start, g.first)
                end = minOf(end, g.second)
            } else {
                return
            }
        }
        start = maxOf(start, options.min())
        end = minOf(end, options.max())
        if (end - start >= minLength - 1e-9) {
            draft = SpansDraft(a.with(base, track, start, end), SpanAction.Draw)
        }
    }

    /**
     * A press on span [key]: a drag moves it (onto another track too), and a press on an edge ([edge]) pulls that end.
     * Returns the [DragSession] to feed the pointer's later events to, or null when the span can't change.
     */
    public fun spanPointerDown(down: PointerInput, key: String, edge: SpanEdge? = null): DragSession? {
        val span = spans.firstOrNull { a.key(it) == key } ?: return null
        if (down.button != 0 || down.defaultPrevented || options.disabled(span)) return null
        val track0 = a.track(span)
        val start0 = a.start(span)
        val end0 = a.end(span)
        val grab = rawAt(track0, down.x, down.y) ?: return null
        session?.stop()
        pointerKind = down.kind
        val s = bindDrag(
            down,
            DragOptions(
                threshold = dragThreshold,
                cancelOnEscape = true,
                onMove = { sample ->
                    drag(sample.x, sample.y) { x, y ->
                        if (edge == null) moveTo(span, track0, start0, end0, grab, x, y) else pullEdge(span, track0, start0, end0, edge, x, y)
                    }
                },
                onEnd = { _, canceled -> finishDrag(canceled, pointerKind.toChangeSource()) },
            ),
        )
        session = s
        return s
    }

    private fun moveTo(span: S, track0: String, start0: Double, end0: Double, grab: Double, x: Double, y: Double) {
        val track = trackAt(x, y, track0)
        val now = rawAt(track, x, y) ?: return
        val length = end0 - start0
        var start = snapValue(start0 + (now - grab))
        start = clampTo(start, options.min(), options.max() - length)
        if (!options.overlap) {
            val at = if (track == track0) (start0 + end0) / 2 else start + length / 2
            val g = gap(track, a.key(span), at) ?: return
            if (g.second - g.first < length) return
            start = clampTo(start, g.first, g.second - length)
        }
        draft = SpansDraft(a.with(span, track, start, start + length), SpanAction.Move)
    }

    private fun pullEdge(span: S, track: String, start0: Double, end0: Double, edge: SpanEdge, x: Double, y: Double) {
        val now = valueAt(track, x, y) ?: return
        var start = start0
        var end = end0
        val maxLen = options.maxSize?.invoke() ?: Double.POSITIVE_INFINITY
        if (edge == SpanEdge.Start) {
            start = clampTo(now, maxOf(options.min(), end0 - maxLen), end0 - minLength)
        } else {
            end = clampTo(now, start0 + minLength, minOf(options.max(), start0 + maxLen))
        }
        if (!options.overlap) {
            val g = gap(track, a.key(span), (start0 + end0) / 2) ?: return
            start = maxOf(start, g.first)
            end = minOf(end, g.second)
            if (end - start < minLength) return
        }
        draft = SpansDraft(a.with(span, track, start, end), SpanAction.Resize)
    }

    // ---- keyboard & code --------------------------------------------------------------------------------------

    /**
     * Moves, resizes or removes a span from the keyboard. For tracks running across ([SpansAxis.X]): Left and Right move
     * the span one step, Shift with them moves its end, Up and Down change track and Delete or Backspace removes it; for
     * tracks running down the arrows swap. Each press commits at once. Returns whether it handled the key.
     */
    public fun keydown(input: KeyInput, key: String): Boolean {
        val span = spans.firstOrNull { a.key(it) == key } ?: return false
        if (options.disabled(span) || input.hasShortcutModifier) return false
        if (input.key == "Delete" || input.key == "Backspace") {
            remove(key, SpansReason.RemovePress, ChangeSource.Keyboard)
            return true
        }
        val along = if (options.axis == SpansAxis.X) "ArrowLeft" to "ArrowRight" else "ArrowUp" to "ArrowDown"
        val across = if (options.axis == SpansAxis.X) "ArrowUp" to "ArrowDown" else "ArrowLeft" to "ArrowRight"
        val flip = options.rtl() && options.axis == SpansAxis.X
        val step = options.step()
        val track = a.track(span)
        val start = a.start(span)
        val end = a.end(span)
        when (input.key) {
            along.first, along.second -> {
                val forward = (input.key == along.second) != flip
                val delta = if (forward) step else -step
                if (input.shift) {
                    val newEnd = clampTo(end + delta, start + minLength, minOf(options.max(), start + (options.maxSize?.invoke() ?: Double.POSITIVE_INFINITY)))
                    apply(span, track, start, newEnd, SpanAction.Resize)
                } else {
                    val length = end - start
                    val newStart = clampTo(start + delta, options.min(), options.max() - length)
                    apply(span, track, newStart, newStart + length, SpanAction.Move)
                }
            }
            across.first, across.second -> {
                val order = trackOrder()
                val i = order.indexOf(track)
                val back = input.key == across.first
                val target = order.getOrNull(if (back) i - 1 else i + 1) ?: return true
                if (i >= 0) apply(span, target, start, end, SpanAction.Move)
            }
            else -> return false
        }
        return true
    }

    private fun apply(span: S, track: String, start: Double, end: Double, action: SpanAction): Boolean {
        val key = a.key(span)
        if (!options.overlap && !isSpanFree(spans, a, track, start, end, key)) return false
        val updated = a.with(span, track, start, end)
        if (updated == span) return false
        val next = spans.map { if (a.key(it) == key) updated else it }
        return commit(next, key, action, SpansReason.MoveKey, ChangeSource.Keyboard, updated)
    }

    /**
     * Changes a span from your code (ui-sdk `update`), following the same range and overlap rules as a drag.
     * `disabled` is a rule for people, so a locked span can still change. Returns whether the change went through.
     */
    public fun update(key: String, patch: SpanPatch): Boolean {
        val span = spans.firstOrNull { a.key(it) == key } ?: return false
        val track = patch.track ?: a.track(span)
        val start = patch.start ?: a.start(span)
        val end = patch.end ?: a.end(span)
        if (start < options.min() || end > options.max() || end - start < minLength - 1e-9) return false
        options.maxSize?.invoke()?.let { if (end - start > it + 1e-9) return false }
        if (!options.overlap && !isSpanFree(spans, a, track, start, end, key)) return false
        val updated = a.with(span, track, start, end)
        if (updated == span) return false
        val action = if (end - start != a.end(span) - a.start(span)) SpanAction.Resize else SpanAction.Move
        return commit(spans.map { if (a.key(it) == key) updated else it }, key, action, SpansReason.Imperative, ChangeSource.Programmatic, updated)
    }

    /** Removes a span (ui-sdk `remove`). Returns whether it went through. */
    public fun remove(key: String): Boolean = remove(key, SpansReason.Imperative, ChangeSource.Programmatic)

    private fun remove(key: String, reason: SpansReason, source: ChangeSource): Boolean {
        val span = spans.firstOrNull { a.key(it) == key } ?: return false
        return commit(spans.filter { a.key(it) != key }, key, SpanAction.Delete, reason, source, span)
    }

    /** Stops any drag, for when the owner is destroyed. */
    public fun dispose() {
        session?.stop()
        session = null
        draft = null
    }
}

/** Creates a [SpansState] over [spans] (ui-sdk `createSpans`). */
public fun <S> createSpans(spans: List<S>, options: SpansOptions<S>): SpansState<S> = SpansState(spans, options)
