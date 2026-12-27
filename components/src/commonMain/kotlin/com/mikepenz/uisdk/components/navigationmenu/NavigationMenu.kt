package com.mikepenz.uisdk.components.navigationmenu

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.HandedOver
import com.mikepenz.uisdk.components.common.NoTransition
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.PartTransition
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentItemValue
import com.mikepenz.uisdk.components.common.agentRequest
import com.mikepenz.uisdk.components.common.detachedLocals
import com.mikepenz.uisdk.components.common.exiting
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.rememberPartTransition
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItem
import com.mikepenz.uisdk.components.roving.IndicatorBounds
import com.mikepenz.uisdk.components.roving.ItemEntry
import com.mikepenz.uisdk.components.roving.ItemRegistry
import com.mikepenz.uisdk.components.roving.Opt
import com.mikepenz.uisdk.components.roving.OrderAxis
import com.mikepenz.uisdk.components.roving.indicatorBounds
import com.mikepenz.uisdk.components.roving.indicatorPlacement
import com.mikepenz.uisdk.components.roving.mirroredInRtl
import com.mikepenz.uisdk.components.roving.onPreviewNav
import com.mikepenz.uisdk.components.roving.pressable
import com.mikepenz.uisdk.components.roving.rememberOptionalControllable
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.popup.popupExpanded
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentOpens
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Why the open item changed (ui-sdk `NavigationMenuReason`). `OutsidePress` comes from a `NavigationMenuViewport`; `ClosePress`, `FindInPage` and `ParentClose` (nested menus) are never emitted. */
public enum class NavigationMenuReason {
    TriggerHover,
    TriggerPress,
    EscapeKey,
    ClosePress,
    OutsidePress,
    FocusOut,
    LinkPress,
    FindInPage,
    ParentClose,
    Imperative,
}

/** State of the menu root and list; [value] is the open item, `null` when closed. */
@Immutable
public data class NavigationMenuState(val value: String?, val open: Boolean, val orientation: Orientation)

/** Which side an incoming panel comes from in logical order (ui-sdk `data-motion`). The `To` values name a leaving panel, which is not kept here. */
public enum class NavigationMenuMotion { FromStart, FromEnd, ToStart, ToEnd }

/**
 * State of an item, trigger and content: [open] when this item is the open one. [motion] is set on a content panel that
 * replaced another one (`null` when the menu just opened).
 * [startingStyle], [endingStyle] and [completeTransition] are set on an animated panel only.
 */
@Immutable
public data class NavigationMenuItemState(
    val open: Boolean,
    val disabled: Boolean,
    val interaction: InteractionState,
    val motion: NavigationMenuMotion? = null,
    val startingStyle: Boolean = false,
    val endingStyle: Boolean = false,
    val completeTransition: () -> Unit = NoTransition,
)

/** State of a `NavigationMenuViewport`. */
@Immutable
public data class NavigationMenuViewportState(
    val open: Boolean,
    val orientation: Orientation,
    val side: Side?,
    val align: Align?,
)

/** State of a link: [current] marks the current page. */
@Immutable
public data class NavigationMenuLinkState(val current: Boolean, val interaction: InteractionState)

/** State of an icon. */
@Immutable
public data class NavigationMenuLinkIconState(val mirror: Boolean)

/** State of the indicator: the open trigger (or the current link while closed) as [bounds] inside the list. */
@Immutable
public data class NavigationMenuIndicatorState(
    val open: Boolean,
    val orientation: Orientation,
    val visible: Boolean,
    val bounds: IndicatorBounds?,
)

/** Imperative API (ui-sdk `createNavigationMenuController`). */
@Stable
public class NavigationMenuApi internal constructor(
    private val read: () -> String?,
    private val write: (String?, NavigationMenuReason) -> Boolean,
    private val focusItem: (String?) -> Unit,
) {
    /** The open item, or `null`. */
    public val value: String? get() = read()

    /** Whether an item is open. */
    public val isOpen: Boolean get() = read() != null

    /** Opens [value] or closes with `null`; `false` when canceled. */
    public fun setValue(value: String?, reason: NavigationMenuReason = NavigationMenuReason.Imperative): Boolean =
        write(value, reason)

    /** Closes the open item; `false` when canceled or already closed. */
    public fun close(reason: NavigationMenuReason = NavigationMenuReason.Imperative): Boolean =
        read() != null && write(null, reason)

    /** Focuses the trigger/link of [value], the open item or the first item. */
    public fun focus(value: String? = null) {
        focusItem(value)
    }
}

/** Creates the controller to pass to [NavigationMenu]. */
@Composable
public fun rememberNavigationMenuController(): Controller<NavigationMenuApi> = rememberController()

internal class NavContext(
    val registry: ItemRegistry,
    val orientation: Orientation,
    val rtl: Boolean,
    val value: String?,
    val delay: Duration,
    val closeDelay: Duration,
    val openOnHover: Boolean,
    val closeOnSelect: Boolean,
    val request: (String?, NavigationMenuReason, ChangeSource) -> Boolean,
    val listRect: Rect?,
    val hover: HoverHolder,
    val focused: FocusHolder,
    val panels: PanelHolder,
)

/** A content part handed to the viewport. */
internal class Panel(
    val item: ItemContext,
    val modifier: State<Modifier>,
    val transition: State<PartTransition>,
    val animated: Boolean,
    val content: State<@Composable (NavigationMenuItemState) -> Unit>,
    val render: State<PartRender<NavigationMenuItemState>?>,
)

internal class PanelHolder {
    var viewports by mutableIntStateOf(0)
    val panels = mutableStateMapOf<String, Panel>()
    var motion: NavigationMenuMotion? = null

    /** The viewport's popup, which the root declares for agents. */
    var popup by mutableStateOf<PopupHandle?>(null)
    private var current: String? = null

    /** Works out [motion] from the logical order of the triggers when the open item changes. */
    fun track(open: String?, order: () -> List<Any?>) {
        if (open == current) return
        val items = if (current != null && open != null) order() else emptyList()
        val from = items.indexOf(current)
        val to = items.indexOf(open)
        motion = when {
            from < 0 || to < 0 -> null
            to > from -> NavigationMenuMotion.FromEnd
            else -> NavigationMenuMotion.FromStart
        }
        current = open
    }
}

internal class HoverHolder {
    var entry: ItemEntry? by mutableStateOf(null)
}

internal class FocusHolder {
    fun restoreTo(entry: ItemEntry?) {
        restore = entry
    }

    var token: Any? = null
    var inside: Boolean = false

    // The list and the viewport's popup are separate focus subtrees.
    var rootFocus: Boolean = false
    var panelFocus: Boolean = false
    val hasFocusNow: Boolean get() = rootFocus || panelFocus
    var lostTick by mutableIntStateOf(0)

    fun focusChanged() {
        if (hasFocusNow) {
            inside = true
        } else if (inside) {
            lostTick++
        }
    }

    /** Entry to give focus to once composition settled (after a panel closed or opened by key). */
    var restore: ItemEntry? by mutableStateOf(null)
}

internal class ItemContext(val value: String, val disabled: Boolean) {
    var triggerHovered by mutableStateOf(false)
    var contentHovered by mutableStateOf(false)
    var openedByHover = false
    var hoverSpent: Boolean = false
    var enterPending by mutableStateOf(false)
    var triggerEntry: ItemEntry? = null
    val contentRegistry = ItemRegistry(axis = { OrderAxis.Vertical }, rtl = { false })
}

private val LocalNavItem = compositionLocalOf<ItemContext?> { null }

private const val ENTER_FRAMES = 12
private const val KIND_TRIGGER = "trigger"
private const val KIND_LINK = "link"
private const val KIND_CONTENT_LINK = "content-link"

/**
 * ui-sdk `NavigationMenu`: a navigation list of triggers (that open a panel) and links.
 *
 * - Tab visits every trigger and link in order; arrows along [orientation] (RTL aware, no wrap) and Home/End move focus
 *   between the top-level items. Enter/Space on a trigger toggles its panel and keeps focus; **Down** opens it and moves into
 *   the first link; arrows (Up/Down in a horizontal menu) and Home/End move between the panel's links; **Escape** closes
 *   and returns focus to the trigger; focus leaving the menu closes it ([NavigationMenuReason.FocusOut]).
 * - Hovering a trigger opens it after [delay] ms (immediately while another item is open) and leaving closes it after
 *   [closeDelay] ms unless the pointer is over the panel (disable with `openOnHover = false`). Pressing a link activates it and
 *   closes the menu unless `closeOnSelect = false`.
 * - Panels are composed inline where `NavigationMenuContent` stands. Add a `NavigationMenuViewport` beside the list to
 *   show them in one popup under the open trigger instead; a press outside then closes it, and Tab goes from the open
 *   trigger into its panel.
 * - `value` (open item; null = uncontrolled; `Controlled(null)` keeps it closed) / `defaultValue`; `onValueChange` runs first and
 *   may `cancel()`. [onOpenChangeComplete] runs after the menu opened or closed.
 * - For agents the menu declares the named actions `setValue(item)` and `close`, each off until the app's policy lists it
 *   (`navigation-menu.setValue`, `navigation-menu.close`). `item` is the label or item value of a trigger, whose panel
 *   opens; a disabled or unknown one is refused. Both fail when [onValueChange] cancels, and report
 *   [NavigationMenuReason.Imperative] with `ChangeSource.Agent`.
 *
 * Pass [render] to draw the menu's own element yourself ([PartRender]), as every element part of [NavigationMenuScope]
 * allows.
 *
 * **Not ported**: placement props on `NavigationMenuContent`, leaving-panel motion, `container`, nested menus.
 * Slot `navigation-menu`.
 */
@Composable
public fun NavigationMenu(
    modifier: Modifier = Modifier,
    value: Controlled<String?>? = null,
    defaultValue: String? = null,
    onValueChange: ((String?, ChangeDetails<NavigationMenuReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    orientation: Orientation = Orientation.Horizontal,
    delay: Duration = 50.milliseconds,
    closeDelay: Duration = 50.milliseconds,
    openOnHover: Boolean = true,
    closeOnSelect: Boolean = true,
    controller: Controller<NavigationMenuApi>? = null,
    render: PartRender<NavigationMenuState>? = null,
    content: @Composable NavigationMenuScope.(NavigationMenuState) -> Unit,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val state = rememberOptionalControllable(value, defaultValue, onValueChange)
    val orientationNow by rememberUpdatedState(orientation)
    val rtlNow by rememberUpdatedState(rtl)
    val registry = remember {
        ItemRegistry(
            axis = { if (orientationNow == Orientation.Horizontal) OrderAxis.Horizontal else OrderAxis.Vertical },
            rtl = { rtlNow },
        )
    }
    val hover = remember { HoverHolder() }
    val focused = remember { FocusHolder() }
    val layers = LocalLayerHost.current
    val request: (String?, NavigationMenuReason, ChangeSource) -> Boolean = { v, reason, source ->
        // While the host is suppressed only code moves the menu: not the focus or the pointer it lost.
        (layers?.suppressed != true || reason == NavigationMenuReason.Imperative) && state.change(Opt(v), reason, source)
    }
    var listRect: Rect? by remember { mutableStateOf(null) }
    val open = state.value.value
    val panels = remember { PanelHolder() }
    panels.track(open) { registry.ordered().filter { it.tag == KIND_TRIGGER }.map { it.value } }
    val ctx = NavContext(registry, orientation, rtl, open, delay, closeDelay, openOnHover, closeOnSelect, request, listRect, hover, focused, panels)
    val latestComplete by rememberUpdatedState(onOpenChangeComplete)
    val isOpen = open != null
    var reportedOpen by remember { mutableStateOf(isOpen) }
    LaunchedEffect(isOpen) {
        if (isOpen == reportedOpen) return@LaunchedEffect
        withFrameNanos { }
        reportedOpen = isOpen
        latestComplete?.invoke(isOpen)
    }
    // Focus that merely passes from one control to another inside the menu is not "leaving": decide after a frame.
    LaunchedEffect(focused.lostTick) {
        if (focused.lostTick == 0) return@LaunchedEffect
        withFrameNanos { }
        if (!focused.hasFocusNow && focused.inside) {
            focused.inside = false
            if (state.value.value != null) {
                val _ = request(null, NavigationMenuReason.FocusOut, ChangeSource.Keyboard)
            }
        }
    }
    val restore = focused.restore
    LaunchedEffect(restore) {
        if (restore != null) {
            withFrameNanos { }
            restore.focusSelf?.invoke()
            focused.restore = null
        }
    }
    val api = remember(registry, state) {
        NavigationMenuApi(
            read = { state.value.value },
            write = { value, reason -> state.change(Opt(value), reason) },
            focusItem = { value ->
                val target = registry.ordered().firstOrNull { value != null && it.value == value }
                    ?: registry.ordered().firstOrNull { state.value.value != null && it.value == state.value.value }
                    ?: registry.ordered().firstOrNull()
                target?.focusSelf?.invoke()
            },
        )
    }
    controller?.AttachEffect(api)
    val scope = remember(open, orientation, rtl, delay, closeDelay, openOnHover, closeOnSelect, listRect, api) {
        NavigationMenuScope(ctx, api) { listRect = it }
    }
    val menu = NavigationMenuState(open, open != null, orientation)
    val gate = rememberAgentActionGate(disabled = layers?.suppressed == true, readOnly = false)
    val actions = listOf(
        // Opens the panel of one trigger, as pressing it would.
        gate.action("setValue", AgentArg("item", item = true)) { values ->
            val triggers = registry.ordered().filter { it.tag == KIND_TRIGGER }
            withAgentItem(
                values.single(),
                keys = triggers.mapNotNull { it.value as? String },
                disabled = { key -> triggers.any { it.value == key && it.disabled } },
            ) { state.agentRequest(Opt(it), NavigationMenuReason.Imperative) }
        },
        gate.action("close", changesValue = false) { state.agentRequest(Opt(null), NavigationMenuReason.Imperative) },
    )
    PartElement(
        render = render,
        state = menu,
        library = modifier.then(panels.popup?.let { Modifier.agentOpens(it) } ?: Modifier),
        wiring = Modifier
            .uiSlot("navigation-menu")
            .agentActions(actions)
            .onFocusChanged {
                focused.rootFocus = it.hasFocus
                focused.focusChanged()
            }
            .onPreviewNav { e -> handleKey(e, ctx) },
        content = { scope.content(menu) },
    )
}

private fun handleKey(e: NavEvent, c: NavContext): Boolean {
    if (e.alt || e.primary || e.defaultPrevented) return false
    val focused = c.focused
    val focusedToken = focused.token ?: return false
    val top = c.registry.ordered().filter { it.focusable }
    val topIndex = top.indexOfFirst { it.token === focusedToken }
    if (e.key == NavKey.Escape) {
        if (c.value == null) return false
        val trigger = top.firstOrNull { it.value == c.value && it.tag == KIND_TRIGGER }
        val _ = c.request(null, NavigationMenuReason.EscapeKey, ChangeSource.Keyboard)
        focused.restoreTo(trigger)
        return true
    }
    if (e.key == NavKey.Tab) return c.panels.viewports > 0 && handleTab(e.shift, c, top, topIndex)
    if (topIndex >= 0) {
        val entry = top[topIndex]
        val horizontal = c.orientation == Orientation.Horizontal
        val forward = if (horizontal) (if (c.rtl) NavKey.ArrowLeft else NavKey.ArrowRight) else NavKey.ArrowDown
        val backward = if (horizontal) (if (c.rtl) NavKey.ArrowRight else NavKey.ArrowLeft) else NavKey.ArrowUp
        return when {
            e.key == forward -> true.also { top.getOrNull(topIndex + 1)?.focusSelf?.invoke() }
            e.key == backward -> true.also { top.getOrNull(topIndex - 1)?.focusSelf?.invoke() }
            e.key == NavKey.Home -> true.also { top.firstOrNull()?.focusSelf?.invoke() }
            e.key == NavKey.End -> true.also { top.lastOrNull()?.focusSelf?.invoke() }
            e.key == NavKey.ArrowDown && horizontal && entry.tag == KIND_TRIGGER && !entry.disabled -> {
                val v = entry.value as? String ?: return false
                val _ = c.request(v, NavigationMenuReason.TriggerPress, ChangeSource.Keyboard)
                entry.contentEnter?.invoke()
                true
            }
            e.key == NavKey.ArrowRight && !horizontal && entry.tag == KIND_TRIGGER && !entry.disabled && !c.rtl -> {
                val v = entry.value as? String ?: return false
                val _ = c.request(v, NavigationMenuReason.TriggerPress, ChangeSource.Keyboard)
                entry.contentEnter?.invoke()
                true
            }
            else -> false
        }
    }
    // Inside a panel: move between its links.
    val owner = top.firstOrNull { t -> t.tag == KIND_TRIGGER && t.contentLinks().any { it.token === focusedToken } } ?: return false
    val links = owner.contentLinks()
    val i = links.indexOfFirst { it.token === focusedToken }
    val horizontal = c.orientation == Orientation.Horizontal
    val next = if (horizontal) NavKey.ArrowDown else NavKey.ArrowRight
    val prev = if (horizontal) NavKey.ArrowUp else NavKey.ArrowLeft
    return when (e.key) {
        next -> true.also { links.getOrNull(i + 1)?.focusSelf?.invoke() }
        prev -> true.also { links.getOrNull(i - 1)?.focusSelf?.invoke() }
        NavKey.Home -> true.also { links.firstOrNull()?.focusSelf?.invoke() }
        NavKey.End -> true.also { links.lastOrNull()?.focusSelf?.invoke() }
        else -> false
    }
}

/** The viewport's popup is not next to its trigger in focus order: move Tab between them by hand. */
private fun handleTab(shift: Boolean, c: NavContext, top: List<ItemEntry>, topIndex: Int): Boolean {
    if (topIndex >= 0) {
        val entry = top[topIndex]
        if (shift || entry.tag != KIND_TRIGGER || entry.value != c.value) return false
        val first = entry.contentLinks().firstOrNull() ?: return false
        first.focusSelf?.invoke()
        return true
    }
    val token = c.focused.token
    val owner = top.firstOrNull { t -> t.tag == KIND_TRIGGER && t.contentLinks().any { it.token === token } } ?: return false
    val links = owner.contentLinks()
    val next = links.indexOfFirst { it.token === token } + if (shift) -1 else 1
    return when {
        next in links.indices -> true.also { links[next].focusSelf?.invoke() }
        next < 0 -> true.also { owner.focusSelf?.invoke() }
        else -> {
            val after = top.getOrNull(top.indexOf(owner) + 1)
            // After the last link: on to the next item, or let Tab leave the menu from the trigger.
            (after ?: owner).focusSelf?.invoke()
            after != null
        }
    }
}

private val viewportPreset = popoverPreset.copy(
    name = "navigation-menu",
    role = null,
    opensOnPress = false,
    closesOnFocusOut = false,
    closesOnTriggerPress = false,
    movesFocusIn = false,
    restoresFocus = false,
)

/** Parts of a [NavigationMenu]. */
@UiPartScope
public class NavigationMenuScope internal constructor(
    private val ctx: NavContext,
    /** The controller of this menu, the one a `controller` passed to [NavigationMenu] is attached to. */
    public val api: NavigationMenuApi,
    private val onListRect: (Rect) -> Unit,
) {
    /** The list of items (`navigation-menu-list`). Lay the items out in a Row/Column inside; place the indicator beside them. */
    @Composable
    public fun NavigationMenuList(
        modifier: Modifier = Modifier,
        render: PartRender<NavigationMenuState>? = null,
        content: @Composable (NavigationMenuState) -> Unit,
    ) {
        val c = ctx
        val state = NavigationMenuState(c.value, c.value != null, c.orientation)
        // The indicator is placed against where the items are, inside whatever element is around them.
        val placed = Modifier.onGloballyPositioned { onListRect(it.boundsInRoot()) }
        PartElement(
            render = render,
            state = state,
            library = modifier,
            wiring = Modifier.uiSlot("navigation-menu-list").then(if (render == null) placed else Modifier),
            content = { if (render == null) content(state) else Box(placed) { content(state) } },
        )
    }

    /**
     * One item (`navigation-menu-item`) identified by [value]: either a trigger with a content panel, or a plain link.
     * Triggers/panels/links inside read the item through composition.
     */
    @Composable
    public fun NavigationMenuItem(
        value: String,
        modifier: Modifier = Modifier,
        render: PartRender<NavigationMenuItemState>? = null,
        content: @Composable (NavigationMenuItemState) -> Unit,
    ) {
        val c = ctx
        val item = remember(value) { ItemContext(value, false) }
        val interaction = rememberInteractionState()
        CompositionLocalProvider(LocalNavItem provides item) {
            val state = NavigationMenuItemState(c.value == value, false, interaction.value)
            PartElement(render, state, modifier, Modifier.uiSlot("navigation-menu-item"), { content(state) })
        }
    }

    /**
     * The button that opens the item's panel (`navigation-menu-trigger`): Enter/Space/click toggle it with focus staying on
     * the trigger; Down (Right in a vertical menu) opens it and moves into the panel; hovering opens it per `openOnHover`.
     * A [disabled] trigger is not focusable and never opens.
     */
    @Composable
    public fun NavigationMenuTrigger(
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        render: PartRender<NavigationMenuItemState>? = null,
        content: @Composable (NavigationMenuItemState) -> Unit,
    ) {
        val c = ctx
        val item = LocalNavItem.current ?: error("NavigationMenuTrigger must be used inside NavigationMenuItem")
        val open = c.value == item.value
        val entry = remember { ItemEntry() }
        entry.value = item.value
        entry.tag = KIND_TRIGGER
        entry.disabled = disabled
        entry.focusable = !disabled
        item.triggerEntry = entry
        entry.contentEnter = { item.enterPending = true }
        val requester = remember { FocusRequester() }
        entry.focusSelf = { runCatching { requester.requestFocus() }.let { } }
        TrackItem(entry)
        val interaction = rememberInteractionState(disabled = disabled, selected = open)
        item.triggerHovered = interaction.value.hovered
        HoverEffects(item, entry, open)
        val strings = LocalScreenReaderStrings.current
        val wiring = Modifier
            .uiSlot("navigation-menu-trigger")
            .agentPart(value = agentItemValue(item.value))
            .semantics {
                role = Role.Button
                stateDescription = (if (open) strings.expanded else strings.collapsed).lowercase()
                popupExpanded = open
                if (disabled) disabled()
            }
            .pressable(enabled = !disabled) { source ->
                // A click on a trigger the pointer opened keeps it open; the next one closes it.
                val keep = open && item.openedByHover && source != ChangeSource.Keyboard
                item.openedByHover = false
                if (!keep) {
                    val _ = c.request(if (open) null else item.value, NavigationMenuReason.TriggerPress, source)
                }
            }
            .focusRequester(requester)
            .onFocusChanged {
                if (it.isFocused) c.focused.token = entry.token
            }
            .onGloballyPositioned { c.registry.placed(entry, it.boundsInRoot()) }
            .interactionTracking(interaction, focusable = !disabled)
        val state = NavigationMenuItemState(open, disabled, interaction.value)
        PartElement(render, state, modifier, wiring, { content(state) })
    }

    /**
     * The item's panel (`navigation-menu-content`), composed while the item is open: inline, or in the
     * `NavigationMenuViewport` when there is one. Links inside move with Up/Down (Left/Right in a vertical menu), Home/End.
     * With [animated] a panel that is no longer the open one stays composed, inert, with `endingStyle` set, until you
     * call `completeTransition()`; `startingStyle` is set for the first frame after it opens.
     */
    @Composable
    public fun NavigationMenuContent(
        modifier: Modifier = Modifier,
        animated: Boolean = false,
        render: PartRender<NavigationMenuItemState>? = null,
        content: @Composable (NavigationMenuItemState) -> Unit,
    ) {
        val c = ctx
        val item = LocalNavItem.current ?: error("NavigationMenuContent must be used inside NavigationMenuItem")
        val open = c.value == item.value
        val transition = rememberPartTransition(open, animated)
        if (!open) item.contentHovered = false
        if (!transition.mounted) return
        if (c.panels.viewports == 0) {
            Panel(item, modifier, transition, render, content)
            return
        }
        val latestTransition = rememberUpdatedState(transition)
        val latestModifier = rememberUpdatedState(modifier)
        val latestContent = rememberUpdatedState(content)
        val latestRender = rememberUpdatedState(render)
        DisposableEffect(c.panels, item, animated) {
            val panel = Panel(item, latestModifier, latestTransition, animated, latestContent, latestRender)
            c.panels.panels[item.value] = panel
            onDispose { if (c.panels.panels[item.value] === panel) c.panels.panels.remove(item.value) }
        }
    }

    @Composable
    private fun Panel(
        item: ItemContext,
        modifier: Modifier,
        transition: PartTransition,
        render: PartRender<NavigationMenuItemState>?,
        content: @Composable (NavigationMenuItemState) -> Unit,
    ) {
        val c = ctx
        val interaction = rememberInteractionState()
        // Keyed on the request too: Down on a trigger whose panel is already open must still move into it.
        LaunchedEffect(item, item.enterPending) {
            if (!item.enterPending) return@LaunchedEffect
            repeat(ENTER_FRAMES) {
                withFrameNanos { }
                val first = item.triggerEntry?.contentLinkList?.firstOrNull()
                if (first != null) {
                    first.focusSelf?.invoke()
                    item.enterPending = false
                    return@LaunchedEffect
                }
            }
            item.enterPending = false
        }
        val wiring = Modifier
            .uiSlot("navigation-menu-content")
            .pointerInput(item) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        when (e.type) {
                            PointerEventType.Enter -> item.contentHovered = true
                            PointerEventType.Exit -> item.contentHovered = false
                        }
                    }
                }
            }
        val state = NavigationMenuItemState(
            !transition.endingStyle,
            false,
            interaction.value,
            c.panels.motion,
            transition.startingStyle,
            transition.endingStyle,
            {
                transition.complete()
                // The last panel of a closing menu takes the viewport with it.
                val popup = c.panels.popup
                if (transition.endingStyle && popup?.open == false) popup.completeTransition()
            },
        )
        PartElement(
            render,
            state,
            modifier,
            wiring.then(if (transition.endingStyle) Modifier.exiting() else Modifier),
            { content(state) },
        ) { element, inner -> Column(element) { inner() } }
    }

    /**
     * `NavigationMenuViewport`: one popup that shows the open item's panel below its trigger (beside it in a vertical
     * menu) and moves with it. Compose it beside the list. It takes no focus by itself; Escape and a press outside close
     * the menu. [anchor] replaces the open trigger as what it is placed against, and [content] can wrap the panel (call
     * `panel()`), e.g. to add a background.
     */
    @Composable
    public fun NavigationMenuViewport(
        modifier: Modifier = Modifier,
        side: Side? = null,
        align: Align? = null,
        sideOffset: Dp = 4.dp,
        alignOffset: Dp = 0.dp,
        collisionPadding: Dp = 8.dp,
        anchor: PopupAnchor? = null,
        render: PartRender<NavigationMenuViewportState>? = null,
        content: @Composable (NavigationMenuViewportState, panel: @Composable () -> Unit) -> Unit = { _, panel -> panel() },
    ) {
        val c = ctx
        DisposableEffect(c.panels) {
            c.panels.viewports++
            onDispose { c.panels.viewports-- }
        }
        val latest by rememberUpdatedState(c)
        val handle = rememberPopup(
            preset = viewportPreset,
            animated = c.panels.panels.values.any { it.animated },
            open = c.value != null,
            onOpenChange = { open, details ->
                if (!open) {
                    val reason = when (details.reason) {
                        PopupReason.OutsidePress -> NavigationMenuReason.OutsidePress
                        PopupReason.EscapeKey, PopupReason.Back -> NavigationMenuReason.EscapeKey
                        else -> NavigationMenuReason.FocusOut
                    }
                    // The layer handles Escape before our keys do: give focus back to the trigger here.
                    val trigger = latest.registry.ordered().firstOrNull { it.tag == KIND_TRIGGER && it.value == latest.value }
                    val restore = reason == NavigationMenuReason.EscapeKey && latest.focused.hasFocusNow
                    if (!latest.request(null, reason, details.source)) {
                        details.cancel()
                    } else if (restore) {
                        latest.focused.restoreTo(trigger)
                    }
                }
            },
            observed = false,
        )
        SideEffect {
            c.panels.popup = handle
            // A press on the list is the list's business, not an outside press.
            handle.options.contains = { target ->
                target is Offset && (latest.listRect?.contains(target) == true || handle.contentBounds?.contains(target) == true)
            }
        }
        val _ = c.registry.layoutVersion
        val trigger = c.registry.ordered().firstOrNull { it.tag == KIND_TRIGGER && it.value == c.value }?.bounds
        val horizontal = c.orientation == Orientation.Horizontal
        // A closing menu has no open trigger: it stays where it was while it animates out.
        val lastTrigger = remember { mutableStateOf<Rect?>(null) }
        if (trigger != null) lastTrigger.value = trigger
        PopupContent(
            handle = handle,
            anchor = anchor ?: PopupAnchor.Bounds(lastTrigger.value ?: c.listRect ?: Rect.Zero),
            side = side ?: if (horizontal) Side.Bottom else Side.End,
            align = align,
            sideOffset = sideOffset,
            alignOffset = alignOffset,
            collisionPadding = collisionPadding,
            initialFocus = PopupInitialFocus.None,
            providers = detachedLocals(),
        ) {
            val current = latest
            DisposableEffect(current.focused) { onDispose { current.focused.panelFocus = false } }
            val state = NavigationMenuViewportState(current.value != null, current.orientation, handle.placement?.side, handle.placement?.align)
            Box(
                modifier
                    .uiSlot("navigation-menu-viewport")
                    .onFocusChanged {
                        current.focused.panelFocus = it.hasFocus
                        current.focused.focusChanged()
                    }
                    .onPreviewNav { e -> handleKey(e, latest) },
                // An element of the app fills what was asked of the viewport.
                propagateMinConstraints = render != null,
            ) {
                val surface: @Composable () -> Unit = {
                    content(state) {
                        // The open panel and those still animating out.
                        current.panels.panels.values.filter { it.item.value == current.value || it.transition.value.endingStyle }.forEach { panel ->
                            key(panel.item) {
                                CompositionLocalProvider(LocalNavItem provides panel.item) {
                                    HandedOver { Panel(panel.item, panel.modifier.value, panel.transition.value, panel.render.value, panel.content.value) }
                                }
                            }
                        }
                    }
                }
                if (render == null) surface() else render(Modifier, state, surface)
            }
        }
    }

    /**
     * A link (`navigation-menu-link`): Enter and click activate [onClick] (Space does not) and close the menu unless
     * [closeOnSelect] is `false`; [current] exposes the current page. A link inside a panel joins the panel's arrow keys.
     */
    @Composable
    public fun NavigationMenuLink(
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        current: Boolean = false,
        closeOnSelect: Boolean? = null,
        render: PartRender<NavigationMenuLinkState>? = null,
        content: @Composable (NavigationMenuLinkState) -> Unit,
    ) {
        val c = ctx
        val item = LocalNavItem.current
        val strings = LocalScreenReaderStrings.current
        val inContent = item != null && item.triggerEntry != null
        val entry = remember { ItemEntry() }
        entry.value = item?.value
        entry.tag = if (inContent) KIND_CONTENT_LINK else KIND_LINK
        entry.current = current
        val requester = remember { FocusRequester() }
        entry.focusSelf = { runCatching { requester.requestFocus() }.let { } }
        if (inContent) {
            DisposableEffect(item, entry) {
                item.triggerEntry?.contentLinkList?.add(entry)
                onDispose { item.triggerEntry?.contentLinkList?.remove(entry) }
            }
        } else {
            TrackItem(entry)
        }
        val interaction = rememberInteractionState()
        val wiring = Modifier
            .uiSlot("navigation-menu-link")
            .semantics { if (current) stateDescription = strings.currentPage }
            .pressable(enabled = true, space = false) { source ->
                onClick()
                if (closeOnSelect ?: c.closeOnSelect) {
                    val _ = c.request(null, NavigationMenuReason.LinkPress, source)
                }
            }
            .focusRequester(requester)
            .onFocusChanged { if (it.isFocused) c.focused.token = entry.token }
            .onGloballyPositioned { if (!inContent) c.registry.placed(entry, it.boundsInRoot()) }
            .interactionTracking(interaction, focusable = true)
        val state = NavigationMenuLinkState(current, interaction.value)
        PartElement(render, state, modifier, wiring, { content(state) })
    }

    /** An icon inside a link (`navigation-menu-link-icon`) that flips in RTL when [mirror] is set (directional icons only). */
    @Composable
    public fun NavigationMenuLinkIcon(
        modifier: Modifier = Modifier,
        mirror: Boolean = false,
        render: PartRender<NavigationMenuLinkIconState>? = null,
        content: @Composable (NavigationMenuLinkIconState) -> Unit,
    ) {
        val state = NavigationMenuLinkIconState(mirror)
        val wiring = Modifier.uiSlot("navigation-menu-link-icon").mirroredInRtl(mirror)
        PartElement(render, state, modifier, wiring, { content(state) })
    }

    /**
     * The highlight (`navigation-menu-indicator`) under the open trigger, or under the current link while closed (or the
     * hovered top-level item with [followHover]). It takes no layout space; place it next to the items inside the list.
     */
    @Composable
    public fun NavigationMenuIndicator(
        modifier: Modifier = Modifier,
        followHover: Boolean = false,
        render: PartRender<NavigationMenuIndicatorState>? = null,
        content: @Composable (NavigationMenuIndicatorState) -> Unit = {},
    ) {
        val c = ctx
        val _ = c.registry.layoutVersion
        val top = c.registry.ordered()
        val target = (if (followHover) c.hover.entry?.takeIf { !it.disabled } else null)
            ?: top.firstOrNull { c.value != null && it.tag == KIND_TRIGGER && it.value == c.value }
            ?: top.firstOrNull { it.tag == KIND_LINK && it.current }
        val bounds = indicatorBounds(c.listRect, target)
        val state = NavigationMenuIndicatorState(c.value != null, c.orientation, bounds != null, bounds)
        val place = Modifier.indicatorPlacement(bounds).then(modifier)
        PartElement(render, state, place, Modifier.uiSlot("navigation-menu-indicator"), { content(state) })
    }

    @Composable
    private fun TrackItem(entry: ItemEntry) {
        val c = ctx
        DisposableEffect(c.registry, entry) {
            c.registry.register(entry)
            onDispose { c.registry.unregister(entry) }
        }
    }

    @Composable
    private fun HoverEffects(item: ItemContext, entry: ItemEntry, open: Boolean) {
        val c = ctx
        val hovered = item.triggerHovered
        val contentHovered = item.contentHovered
        LaunchedEffect(hovered) {
            if (hovered) c.hover.entry = entry else if (c.hover.entry === entry) c.hover.entry = null
        }
        // Closed under a resting pointer (Escape, a click): hover opens it again only after the pointer has left.
        LaunchedEffect(hovered, open) {
            if (!hovered) item.hoverSpent = false else if (open) item.hoverSpent = true
        }
        LaunchedEffect(hovered, open) {
            if (c.openOnHover && hovered && !open && !item.hoverSpent && !entry.disabled) {
                delay(if (c.value != null) Duration.ZERO else c.delay)
                item.openedByHover = true
                val _ = c.request(item.value, NavigationMenuReason.TriggerHover, ChangeSource.Mouse)
            }
        }
        LaunchedEffect(hovered, contentHovered, open) {
            if (!open) item.openedByHover = false
            if (c.openOnHover && open && item.openedByHover && !hovered && !contentHovered) {
                delay(c.closeDelay)
                if (!item.triggerHovered && !item.contentHovered) {
                    val _ = c.request(null, NavigationMenuReason.TriggerHover, ChangeSource.Mouse)
                }
            }
        }
    }
}

private fun ItemEntry.contentLinks(): List<ItemEntry> = contentLinkList.toList()
