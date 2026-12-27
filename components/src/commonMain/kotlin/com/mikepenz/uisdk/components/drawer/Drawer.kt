@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.mikepenz.uisdk.components.drawer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.PartText
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.common.agentRequest
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.overlay.AskedSize
import com.mikepenz.uisdk.components.overlay.LocalOverlayViewport
import com.mikepenz.uisdk.components.overlay.OverlayApi
import com.mikepenz.uisdk.components.overlay.OverlayBackdrop
import com.mikepenz.uisdk.components.overlay.OverlayBackdropState
import com.mikepenz.uisdk.components.overlay.OverlayClose
import com.mikepenz.uisdk.components.overlay.OverlayCloseState
import com.mikepenz.uisdk.components.overlay.OverlayContext
import com.mikepenz.uisdk.components.overlay.OverlayDescription
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.overlay.OverlayShortcut
import com.mikepenz.uisdk.components.overlay.OverlayShortcutState
import com.mikepenz.uisdk.components.overlay.OverlayTitle
import com.mikepenz.uisdk.components.overlay.OverlayTrigger
import com.mikepenz.uisdk.components.overlay.OverlayTriggerState
import com.mikepenz.uisdk.components.overlay.OverlayViewport
import com.mikepenz.uisdk.components.overlay.PopupSurface
import com.mikepenz.uisdk.components.overlay.TrapFocus
import com.mikepenz.uisdk.components.overlay.agentDismiss
import com.mikepenz.uisdk.components.overlay.overlayProviders
import com.mikepenz.uisdk.components.overlay.recordAskedSize
import com.mikepenz.uisdk.components.overlay.rememberOverlay
import com.mikepenz.uisdk.components.overlay.setOpen
import com.mikepenz.uisdk.components.overlay.uiDescription
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.platform.isRtl
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.PopupFinalFocus
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.popup.popupExpanded
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.gesture.SheetPhysics
import com.mikepenz.uisdk.core.gesture.rubberBand
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.popup.AbortSignal
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.PopupResult
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlinx.coroutines.Deferred
import kotlin.math.roundToInt

/** Why a [Drawer] opened or closed: the dialog reasons, `swipe` when a drag dismissed it. */
public typealias DrawerReason = PopupReason

/** The physical edge a drawer sits on, with `Start`/`End` resolved. */
public enum class DrawerEdge { Top, Right, Bottom, Left }

/** Resolves [side] for a layout direction. */
public fun Side.resolve(rtl: Boolean): DrawerEdge = when (this) {
    Side.Top -> DrawerEdge.Top
    Side.Right -> DrawerEdge.Right
    Side.Bottom -> DrawerEdge.Bottom
    Side.Left -> DrawerEdge.Left
    Side.Start -> if (rtl) DrawerEdge.Right else DrawerEdge.Left
    Side.End -> if (rtl) DrawerEdge.Left else DrawerEdge.Right
}

/** State of the [Drawer] root. */
public data class DrawerState(
    val open: Boolean,
    val side: DrawerEdge,
    val snapPoint: UiSize,
    val expanded: Boolean,
    val dragging: Boolean,
    val interactive: Boolean,
    val stack: Int,
    val payload: Any?,
)

/**
 * State of the drawer's content: the `data-*` attributes and the CSS variables of ui-sdk. [progress] is
 * `--drawer-progress` (0 closed, 1 fully shown), [dim] `--drawer-dim`, [expand] `--drawer-expand` (0 at the second largest
 * snap point and below, 1 at the largest) and [stack] `--drawer-stack`. [progress], [dim] and [expand] follow the sheet
 * while it moves, on its way out too, and are 0 once it is gone. [driver] is `data-driver`: what moves the sheet, never
 * [DrawerDriver.Auto].
 */
public data class DrawerContentState(
    val open: Boolean,
    val side: DrawerEdge,
    val snapPoint: UiSize,
    val expanded: Boolean,
    val interactive: Boolean,
    val dragging: Boolean,
    val progress: Float,
    val dim: Float,
    val expand: Float,
    val stack: Int,
    val nested: Boolean,
    val nestedOpen: Boolean,
    val startingStyle: Boolean,
    val endingStyle: Boolean,
    val pending: Boolean,
    val payload: Any?,
    val driver: DrawerDriver = DrawerDriver.Pointer,
)

/** State of the Handle part (`data-snap-point`, `data-expanded`). */
public data class DrawerHandleState(val snapPoint: UiSize, val expanded: Boolean, val interaction: InteractionState? = null)

/**
 * State of the Outlet part: the drawer's progress, to animate an outside element with the sheet (ui-sdk `keyframes`:
 * interpolate with [expand], 0 collapsed to 1 at the largest snap point).
 */
public data class DrawerOutletState(val open: Boolean, val progress: Float, val dim: Float, val expand: Float)

/**
 * The state shared by the parts of one drawer: snap points, the current one, the drag, the motion and the measured
 * geometry. Lengths are in px.
 *
 * What shows is `(extent - dragClose) * entrance`: the extent is where the sheet rests ([moving] while it travels),
 * [dragClose] what a gesture took off it, [entrance] the way in and out.
 */
@Stable
internal class DrawerContext(val ctx: OverlayContext, val snap: ControllableState<UiSize, DrawerSnapReason>) {
    var points: List<UiSize> = listOf(UiSize.Content)
    var edge: DrawerEdge by mutableStateOf(DrawerEdge.Bottom)
    var dismissible: Boolean = true
    var modalBase: Boolean = true
    var modalAbove: UiSize? by mutableStateOf(null)
    var closeOnOutsidePress: Boolean = true
    var animated: Boolean = false
    var physics: SheetPhysics = SheetPhysics()
    var density: Float = 1f
    var requestedDriver: DrawerDriver by mutableStateOf(DrawerDriver.Auto)
    var expandOnScroll: Boolean by mutableStateOf(true)
    var openedByTouch: Boolean by mutableStateOf(false)
    var sheet by mutableStateOf(IntSize.Zero)
    var viewportExtent by mutableDoubleStateOf(0.0)

    /** The room inside the Viewport part's modifier, when there is one. */
    var viewportPartSize by mutableStateOf<IntSize?>(null)

    var dragClose by mutableDoubleStateOf(0.0)
    var dragging by mutableStateOf(false)

    /** 0 out of the window, 1 in. A drawer that is open from the start does not slide in. */
    var entrance by mutableDoubleStateOf(if (ctx.handle.open) 1.0 else 0.0)

    /** The point the sheet rests at or travels to; null until it has one, then [snap] counts. */
    var settled by mutableStateOf<UiSize?>(null)

    /** Where the sheet is between two rest positions, or while a gesture holds it. */
    var moving by mutableStateOf<Double?>(null)

    /** Counted up to restart the motion: when a gesture takes the sheet and when it lets go. */
    var gestures by mutableIntStateOf(0)

    /** The speed the last gesture left the sheet with, px per ms, positive growing. The motion takes it. */
    var releaseVelocity: Double = 0.0

    /** The same for a swipe that dismisses, as a share of the sheet per ms. */
    var closeVelocity: Double = 0.0

    /** A swipe asked a controlled owner to close and has no answer yet. */
    var awaitingClose: Boolean = false

    val vertical: Boolean get() = edge == DrawerEdge.Top || edge == DrawerEdge.Bottom
    val full: Double get() = if (vertical) sheet.height.toDouble() else sheet.width.toDouble()
    val sizes: List<Double> get() = sizesFor(full)

    fun sizesFor(full: Double): List<Double> = resolveSnapPoints(points, viewportExtent, full)

    private fun sizeOf(point: UiSize, full: Double): Double =
        resolveSnapPoint(if (point in points) point else points.first(), viewportExtent, full)

    fun sizeOf(point: UiSize): Double = sizeOf(point, full)

    val currentIndex: Int get() = points.indexOf(snap.value).let { if (it < 0) 0 else it }
    val currentSize: Double get() = sizes.getOrElse(currentIndex) { full }

    /** How much of the sheet shows right now, rubber banded when dragged past the largest point. */
    val visible: Double get() = visibleFor(full)

    fun visibleFor(full: Double): Double {
        val max = sizesFor(full).maxOrNull() ?: full
        var raw = (moving ?: sizeOf(settled ?: snap.value, full)) - dragClose
        if (dragClose < 0.0 && raw > max) {
            val dimension = physics.rubberBandDimension?.let { it * density } ?: full.coerceAtLeast(1.0)
            raw = max + rubberBand(raw - max, dimension, physics.rubberBand)
        }
        return raw.coerceAtLeast(0.0) * entrance.coerceAtLeast(0.0)
    }

    val interactive: Boolean
        get() {
            val above = modalAbove ?: return false
            return currentSize <= resolveSnapPoint(above, viewportExtent, full)
        }

    val expanded: Boolean get() = sizes.isNotEmpty() && currentSize >= (sizes.maxOrNull() ?: 0.0) && sizes.size > 1

    /** ui-sdk `data-driver`: what moves the sheet. */
    val driver: DrawerDriver
        get() {
            val scrolls = when (requestedDriver) {
                DrawerDriver.Pointer -> false
                DrawerDriver.ScrollSnap -> true
                DrawerDriver.Auto -> openedByTouch && modalAbove == null && expandOnScroll
            }
            return if (scrolls && edge == DrawerEdge.Bottom) DrawerDriver.ScrollSnap else DrawerDriver.Pointer
        }

    private val shown: Boolean get() = ctx.handle.open || ctx.handle.mounted

    val progress: Float
        get() = when {
            !shown -> 0f
            full <= 0.0 -> entrance.coerceIn(0.0, 1.0).toFloat()
            else -> (visible / full).coerceIn(0.0, 1.0).toFloat()
        }

    val expand: Float
        get() {
            val sorted = sizes.sorted()
            val visible = visible
            if (!shown || sorted.isEmpty() || visible <= 0.0) return 0f
            if (sorted.size < 2) return if (visible >= sorted.last()) 1f else 0f
            val lo = sorted[sorted.size - 2]
            val hi = sorted.last()
            return if (hi <= lo) 1f else ((visible - lo) / (hi - lo)).coerceIn(0.0, 1.0).toFloat()
        }

    /** `--drawer-dim`: nothing while the page stays usable. */
    val dim: Float get() = if (interactive) 0f else progress

    fun contentState(): DrawerContentState {
        val base = ctx.contentState()
        return DrawerContentState(
            open = base.open, side = edge, snapPoint = snap.value, expanded = expanded, interactive = interactive,
            dragging = dragging, progress = progress, dim = dim, expand = expand,
            stack = base.stack, nested = base.nested, nestedOpen = base.nestedOpen, startingStyle = base.startingStyle,
            endingStyle = base.endingStyle, pending = base.pending, payload = base.payload, driver = driver,
        )
    }

    /** A gesture takes the sheet where it is. */
    fun grab() {
        if (dragging) return
        moving = moving ?: sizeOf(settled ?: snap.value)
        settled = snap.value
        releaseVelocity = 0.0
        awaitingClose = false
        dragging = true
        gestures++
    }

    /**
     * The gesture let go at [openVelocity] px per ms (positive growing): settle on a snap point or dismiss with reason
     * `swipe`. A gesture that was not [completed] goes back.
     */
    fun release(openVelocity: Double, completed: Boolean, source: ChangeSource) {
        if (!dragging) return
        val from = visible
        val release = if (completed) {
            val d = density.toDouble()
            resolveRelease(sizes.map { it / d }, from / d, openVelocity / d, physics)
        } else {
            DrawerRelease.Snap(currentIndex)
        }
        moving = from
        dragClose = 0.0
        dragging = false
        releaseVelocity = openVelocity
        when (release) {
            DrawerRelease.Dismiss -> {
                // The sheet leaves from where it was let go.
                closeVelocity = if (from > 0.0) openVelocity / from else 0.0
                val asked = ctx.handle.setOpen(false, PopupReason.Swipe, source)
                awaitingClose = asked && ctx.handle.open
            }
            is DrawerRelease.Snap -> {
                val point = points.getOrNull(release.index)
                if (point != null && point != snap.value) snap.change(point, DrawerSnapReason.Swipe, source)
            }
        }
        gestures++
    }

    /** `setSnapPoint` of an agent: a person moves only an open drawer, and only to one of its points. */
    fun agentSnapTo(point: UiSize?): String? = when {
        !ctx.handle.open -> AgentRefusal.UNAVAILABLE
        point == null || point !in points -> AgentRefusal.NO_OPTION
        else -> snap.agentRequest(point, DrawerSnapReason.Imperative)
    }

    fun moveTo(index: Int, reason: DrawerSnapReason): Boolean {
        val point = points.getOrNull(index) ?: return false
        if (point == snap.value) return false
        return snap.change(point, reason, ChangeSource.Programmatic)
    }
}

private class DrawerHolder {
    var drawer: DrawerContext? = null
    var lastModal: Boolean? = null
}

/** Imperative API of a [Drawer]: the overlay API plus the snap point. */
@Stable
public class DrawerApi internal constructor(private val drawer: DrawerContext, private val overlay: OverlayApi) {
    /** The overlay controls (open, close, toggle, payload, focus). */
    public val overlayApi: OverlayApi get() = overlay

    /** The current snap point. */
    public val snapPoint: UiSize get() = drawer.snap.value

    /** Moves to [point] with reason `imperative`. Returns false when it is not one of the drawer's points or was canceled. */
    public fun setSnapPoint(point: UiSize, reason: DrawerSnapReason = DrawerSnapReason.Imperative): Boolean =
        drawer.points.contains(point) && drawer.snap.change(point, reason, ChangeSource.Programmatic)

    /** Whether it is open. Observable. */
    public val isOpen: Boolean get() = overlay.isOpen

    /** The payload it opened with. Observable. */
    public val payload: Any? get() = overlay.payload

    /** Opens or closes it with [reason]. Returns false when canceled or unchanged. */
    public fun setOpen(
        open: Boolean,
        reason: PopupReason = PopupReason.Imperative,
        payload: Any? = null,
        trigger: String? = null,
    ): Boolean = overlay.setOpen(open, reason, payload, trigger)

    /** Opens it with [payload] and returns a promise that resolves once when it closes. */
    public fun open(
        payload: Any? = null,
        trigger: String? = null,
        signal: AbortSignal? = null,
        reason: PopupReason = PopupReason.Imperative,
    ): Deferred<PopupResult> = overlay.open(payload, trigger, signal = signal, reason = reason)

    /** Closes it handing [returnValue] to the promise [open] returned. */
    public fun close(returnValue: Any? = null, reason: PopupReason = PopupReason.Imperative): Boolean = overlay.close(returnValue, reason)

    /** Opens it when closed, closes it when open. */
    public fun toggle(reason: PopupReason = PopupReason.Imperative): Boolean = overlay.toggle(reason)

    /** Moves focus to the trigger that opened it. */
    public fun focus(): Boolean = overlay.focus()

    /** Your enter or exit animation finished (`Drawer(animated = true)`). */
    public fun completeTransition() {
        overlay.completeTransition()
    }

    /** What the outlet of this drawer exposes: whether it is open and how far it shows. Observable. */
    public val outletState: DrawerOutletState get() {
        val state = drawer.contentState()
        return DrawerOutletState(state.open, state.progress, state.dim, state.expand)
    }
}

/** The drawers attached to a controller, observable so an outlet outside a drawer follows it. */
private val attachedDrawers = mutableStateMapOf<Controller<DrawerApi>, DrawerApi>()

/**
 * `DrawerOutlet` outside its drawer (ui-sdk `controller` prop): for the app shell or a page behind the sheet that animates
 * with the drawer that [controller] is handed to. Reports a closed drawer until there is one.
 */
@Composable
public fun DrawerOutlet(
    controller: Controller<DrawerApi>,
    modifier: Modifier = Modifier,
    render: PartRender<DrawerOutletState>? = null,
    content: @Composable (DrawerOutletState) -> Unit,
) {
    val state = attachedDrawers[controller]?.outletState ?: DrawerOutletState(open = false, progress = 0f, dim = 0f, expand = 0f)
    PartElement(render, state, modifier, Modifier.uiSlot("drawer-outlet"), { content(state) })
}

/** Creates the controller handed to a [Drawer]. */
@Composable
public fun rememberDrawerController(): Controller<DrawerApi> = com.mikepenz.uisdk.compose.change.rememberController()

/**
 * Parts of a [Drawer]. Every element part takes `render` ([PartRender]) to draw its element yourself. The `render` of
 * `DrawerContent` draws the surface inside the content box, which stays the library's: it keeps the slot, the role and title,
 * the keys and the focus handling, so the `modifier` handed to `render` is empty.
 */
@UiPartScope
public class DrawerScope internal constructor(
    private val drawer: DrawerContext,
    /** The controller of this drawer, the one a `controller` passed to the root is attached to. */
    public val api: DrawerApi,
) {
    private val ctx: OverlayContext get() = drawer.ctx

    /** `DrawerTrigger`: Enter/Space or a click opens it. */
    @Composable
    public fun DrawerTrigger(
        modifier: Modifier = Modifier,
        id: String = "trigger",
        disabled: Boolean = false,
        focusableWhenDisabled: Boolean = false,
        payload: Any? = null,
        shortcut: String? = null,
        render: PartRender<OverlayTriggerState>? = null,
        content: @Composable (OverlayTriggerState) -> Unit,
    ) {
        OverlayTrigger(
            ctx, "drawer-trigger", modifier, disabled, focusableWhenDisabled, payload, id, shortcut,
            render = render, content = content,
        )
    }

    /** `DrawerBackdrop`: the dim layer. Its press dismisses a modal drawer. [content] reads `interactive`, `dim` and the transition flags. */
    @Composable
    public fun DrawerBackdrop(
        modifier: Modifier = Modifier,
        render: PartRender<OverlayBackdropState>? = null,
        content: @Composable (OverlayBackdropState) -> Unit = {},
    ) {
        OverlayBackdrop(ctx, "drawer-backdrop", modifier, render, content, dim = { drawer.dim }, dragging = { drawer.dragging })
    }

    /**
     * `DrawerContent`: the sheet. It sits on the drawer's edge and shows as much of itself as the current snap point
     * says; a drag along its axis moves it and settles on a snap point or dismisses it (reason `swipe`).
     * [modifier] sizes and styles the sheet. [keepMounted] keeps the content composed but hidden while closed, so its
     * state survives between openings.
     */
    @Composable
    public fun DrawerContent(
        modifier: Modifier = Modifier,
        initialFocus: PopupInitialFocus = PopupInitialFocus.Auto,
        finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
        keepMounted: Boolean = false,
        render: PartRender<DrawerContentState>? = null,
        content: @Composable (DrawerContentState) -> Unit,
    ) {
        val handle = ctx.handle
        val host = LocalLayerHost.current
        val edge = drawer.edge
        val viewport = host?.size
        val part = LocalOverlayViewport.current?.takeIf { it.ctx === ctx }
        SideEffect {
            val size = if (part != null) drawer.viewportPartSize else viewport
            if (size != null) drawer.viewportExtent = if (drawer.vertical) size.height.toDouble() else size.width.toDouble()
        }
        val title = ctx.title
        val description = ctx.description
        val state = drawer.contentState()
        val backdrop = ctx.backdrop
        val modal = handle.modal
        // The sheet is anchored to a zero thickness line on its edge, so the popup places it flush against the edge.
        val origin = host?.originInRoot ?: androidx.compose.ui.geometry.Offset.Zero
        val width = (viewport?.width ?: 0).toFloat()
        val height = (viewport?.height ?: 0).toFloat()
        val line = when (edge) {
            DrawerEdge.Bottom -> Rect(origin.x, origin.y + height, origin.x + width, origin.y + height)
            DrawerEdge.Top -> Rect(origin.x, origin.y, origin.x + width, origin.y)
            DrawerEdge.Left -> Rect(origin.x, origin.y, origin.x, origin.y + height)
            DrawerEdge.Right -> Rect(origin.x + width, origin.y, origin.x + width, origin.y + height)
        }
        val asked = remember { AskedSize() }
        val gate = rememberAgentActionGate(disabled = false, readOnly = false)
        val actions = listOf(
            gate.setOpen(open = { if (handle.open) null else AgentRefusal.UNAVAILABLE }, close = { ctx.agentDismiss() }),
            gate.action("setSnapPoint", AgentArg("point", accepts = { agentSnapPointOrNull(it) != null })) { values ->
                drawer.agentSnapTo(agentSnapPointOrNull(values.single()))
            },
        )
        PopupContent(
            handle = handle,
            modifier = Modifier
                .uiSlot("drawer-content")
                .uiRole(UiRole.Dialog, label = title)
                .semantics { if (description != null) uiDescription = description }
                .clipToBounds()
                .drawerLayout(drawer)
                .then(modifier)
                // After the app's modifier: of two declarations on an element the first counts, and the app's does.
                .agentActions(actions)
                .then(if (render != null) Modifier.recordAskedSize(asked) else Modifier)
                .drawerGestures(drawer),
            anchor = PopupAnchor.Bounds(line),
            side = edge.popupSide(),
            align = Align.Center,
            sideOffset = 0.dp,
            alignOffset = 0.dp,
            collisionPadding = 0.dp,
            initialFocus = initialFocus,
            finalFocus = finalFocus,
            backdrop = backdrop?.let { b -> { _ -> b() } },
            providers = overlayProviders(ctx),
            keepMounted = keepMounted,
            viewport = part?.render,
        ) {
            TrapFocus(handle, disabled = !modal) { PopupSurface(render, state, asked) { content(state) } }
        }
    }

    /**
     * `DrawerViewport`: a full size box in the host that the `DrawerContent` inside [content] is laid out in, on its edge,
     * instead of being placed against the window. [modifier] shapes that box, for example with `imePadding()` to keep the
     * sheet above the keyboard; fraction and percent snap points then measure what is left of it.
     */
    @Composable
    public fun DrawerViewport(modifier: Modifier = Modifier, render: PartRender<Unit>? = null, content: @Composable () -> Unit) {
        val alignment = when (drawer.edge) {
            DrawerEdge.Bottom -> Alignment.BottomCenter
            DrawerEdge.Top -> Alignment.TopCenter
            DrawerEdge.Left -> AbsoluteAlignment.CenterLeft
            DrawerEdge.Right -> AbsoluteAlignment.CenterRight
        }
        OverlayViewport(ctx, "drawer-viewport", modifier.onSizeChanged { drawer.viewportPartSize = it }, alignment, render, content)
    }

    /**
     * `DrawerHandle`: a button that resizes the sheet. Enter/Space (or a press) moves to the next larger snap point and
     * wraps to the smallest; the arrow keys along the drawer's axis step one point without wrapping; Home/End jump to the
     * smallest/largest.
     */
    @Composable
    public fun DrawerHandle(
        modifier: Modifier = Modifier,
        render: PartRender<DrawerHandleState>? = null,
        content: @Composable (DrawerHandleState) -> Unit,
    ) {
        val interaction = rememberInteractionState()
        val keys = Modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val larger = when (drawer.edge) {
                DrawerEdge.Bottom -> Key.DirectionUp
                DrawerEdge.Top -> Key.DirectionDown
                DrawerEdge.Right -> Key.DirectionLeft
                DrawerEdge.Left -> Key.DirectionRight
            }
            val smaller = when (drawer.edge) {
                DrawerEdge.Bottom -> Key.DirectionDown
                DrawerEdge.Top -> Key.DirectionUp
                DrawerEdge.Right -> Key.DirectionRight
                DrawerEdge.Left -> Key.DirectionLeft
            }
            val sizes = drawer.sizes
            val index = drawer.currentIndex
            val target = when (event.key) {
                larger -> DrawerSnapSteps.step(sizes, index, +1)
                smaller -> DrawerSnapSteps.step(sizes, index, -1)
                Key.MoveHome -> DrawerSnapSteps.smallest(sizes)
                Key.MoveEnd -> DrawerSnapSteps.largest(sizes)
                else -> return@onPreviewKeyEvent false
            }
            drawer.moveTo(target, DrawerSnapReason.HandleKey)
            true
        }
        val strings = LocalScreenReaderStrings.current
        val wiring = Modifier
            .uiSlot("drawer-handle")
            .interactionTracking(interaction, focusable = false)
            .then(keys)
            .uiPress(enabled = true) {
                drawer.moveTo(DrawerSnapSteps.next(drawer.sizes, drawer.currentIndex), DrawerSnapReason.HandlePress)
            }
            .semantics {
                role = Role.Button
                stateDescription = if (drawer.expanded) strings.expanded else strings.collapsed
                popupExpanded = drawer.expanded
            }
        val state = DrawerHandleState(drawer.snap.value, drawer.expanded, interaction.value)
        PartElement(render, state, modifier, wiring, { content(state) })
    }

    /** `DrawerOutlet`: exposes the sheet's progress so an element outside it (the page behind) can animate with it. */
    @Composable
    public fun DrawerOutlet(
        modifier: Modifier = Modifier,
        render: PartRender<DrawerOutletState>? = null,
        content: @Composable (DrawerOutletState) -> Unit,
    ) {
        val state = drawer.contentState()
        val outlet = DrawerOutletState(state.open, state.progress, state.dim, state.expand)
        PartElement(render, outlet, modifier, Modifier.uiSlot("drawer-outlet"), { content(outlet) })
    }

    /** Your enter or exit animation finished (`Drawer(animated = true)`): after a close this removes the sheet. */
    public fun completeTransition() {
        ctx.handle.completeTransition()
    }

    /** `DrawerTitle`: names the dialog. */
    @Composable
    public fun DrawerTitle(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<Unit>? = null,
        content: @Composable (text: String) -> Unit = { PartText(it) },
    ) {
        OverlayTitle(ctx, "drawer-title", modifier, text, render, content)
    }

    /** `DrawerDescription`: describes the dialog. */
    @Composable
    public fun DrawerDescription(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<Unit>? = null,
        content: @Composable (text: String) -> Unit = { PartText(it) },
    ) {
        OverlayDescription(ctx, "drawer-description", modifier, text, render, content)
    }

    /** `DrawerClose`: closes with `close-press` (or runs [onAction] first, then closes with `action`). */
    @Composable
    public fun DrawerClose(
        modifier: Modifier = Modifier,
        value: Any? = null,
        disabled: Boolean = false,
        onAction: (suspend (ChangeSource) -> Unit)? = null,
        render: PartRender<OverlayCloseState>? = null,
        content: @Composable (OverlayCloseState) -> Unit,
    ) {
        OverlayClose(ctx, "drawer-close", modifier, value, onAction, disabled, false, render, content)
    }

    /** `DrawerShortcut`: renders the platform text of [shortcut]. */
    @Composable
    public fun DrawerShortcut(
        shortcut: String,
        modifier: Modifier = Modifier,
        render: PartRender<OverlayShortcutState>? = null,
        content: @Composable (OverlayShortcutState) -> Unit,
    ) {
        OverlayShortcut("drawer-shortcut", modifier, shortcut, render, content)
    }
}

private fun DrawerEdge.popupSide(): Side = when (this) {
    DrawerEdge.Bottom -> Side.Top
    DrawerEdge.Top -> Side.Bottom
    DrawerEdge.Left -> Side.Right
    DrawerEdge.Right -> Side.Left
}

/**
 * Lays the sheet out at its full size but reports only the visible extent along the drawer's axis, showing the part of the
 * sheet next to the open edge: the container the popup places (and measures outside presses against) is exactly what shows.
 */
private fun Modifier.drawerLayout(drawer: DrawerContext): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val vertical = drawer.vertical
    val full = if (vertical) placeable.height else placeable.width
    val size = IntSize(placeable.width, placeable.height)
    if (drawer.sheet != size) drawer.sheet = size
    val visible = drawer.visibleFor(full.toDouble()).roundToInt().coerceIn(0, full)
    val hidden = full - visible
    when (drawer.edge) {
        DrawerEdge.Bottom -> layout(placeable.width, visible) { placeable.place(0, 0) }
        DrawerEdge.Top -> layout(placeable.width, visible) { placeable.place(0, -hidden) }
        DrawerEdge.Right -> layout(visible, placeable.height) { placeable.place(0, 0) }
        DrawerEdge.Left -> layout(visible, placeable.height) { placeable.place(-hidden, 0) }
    }
}

/**
 * ui-sdk `Drawer`: a sheet from a screen edge with snap points, drag and a keyboard operable handle. It shares the
 * dialog's focus and dismissal; Escape closes the topmost drawer; a drag past the smallest snap point dismisses it with
 * reason `swipe`. [snapPoints] lists where it can rest (default: its own size); [snapPoint]/[defaultSnapPoint] and
 * [onSnapPointChange] control the current one (`defaultSnapPoint` is applied each time it opens). At or below
 * [modalAbove] the page stays usable: no dim, no inert page. With [animated] the sheet stays after closing
 * (`data-ending-style`) until `completeTransition()` is called, and [onOpenChangeComplete] waits for it in both
 * directions. Create it **inside** a `PopupHost`.
 *
 * **Motion**: the sheet slides in and out, travels between snap points and settles after a drag on a spring from
 * [physics] (ui-sdk `sheetPhysics.ios`); the system's animation scale applies. Without [animated] the content leaves the
 * composition, and [onOpenChangeComplete] runs, when the spring has settled.
 *
 * **Drivers** ([driver], ui-sdk `driver`): [DrawerDriver.Pointer] drags the sheet with any pointer on any edge.
 * [DrawerDriver.ScrollSnap] (bottom drawers) moves it like a scrollable: finger and pen drags with the platform's fling,
 * the wheel and the trackpad. [DrawerDriver.Auto] takes ScrollSnap for a bottom drawer opened by touch, unless [modalAbove]
 * is set or [expandOnScroll] is false. With [expandOnScroll], a drag on scrollable content toward a larger snap point grows
 * the sheet first; dragging on past the start of the content moves the sheet toward closing.
 * After a close, `details.returnValue` of [onOpenChange] is the value of the Close part or of `close(returnValue)`.
 * [onPayloadChange] hears a different payload before it applies (another trigger, or `open(payload)`);
 * `details.cancel()` keeps the previous one.
 *
 * For agents the trigger and the content declare the named action `setOpen(open)`, and the content also
 * `setSnapPoint(point)`, off until the app's policy lists `drawer.setOpen` and `drawer.setSnapPoint`. Closing dismisses as
 * Escape does: a drawer that is not [dismissible], runs a Close action, or whose [onOpenChange] cancels, stays. Only a
 * trigger opens it. A point is written `content`, `0.5` (up to 1 a fraction, above it pixels), `320px`, `50%` or `20rem`
 * and has to be one of [snapPoints] of an open drawer. Changes report `imperative` with `ChangeSource.Agent`.
 *
 * The root is no layout node: only the parts placed in your layout (trigger, input) take room there, so it takes no
 * `modifier` and has no slot.
 */
@Composable
public fun Drawer(
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<DrawerReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    onPayloadChange: ((Any?, ChangeDetails<PopupReason>) -> Unit)? = null,
    side: Side = Side.Bottom,
    snapPoints: List<UiSize> = listOf(UiSize.Content),
    snapPoint: UiSize? = null,
    defaultSnapPoint: UiSize? = null,
    onSnapPointChange: ((UiSize, ChangeDetails<DrawerSnapReason>) -> Unit)? = null,
    modalAbove: UiSize? = null,
    modal: OverlayModal = OverlayModal.True,
    closeOnOutsidePress: Boolean = true,
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<DrawerReason>) -> Unit)? = null,
    pendingAnnouncement: String? = null,
    animated: Boolean = false,
    driver: DrawerDriver = DrawerDriver.Auto,
    expandOnScroll: Boolean = true,
    physics: SheetPhysics = SheetPhysics(),
    controller: Controller<DrawerApi>? = null,
    content: @Composable DrawerScope.(DrawerState) -> Unit,
) {
    require(snapPoints.isNotEmpty()) { "A drawer needs at least one snap point" }
    val preset = remember(closeOnOutsidePress) { dialogPreset.copy(name = "drawer", anchored = true, closesOnOutsidePress = closeOnOutsidePress) }
    val holder = remember { DrawerHolder() }
    val ctx = rememberOverlay(
        preset = preset,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = { value, details ->
            // At or below modalAbove the page stays usable, so pressing it must not dismiss the drawer.
            if (!value && details.reason == PopupReason.OutsidePress && holder.drawer?.interactive == true) {
                details.cancel()
            } else {
                onOpenChange?.invoke(value, details)
            }
        },
        onOpenChangeComplete = onOpenChangeComplete,
        onPayloadChange = onPayloadChange,
        modal = modal == OverlayModal.True,
        modalProvider = { holder.drawer?.let { modal == OverlayModal.True && !it.interactive } ?: (modal == OverlayModal.True) },
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
        pendingAnnouncement = pendingAnnouncement,
        // The sheet slides out, so it outlives closing; without [animated] the drawer finishes the transition itself.
        animated = true,
    )
    val initial = defaultSnapPoint ?: snapPoints.first()
    val snap = rememberControllable<UiSize, DrawerSnapReason>(snapPoint, initial, onSnapPointChange)
    snap.observedKey = "snapPoint"
    val drawer = remember(ctx, snap) { DrawerContext(ctx, snap) }
    holder.drawer = drawer
    val rtl = isRtl()
    drawer.points = snapPoints
    drawer.edge = side.resolve(rtl)
    drawer.dismissible = dismissible
    drawer.modalAbove = modalAbove
    drawer.modalBase = modal == OverlayModal.True
    drawer.closeOnOutsidePress = closeOnOutsidePress
    drawer.animated = animated
    drawer.physics = physics
    drawer.density = LocalDensity.current.density
    drawer.requestedDriver = driver
    drawer.expandOnScroll = expandOnScroll
    val host = LocalLayerHost.current
    val interactive = drawer.interactive
    SideEffect {
        val wanted = modal == OverlayModal.True && !interactive
        if (holder.lastModal != wanted) {
            holder.lastModal = wanted
            // Re-evaluates the host's inertness (it observes the handle).
            ctx.handle.refresh()
        }
    }
    // defaultSnapPoint is reused each time it opens.
    val latestDefault by rememberUpdatedState(initial)
    DrawerMotion(drawer) {
        drawer.openedByTouch = host?.lastPointerKind == PointerKind.Touch
        if (!snap.isControlled) snap.set(latestDefault)
    }
    val api = remember(drawer) { DrawerApi(drawer, ctx.api) }
    controller?.let { c ->
        DisposableEffect(c, api) {
            val detach = c.attach(api)
            attachedDrawers[c] = api
            onDispose {
                detach()
                if (attachedDrawers[c] === api) attachedDrawers.remove(c)
            }
        }
    }
    val scope = remember(drawer, api) { DrawerScope(drawer, api) }
    scope.content(
        DrawerState(
            open = ctx.handle.open, side = drawer.edge, snapPoint = snap.value, expanded = drawer.expanded,
            dragging = drawer.dragging, interactive = interactive, stack = ctx.stack, payload = ctx.handle.payload,
        ),
    )
}
