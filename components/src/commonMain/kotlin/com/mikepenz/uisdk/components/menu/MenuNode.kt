package com.mikepenz.uisdk.components.menu

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.mikepenz.uisdk.components.common.ActionRun
import com.mikepenz.uisdk.components.common.SelectEvent
import com.mikepenz.uisdk.components.common.effectiveSource
import com.mikepenz.uisdk.components.menubar.MenubarContext
import com.mikepenz.uisdk.components.menubar.MenubarEntry
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.semantics.AgentItem
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** One focusable item of a menu level, registered by the item part. */
@Stable
internal class MenuEntry(var label: String) {
    val requester = FocusRequester()

    /** Kept by [MenuNode.highlighted]; per entry, so a move of the highlight recomposes two items. */
    var isHighlighted: Boolean by mutableStateOf(false)
    var disabled: Boolean by mutableStateOf(false)
    var sub: MenuNode? = null

    /** Where the item was placed, which orders the level; observable, so an item learns its position in it. */
    var y: Float by mutableFloatStateOf(0f)
    var bounds: Rect = Rect.Zero
    var shortcut: String? by mutableStateOf(null)
    var activate: (ChangeSource) -> Unit = {}
}

/**
 * One level of a menu: the root menu or a submenu. Owns the registered items in display order, the highlighted
 * item, the popup and everything the keys and the pointer need.
 */
@Stable
internal class MenuNode(val parent: MenuNode?, val menubar: MenubarContext?, val scope: CoroutineScope) {
    val root: MenuNode = parent?.root ?: this
    lateinit var popup: PopupHandle

    /** The controller of the whole menu, also handed to the scopes of its parts. */
    val api: MenuApi get() = root.ownApi
    private val ownApi by lazy { MenuApi(this) }
    val entries = mutableStateListOf<MenuEntry>()
    private var highlightedEntry: MenuEntry? by mutableStateOf(null)
    var highlighted: MenuEntry?
        get() = highlightedEntry
        set(entry) {
            val previous = Snapshot.withoutReadObservation { highlightedEntry }
            if (previous === entry) return
            previous?.isHighlighted = false
            entry?.isHighlighted = true
            highlightedEntry = entry
        }
    var rtl: Boolean = false
    var loop: Boolean = true
    var delay: Duration = DEFAULT_SUB_DELAY
    var pendingFocus: MenuOpenFocus? = null
    var openFocus: MenuOpenFocus = MenuOpenFocus.Popup
    val containerRequester = FocusRequester()
    var triggerEntry: MenubarEntry? = null
    var subTrigger: MenuEntry? = null
    var origin: Offset = Offset.Zero
    var previousPointer: Offset? = null
    var lastPointer: Offset? = null

    var contextPoint: Offset? by mutableStateOf(null)
    var consumeOutsidePress: Boolean by mutableStateOf(false)
    var pendingAnnouncement: String = ""
    var contextRequester: FocusRequester? = null

    /** A right press the menu's press blocker took, for the context area under it. */
    var contextPress: ((Offset) -> Unit)? = null

    var onAction: (suspend (String, MenuActionDetails) -> Unit)? = null
    var onCheckedChange: ((Boolean, MenuCheckedDetails) -> Unit)? = null
    var onValueChange: ((String?, MenuRadioDetails) -> Unit)? = null

    /** A `MenuContextTrigger` opens this menu: it is always a popover. */
    var contextual: Boolean by mutableStateOf(false)

    // Kept on the root, by item (its value; a pair for checkbox and radio items): they outlive the popup's content.
    val pendingItems = mutableStateMapOf<Any, Boolean>()
    val itemErrors = mutableStateMapOf<Any, Throwable>()

    /** Checked state and radio choices of data-driven items, so they survive closing. */
    val dataState = HashMap<String, Any?>()

    /** The entries this level was given as data, if it was. */
    var data: List<MenuData>? by mutableStateOf(null)

    private val told: () -> List<AgentItem> = { tell(data.orEmpty(), emptyList(), disabled = false, confirm = null) }

    /** What the element that opens this level tells the agent bridge: its [data], also while nothing is composed. */
    val agentItems: (() -> List<AgentItem>)? get() = if (data == null) null else told

    private fun tell(list: List<MenuData>, path: List<String>, disabled: Boolean, confirm: String?): List<AgentItem> = buildList {
        val memory = root.dataState
        fun leaf(value: String, label: String, off: Boolean, mark: String?, checked: Boolean = false) {
            add(AgentItem(value, label, disabled || off, checked, path, mark ?: confirm))
        }
        for (entry in list) {
            when (entry) {
                is MenuData.Item -> if (!entry.agentHidden) {
                    leaf(entry.value, entry.label, entry.disabled || root.pendingItems[entry.value] == true, entry.agentConfirm)
                }
                is MenuData.Checkbox -> if (!entry.agentHidden) {
                    val checked = memory["checkbox:${entry.value}"] as? Boolean ?: entry.defaultChecked
                    leaf(entry.value, entry.label, entry.disabled, entry.agentConfirm, checked)
                }
                is MenuData.Choice -> if (!entry.agentHidden) leaf(entry.value, entry.label, entry.disabled, entry.agentConfirm)
                is MenuData.RadioGroup -> if (!entry.agentHidden) {
                    val chosen = memory["radio:${entry.name}"] as? String ?: entry.defaultValue
                    entry.items.filter { !it.agentHidden }.forEach {
                        leaf(it.value, it.label, it.disabled, it.agentConfirm ?: entry.agentConfirm, it.value == chosen)
                    }
                }
                is MenuData.Group -> if (!entry.agentHidden) {
                    addAll(tell(entry.items, path, disabled, entry.agentConfirm ?: confirm))
                }
                // An open submenu's trigger is on screen and tells its own entries.
                is MenuData.Submenu -> if (!entry.agentHidden && !(popup.open && entries.any { it.sub != null && it.label == entry.label })) {
                    addAll(tell(entry.items, path + entry.label, disabled || entry.disabled, entry.agentConfirm ?: confirm))
                }
                MenuData.Separator -> Unit
            }
        }
    }

    /**
     * An item was chosen: [onSelect] runs, then [default] unless it prevented that. The item [key] is pending while
     * either suspends; after both the menu closes when [close], and a failure keeps it open.
     */
    fun activate(
        key: Any,
        close: Boolean,
        source: ChangeSource,
        onSelect: (suspend (SelectEvent) -> Unit)?,
        default: (ActionRun) -> Unit,
    ) {
        if (root.pendingItems[key] == true) return
        root.itemErrors.remove(key)
        val event = SelectEvent(effectiveSource(source))
        // The root's scope: a submenu's ends with its parent's content, which must not cancel the action.
        val run = ActionRun(root.scope)
        if (onSelect != null) run.call { onSelect(event) }
        if (!event.defaultPrevented && !run.stopped) default(run)
        val pending = run.then(
            done = {
                root.pendingItems.remove(key)
                if (close && !event.defaultPrevented && root.popup.open) closeChain(PopupReason.ItemPress, source)
            },
            failed = {
                root.pendingItems.remove(key)
                root.itemErrors[key] = it
            },
            aborted = { root.pendingItems.remove(key) },
        )
        if (pending) root.pendingItems[key] = true
    }

    fun ordered(): List<MenuEntry> = entries.sortedBy { it.y }

    /** Decides where focus goes for the opening that is being reported. */
    fun noteOpening(reason: PopupReason, source: ChangeSource) {
        openFocus = pendingFocus ?: when {
            reason == PopupReason.TriggerHover && menubar == null -> MenuOpenFocus.None
            source == ChangeSource.Keyboard -> MenuOpenFocus.First
            else -> MenuOpenFocus.Popup
        }
        pendingFocus = null
        if (parent == null) menubar?.let { bar -> triggerEntry?.let { bar.tabStop = it } }
    }

    fun focus(entry: MenuEntry) {
        entry.requester.tryFocus()
    }

    fun focusContainer() {
        containerRequester.tryFocus()
    }

    fun focusInto(mode: MenuOpenFocus) {
        val list = ordered()
        when (mode) {
            MenuOpenFocus.First -> list.firstOrNull()?.let(::focus) ?: focusContainer()
            MenuOpenFocus.Last -> list.lastOrNull()?.let(::focus) ?: focusContainer()
            MenuOpenFocus.Popup -> focusContainer()
            MenuOpenFocus.None -> Unit
        }
    }

    /** Moves focus [delta] items from the highlighted one (wrapping with [loop]); from nothing, down goes to the first, up to the last. */
    fun move(delta: Int): Boolean {
        val list = ordered()
        if (list.isEmpty()) return false
        val current = list.indexOf(highlighted)
        val target = when {
            current < 0 -> if (delta > 0) 0 else list.lastIndex
            else -> {
                val raw = current + delta
                when {
                    raw in list.indices -> raw
                    loop -> (raw + list.size) % list.size
                    else -> current
                }
            }
        }
        focus(list[target])
        return true
    }

    fun jump(end: Boolean): Boolean {
        val list = ordered()
        if (list.isEmpty()) return false
        focus(if (end) list.last() else list.first())
        return true
    }

    /** Opens the submenu of [entry] for the keyboard (focus goes to its first item); focuses into it when already open. */
    fun openSub(entry: MenuEntry): Boolean {
        val sub = entry.sub ?: return false
        if (entry.disabled) return true
        if (sub.popup.open) {
            sub.focusInto(MenuOpenFocus.First)
        } else {
            sub.pendingFocus = MenuOpenFocus.First
            sub.popup.setOpen(true, PopupReason.TriggerPress, ChangeSource.Keyboard, SUB_TRIGGER_KEY)
        }
        return true
    }

    /** Pointer entered [entry]: focus follows the pointer unless it is on its way into an open submenu. */
    fun hoverEntry(entry: MenuEntry) {
        val open = entries.firstOrNull { it !== entry && it.sub?.popup?.open == true }
        if (open != null) {
            val bounds = open.sub?.popup?.contentBounds
            val from = previousPointer
            val to = lastPointer
            if (bounds != null && from != null && to != null && isHeadingToward(from, to, bounds)) return
            open.sub?.popup?.setOpen(false, PopupReason.SubmenuSwitch, ChangeSource.Mouse)
        }
        focus(entry)
    }

    /** This level and the open submenus below it. */
    private fun openLevels(): List<MenuNode> =
        listOf(this) + entries.mapNotNull { it.sub }.filter { it.popup.open }.flatMap { it.openLevels() }

    /** The open level under [point], deepest first, and its item there. */
    private fun at(point: Offset): Pair<MenuNode?, MenuEntry?> {
        val level = openLevels().lastOrNull { it.popup.contentBounds?.contains(point) == true }
        return level to level?.entries?.firstOrNull { it.bounds.contains(point) }
    }

    private var dragOpen: Job? = null
    private var dragged: MenuEntry? = null

    /** A held press moved to [point]: items highlight and submenus open as under a hovering pointer. */
    fun dragOver(point: Offset) {
        val (level, entry) = at(point)
        level?.let {
            it.previousPointer = it.lastPointer
            it.lastPointer = point
        }
        if (entry === dragged) return
        endDrag()
        dragged = entry
        if (level == null || entry == null) return
        level.hoverEntry(entry)
        val sub = entry.sub?.takeUnless { entry.disabled || it.popup.open } ?: return
        dragOpen = scope.launch {
            delay(level.delay)
            sub.popup.setOpen(true, PopupReason.TriggerHover, ChangeSource.Mouse, SUB_TRIGGER_KEY)
        }
    }

    fun endDrag() {
        dragOpen?.cancel()
        dragOpen = null
        dragged = null
    }

    /** A held press was released at [point]: chooses the item there, or closes the menu when it is outside of it. */
    fun release(point: Offset, onTrigger: Boolean, source: ChangeSource) {
        val (level, entry) = at(point)
        when {
            entry != null -> if (!entry.disabled && entry.sub == null) entry.activate(source)
            level == null && !onTrigger -> popup.setOpen(false, PopupReason.TriggerRelease, source)
        }
    }

    /** Closes this level and every level above it (toward the root), leaf first. */
    fun closeChain(reason: PopupReason, source: ChangeSource) {
        var node: MenuNode? = this
        val nested = parent != null
        while (node != null) {
            node.popup.setOpen(false, reason, source)
            node = node.parent
        }
        if (nested && reason != PopupReason.FocusOut && reason != PopupReason.OutsidePress) restoreRootFocus()
    }

    private fun restoreRootFocus() {
        scope.launch {
            repeat(RESTORE_ATTEMPTS) {
                withFrameNanos { }
                val requester = root.contextRequester?.takeIf { root.contextPoint != null }
                val moved = if (requester != null) requester.tryFocus() else root.popup.focusTrigger()
                if (moved) return@launch
            }
        }
    }

    companion object {
        val DEFAULT_SUB_DELAY: Duration = 100.milliseconds
        val SUB_CLOSE_DELAY: Duration = 300.milliseconds
        const val SUB_TRIGGER_KEY: String = "trigger"
        private const val RESTORE_ATTEMPTS = 4
    }
}

/** Requests focus, `false` when the element is not composed (yet). */
internal fun FocusRequester.tryFocus(): Boolean = try {
    requestFocus()
} catch (_: IllegalStateException) {
    false
}
