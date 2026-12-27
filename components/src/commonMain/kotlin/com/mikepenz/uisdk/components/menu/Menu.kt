package com.mikepenz.uisdk.components.menu

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.detachedLocals
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.takesOfferedName
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.listpopup.HostedAnnouncementRegion
import com.mikepenz.uisdk.components.menubar.LocalMenubar
import com.mikepenz.uisdk.components.menubar.MenubarEntry
import com.mikepenz.uisdk.components.menubar.menubarHover
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.overlay.agentDismiss
import com.mikepenz.uisdk.components.overlay.setOpen
import com.mikepenz.uisdk.components.overlay.sheetSwipe
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.platform.ShortcutBinding
import com.mikepenz.uisdk.compose.platform.shortcut
import com.mikepenz.uisdk.compose.platform.shortcuts
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.PopupFinalFocus
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.popup.PopupPressBlocker
import com.mikepenz.uisdk.compose.popup.popupExpanded
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentOpens
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.compose.typeahead.rememberTypeahead
import com.mikepenz.uisdk.compose.typeahead.typeaheadTarget
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.core.popup.menuPreset
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * ui-sdk `Menu`: a list of actions beside a trigger. Compose the parts in [content]: [MenuScope.MenuTrigger] (or
 * [MenuScope.MenuContextTrigger]) and [MenuScope.MenuContent] with its items ([MenuContentScope]).
 *
 * - [open]/[defaultOpen]/[onOpenChange] (reasons are [PopupReason]: `TriggerPress`, `ItemPress`, `EscapeKey`,
 *   `OutsidePress`, `FocusOut`, `SubmenuSwitch`, ...; `details.cancel()` refuses), [onOpenChangeComplete].
 * - [modal] = [OverlayModal.True] makes the page inert while open, [dismissible]/[onDismissAttempt] guard Escape, outside press and focus-out.
 * - [loop] wraps the arrow keys, [delay] is the hover wait (ms) before submenus open.
 * - [onAction] runs for every plain item (also those of submenus), [onCheckedChange] for checkbox items and
 *   [onValueChange] for radio groups. [onAction] may suspend (ui-sdk's promise): the item is pending and the menu stays
 *   open until it returns, an exception keeps it open (see [MenuContentScope.MenuItem]); [pendingAnnouncement] is
 *   spoken once an item has been pending for a second (`""` says nothing).
 * - [items] describes the entries as data ([MenuData]) instead: `MenuContent()` then renders them ([MenuItems] does the
 *   same with your own drawing), and the agent bridge can search and act on them while the menu is closed.
 * - [controller] (from [rememberMenuController]) opens, closes and focuses from outside.
 * - **Presentation**: [presentation] shows the menu beside its trigger, as a bottom sheet (swipe down to dismiss; modal
 *   unless [modal] is [OverlayModal.False]; submenus open as sheets over it) or a sheet on small touch screens. Context menus and
 *   menus of a `Menubar` are always popovers.
 * - **Outside presses** (ui-sdk `modal`, default `"pointer"`): with [modal] unset, a press outside only closes the menu
 *   and does not reach what is behind it; [OverlayModal.False] (and [OverlayModal.TrapFocus], as a menu holds focus anyway) lets it through, [OverlayModal.True] also makes the page inert.
 *   [consumeOutsidePress] overrides just that part of a non-modal menu.
 * - [onPayloadChange] hears another trigger (or `open(payload = ...)`) handing the menu a new payload;
 *   `details.cancel()` keeps the previous one.
 * - For agents the triggers declare the named action `setOpen(open)`, off until the app's policy lists `menu.setOpen`.
 *   Closing dismisses as Escape does: a menu that is not [dismissible] or whose [onOpenChange] cancels stays. A disabled
 *   trigger does nothing, and submenus declare none. Changes report [PopupReason.Imperative] with `ChangeSource.Agent`.
 *
 * Inside a `Menubar` the menu joins the bar automatically.
 */
@Composable
public fun Menu(
    items: List<MenuData>? = null,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<MenuReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    onPayloadChange: ((Any?, ChangeDetails<MenuReason>) -> Unit)? = null,
    modal: OverlayModal? = null,
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<MenuReason>) -> Unit)? = null,
    loop: Boolean = true,
    delay: Duration = MenuNode.DEFAULT_SUB_DELAY,
    onAction: (suspend (String, MenuActionDetails) -> Unit)? = null,
    onCheckedChange: ((Boolean, MenuCheckedDetails) -> Unit)? = null,
    onValueChange: ((String?, MenuRadioDetails) -> Unit)? = null,
    presentation: Presentation = Presentation.Popover,
    consumeOutsidePress: Boolean? = null,
    pendingAnnouncement: String? = null,
    controller: Controller<MenuApi>? = null,
    content: @Composable MenuScope.() -> Unit,
) {
    val bar = LocalMenubar.current
    val scope = rememberCoroutineScope()
    val node = remember(bar) { MenuNode(null, bar, scope) }
    val latestChange = rememberUpdatedState(onOpenChange)
    node.popup = rememberPopup(
        preset = menuPreset,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = { value, details ->
            latestChange.value?.invoke(value, details)
            if (!details.canceled && value) node.noteOpening(details.reason, details.source)
        },
        onOpenChangeComplete = onOpenChangeComplete,
        modal = (modal ?: bar?.modal)?.let { it == OverlayModal.True },
        closeDelay = if (bar != null) MENUBAR_CLOSE_DELAY else null,
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
        presentation = if (bar != null || node.contextual) Presentation.Popover else presentation,
        sheetModal = true,
    )
    val latestPayload = rememberUpdatedState(onPayloadChange)
    node.popup.options.onPayloadChange = { next, details -> latestPayload.value?.invoke(next, details) }
    node.consumeOutsidePress = consumeOutsidePress ?: ((modal ?: bar?.modal)?.let { it == OverlayModal.True } != false)
    node.pendingAnnouncement = pendingAnnouncement ?: LocalScreenReaderStrings.current.loading
    node.data = items
    node.loop = if (bar != null) loop && bar.loop else loop
    node.delay = delay
    node.rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    node.onAction = onAction
    node.onCheckedChange = onCheckedChange
    node.onValueChange = onValueChange
    controller?.AttachMenu(node)
    LaunchedEffect(node.popup.open) {
        if (!node.popup.open) node.contextPoint = null
    }
    val menuScope = remember(node) { MenuScope(node) }
    menuScope.content()
}

private val MENUBAR_CLOSE_DELAY = 150.milliseconds
private const val PENDING_ANNOUNCE_DELAY = 1000L

/**
 * Parts of a [Menu]. Every element part takes `render` ([PartRender]) to draw its element yourself. The `render` of
 * `MenuContent` draws the surface inside the content box, which stays the library's: it keeps the slot, the role, the keys
 * and the focus handling, so the `modifier` handed to `render` is empty.
 */
@UiPartScope
@Stable
public class MenuScope internal constructor(private val node: MenuNode) {
    /** The controller of the menu these parts belong to, the one a `controller` passed to [Menu] is attached to. */
    public val api: MenuApi get() = node.api

    /**
     * `MenuTrigger`: the element that opens the menu (press, Enter or Space opens at the first item; ArrowDown at the
     * first, ArrowUp at the last). A mouse or pen opens it as it goes down: holding on and releasing over an item
     * chooses it, releasing outside closes it (`TriggerRelease`); a finger opens it on release. [disabled] blocks opening; [focusableWhenDisabled] keeps it focusable. [payload] is
     * handed to the content (see [MenuContentState.payload]); [label] is the name typeahead of a menubar finds it by.
     * [shortcut] (like `"mod+shift+m"`) toggles the menu from anywhere inside a `ShortcutHost` (without one only while the
     * trigger has focus), see a global [ShortcutBinding][com.mikepenz.uisdk.compose.platform.ShortcutBinding] for when it rests.
     */
    @Composable
    public fun MenuTrigger(
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        focusableWhenDisabled: Boolean = false,
        payload: Any? = null,
        label: String? = null,
        shortcut: String? = null,
        render: PartRender<MenuTriggerState>? = null,
        content: @Composable (MenuTriggerState) -> Unit,
    ) {
        val bar = node.menubar
        val off = disabled || bar?.disabled == true
        val interaction = rememberInteractionState(disabled = off)
        val entry = remember(node) { bar?.let { MenubarEntry(node, label.orEmpty()) } }
        if (bar != null && entry != null) {
            DisposableEffect(bar, entry) {
                node.triggerEntry = entry
                bar.register(entry)
                onDispose { bar.unregister(entry) }
            }
            SideEffect {
                entry.disabled = off
                entry.label = label.orEmpty()
            }
        }
        val popup = node.popup
        val state = MenuTriggerState(popup.open, off, interaction.value)
        // Only on the triggers: the bridge reads the content as part of them, and offers a name declared once.
        val suppressed = LocalLayerHost.current?.suppressed == true
        val gate = rememberAgentActionGate(disabled = off || suppressed, readOnly = false)
        val actions = listOf(
            gate.setOpen(open = { node.agentOpen(MenuNode.SUB_TRIGGER_KEY, payload) }, close = { popup.agentDismiss() }),
        )
        val shortcuts = if (shortcut != null) {
            val toggle = {
                val _ = if (popup.open) {
                    popup.setOpen(false, PopupReason.Shortcut, ChangeSource.Keyboard)
                } else {
                    node.pendingFocus = MenuOpenFocus.First
                    popup.setOpen(true, PopupReason.Shortcut, ChangeSource.Keyboard, MenuNode.SUB_TRIGGER_KEY, payload)
                }
            }
            Modifier.shortcut(shortcut, disabled = off, onTrigger = toggle)
                .shortcuts(ShortcutBinding(shortcut, global = true, action = toggle), disabled = off)
        } else {
            Modifier
        }
        val wiring = Modifier
            .uiSlot("menu-trigger")
            .then(shortcuts)
            .agentActions(actions)
            .takesOfferedName()
            .agentPart(owner = popup, fallbackName = label, items = node.agentItems)
            .then(
                if (bar != null && entry != null) {
                    val stop = bar.isTabStop(entry)
                    Modifier
                        .onGloballyPositioned {
                            val p = it.positionInRoot()
                            entry.x = p.x
                            entry.y = p.y
                        }
                        .focusProperties { canFocus = stop }
                        .onFocusChanged { if (it.isFocused) bar.tabStop = entry }
                        .focusRequester(entry.requester)
                        .menubarHover(bar, entry)
                } else {
                    Modifier
                },
            )
            .interactionTracking(interaction, focusable = false)
            .menuTriggerKeys(node, entry, payload)
            .popupTrigger(popup, MenuNode.SUB_TRIGGER_KEY, payload, disabled = off, focusable = true)
            .menuPressOpen(node, !off, payload)
            .then(if (off && (focusableWhenDisabled || bar != null)) Modifier.focusable() else Modifier)
            .semantics { if (off) disabled() }
        PartElement(render, state, modifier.agentOpens(popup), wiring, { content(state) })
    }

    /**
     * `MenuContextTrigger`: an area that opens the menu at the pointer on right-click or long press, and at its center
     * on Shift+F10 or the context-menu key. It is focusable so the keyboard can reach it; focus returns to it on close.
     * Assistive technology (and the agent bridge) opens and closes it with the expand and collapse actions.
     */
    @Composable
    public fun MenuContextTrigger(
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        payload: Any? = null,
        render: PartRender<MenuContextTriggerState>? = null,
        content: @Composable (MenuContextTriggerState) -> Unit,
    ) {
        val requester = remember { androidx.compose.ui.focus.FocusRequester() }
        val origin = remember { FloatArray(4) }
        val latestPayload = rememberUpdatedState(payload)
        val open = node.popup.open
        fun openAt(point: Offset, source: ChangeSource) {
            node.contextPoint = point
            if (!node.popup.open) node.popup.setOpen(true, PopupReason.TriggerPress, source, payload = latestPayload.value)
        }
        SideEffect {
            node.contextRequester = requester
            node.contextual = true
            // The open menu's press blocker covers this area: a right-click there still moves the menu.
            node.contextPress = { point ->
                if (!disabled && Rect(origin[0], origin[1], origin[0] + origin[2], origin[1] + origin[3]).contains(point)) {
                    openAt(point, ChangeSource.Mouse)
                }
            }
        }
        val suppressed = LocalLayerHost.current?.suppressed == true
        val gate = rememberAgentActionGate(disabled = disabled || suppressed, readOnly = false)
        val actions = listOf(
            gate.setOpen(
                open = {
                    if (node.popup.open) {
                        null
                    } else {
                        // At the middle of the area, as the menu key opens it.
                        node.contextPoint = Offset(origin[0] + origin[2] / 2f, origin[1] + origin[3] / 2f)
                        node.agentOpen(null, latestPayload.value).also { refusal -> if (refusal != null) node.contextPoint = null }
                    }
                },
                close = { node.popup.agentDismiss() },
            ),
        )
        val wiring = Modifier
            .uiSlot("menu-context-trigger")
            .agentActions(actions)
            .agentPart(owner = node.popup, items = node.agentItems)
            .semantics {
                if (disabled) return@semantics
                popupExpanded = open
                if (open) {
                    collapse { node.popup.setOpen(false, PopupReason.TriggerPress, ChangeSource.Programmatic) }
                } else {
                    expand {
                        openAt(Offset(origin[0] + origin[2] / 2f, origin[1] + origin[3] / 2f), ChangeSource.Programmatic)
                        true
                    }
                }
            }
            .onGloballyPositioned {
                val b = it.boundsInRoot()
                origin[0] = b.left
                origin[1] = b.top
                origin[2] = b.width
                origin[3] = b.height
            }
            .focusRequester(requester)
            .focusable(!disabled)
            .onPreviewKeyEvent { e ->
                val menuKey = e.key == Key.Menu || (e.key == Key.F10 && e.isShiftPressed)
                if (!disabled && menuKey && e.type == KeyEventType.KeyDown) {
                    node.pendingFocus = MenuOpenFocus.First
                    openAt(Offset(origin[0] + origin[2] / 2f, origin[1] + origin[3] / 2f), ChangeSource.Keyboard)
                    true
                } else {
                    false
                }
            }
            .pointerInput(disabled) {
                if (disabled) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (event.type == PointerEventType.Press) requester.tryFocus()
                        if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                            openAt(change.position + Offset(origin[0], origin[1]), ChangeSource.Mouse)
                        }
                    }
                }
            }
            .pointerInput(disabled) {
                if (disabled) return@pointerInput
                detectTapGestures(onLongPress = { local ->
                    openAt(local + Offset(origin[0], origin[1]), ChangeSource.Touch)
                })
            }
        val state = MenuContextTriggerState(open, disabled)
        PartElement(render, state, modifier.agentOpens(node.popup), wiring, { content(state) })
    }

    /**
     * `MenuContent`: the popup with the items. It opens beside the trigger (or at the pointer for a context trigger),
     * flips and shifts to stay on screen, and hands focus to the first/last item (keyboard) or to itself (pointer).
     * Arrow keys move, Home/End jump, typing finds an item, Escape closes and returns focus to the trigger, Tab closes.
     *
     * [arrowSize]/[arrowPadding] position a `MenuArrow`, [keepMounted] keeps the items composed while closed and
     * [backdrop] is drawn behind the menu (e.g. a sheet's scrim). Without a [content] it renders the menu's `items`.
     * Children stack in a `Column`.
     */
    @Composable
    public fun MenuContent(
        modifier: Modifier = Modifier,
        side: Side? = null,
        align: Align? = null,
        sideOffset: Dp = 4.dp,
        alignOffset: Dp = 0.dp,
        collisionPadding: Dp = 8.dp,
        arrowSize: DpSize? = null,
        finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
        arrowPadding: Dp = 6.dp,
        keepMounted: Boolean = false,
        backdrop: (@Composable () -> Unit)? = null,
        render: PartRender<MenuContentState>? = null,
        content: @Composable MenuContentScope.(MenuContentState) -> Unit = { MenuItems() },
    ) {
        val context = node.contextPoint
        MenuPopup(
            node, modifier,
            if (context != null) PopupAnchor.At(context) else PopupAnchor.Trigger,
            side, align, sideOffset, alignOffset, collisionPadding, arrowSize,
            if (context != null) node.contextRequester?.let { PopupFinalFocus.Element(it) } ?: finalFocus else finalFocus,
            arrowPadding, keepMounted, backdrop,
            render, content,
        )
    }
}

@Composable
internal fun MenuPopup(
    node: MenuNode,
    modifier: Modifier,
    anchor: PopupAnchor,
    side: Side?,
    align: Align?,
    sideOffset: Dp,
    alignOffset: Dp,
    collisionPadding: Dp,
    arrowSize: DpSize?,
    finalFocus: PopupFinalFocus,
    arrowPadding: Dp,
    keepMounted: Boolean,
    backdrop: (@Composable () -> Unit)?,
    render: PartRender<MenuContentState>?,
    content: @Composable MenuContentScope.(MenuContentState) -> Unit,
) {
    val scope = remember(node) { MenuContentScope(node) }
    // A modal layer swallows the press by itself.
    val block = node.parent == null && node.consumeOutsidePress && !node.popup.modal
    PopupContent(
        handle = node.popup,
        anchor = anchor,
        side = side,
        align = align,
        sideOffset = sideOffset,
        alignOffset = alignOffset,
        collisionPadding = collisionPadding,
        arrowSize = arrowSize,
        arrowPadding = arrowPadding,
        initialFocus = PopupInitialFocus.None,
        finalFocus = finalFocus,
        keepMounted = keepMounted,
        providers = detachedLocals(),
        backdrop = if (block || backdrop != null) {
            { handle ->
                if (block && handle.open) {
                    PopupPressBlocker(handle, uncovered = node.menubar?.bounds, onSecondaryPress = node.contextPress)
                }
                backdrop?.invoke()
            }
        } else {
            null
        },
    ) { handle ->
        // Only a new order recomposes, not every move of the items (a scroll).
        val ordered by remember(node) { derivedStateOf { node.ordered() } }
        val typeahead = rememberTypeahead()
        val current = ordered.indexOf(node.highlighted)
        var announcePending by remember { mutableStateOf(false) }
        val pendingAny = node.root.pendingItems.isNotEmpty()
        LaunchedEffect(pendingAny) {
            announcePending = false
            if (pendingAny) {
                delay(PENDING_ANNOUNCE_DELAY)
                announcePending = true
            }
        }
        LaunchedEffect(handle, handle.open) {
            if (!handle.open) {
                // Content kept mounted must not come back with a stale highlight.
                node.highlighted = null
                return@LaunchedEffect
            }
            withFrameNanos { }
            withFrameNanos { }
            node.focusInto(node.openFocus)
        }
        val placement = handle.placement
        val state = MenuContentState(
            open = handle.open,
            nested = node.parent != null,
            side = placement?.side,
            align = placement?.align,
            startingStyle = handle.startingStyle,
            endingStyle = handle.endingStyle,
            payload = handle.payload,
            sheet = handle.presentedAsSheet,
        )
        val bindings = ordered.mapNotNull { entry ->
            val spec = entry.shortcut ?: return@mapNotNull null
            ShortcutBinding(spec) { if (!entry.disabled) entry.activate(ChangeSource.Keyboard) }
        }
        CompositionLocalProvider(LocalMenuNode provides node) {
            Box(
                modifier
                    .then(if (handle.presentedAsSheet) Modifier.sheetSwipe(handle) else Modifier)
                    .uiSlot(if (node.parent == null) "menu-content" else "menu-sub-content")
                    .agentPart(owner = node.popup)
                    .uiRole(UiRole.Menu, count = ordered.size)
                    .onGloballyPositioned { node.origin = it.positionInRoot() }
                    .pointerInput(node) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull() ?: continue
                                node.previousPointer = node.lastPointer
                                node.lastPointer = change.position + node.origin
                            }
                        }
                    }
                    .onPreviewKeyEvent { menuKey(node, it) }
                    .shortcuts(*bindings.toTypedArray())
                    .typeaheadTarget(typeahead, ordered.map { it.label }, current) { node.focus(ordered[it]) }
                    .focusRequester(node.containerRequester)
                    .focusable(),
                // An element of the app fills what was asked of the content box.
                propagateMinConstraints = render != null,
            ) {
                if (render == null) Column { scope.content(state) } else render(Modifier, state) { scope.content(state) }
                if (pendingAny) HostedAnnouncementRegion("menu-pending", if (announcePending) node.root.pendingAnnouncement else "")
            }
        }
    }
}

internal val LocalMenuNode = compositionLocalOf<MenuNode?> { null }

private fun Modifier.menuTriggerKeys(node: MenuNode, entry: MenubarEntry?, payload: Any?): Modifier =
    onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown || e.isCtrlPressed || e.isMetaPressed || e.isAltPressed) return@onPreviewKeyEvent false
        val bar = node.menubar
        if (bar != null && entry != null && bar.handleTriggerKey(entry, e.key, e.utf16CodePoint)) return@onPreviewKeyEvent true
        if (entry?.disabled == true) return@onPreviewKeyEvent false
        val vertical = bar?.vertical == true
        val forward = if (node.rtl) Key.DirectionLeft else Key.DirectionRight
        val mode = when {
            vertical && e.key == forward -> MenuOpenFocus.First
            !vertical && e.key == Key.DirectionDown -> MenuOpenFocus.First
            !vertical && e.key == Key.DirectionUp -> MenuOpenFocus.Last
            else -> null
        } ?: return@onPreviewKeyEvent false
        if (node.popup.open) {
            node.focusInto(mode)
        } else {
            node.pendingFocus = mode
            node.popup.setOpen(true, PopupReason.TriggerPress, ChangeSource.Keyboard, MenuNode.SUB_TRIGGER_KEY, payload)
        }
        true
    }

private fun menuKey(node: MenuNode, event: KeyEvent): Boolean {
    if (event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return false
    val bar = node.root.menubar
    val forward = if (node.rtl) Key.DirectionLeft else Key.DirectionRight
    val backward = if (node.rtl) Key.DirectionRight else Key.DirectionLeft
    return when (event.key) {
        Key.DirectionDown -> node.move(1)
        Key.DirectionUp -> node.move(-1)
        Key.MoveHome -> node.jump(end = false)
        Key.MoveEnd -> node.jump(end = true)
        forward -> {
            val sub = node.highlighted?.takeIf { it.sub != null }
            when {
                sub != null -> node.openSub(sub)
                bar != null && !bar.vertical -> node.root.triggerEntry?.let { bar.switchOpen(it, 1) } ?: false
                else -> false
            }
        }
        backward -> when {
            node.parent != null -> {
                node.popup.setOpen(false, PopupReason.EscapeKey, ChangeSource.Keyboard)
                true
            }
            bar != null && !bar.vertical -> node.triggerEntry?.let { bar.switchOpen(it, -1) } ?: false
            bar != null -> {
                node.popup.setOpen(false, PopupReason.EscapeKey, ChangeSource.Keyboard)
                true
            }
            else -> false
        }
        Key.Tab -> {
            node.closeChain(PopupReason.FocusOut, ChangeSource.Keyboard)
            false
        }
        else -> false
    }
}
