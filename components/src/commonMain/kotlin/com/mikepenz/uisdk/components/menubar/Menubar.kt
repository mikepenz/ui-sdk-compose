package com.mikepenz.uisdk.components.menubar

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.menu.MenuNode
import com.mikepenz.uisdk.components.menu.MenuOpenFocus
import com.mikepenz.uisdk.components.menu.tryFocus
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.overlay.agentDismiss
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.typeahead.createTypeahead
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** State of a [Menubar]: `data-orientation`, `data-disabled`, `data-open` (a menu is open) and the inherited `modal`. */
public data class MenubarState(
    val orientation: Orientation,
    val disabled: Boolean,
    val open: Boolean,
    val modal: OverlayModal?,
)

/** Imperative API of a [Menubar] (ui-sdk `createMenubarController`). */
@Stable
public class MenubarApi internal constructor(private val bar: MenubarContext) {
    /** Moves focus to the trigger holding the tab stop (the last one used, or the first). */
    public fun focus() {
        (bar.tabStop?.takeIf { it in bar.entries } ?: bar.ordered().firstOrNull())?.let { bar.focus(it) }
    }

    /** Whether one of the menus is open. */
    public val isOpen: Boolean get() = bar.openEntry() != null

    /** Closes the open menu and its submenus; `false` when nothing was open or the close was canceled. */
    public fun close(reason: PopupReason = PopupReason.Imperative): Boolean =
        bar.openEntry()?.node?.popup?.setOpen(false, reason, ChangeSource.Programmatic) ?: false
}

/** Creates the controller handed to a [Menubar]. */
@Composable
public fun rememberMenubarController(): Controller<MenubarApi> = rememberController()

/** A menu of a bar: its root node, the trigger's focus requester and the label and position typeahead and order use. */
@Stable
internal class MenubarEntry(val node: MenuNode, var label: String) {
    val requester = FocusRequester()
    var disabled: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
}

internal val LocalMenubar = compositionLocalOf<MenubarContext?> { null }

/** What the menus of a bar share: the single tab stop, arrow-key movement, hover switching. */
@Stable
internal class MenubarContext(private val scope: CoroutineScope) {
    val entries = mutableStateListOf<MenubarEntry>()
    var tabStop: MenubarEntry? by mutableStateOf(null)

    /** The bar in root coordinates: it stays pressable and hoverable while one of its menus is open. */
    var bounds: Rect? by mutableStateOf(null)
    var vertical: Boolean by mutableStateOf(false)
    var loop: Boolean = true
    var disabled: Boolean = false
    var modal: OverlayModal? = null
    var rtl: Boolean = false
    private val typeahead = createTypeahead()
    private var pendingSwitch: Pair<MenubarEntry, Job>? = null

    fun ordered(): List<MenubarEntry> = when {
        vertical -> entries.sortedBy { it.y }
        rtl -> entries.sortedByDescending { it.x }
        else -> entries.sortedBy { it.x }
    }

    fun register(entry: MenubarEntry) {
        entries.add(entry)
    }

    fun unregister(entry: MenubarEntry) {
        entries.remove(entry)
        if (tabStop === entry) tabStop = null
    }

    fun isTabStop(entry: MenubarEntry): Boolean = (tabStop?.takeIf { it in entries } ?: ordered().firstOrNull()) === entry

    fun openEntry(): MenubarEntry? = entries.firstOrNull { it.node.popup.open }

    fun focus(entry: MenubarEntry) {
        tabStop = entry
        scope.launch {
            withFrameNanos { }
            withFrameNanos { }
            entry.requester.tryFocus()
        }
    }

    private fun step(from: MenubarEntry, delta: Int, skipDisabled: Boolean): MenubarEntry? {
        val list = ordered()
        val index = list.indexOf(from)
        if (index < 0 || list.isEmpty()) return null
        var i = index
        repeat(list.size) {
            i += delta
            if (i !in list.indices) {
                if (!loop) return null
                i = (i + list.size) % list.size
            }
            val candidate = list[i]
            if (candidate === from) return null
            if (!skipDisabled || !candidate.disabled) return candidate
        }
        return null
    }

    /** Key presses on a trigger that move between triggers; `true` when handled. */
    fun handleTriggerKey(entry: MenubarEntry, key: Key, codePoint: Int): Boolean {
        val next = if (vertical) Key.DirectionDown else if (rtl) Key.DirectionLeft else Key.DirectionRight
        val previous = if (vertical) Key.DirectionUp else if (rtl) Key.DirectionRight else Key.DirectionLeft
        return when (key) {
            next -> {
                step(entry, 1, skipDisabled = false)?.let(::focus)
                true
            }
            previous -> {
                step(entry, -1, skipDisabled = false)?.let(::focus)
                true
            }
            Key.MoveHome -> {
                ordered().firstOrNull()?.let(::focus)
                true
            }
            Key.MoveEnd -> {
                ordered().lastOrNull()?.let(::focus)
                true
            }
            else -> {
                if (!typeahead.accepts(codePoint)) return false
                val list = ordered()
                val index = typeahead.type(codePoint, list.map { it.label }, list.indexOf(entry))
                if (index >= 0) focus(list[index])
                true
            }
        }
    }

    /** From inside the open menu of [from]: closes it and opens the next/previous enabled menu at its first item. */
    fun switchOpen(from: MenubarEntry, delta: Int): Boolean {
        val target = step(from, delta, skipDisabled = true) ?: return true
        switchTo(target, PopupReason.TriggerPress, ChangeSource.Keyboard, MenuOpenFocus.First)
        return true
    }

    fun switchTo(target: MenubarEntry, reason: PopupReason, source: ChangeSource, focus: MenuOpenFocus) {
        openEntry()?.takeIf { it !== target }?.node?.popup?.setOpen(false, PopupReason.SubmenuSwitch, source)
        tabStop = target
        target.node.pendingFocus = focus
        target.node.popup.setOpen(true, reason, source, MenuNode.SUB_TRIGGER_KEY)
    }

    /** The pointer reached [entry]; while a menu is open, resting there for [HOVER_REST] ms switches to it (a disabled trigger just closes the open menu). */
    fun hoverEnter(entry: MenubarEntry) {
        val open = openEntry() ?: return
        if (open === entry) return
        pendingSwitch?.second?.cancel()
        pendingSwitch = entry to scope.launch {
            delay(HOVER_REST)
            val current = openEntry() ?: return@launch
            if (current === entry) return@launch
            if (entry.disabled) {
                current.node.popup.setOpen(false, PopupReason.SubmenuSwitch, ChangeSource.Mouse)
            } else {
                switchTo(entry, PopupReason.TriggerHover, ChangeSource.Mouse, MenuOpenFocus.Popup)
            }
        }
    }

    fun hoverExit(entry: MenubarEntry) {
        pendingSwitch?.takeIf { it.first === entry }?.let {
            it.second.cancel()
            pendingSwitch = null
        }
    }

    companion object {
        const val HOVER_REST: Long = 100
    }
}

internal fun Modifier.menubarHover(bar: MenubarContext, entry: MenubarEntry): Modifier = pointerInput(bar, entry) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            if (event.changes.firstOrNull()?.type != PointerType.Mouse) continue
            when (event.type) {
                PointerEventType.Enter -> bar.hoverEnter(entry)
                PointerEventType.Exit -> bar.hoverExit(entry)
            }
        }
    }
}

/**
 * ui-sdk `Menubar`: groups several [com.mikepenz.uisdk.components.menu.Menu]s so the bar is one tab stop (the last
 * trigger used). Put `Menu`s (trigger + content) in [content]; they join the bar automatically and always open as popovers.
 *
 * - On a trigger: Left/Right (Up/Down when vertical) and Home/End move between triggers, typing a letter finds one by
 *   its `label`, Down/Enter/Space open at the first item, Up at the last (vertical: the forward arrow opens).
 * - In an open menu: Left/Right switch to the previous/next menu (entering/leaving submenus first); Escape closes and
 *   returns focus to the trigger; Tab closes.
 * - Pointing at another trigger while a menu is open switches after resting there 100 ms.
 * - [disabled] stops every menu from opening while triggers stay focusable. [loop] wraps between triggers and menus.
 * - [modal] is handed to every menu that does not set its own.
 * - For agents the bar declares the named action `close`, off until the app's policy lists `menubar.close`: it dismisses
 *   the open menu as Escape does. Each menu's triggers declare `menu.setOpen` (see [com.mikepenz.uisdk.components.menu.Menu]).
 * - Pass [render] to draw the bar's element yourself ([PartRender]); the menus stay in a row (a column when vertical)
 *   inside it.
 */
@Composable
public fun Menubar(
    modifier: Modifier = Modifier,
    orientation: Orientation = Orientation.Horizontal,
    loop: Boolean = true,
    modal: OverlayModal? = null,
    disabled: Boolean = false,
    controller: Controller<MenubarApi>? = null,
    render: PartRender<MenubarState>? = null,
    content: @Composable (MenubarState) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val bar = remember { MenubarContext(scope) }
    bar.vertical = orientation == Orientation.Vertical
    bar.loop = loop
    bar.disabled = disabled
    bar.modal = modal
    bar.rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    controller?.AttachEffect(remember(bar) { MenubarApi(bar) })
    val state = MenubarState(orientation, disabled, bar.entries.any { it.node.popup.open }, modal)
    val suppressed = LocalLayerHost.current?.suppressed == true
    val gate = rememberAgentActionGate(disabled = disabled || suppressed, readOnly = false)
    val actions = listOf(
        gate.action("close", changesValue = false) { bar.openEntry()?.node?.popup?.agentDismiss() },
    )
    CompositionLocalProvider(LocalMenubar provides bar) {
        val vertical = bar.vertical
        val line: @Composable (Modifier, @Composable () -> Unit) -> Unit = { m, inner ->
            if (vertical) Column(m) { inner() } else Row(m) { inner() }
        }
        PartElement(
            render = render,
            state = state,
            library = modifier.onGloballyPositioned { bar.bounds = it.boundsInRoot() },
            wiring = Modifier.uiSlot("menubar").agentActions(actions).uiRole(UiRole.Menubar),
            content = { if (render == null) content(state) else line(Modifier) { content(state) } },
            element = line,
        )
    }
}
