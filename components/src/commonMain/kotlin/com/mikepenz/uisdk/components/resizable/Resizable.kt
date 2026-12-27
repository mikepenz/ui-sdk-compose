package com.mikepenz.uisdk.components.resizable

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.mikepenz.uisdk.components.common.LayoutPartElement
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.common.agentHides
import com.mikepenz.uisdk.components.common.agentNumberArg
import com.mikepenz.uisdk.components.common.agentNumberOrNull
import com.mikepenz.uisdk.components.common.agentOption
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.drag.dragSource
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.move.defaultResizeCursor
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentValue
import com.mikepenz.uisdk.compose.semantics.hideSubtreeFromAccessibility
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.move.ResizeEdge

private data class PanelLayoutId(val id: String)

private data class HandleLayoutId(val key: Any)

/** The storage [Resizable] uses for `autoSaveId` when none is given: in memory, shared by the process. */
public val DefaultResizableStorage: ResizableStorage = InMemoryResizableStorage()

/** Imperative API of a [Resizable] group (ui-sdk `createResizableController`); panels are addressed by id or index. */
@Stable
public class ResizableApi internal constructor(private val runtime: ResizableRuntime) {
    /** The layout in percent per panel. */
    public val layout: List<Double> get() = runtime.layout

    /** Sets the layout, fitted to the panels' bounds so it sums to 100, reporting [reason]. `false` when unchanged or canceled. */
    public fun setLayout(layout: List<Double>, reason: ResizableReason = ResizableReason.Imperative): Boolean =
        runtime.setLayout(layout, reason)

    /** Collapses a collapsible panel; its neighbours absorb the space. */
    public fun collapse(panel: String, reason: ResizableReason = ResizableReason.Imperative): Boolean =
        runtime.collapsePanel(runtime.indexOfPanel(panel), reason)

    /** Collapses the collapsible panel at [panel]. */
    public fun collapse(panel: Int, reason: ResizableReason = ResizableReason.Imperative): Boolean =
        runtime.collapsePanel(panel, reason)

    /** Restores a collapsed panel to the size it had before, or its minimum. */
    public fun expand(panel: String, reason: ResizableReason = ResizableReason.Imperative): Boolean =
        runtime.expandPanel(runtime.indexOfPanel(panel), reason)

    /** Restores the collapsed panel at [panel]. */
    public fun expand(panel: Int, reason: ResizableReason = ResizableReason.Imperative): Boolean =
        runtime.expandPanel(panel, reason)

    /** Resizes a panel; neighbours absorb the difference. */
    public fun resize(panel: String, size: UiSize, reason: ResizableReason = ResizableReason.Imperative): Boolean =
        runtime.resizePanel(runtime.indexOfPanel(panel), size, reason)

    /** Resizes the panel at [panel]. */
    public fun resize(panel: Int, size: UiSize, reason: ResizableReason = ResizableReason.Imperative): Boolean =
        runtime.resizePanel(panel, size, reason)

    /** Whether a panel is collapsed. */
    public fun isCollapsed(panel: String): Boolean = runtime.isCollapsed(panel)

    /** Whether the panel at [panel] is collapsed. */
    public fun isCollapsed(panel: Int): Boolean = runtime.order.getOrNull(panel)?.let(runtime::isCollapsed) ?: false
}

/** Creates the controller handed to a [Resizable]. */
@Composable
public fun rememberResizableController(): Controller<ResizableApi> = rememberController()

/** Parts of a [Resizable] group: [ResizablePanel]s with a [ResizableHandle] between each pair. */
@UiPartScope
public class ResizableScope internal constructor(private val runtime: ResizableRuntime) {
    /** The controller API of this group, for parts of your own. */
    public val api: ResizableApi = ResizableApi(runtime)

    /**
     * `ResizablePanel`: a share of the group. [defaultSize] starts it (panels without one share the rest evenly), [minSize]/[maxSize]
     * bound it (percent, px or rem); a [collapsible] panel collapses to [collapsedSize] (default 0, then its content leaves the
     * accessibility tree and focus order) when its handle is dragged past half way below [minSize], by Enter, or a double press.
     *
     * [size] or [onSizeChange] makes the panel keep its width in dp (height in a vertical group) as the group resizes; the
     * panels without either share the rest. [size] controls the width, without it the panel starts at [defaultSize].
     * [onSizeChange] fires with every change a handle, key or the controller makes to the width (before `onLayoutChange`;
     * `details.cancel()` refuses it). A group too small for the width shows less, reports nothing to the panel and gives the
     * width back when it grows. With every panel keeping a width the last one takes what the others leave. A group with a
     * controlled `layout` is sized by that alone: [onSizeChange] still reports, and [size] is not allowed.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun ResizablePanel(
        modifier: Modifier = Modifier,
        id: String? = null,
        defaultSize: UiSize? = null,
        minSize: UiSize? = null,
        maxSize: UiSize? = null,
        collapsible: Boolean = false,
        collapsedSize: UiSize = UiSize.Fraction(0.0),
        size: Dp? = null,
        onSizeChange: ((Dp, ChangeDetails<ResizableReason>) -> Unit)? = null,
        render: PartRender<ResizablePanelState>? = null,
        content: @Composable (ResizablePanelState) -> Unit,
    ) {
        require(size == null || !runtime.controlledLayout) { "Control a Resizable by `layout` or its panels by `size`, not both" }
        val panelId = id ?: remember { runtime.autoId() }
        val spec = PanelSpec(
            id = panelId,
            defaultSize = defaultSize,
            minSize = minSize,
            maxSize = maxSize,
            collapsible = collapsible,
            collapsedSize = collapsedSize,
            keepsWidth = (size != null || onSizeChange != null) && !runtime.controlledLayout,
            size = size?.value?.toDouble(),
        )
        // Nothing else would lay the group out again for a declaration that changed.
        val owner = remember { Any() }
        if (runtime.registerPanel(owner, spec, onSizeChange)) SideEffect { runtime.revision.bump() }
        DisposableEffect(runtime, panelId) { onDispose { runtime.unregisterPanel(owner, panelId) } }
        runtime.revision.read()
        val collapsed = runtime.isCollapsed(panelId)
        val hidden = collapsed && (runtime.boundsOf(runtime.indexOfPanel(panelId))?.collapsed ?: 0.0) <= EPSILON
        val state = ResizablePanelState(runtime.orientation, runtime.sizeOf(panelId), collapsed, collapsible)
        // Hidden last on the node that draws the panel, so that it keeps the wiring: that is the panel's own element,
        // or the box around an element of the app.
        val hide = if (hidden) Modifier.hideSubtreeFromAccessibility() else Modifier
        PartElement(
            render,
            state,
            // A panel collapsed to nothing is closed off here, around an element of the app.
            library = modifier
                .layoutId(PanelLayoutId(panelId))
                .clipToBounds()
                .then(if (hidden) Modifier.focusGroup().focusProperties { onEnter = { cancelFocusChange() } } else Modifier)
                .then(if (render == null) Modifier else hide),
            wiring = Modifier.uiSlot("resizable-panel").agentOption(runtime, panelId).then(if (render == null) hide else Modifier),
            content = { content(state) },
        )
    }

    /**
     * `ResizableHandle` between the panel before and the panel after it: a window splitter. Drag it (Escape restores the start layout),
     * use the arrow keys along the axis (Shift: large step; Home/End as far as allowed), Enter to collapse or restore a collapsible
     * neighbour, or double press (collapse/restore, otherwise reset to the starting layout). Give it a size across the group.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun ResizableHandle(
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        label: String? = null,
        render: PartRender<ResizableHandleState>? = null,
        content: @Composable (ResizableHandleState) -> Unit = {},
    ) {
        runtime.revision.read()
        val key = remember { Any() }
        val index = runtime.indexOfHandle(key)
        val off = disabled || runtime.disabled
        SideEffect { if (off) runtime.disabledHandles.add(key) else runtime.disabledHandles.remove(key) }
        DisposableEffect(runtime, key) { onDispose { val _ = runtime.disabledHandles.remove(key) } }
        val horizontal = runtime.orientation == Orientation.Horizontal
        val interaction = rememberInteractionState(disabled = off)
        val requester = remember { FocusRequester() }
        val bounds = runtime.boundsOf(index)
        val size = runtime.layout.getOrNull(index) ?: 0.0
        val dragging = runtime.dragging && runtime.draggingHandle == index
        var source = ChangeSource.Mouse
        val state = ResizableHandleState(runtime.orientation, off, dragging, interaction.value.hovered, interaction.value)
        PartElement(
            render,
            state,
            library = modifier.layoutId(HandleLayoutId(key)),
            wiring = Modifier
                .uiSlot("resizable-handle")
                .interactionTracking(interaction, focusable = false)
                .dragSource(
                    disabled = off,
                    threshold = 0.0,
                    onStart = { down ->
                        source = if (down.kind == com.mikepenz.uisdk.core.gesture.PointerKind.Touch) ChangeSource.Touch else ChangeSource.Mouse
                        runtime.startDrag(index)
                        true
                    },
                    onMove = { sample -> runtime.dragBy(index, if (horizontal) sample.movementX else sample.movementY, source) },
                    onEnd = { _, canceled -> runtime.endDrag(canceled, source) },
                )
                .pointerInput(runtime, index, off) {
                    if (off) return@pointerInput
                    detectTapGestures(onDoubleTap = { runtime.doubleActivate(index, ChangeSource.Mouse) })
                }
                .pointerHoverIcon(if (off) PointerIcon.Default else defaultResizeCursor(if (horizontal) ResizeEdge.E else ResizeEdge.S))
                .focusRequester(requester)
                .focusable(enabled = !off)
                .onPreviewKeyEvent { event ->
                    if (off || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.key == Key.Escape) return@onPreviewKeyEvent runtime.dragging.also { if (it) runtime.endDrag(true, source) }
                    if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                    val step = runtime.arrowStep(large = event.isShiftPressed)
                    val forward = if (horizontal) (if (runtime.rtl) Key.DirectionLeft else Key.DirectionRight) else Key.DirectionDown
                    val backward = if (horizontal) (if (runtime.rtl) Key.DirectionRight else Key.DirectionLeft) else Key.DirectionUp
                    when (event.key) {
                        forward -> runtime.keyMove(index, step).let { true }
                        backward -> runtime.keyMove(index, -step).let { true }
                        Key.MoveHome -> runtime.keyMove(index, -HUGE).let { true }
                        Key.MoveEnd -> runtime.keyMove(index, HUGE).let { true }
                        Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> runtime.toggleCollapse(index, ChangeSource.Keyboard)
                        else -> false
                    }
                }
                .uiRole(
                    UiRole.Slider,
                    disabled = off,
                    valueNow = size.toFloat(),
                    valueRange = (if (bounds?.collapsible == true) bounds.collapsed else bounds?.min ?: 0.0).toFloat()..(bounds?.max ?: 100.0).toFloat(),
                    label = label,
                    stateDescription = percentText(size),
                )
                .semantics {
                    setProgress { target ->
                        if (off) {
                            false
                        } else {
                            runtime.report(runtime.model.move(runtime.layout, index, target - runtime.layout.take(index + 1).sum()), ResizableReason.StepKey, ChangeSource.Virtual)
                            true
                        }
                    }
                },
            content = { content(state) },
        )
    }
}

private const val HUGE = 1e9

private fun percentText(size: Double): String {
    val rounded = kotlin.math.round(size * 10.0) / 10.0
    return (if (rounded == kotlin.math.floor(rounded)) rounded.toLong().toString() else rounded.toString()) + "%"
}

/**
 * ui-sdk `Resizable`: a group of [ResizableScope.ResizablePanel]s separated by [ResizableScope.ResizableHandle]s.
 *
 * [layout] (percent per panel, summing to 100) makes the group controlled, [defaultLayout] seeds it; [onLayoutChange] fires on every drag
 * frame and key press (callback first, `details.cancel()` refuses an uncontrolled change), [onLayoutCommit] once when an interaction ends.
 * With [autoSaveId] the layout is saved to [storage] when an interaction completes and restored when the group first lays out (each set of panel ids keeps its own). [step] and
 * [largeStep] (percent) size arrow keys; [keyStep] gives the arrow step in another unit (`UiSize.Px(16.0)` is 16 dp)
 * and wins over [step]. RTL reverses a horizontal group. Give the group a bounded size along its axis.
 * [render] draws an element around the layout of the group instead ([PartRender]).
 *
 * For agents it declares the named actions `setLayout(size…)` (percent per panel), `collapse(panel)` and `expand(panel)`
 * (by panel id; the value of the group lists the ids and sizes, those of panels hidden from the agent left out, and
 * `setLayout` then also takes the sizes of the shown panels only), each off until the app's policy lists it
 * (`resizable.collapse`). They are refused when the group is disabled, for sizes the panels do not allow, where a boundary
 * that would move has no enabled handle, for a change of the size of a panel that is hidden from the agent, and when the
 * change is canceled. Changes report [ResizableReason.Imperative]
 * with `ChangeSource.Agent`, and an accepted one is committed (`onLayoutCommit`).
 */
@Composable
public fun Resizable(
    modifier: Modifier = Modifier,
    orientation: Orientation = Orientation.Horizontal,
    layout: List<Double>? = null,
    defaultLayout: List<Double>? = null,
    onLayoutChange: ((List<Double>, ChangeDetails<ResizableReason>) -> Unit)? = null,
    onLayoutCommit: ((List<Double>, ChangeDetails<ResizableReason>) -> Unit)? = null,
    disabled: Boolean = false,
    step: Double = 1.0,
    largeStep: Double = 10.0,
    keyStep: UiSize? = null,
    autoSaveId: String? = null,
    storage: ResizableStorage? = null,
    controller: Controller<ResizableApi>? = null,
    render: PartRender<ResizableGroupState>? = null,
    content: @Composable ResizableScope.(ResizableGroupState) -> Unit,
) {
    val runtime = remember { ResizableRuntime() }
    val rtl = isRtl()
    runtime.orientation = orientation
    runtime.rtl = rtl
    runtime.disabled = disabled
    runtime.step = step
    runtime.largeStep = largeStep
    runtime.keyStep = keyStep
    runtime.controlledLayout = layout != null
    runtime.defaultLayout = defaultLayout
    runtime.autoSaveId = autoSaveId
    runtime.storage = storage ?: if (autoSaveId != null) DefaultResizableStorage else null
    runtime.onLayoutChange = onLayoutChange
    runtime.onLayoutCommit = onLayoutCommit
    runtime.revision.read()
    val scope = remember(runtime) { ResizableScope(runtime) }
    controller?.AttachEffect(scope.api)
    val horizontal = orientation == Orientation.Horizontal
    SideEffect {
        if (layout != null) runtime.syncControlled(layout)
        runtime.flushResize()
    }
    val state = ResizableGroupState(orientation, disabled, runtime.dragging, runtime.layout)
    val gate = rememberAgentActionGate(disabled = disabled, readOnly = false)
    val actions = listOf(
        gate.action("setLayout", agentNumberArg("size", rest = true)) { values ->
            runtime.agentSetLayout(values.map { agentNumberOrNull(it)!! })
        },
        gate.action("collapse", AgentArg("panel")) { values -> runtime.agentCollapse(values.single(), collapsed = true) },
        gate.action("expand", AgentArg("panel")) { values -> runtime.agentCollapse(values.single(), collapsed = false) },
    )
    val measure = MeasurePolicy { measurables, constraints ->
        runtime.revision.read()
        val maxMain = if (horizontal) constraints.maxWidth else constraints.maxHeight
        val minMain = if (horizontal) constraints.minWidth else constraints.minHeight
        val total = if (maxMain == Constraints.Infinity) minMain else maxMain
        val maxCross = if (horizontal) constraints.maxHeight else constraints.maxWidth
        val minCross = if (horizontal) constraints.minHeight else constraints.minWidth
        val cross = if (maxCross == Constraints.Infinity) minCross else maxCross
        val handles = measurables.filter { it.layoutId is HandleLayoutId }.map {
            it to it.measure(
                if (horizontal) Constraints(0, total, cross, cross) else Constraints(cross, cross, 0, total),
            )
        }
        val handlePx = handles.sumOf { (_, p) -> if (horizontal) p.width else p.height }
        val available = (total - handlePx).coerceAtLeast(0)
        val previousOrder = runtime.order
        val previousLayout = runtime.layout
        val previousHandles = runtime.handleOrder
        runtime.reconcile(
            available.toDouble(),
            density.toDouble(),
            layout,
            measurables.mapNotNull { (it.layoutId as? PanelLayoutId)?.id },
            measurables.mapNotNull { (it.layoutId as? HandleLayoutId)?.key },
        )
        if (runtime.order != previousOrder || runtime.layout != previousLayout || runtime.handleOrder != previousHandles) runtime.revision.bump()
        val sizes = runtime.pixels(available)
        val items = ArrayList<Pair<androidx.compose.ui.layout.Placeable, Int>>()
        var handleIndex = 0
        for (m in measurables) {
            val id = m.layoutId
            if (id is PanelLayoutId) {
                val px = sizes.getOrElse(runtime.indexOfPanel(id.id)) { 0 }
                val p = m.measure(if (horizontal) Constraints.fixed(px, cross) else Constraints.fixed(cross, px))
                items += p to px
            } else {
                items += handles[handleIndex++].second to (if (horizontal) handles[handleIndex - 1].second.width else handles[handleIndex - 1].second.height)
            }
        }
        val width = if (horizontal) total else cross
        val height = if (horizontal) cross else total
        layout(width, height) {
            var offset = 0
            for ((p, main) in items) {
                if (horizontal) {
                    val x = if (rtl) total - offset - main else offset
                    p.place(IntOffset(x, 0))
                } else {
                    p.place(IntOffset(0, offset))
                }
                offset += main
            }
        }
    }
    val strings = LocalScreenReaderStrings.current
    LayoutPartElement(
        render,
        state,
        library = modifier,
        wiring = Modifier
            .uiSlot("resizable")
            .agentActions(actions)
            .agentValue {
                runtime.order.filterNot { agentHides(runtime, it) }.joinToString { "$it ${percentText(runtime.sizeOf(it))}" }.ifEmpty { null }
            }
            .semantics { contentDescription = strings.resizablePanels },
    ) { element -> Layout(content = { scope.content(state) }, modifier = element, measurePolicy = measure) }
}
