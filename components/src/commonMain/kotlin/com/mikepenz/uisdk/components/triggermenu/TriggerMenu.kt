package com.mikepenz.uisdk.components.triggermenu

import androidx.compose.foundation.lazy.LazyListDefaults
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ActionRun
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.TextPartElement
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.common.UiGroup
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.UiTextBinding
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.effectiveSource
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiGroup
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItem
import com.mikepenz.uisdk.components.input.agentLineArg
import com.mikepenz.uisdk.components.listpopup.Arrow
import com.mikepenz.uisdk.components.listpopup.AutoHighlight
import com.mikepenz.uisdk.components.listpopup.Content
import com.mikepenz.uisdk.components.listpopup.DefaultCursor
import com.mikepenz.uisdk.components.listpopup.Empty
import com.mikepenz.uisdk.components.listpopup.EmptyState
import com.mikepenz.uisdk.components.listpopup.HighlightAnnouncement
import com.mikepenz.uisdk.components.listpopup.ItemText
import com.mikepenz.uisdk.components.listpopup.ItemTextState
import com.mikepenz.uisdk.components.listpopup.ListPopupState
import com.mikepenz.uisdk.components.listpopup.Option
import com.mikepenz.uisdk.components.listpopup.OptionList
import com.mikepenz.uisdk.components.listpopup.OptionState
import com.mikepenz.uisdk.components.listpopup.OptionsStatus
import com.mikepenz.uisdk.components.listpopup.Picker
import com.mikepenz.uisdk.components.listpopup.Status
import com.mikepenz.uisdk.components.listpopup.StatusState
import com.mikepenz.uisdk.components.listpopup.activeDescendant
import com.mikepenz.uisdk.components.listpopup.highlightOwner
import com.mikepenz.uisdk.components.listpopup.keyboard
import com.mikepenz.uisdk.components.listpopup.rememberPicker
import com.mikepenz.uisdk.components.overlay.OverlayArrowState
import com.mikepenz.uisdk.components.overlay.staysOpen
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.keys.isKeyDown
import com.mikepenz.uisdk.compose.keys.toKeyChord
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.platform.Announcer
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.compose.platform.LocalIsApple
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.popup.popupAnchor
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentOpens
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListHighlightDetails
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.list.foldForMatch
import com.mikepenz.uisdk.core.list.noFilter
import com.mikepenz.uisdk.core.platform.matchesShortcut
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Why a [TriggerMenu] opened, closed or changed its query (ui-sdk trigger-menu reasons). */
public enum class TriggerMenuReason {
    /** Typing, pasting or deleting text started, extended or ended a match. */
    InputChange,

    /** The caret left the match (arrows, Home/End, click). */
    CaretMove,

    /** An item was chosen. */
    ItemPress,

    /** Escape dismissed the match. */
    EscapeKey,

    /** A close part was pressed. */
    ClosePress,

    /** A press outside the menu. */
    OutsidePress,

    /** Focus left the editor and the menu. */
    FocusOut,

    /** The window lost focus. */
    WindowBlur,

    /** The anchor stopped rendering. */
    AnchorHidden,

    /** The controller (or code) did it. */
    Imperative,

    /** The reopen shortcut ran. */
    Shortcut,
}

/** Details of `onQueryChange`: adds the [match] the query is of. The query follows the text, so `cancel()` has no effect. */
public class TriggerQueryDetails internal constructor(
    public val match: TriggerMatch,
    source: ChangeSource,
) : ChangeDetails<TriggerMenuReason>(TriggerMenuReason.InputChange, source)

/** State of a [TriggerMenu]: whether it is [open], the active [trigger] text (`"@"`), the [query], the [argument] being asked, the async [status] and the number of items. */
@Stable
public data class TriggerMenuState(
    val open: Boolean,
    val trigger: String?,
    val query: String,
    val argument: String?,
    val status: OptionsStatus,
    val count: Int,
)

/**
 * What `onSelect` receives: the chosen item, the collected [arguments], how it was chosen, `preventDefault()` to skip the
 * default insertion (call it before the first suspension) and [updateToken] to complete the token it became.
 */
public class TriggerSelectDetails(
    public val trigger: TriggerDefinition,
    public val item: TriggerItem,
    public val arguments: Map<String, String>,
    public val source: ChangeSource,
) {
    /** Set by [preventDefault]. */
    public var defaultPrevented: Boolean = false
        private set

    /** Skips the default insertion of the item (the text of the match stays as typed). */
    public fun preventDefault() {
        defaultPrevented = true
    }

    internal var patch: ((Token) -> Token)? = null

    /**
     * What the token takes over once a suspending `onSelect` returned (ui-sdk resolves its promise with part of a token):
     * the parts given replace those of the pending token, and [status] is what it is left with (`null`: settled). Has no
     * effect where no token was written.
     */
    public fun updateToken(
        label: String? = null,
        value: String? = null,
        data: Any? = null,
        status: TokenStatus? = null,
        type: String? = null,
    ) {
        patch = {
            it.copy(
                type = type ?: it.type,
                value = value ?: it.value,
                label = label ?: it.label,
                data = data ?: it.data,
                status = status,
            )
        }
    }
}

/** Imperative API of a [TriggerMenu] (ui-sdk `createTriggerMenuController`). */
@Stable
public class TriggerMenuApi internal constructor(private val context: TriggerMenuContext) {
    /** Whether the menu is open. */
    public val isOpen: Boolean get() = context.open

    /** Closes the menu without dismissing the match (typing reopens it); opens it again when a match exists. */
    public fun setOpen(open: Boolean, reason: TriggerMenuReason = TriggerMenuReason.Imperative): Boolean {
        if (open == context.open) return false
        context.reason = reason
        if (open) {
            if (context.match == null) return false
            context.closedByApi = false
            context.dismissedStart = null
            context.armRequested = true
        } else {
            context.closedByApi = true
        }
        return true
    }

    /** Closes the menu without dismissing the match. */
    public fun close(reason: TriggerMenuReason = TriggerMenuReason.Imperative): Boolean = setOpen(false, reason)

    /** Types [trigger] (default: the first one) at the caret when there is no match, which opens the menu. */
    public fun open(trigger: String? = null, reason: TriggerMenuReason = TriggerMenuReason.Imperative): Boolean {
        if (!context.open) context.reason = reason
        context.closedByApi = false
        context.dismissedStart = null
        context.armRequested = true
        if (context.match != null) return true
        val char = trigger ?: context.triggers().firstOrNull()?.char ?: return false
        val caret = context.adapter()?.selection()?.end ?: return false
        context.adapter()?.replace(caret, caret, char)
        return true
    }

    /** The text after the trigger (or of the current argument); empty while closed. */
    public val query: String get() = if (context.open) context.query else ""

    /** The current match, or `null`. */
    public val match: TriggerMatch? get() = context.match

    /** Replaces the match (or inserts at the caret) with [content]. */
    public fun insert(content: String): Boolean {
        val adapter = context.adapter() ?: return false
        val match = context.match
        val caret = adapter.selection()?.end ?: return false
        adapter.replace(match?.start ?: caret, match?.end ?: caret, content)
        return true
    }

    /** Chooses the open item with [value] as Enter would; `false` when closed, missing or disabled. */
    public fun choose(value: String): Boolean = context.open && context.choose(value, ChangeSource.Programmatic)

    /** Moves focus to the editor. */
    public fun focus() {
        context.focusEditor()
    }
}

/** Creates the controller handed to a [TriggerMenu]. */
@Composable
public fun rememberTriggerMenuController(): Controller<TriggerMenuApi> = rememberController()

@Stable
internal class ArgSession(
    val item: TriggerItem,
    val trigger: TriggerDefinition,
    val commandStart: Int,
    val argStart: Int,
    val index: Int,
    val values: Map<String, String>,
)

@Stable
internal class TriggerMenuContext(val handle: PopupHandle) {
    lateinit var picker: Picker<String>
    val api: TriggerMenuApi = TriggerMenuApi(this)
    var adapter: () -> TextEditorAdapter? = { null }
    var triggers: () -> List<TriggerDefinition> = { emptyList() }
    var onSelect: (suspend (String, TriggerSelectDetails) -> Unit)? = null
    lateinit var scope: CoroutineScope
    var announcer: Announcer? = null
    var pendingAnnouncement: String = ""
    var match: TriggerMatch? = null
    var session: ArgSession? by mutableStateOf(null)
    var open: Boolean = false
    var query: String = ""
    var byValue: Map<String, TriggerItem> = emptyMap()
    var dismissedStart: Int? by mutableStateOf(null)
    var closedByApi: Boolean by mutableStateOf(false)

    /** The text was edited since the last composition looked at it. */
    var edited: Boolean = false

    /** Asked to open a match nobody typed (shortcut, controller, agent). */
    var armRequested: Boolean by mutableStateOf(false)

    /** Start of the match the user typed into; a match merely reached by the caret, focus or a prefill stays closed. */
    var armedStart: Int? = null
    var shortcut: String = "ctrl+space"
    var inputLayout: TextLayoutResult? = null
    var inputPosition: Offset = Offset.Zero
    var focusRequester: androidx.compose.ui.focus.FocusRequester = androidx.compose.ui.focus.FocusRequester()
    var reason: TriggerMenuReason? = null

    /** The named actions for agents, which `TriggerMenuInput` declares. */
    var actions: List<AgentAction> = emptyList()

    /** Whether there is a match whose menu could be open, whatever closed or dismissed it. */
    var canOpen: Boolean = false

    /** Who the composition that follows an agent's action acts for, and who opened or closed the menu last. */
    var acting: ChangeSource? = null

    /** Whether the `PopupHost` around it hides its popups, where an agent opens and closes none, as a person does not. */
    var suppressed: Boolean = false
    var openSource: ChangeSource? = null

    fun focusEditor() {
        try {
            focusRequester.requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }

    fun rectAt(offset: Int): Rect? {
        val layout = inputLayout ?: return null
        if (offset > layout.layoutInput.text.length) return null
        return layout.getCursorRect(offset).translate(inputPosition)
    }

    fun currentArgument(): TriggerArgument? = session?.let { it.item.arguments.getOrNull(it.index) }

    /** [maySubmit] is off for Tab, which never sends the content (ui-sdk). */
    fun choose(value: String, source: ChangeSource, maySubmit: Boolean = true): Boolean {
        val s = session
        if (s != null) return acceptArgument(value, source, maySubmit)
        val item = byValue[value] ?: return false
        val m = match ?: return false
        if (item.disabled) return false
        reason = TriggerMenuReason.ItemPress
        if (item.arguments.isNotEmpty()) {
            val adapter = adapter() ?: return false
            val prefix = m.trigger.char + item.label + " "
            adapter.replace(m.start, m.end, prefix)
            session = ArgSession(item, m.trigger, m.start, m.start + prefix.length, 0, emptyMap())
            return true
        }
        finish(item, m.trigger, m.start, m.end, emptyMap(), source, maySubmit)
        return true
    }

    private fun typedArgument(): String {
        val s = session ?: return ""
        val adapter = adapter() ?: return ""
        val caret = adapter.selection()?.end ?: return ""
        val before = adapter.textBefore(caret - s.argStart + 1) ?: return ""
        return before.text.takeLast((caret - s.argStart).coerceAtLeast(0))
    }

    fun acceptArgument(value: String?, source: ChangeSource, maySubmit: Boolean = true): Boolean {
        val s = session ?: return false
        val adapter = adapter() ?: return false
        val caret = adapter.selection()?.end ?: return false
        val argument = s.item.arguments[s.index]
        val typed = typedArgument()
        val chosen = value ?: typed
        if (chosen.isEmpty()) {
            if (argument.required) return false
            return advance(s, argument, "", caret, source, maySubmit)
        }
        if (value == null && argument.items != null && !argument.allowCustomValue && chosen !in argument.items) return false
        val last = s.index == s.item.arguments.lastIndex
        val text = if (last) chosen else "$chosen "
        adapter.replace(s.argStart, caret, text)
        return advance(s, argument, chosen, s.argStart + text.length, source, maySubmit)
    }

    private fun advance(
        s: ArgSession,
        argument: TriggerArgument,
        value: String,
        caretAfter: Int,
        source: ChangeSource,
        maySubmit: Boolean,
    ): Boolean {
        val values = s.values + (argument.name to value)
        if (s.index == s.item.arguments.lastIndex) {
            finish(s.item, s.trigger, s.commandStart, caretAfter, values, source, maySubmit)
        } else {
            session = ArgSession(s.item, s.trigger, s.commandStart, caretAfter, s.index + 1, values)
        }
        return true
    }

    /** Enter in an argument: finishes when only optional arguments remain. */
    fun finishOptional(source: ChangeSource): Boolean {
        val s = session ?: return false
        val adapter = adapter() ?: return false
        if (typedArgument().isNotEmpty()) return acceptArgument(null, source)
        val remaining = s.item.arguments.drop(s.index)
        if (remaining.any { it.required }) return false
        val caret = adapter.selection()?.end ?: return false
        finish(s.item, s.trigger, s.commandStart, caret, s.values, source)
        return true
    }

    fun backUp(): Boolean {
        val s = session ?: return false
        val adapter = adapter() ?: return false
        val caret = adapter.selection()?.end ?: return false
        if (caret != s.argStart) return false
        if (s.index == 0) {
            session = null
            return false
        }
        val previous = s.item.arguments[s.index - 1]
        val valueText = s.values[previous.name].orEmpty()
        val start = (caret - valueText.length - 1).coerceAtLeast(s.commandStart)
        adapter.replace(start, caret, "")
        session = ArgSession(s.item, s.trigger, s.commandStart, start, s.index - 1, s.values - previous.name)
        return true
    }

    private fun finish(
        item: TriggerItem,
        trigger: TriggerDefinition,
        start: Int,
        end: Int,
        args: Map<String, String>,
        source: ChangeSource,
        maySubmit: Boolean = true,
    ) {
        val details = TriggerSelectDetails(trigger, item, args, effectiveSource(source))
        reason = TriggerMenuReason.ItemPress
        val run = ActionRun(scope)
        onSelect?.let { select -> run.call { select(item.value, details) } }
        session = null
        val adapter = adapter()
        var token: Token? = null
        if (!details.defaultPrevented && adapter != null) {
            val insert = trigger.insert
            if (insert == null && adapter.takesTokens) {
                if (!run.stopped) token = adapter.replaceWithToken(start, end, tokenOf(item, trigger, args, pending = !run.finished))
            } else {
                val text = insert?.invoke(item, args) ?: if (args.isEmpty()) trigger.char + item.label + " " else null
                if (text != null) adapter.replace(start, end, text)
            }
        }
        settle(run, details, adapter, token)
        if (!details.defaultPrevented) {
            when (item.after) {
                TriggerAfter.Compose -> Unit
                TriggerAfter.Continue -> {
                    val caret = adapter?.selection()?.end
                    if (adapter != null && caret != null) adapter.replace(caret, caret, trigger.char)
                }
                TriggerAfter.Submit -> if (maySubmit) adapter?.submit()
            }
        }
        dismissedStart = match?.start
    }

    private fun tokenOf(item: TriggerItem, trigger: TriggerDefinition, args: Map<String, String>, pending: Boolean): Token {
        val values = item.arguments.mapNotNull { args[it.name]?.takeIf(String::isNotEmpty) }
        val data: Map<String, Any> = buildMap {
            put("trigger", trigger.char)
            if (args.isNotEmpty()) put("arguments", args)
        }
        return Token(
            type = trigger.type ?: "mention",
            value = item.value,
            label = (listOf(item.label) + values).joinToString(" "),
            status = if (pending) TokenStatus.Pending else null,
            data = data,
        )
    }

    /** Completes the pending [token] when `onSelect` returns, or takes it out again when it failed. */
    private fun settle(run: ActionRun, details: TriggerSelectDetails, adapter: TextEditorAdapter?, token: Token?) {
        val watcher = if (run.finished || pendingAnnouncement.isEmpty()) {
            null
        } else {
            val text = pendingAnnouncement
            scope.launch {
                delay(PENDING_ANNOUNCE_DELAY)
                val _ = announcer?.announce(text)
            }
        }
        val drop = {
            watcher?.cancel()
            token?.let { adapter?.resolveToken(it.key, null) }
            Unit
        }
        val _ = run.then(
            done = {
                watcher?.cancel()
                val patch = details.patch
                if (token != null && (token.status != null || patch != null)) {
                    adapter?.resolveToken(token.key, patch?.invoke(token) ?: token.copy(status = null))
                }
            },
            failed = { drop() },
            aborted = drop,
        )
    }
}

private const val PENDING_ANNOUNCE_DELAY = 1000L

/** The named actions of a [TriggerMenu]; its items and state are read when one runs. */
private fun triggerMenuActions(gate: AgentActionGate, context: TriggerMenuContext): List<AgentAction> = listOf(
    gate.booleanAction("setOpen", "open") { open ->
        when {
            context.open == open -> null
            context.suppressed -> AgentRefusal.DISABLED
            open && !context.canOpen -> AgentRefusal.UNAVAILABLE
            !open && context.handle.staysOpen() -> AgentRefusal.UNAVAILABLE
            else -> {
                context.acting = ChangeSource.Agent
                context.reason = TriggerMenuReason.Imperative
                agentChange(isThere = false) { context.api.setOpen(open) }
            }
        }
    },
    gate.action("insert", agentLineArg("text")) { values ->
        context.acting = ChangeSource.Agent
        if (context.api.insert(values.single())) null else AgentRefusal.UNAVAILABLE
    },
    gate.action("choose", AgentArg("item", item = true)) { values ->
        // As a person: only what the open menu lists.
        if (context.suppressed) {
            AgentRefusal.DISABLED
        } else if (!context.open) {
            AgentRefusal.UNAVAILABLE
        } else {
            val items = context.byValue.filterValues { !it.agentHidden }
            withAgentItem(values.single(), items.keys, { items[it]?.disabled == true }) { value ->
                context.acting = ChangeSource.Agent
                if (context.choose(value, ChangeSource.Agent)) null else AgentRefusal.UNAVAILABLE
            }
        }
    },
)

private val menuPreset = popoverPreset.copy(
    name = "trigger-menu",
    role = null,
    opensOnPress = false,
    movesFocusIn = false,
    restoresFocus = false,
    closesOnTriggerPress = false,
)

private const val MAX_BEFORE = 400

/**
 * ui-sdk `TriggerMenu`: a menu that opens beside the caret while the text before it matches one of [triggers] (`@` mentions,
 * `/` commands, `#` tags) and inserts the chosen item. Focus stays in the editor; the highlight is virtual.
 *
 * - The editor is the [textState] of a `TriggerMenuInput`, or any [editor] adapter (apply [TriggerMenuScope.keys] to its element).
 * - **Keys**: ArrowUp/ArrowDown move; Enter and Tab choose (Tab accepts the current argument and advances; Enter finishes once only
 *   optional arguments remain); Escape dismisses the match so typing does not reopen it; the [shortcut] (default `ctrl+space`)
 *   reopens it; Backspace at the start of an argument goes back; the editor's own undo (Ctrl/Cmd+Z) undoes an insertion.
 * - Only typing opens it: focusing a field, moving the caret into a match or a prefilled text does not ([shortcut] does).
 *   With [autoHighlight] [AutoHighlight.Always] (the default) the first match is highlighted
 *   ([AutoHighlight.Typing]: once a query is typed).
 * - [keepOpenWhenEmpty] keeps the menu open while nothing matches so a `TriggerMenuEmpty` can say so (ui-sdk infers it from the part, which
 *   Compose cannot see before the popup is composed); otherwise the menu closes until something matches.
 * - [onSubmit] runs for items with [TriggerAfter.Submit] when the editor is the built-in text field.
 * - While the editor has focus, the highlighted item's label is announced.
 * - [onSelect] runs when an item and all its arguments are chosen; `details.preventDefault()` skips the default insertion.
 *   It may suspend (ui-sdk's promise): the menu closes and the insertion happens at once, a token written by it is
 *   `Pending` until [onSelect] returns (completed with `details.updateToken(...)`) and is removed when it throws;
 *   [pendingAnnouncement] is spoken after a second (`""` says nothing).
 * - [onOpenChange] hears the menu opening and closing with a [TriggerMenuReason]; `details.cancel()` refuses the dismissals that
 *   come from the popup (Escape, outside press, focus-out) and is ignored for the changes caused by typing.
 *
 * The root is no layout node: only the parts placed in your layout (trigger, input) take room there, so it takes no
 * `modifier` and has no slot.
 *
 * For agents `TriggerMenuInput` declares the named actions `setOpen(open)`, `insert(text)` and `choose(item)`, off until
 * the app's policy lists them (`trigger-menu.choose`). `setOpen(true)` needs a match to open for, `setOpen(false)` is
 * refused when it is not [dismissible], `insert` replaces the
 * match or writes at the caret, and `choose` takes an enabled item the open menu lists. With an [editor] of your own
 * there is no `TriggerMenuInput` and so no such action. [TriggerItem.agentHidden] and
 * [TriggerArgument.agentHiddenItems] keep an item or a suggestion from agents whether or not it is composed.
 *
 * Every part that emits an element takes a `render` that draws it with an element of the app (see [PartRender]), and
 * the part scopes carry the [TriggerMenuApi] of this instance as `api`, for parts the app writes on them.
 */
@Composable
public fun TriggerMenu(
    triggers: List<TriggerDefinition>,
    textState: TextFieldState = rememberTextFieldState(),
    editor: TextEditorAdapter? = null,
    open: Boolean? = null,
    onOpenChange: ((Boolean, ChangeDetails<TriggerMenuReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    onQueryChange: ((String, TriggerQueryDetails) -> Unit)? = null,
    onSelect: (suspend (String, TriggerSelectDetails) -> Unit)? = null,
    onSubmit: (() -> Unit)? = null,
    keepOpenWhenEmpty: Boolean = false,
    status: OptionsStatus = OptionsStatus.Idle,
    autoHighlight: AutoHighlight = AutoHighlight.Always,
    onHighlight: ((String?, ListHighlightDetails) -> Unit)? = null,
    loop: Boolean = true,
    shortcut: String = "ctrl+space",
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)? = null,
    pendingAnnouncement: String? = null,
    controller: Controller<TriggerMenuApi>? = null,
    content: @Composable TriggerMenuScope.(TriggerMenuState) -> Unit,
) {
    val holder = remember { arrayOfNulls<TriggerMenuContext>(1) }
    val reportedOpen = remember { BooleanArray(1) }
    val latestChange by rememberUpdatedState(onOpenChange)
    val handle = rememberPopup(
        menuPreset,
        open = null,
        onOpenChange = { isOpen, details ->
            val context = holder[0]
            // Changes the menu makes itself (follow the match) are reported by the effect below.
            if (details.reason == PopupReason.Imperative) return@rememberPopup
            val mapped = ChangeDetails(details.reason.toMenuReason(), details.source)
            latestChange?.invoke(isOpen, mapped)
            if (mapped.canceled) {
                details.cancel()
            } else if (!isOpen && context != null) {
                reportedOpen[0] = false
                context.dismissedStart = context.match?.start
            }
        },
        onOpenChangeComplete = onOpenChangeComplete,
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
    )
    val context = remember(handle) { TriggerMenuContext(handle).also { holder[0] = it } }
    val adapter = editor ?: rememberTextFieldAdapter(textState, rectAt = { context.rectAt(it) }, onSubmit = { onSubmit?.invoke() })
    context.adapter = { adapter }
    context.triggers = { triggers }
    context.onSelect = onSelect
    context.scope = rememberCoroutineScope()
    context.announcer = LocalAnnouncer.current
    context.pendingAnnouncement = pendingAnnouncement ?: LocalScreenReaderStrings.current.loading
    context.shortcut = shortcut
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(adapter) {
        val off = adapter.subscribe { user ->
            if (user) context.edited = true
            tick++
        }
        onDispose(off)
    }
    @Suppress("UNUSED_EXPRESSION")
    tick
    val before = adapter.textBefore(MAX_BEFORE)
    val found = if (before == null || adapter.composing()) null else findTriggerMatch(before.text, triggers, before.offset)
    val caret = adapter.selection()?.end
    val active = context.session?.takeIf { s -> caret != null && caret >= s.argStart && before != null && before.offset <= s.commandStart }
    val match: TriggerMatch? = if (active != null && caret != null) {
        val text = before?.text.orEmpty().takeLast((caret - active.argStart).coerceAtLeast(0))
        TriggerMatch(active.trigger, active.commandStart, text, caret)
    } else {
        found
    }
    if (active == null && context.session != null) context.session = null
    context.match = match
    if (context.armRequested || (context.edited && !adapter.composing())) {
        context.armedStart = match?.start
        context.edited = false
        context.armRequested = false
    } else if (match?.start != context.armedStart) {
        context.armedStart = null
    }
    val armed = open == true || active != null || (match != null && context.armedStart == match.start)
    val trigger = match?.trigger
    val argument = active?.item?.arguments?.getOrNull(active.index)
    val query = match?.query.orEmpty()
    context.query = query
    if (match != null && context.dismissedStart != null && context.dismissedStart != match.start) context.dismissedStart = null
    if (match == null) {
        context.dismissedStart = null
        context.closedByApi = false
    }

    // Items: loader results, or data narrowed by the trigger's filter.
    var loaded by remember(trigger, active?.index) { mutableStateOf<List<TriggerItem>?>(null) }
    var loadStatus by remember(trigger, active?.index) { mutableStateOf(OptionsStatus.Idle) }
    val loader = if (argument == null) trigger?.loader else null
    LaunchedEffect(trigger, loader, query, argument) {
        if (loader == null) return@LaunchedEffect
        loadStatus = OptionsStatus.Loading
        try {
            loaded = loader(query)
            loadStatus = OptionsStatus.Idle
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            loadStatus = OptionsStatus.Error
        }
    }
    val rawItems: List<TriggerItem> = remember(argument, active?.item, loader, loaded, trigger) {
        when {
            // The suggestions of a hidden item's argument are hidden with it.
            argument != null -> argument.items.orEmpty().map {
                TriggerItem(
                    it,
                    agentHidden = active.item.agentHidden || it in argument.agentHiddenItems,
                    agentSecret = active.item.agentSecret,
                    agentConfirm = active.item.agentConfirm,
                )
            }
            loader != null -> loaded.orEmpty()
            else -> trigger?.items.orEmpty()
        }
    }
    val filtered = remember(rawItems, query, trigger, loader, argument) {
        if (trigger == null) {
            emptyList()
        } else if (loader != null) {
            rawItems
        } else {
            val folded = foldForMatch(query)
            val f = if (argument != null) com.mikepenz.uisdk.core.list.containsFilter<String>() else trigger.filter
            val ranked = rawItems.map { it to f.score(ListOption(it.value, it.label, it.keywords, it.disabled), folded) }
                .filter { it.second > 0.0 }
                .sortedByDescending { it.second }
                .map { it.first }
            trigger.maxVisible?.let { ranked.take(it) } ?: ranked
        }
    }
    context.byValue = filtered.associateBy { it.value }
    val entries = remember(filtered) { filtered.toEntries() }
    val effectiveStatus = if (loader != null) loadStatus else status
    val itemsAvailable = filtered.isNotEmpty() || keepOpenWhenEmpty || effectiveStatus == OptionsStatus.Loading
    val dismissed = match != null && context.dismissedStart == match.start
    val effectiveOpen = match != null &&
        !dismissed &&
        !context.closedByApi &&
        armed &&
        (open ?: true) &&
        itemsAvailable &&
        (active == null || argument?.items != null)
    context.canOpen = match != null && (open ?: true) && itemsAvailable && (active == null || argument?.items != null)
    val acting = context.acting
    context.acting = null
    if (effectiveOpen != context.open) context.openSource = acting
    context.open = effectiveOpen
    context.picker = rememberPicker(
        prefix = "trigger-menu",
        handle = handle,
        items = entries,
        query = "",
        filter = noFilter(),
        loop = loop,
        status = effectiveStatus,
        inert = false,
        selected = { emptySet() },
        onHighlight = onHighlight,
        onLoadMore = null,
        choose = { key, source -> context.choose(key, source) },
    )
    // The popup follows the derived open state.
    LaunchedEffect(effectiveOpen) {
        if (handle.open != effectiveOpen) handle.setOpen(effectiveOpen, PopupReason.Imperative, ChangeSource.Programmatic, "input")
        if (reportedOpen[0] != effectiveOpen) {
            reportedOpen[0] = effectiveOpen
            val why = context.reason ?: if (effectiveOpen) TriggerMenuReason.InputChange else TriggerMenuReason.CaretMove
            context.reason = null
            latestChange?.invoke(effectiveOpen, ChangeDetails(why, context.openSource ?: ChangeSource.Keyboard))
        }
    }
    LaunchedEffect(trigger, query, argument?.name) {
        if (match != null) onQueryChange?.invoke(query, TriggerQueryDetails(match, context.openSource ?: ChangeSource.Keyboard))
    }
    val list = context.picker.list
    LaunchedEffect(effectiveOpen, query, entries) {
        if (!effectiveOpen) {
            list.highlight(null)
            return@LaunchedEffect
        }
        if (autoHighlight == AutoHighlight.Always || (autoHighlight == AutoHighlight.Typing && query.isNotEmpty())) {
            list.moveToFirst()
        } else {
            val current = list.highlighted
            if (current != null && list.options().none { it.value == current }) list.highlight(null)
        }
    }
    val gate = rememberAgentActionGate(disabled = false, readOnly = false)
    context.suppressed = LocalLayerHost.current?.suppressed == true
    context.actions = remember(context, gate) { triggerMenuActions(gate, context) }
    controller?.AttachEffect(context.api)
    val state = TriggerMenuState(effectiveOpen, trigger?.char, query, argument?.name, effectiveStatus, filtered.size)
    val menuScope = remember(context, textState) { TriggerMenuScope(context, textState) }
    val picker = context.picker
    picker.group = remember(picker) { UiGroup("trigger-menu", context.handle, items = { picker.agentItems { false } }) }
    menuScope.content(state)
    picker.HighlightAnnouncement()
}

/** Items as list entries; those sharing a [TriggerItem.group] are gathered where the group first appears. */
private fun List<TriggerItem>.toEntries(): List<ListEntry<String>> {
    fun option(item: TriggerItem) = ListOption(
        item.value,
        item.label,
        item.keywords,
        item.disabled,
        item.agentHidden,
        item.agentSecret,
        item.agentConfirm,
    )
    val groups = filter { it.group != null }.groupBy { it.group.orEmpty() }
    val seen = HashSet<String>()
    return mapNotNull { item ->
        val group = item.group ?: return@mapNotNull option(item)
        if (seen.add(group)) ListGroup(group, groups.getValue(group).map(::option)) else null
    }
}

private fun PopupReason.toMenuReason(): TriggerMenuReason = when (this) {
    PopupReason.EscapeKey, PopupReason.Back -> TriggerMenuReason.EscapeKey
    PopupReason.OutsidePress -> TriggerMenuReason.OutsidePress
    PopupReason.FocusOut -> TriggerMenuReason.FocusOut
    PopupReason.WindowBlur -> TriggerMenuReason.WindowBlur
    PopupReason.ClosePress -> TriggerMenuReason.ClosePress
    PopupReason.ItemPress -> TriggerMenuReason.ItemPress
    PopupReason.AnchorHidden -> TriggerMenuReason.AnchorHidden
    PopupReason.Shortcut -> TriggerMenuReason.Shortcut
    else -> TriggerMenuReason.Imperative
}

/** The editor, popup and hint parts of a [TriggerMenu]. */
@UiPartScope
public class TriggerMenuScope internal constructor(
    private val context: TriggerMenuContext,
    private val textState: TextFieldState,
) {
    private val picker: Picker<String> get() = context.picker

    /** The imperative API of this menu, the one its `controller` gets. */
    public val api: TriggerMenuApi get() = context.api

    /**
     * Key handling of the menu for a custom editor element: arrows, Enter/Tab, shortcut, Backspace in arguments.
     * `TriggerMenuInput` applies it already.
     */
    @Composable
    public fun keys(): Modifier {
        val apple = LocalIsApple.current
        return Modifier
            .onPreviewKeyEvent { event -> handleKey(event, apple) }
            .then(picker.keyboard { context.adapter()?.composing() == true })
    }

    private fun handleKey(event: KeyEvent, apple: Boolean): Boolean {
        if (!event.isKeyDown || context.adapter()?.composing() == true) return false
        if (!context.open && context.session == null) {
            val match = context.match
            val dismissed = context.dismissedStart != null || context.closedByApi || (match != null && context.armedStart != match.start)
            if (dismissed && matchesShortcut(event.toKeyChord(), context.shortcut, apple)) {
                context.reason = TriggerMenuReason.Shortcut
                context.dismissedStart = null
                context.closedByApi = false
                context.armRequested = true
                return true
            }
            return false
        }
        val highlighted = picker.list.highlighted
        return when (event.key) {
            Key.Tab -> if (highlighted != null) {
                context.choose(highlighted, ChangeSource.Keyboard, maySubmit = false)
            } else {
                context.session != null && context.acceptArgument(null, ChangeSource.Keyboard, maySubmit = false)
            }
            Key.Enter -> if (highlighted == null) context.session != null && context.finishOptional(ChangeSource.Keyboard) else false
            Key.Backspace -> context.session != null && context.backUp()
            else -> false
        }
    }

    /**
     * `TriggerMenuInput`: the editor, a single-line text field over the root's `textState`. Its caret anchors the
     * popup; focus stays here while the menu is open.
     */
    @Composable
    public fun TriggerMenuInput(
        modifier: Modifier = Modifier,
        textStyle: TextStyle = TextStyle.Default,
        cursorBrush: Brush = DefaultCursor,
        render: TextPartRender? = null,
        decorationBox: @Composable (inner: @Composable () -> Unit, state: TriggerMenuInputState) -> Unit = { inner, _ -> inner() },
    ) {
        val handle = context.handle
        val highlighted = picker.list.highlighted
        val activeLabel = if (context.open && highlighted != null) picker.labelOf(highlighted) else null
        val keyModifier = keys()
        val owner = picker.highlightOwner()
        val binding = UiTextBinding(
            state = textState,
            disabled = false,
            readOnly = false,
            inputTransformation = null,
            outputTransformation = null,
            keyboardOptions = KeyboardOptions.Default,
            onKeyboardAction = null,
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        TextPartElement(
            render = render,
            field = binding,
            library = modifier.agentOpens(handle),
            wiring = Modifier
                .uiSlot("trigger-menu-input")
                .uiGroup(picker.group)
                .agentActions(context.actions)
                .then(owner)
                .focusRequester(context.focusRequester)
                .semantics { activeLabel?.let { activeDescendant = it } }
                .then(keyModifier)
                .onGloballyPositioned { context.inputPosition = it.positionInRoot() }
                .popupTrigger(handle, key = "input", focusable = false)
                .popupAnchor(handle),
        ) { wired ->
            BasicTextField(
                state = binding.state,
                modifier = wired,
                textStyle = textStyle,
                cursorBrush = cursorBrush,
                lineLimits = binding.lineLimits,
                onTextLayout = { result -> context.inputLayout = result() },
                decorator = TextFieldDecorator { inner ->
                    decorationBox(inner, TriggerMenuInputState(context.open, context.match?.trigger?.char))
                },
            )
        }
    }

    /** `TriggerMenuStatus`: a polite live region announcing the count of matches and the loading state. */
    @Composable
    public fun TriggerMenuStatus(
        modifier: Modifier = Modifier,
        render: PartRender<StatusState>? = null,
        content: @Composable (StatusState) -> Unit,
    ) {
        picker.Status(modifier, render, content)
    }

    /** `TriggerMenuContent`: the popup, placed at the caret (or below the editor when the adapter has no geometry). It never takes focus. */
    @Composable
    public fun TriggerMenuContent(
        modifier: Modifier = Modifier,
        side: Side? = null,
        align: Align? = null,
        sideOffset: Dp = 4.dp,
        alignOffset: Dp = 0.dp,
        collisionPadding: Dp = 8.dp,
        arrowSize: DpSize? = null,
        arrowPadding: Dp = 6.dp,
        keepMounted: Boolean = false,
        anchor: PopupAnchor? = null,
        render: PartRender<ListPopupState>? = null,
        content: @Composable TriggerMenuContentScope.(ListPopupState) -> Unit,
    ) {
        val scope = remember(context) { TriggerMenuContentScope(context) }
        val rect = context.match?.let { context.adapter()?.rectAt(it.start) }
        picker.Content(
            modifier = modifier,
            side = side,
            align = align,
            sideOffset = sideOffset,
            alignOffset = alignOffset,
            collisionPadding = collisionPadding,
            initialFocus = PopupInitialFocus.None,
            keys = Modifier,
            anchor = anchor ?: if (rect != null) PopupAnchor.Bounds(rect) else PopupAnchor.Element,
            arrowSize = arrowSize,
            arrowPadding = arrowPadding,
            keepMounted = keepMounted,
            render = render,
        ) { state -> scope.content(state) }
    }

    /** `TriggerMenuHint`: ghost text for the argument being asked; renders nothing while no argument is pending. */
    @Composable
    public fun TriggerMenuHint(
        modifier: Modifier = Modifier,
        render: PartRender<TriggerArgument>? = null,
        content: @Composable (argument: String, hint: String) -> Unit = { _, hint -> BasicText(hint) },
    ) {
        val argument = context.currentArgument() ?: return
        PartElement(
            render = render,
            state = argument,
            library = modifier,
            wiring = Modifier.uiSlot("trigger-menu-hint").uiGroup(picker.group),
            content = { content(argument.name, argument.hint) },
        )
    }
}

/** State of a `TriggerMenuInput`: whether the menu is [open] and the active [trigger] text. */
@Stable
public data class TriggerMenuInputState(val open: Boolean, val trigger: String?)

/** The parts that live inside a [TriggerMenuScope.TriggerMenuContent]. */
@UiPartScope
public class TriggerMenuContentScope internal constructor(private val context: TriggerMenuContext) {
    private val picker: Picker<String> get() = context.picker

    /** The imperative API of this menu, the one its `controller` gets. */
    public val api: TriggerMenuApi get() = context.api

    /**
     * `TriggerMenuList`: the listbox as a `LazyColumn`, so only visible options are composed and the highlighted one is scrolled
     * into view; its height follows the options up to what there is room for, so bound it, and give it a width where
     * rows differ. [item] draws an option (call [TriggerMenuItem] in it), [groupLabel] a group header and [separator] a
     * separator. [state] is its scroll state and
     * [cacheWindow] says what stays composed beyond what is visible.
     */
    @Composable
    public fun TriggerMenuList(
        modifier: Modifier = Modifier,
        state: LazyListState = rememberLazyListState(),
        cacheWindow: LazyLayoutCacheWindow = LazyListDefaults.cacheWindow(state),
        groupLabel: @Composable (String) -> Unit = { label -> TriggerMenuGroupLabel { BasicText(label) } },
        separator: @Composable () -> Unit = { TriggerMenuSeparator() },
        render: PartRender<Unit>? = null,
        item: @Composable (ListOption<String>) -> Unit,
    ) {
        picker.OptionList(modifier, state, cacheWindow, render, groupLabel, separator, item)
    }

    /** The entries matching the query, in display order: for a list you lay out yourself. */
    public val filteredItems: List<ListEntry<String>> get() = picker.matching.entries

    /** The highlighted value, to scroll your own virtualized list to it. */
    public val highlighted: String? get() = picker.list.highlighted

    /** `TriggerMenuGroupLabel`: the header text of a group. */
    @Composable
    public fun TriggerMenuGroupLabel(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("trigger-menu-group-label"), content = content)
    }

    /** `TriggerMenuSeparator`: a divider, e.g. at the top of a group heading. */
    @Composable
    public fun TriggerMenuSeparator(modifier: Modifier = Modifier, render: PartRender<Unit>? = null) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("trigger-menu-separator"), content = {})
    }

    /** `TriggerMenuArrow`: points at the caret; give `TriggerMenuContent` its `arrowSize` so it is positioned. */
    @Composable
    public fun TriggerMenuArrow(
        modifier: Modifier = Modifier,
        render: PartRender<OverlayArrowState>? = null,
        content: @Composable (OverlayArrowState) -> Unit,
    ) {
        picker.Arrow(modifier, render, content)
    }

    /** `TriggerMenuItem`: the item [value]; [content] receives its state. Pressing it chooses it. */
    @Composable
    public fun TriggerMenuItem(
        value: String,
        modifier: Modifier = Modifier,
        render: PartRender<OptionState>? = null,
        content: @Composable (OptionState) -> Unit,
    ) {
        picker.Option(value, modifier, render, { it }, content)
    }

    /** `TriggerMenuItemText`: the item's label (the typed query is not highlighted: it belongs to the trigger). */
    @Composable
    public fun TriggerMenuItemText(
        modifier: Modifier = Modifier,
        render: PartRender<ItemTextState>? = null,
        content: @Composable (ItemTextState) -> Unit = { BasicText(it.text) },
    ) {
        picker.ItemText(modifier, render, content)
    }

    /** `TriggerMenuItemIcon`: decorative icon slot of an item. */
    @Composable
    public fun TriggerMenuItemIcon(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("trigger-menu-item-icon"), content = content)
    }

    /** `TriggerMenuEmpty`: shown while no item matches (set `keepOpenWhenEmpty` on the root so the menu stays open to show it). */
    @Composable
    public fun TriggerMenuEmpty(
        modifier: Modifier = Modifier,
        render: PartRender<EmptyState>? = null,
        content: @Composable (EmptyState) -> Unit,
    ) {
        picker.Empty(modifier, render, content)
    }
}
