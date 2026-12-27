package com.mikepenz.uisdk.components.resizable

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.unit.Dp
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.common.agentHides
import com.mikepenz.uisdk.compose.change.Revision
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.abs
import kotlin.math.roundToInt

/** Why a [Resizable] layout changed (ui-sdk reasons). */
public enum class ResizableReason(override val id: String) : ChangeReason {
    /** A handle was dragged. */
    Drag("drag"),

    /** An arrow, Home or End key moved a handle. */
    StepKey("step-key"),

    /** Enter or a double press collapsed or restored a panel. */
    Collapse("collapse"),

    /** A double press reset a handle that has no collapsible panel beside it. */
    HandleReset("handle-reset"),

    /** The group resized and panels with pixel or rem bounds were clamped, or panels keeping a dp width changed share. */
    Resize("resize"),

    /** The controller or your code changed the layout. */
    Imperative("imperative"),
}

/** State of the [Resizable] group: its [orientation], whether a handle is being [dragging], and the [layout] in percent per panel. */
public data class ResizableGroupState(
    val orientation: Orientation,
    val disabled: Boolean,
    val dragging: Boolean,
    val layout: List<Double>,
)

/** State of a panel: [size] in percent of the shared space (ui-sdk's `--resizable-panel-size`), whether it is [collapsed]. */
public data class ResizablePanelState(
    val orientation: Orientation,
    val size: Double,
    val collapsed: Boolean,
    val collapsible: Boolean,
)

/** State of a handle. */
public data class ResizableHandleState(
    val orientation: Orientation,
    val disabled: Boolean,
    val dragging: Boolean,
    val hovering: Boolean,
    val interaction: com.mikepenz.uisdk.core.interaction.InteractionState,
)

/** Widths closer than this, in dp, are the same: a width comes back through a `Float` and a percentage. */
private const val DP_EPSILON = 0.01

/** Percent: how close sizes an agent wrote have to be to what they stand for. */
private const val AGENT_EPSILON = 0.001

/** Mutable runtime of a resizable group: declarations of its parts, the layout in percent and the interaction state. */
internal class ResizableRuntime {
    val revision: Revision = Revision()
    var orientation: Orientation = Orientation.Horizontal
    var rtl: Boolean = false
    var disabled: Boolean = false
    var step: Double = 1.0
    var largeStep: Double = 10.0
    var keyStep: UiSize? = null

    /** Whether the app controls the percent layout, which then sizes every panel. */
    var controlledLayout: Boolean = false

    // Declarations made while composing, in composition order.
    private val specs = HashMap<String, PanelSpec>()
    private val sizeCallbacks = HashMap<String, (Dp, ChangeDetails<ResizableReason>) -> Unit>()
    private val owners = HashMap<String, Any>()
    private var autoIds = 0

    /** The handles in layout order, as seen by the last layout pass. */
    var handleOrder: List<Any> = emptyList()
        private set

    /** The composed handles a person cannot move. */
    val disabledHandles: HashSet<Any> = HashSet()

    var model: ResizableModel = ResizableModel(emptyList(), 0.0)
        private set
    var order: List<String> = emptyList()
        private set
    var layout: List<Double> = emptyList()
        private set
    var initial: List<Double> = emptyList()
        private set

    /** The space the panels share, in pixels and in dp. */
    private var groupPx: Double = 0.0
    private var groupDp: Double = 0.0

    /** The dp width each panel that keeps one should have. A group too small for it shows less and leaves this alone. */
    private val kept = HashMap<String, Double>()
    private var initialKept: Map<String, Double> = emptyMap()
    private var startKept: Map<String, Double> = emptyMap()
    private val restoreWidths = HashMap<String, Double>()

    var dragging: Boolean = false
        private set
    var draggingHandle: Int = -1
        private set
    private var startLayout: List<Double> = emptyList()
    private var dragAccum: Double = 0.0
    private val restoreSizes = HashMap<String, Double>()
    private var pendingResize = false

    var defaultLayout: List<Double>? = null
    var autoSaveId: String? = null
    var storage: ResizableStorage? = null
    var restored = false
    var syncedIn: List<Double>? = null
    var syncedOut: List<Double>? = null

    var onLayoutChange: ((List<Double>, ChangeDetails<ResizableReason>) -> Unit)? = null
    var onLayoutCommit: ((List<Double>, ChangeDetails<ResizableReason>) -> Unit)? = null

    fun autoId(): String = "panel-${autoIds++}"

    /** Takes a panel's declaration; `true` when a panel declared before now says something else. */
    /**
     * Declares a panel of [owner]. The latest owner of an id keeps it: a panel composed anew, as inside another element,
     * declares itself before the one it replaces is disposed.
     */
    fun registerPanel(owner: Any, spec: PanelSpec, onSizeChange: ((Dp, ChangeDetails<ResizableReason>) -> Unit)?): Boolean {
        owners[spec.id] = owner
        if (onSizeChange != null) sizeCallbacks[spec.id] = onSizeChange else sizeCallbacks.remove(spec.id)
        val previous = specs.put(spec.id, spec)
        return previous != null && previous != spec
    }

    fun unregisterPanel(owner: Any, id: String) {
        if (owners[id] !== owner) return
        owners.remove(id)
        specs.remove(id)
        sizeCallbacks.remove(id)
        revision.bump()
    }

    /** The position of handle [key] among the handles, or -1 before the first layout. */
    fun indexOfHandle(key: Any): Int = handleOrder.indexOf(key)

    fun indexOfPanel(id: String): Int = order.indexOf(id)

    fun sizeOf(id: String): Double = layout.getOrNull(order.indexOf(id)) ?: 0.0

    fun isCollapsed(id: String): Boolean {
        val i = order.indexOf(id)
        return i >= 0 && model.isCollapsed(layout, i)
    }

    fun boundsOf(index: Int): PanelBounds? = model.bounds.getOrNull(index)

    /**
     * Brings [layout] in line with the declared panels and the shared size [available] (px). A new set of panels starts from
     * the controlled/saved/default/declared sizes; the same set is only refitted to bounds that depend on pixels and to the
     * widths its panels keep.
     */
    fun reconcile(available: Double, density: Double, controlled: List<Double>?, ids: List<String>, handles: List<Any>) {
        handleOrder = handles
        val list = ids.mapNotNull { specs[it] }
        val collapsed = order.filterIndexedTo(HashSet()) { i, _ -> i < model.count && i < layout.size && model.isCollapsed(layout, i) }
        val resized = available != groupPx
        groupPx = available
        groupDp = available / density
        model = ResizableModel(list, groupDp)
        // A width to keep means nothing while the group has none.
        if (groupDp <= 0.0 && list.any { it.keepsWidth }) {
            if (ids != order) {
                order = emptyList()
                layout = emptyList()
            }
            return
        }
        var sized = false
        for (spec in list) {
            if (!spec.keepsWidth) kept.remove(spec.id)
            val size = spec.size ?: continue
            if (abs((kept[spec.id] ?: -1.0) - size) > DP_EPSILON) {
                kept[spec.id] = size
                sized = true
            }
        }
        if (ids != order || layout.size != ids.size) {
            order = ids
            val saved = readSaved(ids, first = !restored)
            restored = true
            val given = controlled?.takeIf { it.size == ids.size }
            if (given != null) {
                layout = given
            } else {
                val start = saved?.let { restoredLayout(it) }
                    ?: defaultLayout?.takeIf { it.size == ids.size }
                    ?: declaredLayout()
                layout = settle(start, collapsedIn(model.fit(start)), kept)
            }
            keepMissing()
            initial = layout
            initialKept = HashMap(kept)
            return
        }
        val fitted = settle(layout, collapsed, kept)
        if (fitted.zip(layout).any { (a, b) -> abs(a - b) > EPSILON }) {
            layout = fitted
            // A width the app just set, or took back, is its own doing and not reported to it.
            if (resized || !sized) pendingResize = true
        }
        keepMissing()
    }

    /** The layout the panels declare; the ones keeping a width remember a `defaultSize` given in dp even if it does not fit. */
    private fun declaredLayout(): List<Double> {
        for (spec in model.specs) {
            if (!spec.keepsWidth) continue
            when (val size = spec.defaultSize) {
                is UiSize.Dp -> keep(spec.id, size.value.value.toDouble())
                else -> {}
            }
        }
        return model.initialLayout()
    }

    private fun restoredLayout(saved: List<UiSize>): List<Double> = saved.mapIndexed { i, size ->
        if (size is UiSize.Dp && model.specs.getOrNull(i)?.keepsWidth == true) keep(order[i], size.value.value.toDouble())
        model.percentOf(size, 0.0)
    }

    /** Remembers [width] for a panel that has none yet. */
    private fun keep(id: String, width: Double) {
        if (id !in kept) kept[id] = width
    }

    private fun keepMissing() {
        if (groupDp <= 0.0) return
        model.specs.forEachIndexed { i, spec ->
            if (spec.keepsWidth && i < layout.size) keep(spec.id, layout[i] / 100.0 * groupDp)
        }
    }

    private fun collapsedIn(of: List<Double>): Set<String> =
        order.filterIndexedTo(HashSet()) { i, _ -> i < model.count && i < of.size && model.isCollapsed(of, i) }

    /** The panels that hold their width. With every panel keeping one, the last takes what the others leave. */
    private fun holding(): Set<Int> {
        val all = model.specs.indices.filter { model.specs[it].keepsWidth }
        return (if (all.size == model.count) all.dropLast(1) else all).toSet()
    }

    /**
     * [weights] brought to the current group: each panel holding a width gets the [preferred] one, the others share the rest
     * in the proportion they have in [weights], and the whole is fitted to the bounds. [collapsed] panels stay collapsed.
     */
    private fun settle(weights: List<Double>, collapsed: Set<String>, preferred: Map<String, Double>): List<Double> {
        val held = holding()
        if (held.isEmpty() || groupDp <= 0.0 || weights.size != model.count) return model.fit(weights)
        val result = weights.toMutableList()
        val free = ArrayList<Int>()
        model.specs.forEachIndexed { i, spec ->
            val bounds = model.bounds[i]
            when {
                spec.id in collapsed && spec.size == null -> result[i] = bounds.collapsed
                i !in held -> free += i
                else -> preferred[spec.id]?.let {
                    val share = it / groupDp * 100.0
                    // Only the app collapses a panel by its width; a group that grew does not.
                    result[i] = if (spec.size == null) share.coerceAtLeast(bounds.min) else share
                }
            }
        }
        val rest = (100.0 - result.indices.filter { it !in free }.sumOf { result[it] }).coerceAtLeast(0.0)
        val shares = free.sumOf { weights[it] }
        for (i in free) {
            val share = if (shares > EPSILON) weights[i] * rest / shares else rest / free.size
            // Squeezed, a panel stops at its minimum and the held ones give way; it does not collapse.
            result[i] = share.coerceAtLeast(model.bounds[i].min)
        }
        return model.fit(result, held)
    }

    /** Whole pixels per panel out of [available]. A held width is rounded on its own, so no neighbour's rounding moves it. */
    fun pixels(available: Int): IntArray {
        val result = IntArray(layout.size)
        val held = holding().filter { it < layout.size }.toSet()
        held.forEach { result[it] = (layout[it] / 100.0 * available).roundToInt().coerceIn(0, available) }
        val free = layout.indices.filter { it !in held }
        val space = (available - result.sum()).coerceAtLeast(0)
        val shares = if (held.isEmpty()) 100.0 else free.sumOf { layout[it] }
        var cumulative = 0.0
        var placed = 0
        for (i in free) {
            cumulative += layout[i]
            val end = when {
                i == free.last() -> space
                shares > EPSILON -> (cumulative / shares * space).roundToInt().coerceIn(placed, space)
                else -> placed
            }
            result[i] = end - placed
            placed = end
        }
        return result
    }

    /**
     * The layout saved for these panels; at the [first] layout also the one under the group's own key, when it names no other
     * panels (one the app or an earlier version wrote).
     */
    private fun readSaved(ids: List<String>, first: Boolean): List<UiSize>? {
        val key = autoSaveId?.let(::resizableStorageKey) ?: return null
        val own = decodeLayout(storage?.getItem(panelsKey(key, ids)))
        if (own != null || !first) return own?.takeIf { it.size == ids.size }
        val panels = storage?.getItem("$key:panels")
        if (panels != null && panels != ids.joinToString(",")) return null
        return decodeLayout(storage?.getItem(key))?.takeIf { it.size == ids.size }
    }

    private fun panelsKey(key: String, ids: List<String>): String = "$key:${ids.joinToString(",")}"

    /** Delivers a refit caused by a group resize (reason `resize`); call outside layout. */
    fun flushResize() {
        if (!pendingResize) return
        pendingResize = false
        onLayoutChange?.invoke(layout, ChangeDetails(ResizableReason.Resize, ChangeSource.Programmatic))
        revision.bump()
    }

    /** Applies controlled [value] unless the state already shows it (or showed the result of an identical earlier sync). */
    fun syncControlled(value: List<Double>) {
        if (value.size != order.size || value == layout) return
        if (value == syncedIn && layout == syncedOut) return
        layout = value
        syncedIn = value
        syncedOut = layout
        revision.bump()
    }

    private fun remember(from: List<Double>, to: List<Double>) {
        for (i in order.indices) {
            val id = order[i]
            val wasCollapsed = model.isCollapsed(from, i)
            val isCollapsed = model.isCollapsed(to, i)
            if (!wasCollapsed && isCollapsed) {
                restoreSizes[id] = from[i]
                restoreWidths[id] = from[i] / 100.0 * groupDp
            }
        }
    }

    /** The share panel [index] had before it collapsed: a panel that keeps its width comes back that wide. */
    private fun restoreSize(index: Int): Double? {
        val id = order.getOrNull(index) ?: return null
        if (model.specs.getOrNull(index)?.keepsWidth != true || groupDp <= 0.0) return restoreSizes[id]
        return restoreWidths[id]?.let { it / groupDp * 100.0 }
    }

    /**
     * Reports [next] (callbacks first: each panel whose dp width changes, then the layout); returns whether it was accepted.
     */
    fun report(next: List<Double>, reason: ResizableReason, source: ChangeSource): Boolean {
        if (next == layout) return false
        val details = ChangeDetails(reason, source)
        val moved = order.indices.filter { abs(next[it] - layout[it]) / 100.0 * groupDp > DP_EPSILON }
        for (i in moved) {
            sizeCallbacks[order[i]]?.invoke(Dp((next[i] / 100.0 * groupDp).toFloat()), details)
            if (details.canceled) return false
        }
        onLayoutChange?.invoke(next, details)
        if (details.canceled) return false
        remember(layout, next)
        layout = next
        for (i in moved) if (order[i] in kept) kept[order[i]] = next[i] / 100.0 * groupDp
        revision.bump()
        return true
    }

    /** Reports the end of an interaction and saves the layout when `autoSaveId` is set. */
    fun commit(reason: ResizableReason, source: ChangeSource) {
        onLayoutCommit?.invoke(layout, ChangeDetails(reason, source))
        save()
    }

    fun save() {
        val key = autoSaveId?.let(::resizableStorageKey) ?: return
        val widths = order.indices.mapNotNull { i -> kept[order[i]]?.let { i to it } }.toMap()
        val text = encodeLayout(layout, widths)
        storage?.setItem(key, text)
        storage?.setItem("$key:panels", order.joinToString(","))
        storage?.setItem(panelsKey(key, order), text)
    }

    // ---- interactions --------------------------------------------------------------------------------------------

    fun startDrag(handle: Int) {
        startLayout = layout
        startKept = HashMap(kept)
        dragAccum = 0.0
        dragging = true
        draggingHandle = handle
        revision.bump()
    }

    /** The pointer moved by [movement] px along the axis since the last report. */
    fun dragBy(handle: Int, movement: Double, source: ChangeSource) {
        if (!dragging || groupPx <= 0.0) return
        dragAccum += movement
        val delta = dragAccum / groupPx * 100.0 * (if (rtl && orientation == Orientation.Horizontal) -1.0 else 1.0)
        report(model.move(startLayout, handle, delta, fixedBoundaries()), ResizableReason.Drag, source)
    }

    fun endDrag(canceled: Boolean, source: ChangeSource) {
        if (!dragging) return
        dragging = false
        draggingHandle = -1
        if (canceled) {
            if (report(startLayout, ResizableReason.Drag, source)) kept.putAll(startKept)
        } else {
            commit(ResizableReason.Drag, source)
        }
        revision.bump()
    }

    private fun fixedBoundaries(): Set<Int> = handleOrder.indices.filterTo(HashSet()) { handleOrder[it] in disabledHandles }

    /** How far an arrow key moves a handle, in percent; [keyStep] stands in for [step] when set. */
    fun arrowStep(large: Boolean): Double = if (large) largeStep else keyStep?.let { model.percentOf(it, step) } ?: step

    /** A key moved handle [handle] by [delta] percent (positive grows the earlier panel). */
    fun keyMove(handle: Int, delta: Double): Boolean {
        val moved = report(model.move(layout, handle, delta, fixedBoundaries()), ResizableReason.StepKey, ChangeSource.Keyboard)
        if (moved) commit(ResizableReason.StepKey, ChangeSource.Keyboard)
        return moved
    }

    /** The collapsible panel next to [handle] (the earlier one first, collapsed ones preferred), or -1. */
    private fun collapsibleNear(handle: Int): Int {
        val candidates = listOf(handle, handle + 1).filter { model.bounds.getOrNull(it)?.collapsible == true }
        return candidates.firstOrNull { model.isCollapsed(layout, it) } ?: candidates.firstOrNull() ?: -1
    }

    /** Collapses or restores the collapsible panel beside [handle]; `false` when there is none. */
    fun toggleCollapse(handle: Int, source: ChangeSource): Boolean {
        val panel = collapsibleNear(handle)
        if (panel < 0) return false
        val next = if (model.isCollapsed(layout, panel)) {
            model.expand(layout, panel, restoreSize(panel))
        } else {
            model.collapse(layout, panel)
        } ?: return true
        if (report(next, ResizableReason.Collapse, source)) commit(ResizableReason.Collapse, source)
        return true
    }

    /** Double press: collapse/restore where possible, otherwise put the boundary back where the layout started. */
    fun doubleActivate(handle: Int, source: ChangeSource) {
        if (toggleCollapse(handle, source)) return
        val boundary = layout.take(handle + 1).sum()
        val starting = if (holding().isEmpty()) initial else settle(initial, collapsedIn(initial), initialKept)
        val original = starting.take(handle + 1).sum()
        val next = model.move(layout, handle, original - boundary, fixedBoundaries())
        if (report(next, ResizableReason.HandleReset, source)) commit(ResizableReason.HandleReset, source)
    }

    // ---- agents ----------------------------------------------------------------------------------------------------

    /**
     * `setLayout` of an agent: only sizes the panels allow and only boundaries that an enabled handle moves. An accepted
     * change is committed, as the end of a drag is.
     */
    fun agentSetLayout(sizes: List<Double>): String? {
        if (order.isEmpty()) return AgentRefusal.UNAVAILABLE
        // A hidden panel is not in the group's value, so the sizes may be those of the shown panels only.
        val shown = order.filterNot { agentHides(this, it) }.toSet()
        val given = sizes.iterator()
        val next = if (shown.isNotEmpty() && shown.size < order.size && sizes.size == shown.size) {
            order.indices.map { if (order[it] in shown) given.next() else layout[it] }
        } else {
            sizes
        }
        if (next.size != order.size) return AgentRefusal.ARGUMENTS
        if (!same(model.fit(next), next)) return AgentRefusal.OUT_OF_RANGE
        // A panel that is hidden from the agent keeps its size.
        if (order.indices.any { agentHides(this, order[it]) && !same(listOf(next[it]), listOf(layout[it])) }) return AgentRefusal.UNAVAILABLE
        return agentApply(next)
    }

    /** `collapse` and `expand` of an agent, for the panel with [id]. */
    fun agentCollapse(id: String, collapsed: Boolean): String? {
        val index = order.indexOf(id)
        if (index < 0) return AgentRefusal.NO_OPTION
        if (agentHides(this, id)) return AgentRefusal.UNAVAILABLE
        if (model.bounds.getOrNull(index)?.collapsible != true) return AgentRefusal.UNAVAILABLE
        if (model.isCollapsed(layout, index) == collapsed) return null
        val next = if (collapsed) model.collapse(layout, index) else model.expand(layout, index, restoreSize(index))
        return if (next == null) AgentRefusal.UNAVAILABLE else agentApply(next)
    }

    /** Whether every boundary that [next] moves has a handle a person could move it with. */
    private fun movable(next: List<Double>): Boolean {
        var from = 0.0
        var to = 0.0
        return (0 until order.size - 1).all { boundary ->
            from += layout[boundary]
            to += next[boundary]
            val handle = handleOrder.getOrNull(boundary)
            abs(from - to) <= AGENT_EPSILON || (handle != null && handle !in disabledHandles)
        }
    }

    private fun same(a: List<Double>, b: List<Double>): Boolean =
        a.size == b.size && a.indices.all { abs(a[it] - b[it]) <= AGENT_EPSILON }

    private fun agentApply(next: List<Double>): String? = when {
        same(next, layout) -> null
        !movable(next) -> AgentRefusal.UNAVAILABLE
        !report(next, ResizableReason.Imperative, ChangeSource.Programmatic) -> AgentRefusal.CANCELED
        else -> {
            commit(ResizableReason.Imperative, ChangeSource.Agent)
            null
        }
    }

    // ---- imperative ------------------------------------------------------------------------------------------------

    fun setLayout(value: List<Double>, reason: ResizableReason): Boolean {
        if (value.size != order.size) return false
        return report(model.fit(value), reason, ChangeSource.Programmatic)
    }

    fun collapsePanel(index: Int, reason: ResizableReason): Boolean {
        val next = model.collapse(layout, index) ?: return false
        return report(next, reason, ChangeSource.Programmatic)
    }

    fun expandPanel(index: Int, reason: ResizableReason): Boolean {
        val next = model.expand(layout, index, restoreSize(index)) ?: return false
        return report(next, reason, ChangeSource.Programmatic)
    }

    fun resizePanel(index: Int, size: UiSize, reason: ResizableReason): Boolean {
        if (index !in order.indices) return false
        if (size !is UiSize.Fraction && groupDp <= 0.0) return false
        val percent = model.percentOf(size, 0.0)
        return report(model.resizePanel(layout, index, percent), reason, ChangeSource.Programmatic)
    }
}
