package com.mikepenz.uisdk.components.command

import androidx.compose.foundation.lazy.LazyListDefaults
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import com.mikepenz.uisdk.components.common.ActionRun
import com.mikepenz.uisdk.components.common.AgentActionGate
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.SelectEvent
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.agentChange
import com.mikepenz.uisdk.components.common.agentRequest
import com.mikepenz.uisdk.components.common.effectiveSource
import com.mikepenz.uisdk.components.common.rememberAgentActionGate
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.common.withAgentItem
import com.mikepenz.uisdk.components.input.InputReason
import com.mikepenz.uisdk.components.input.TextEntry
import com.mikepenz.uisdk.components.input.agentLineArg
import com.mikepenz.uisdk.components.input.rememberObservedTextEntry
import com.mikepenz.uisdk.components.listpopup.Announcements
import com.mikepenz.uisdk.components.listpopup.AutoHighlight
import com.mikepenz.uisdk.components.listpopup.DefaultCursor
import com.mikepenz.uisdk.components.listpopup.Empty
import com.mikepenz.uisdk.components.listpopup.EmptyState
import com.mikepenz.uisdk.components.listpopup.HostedAnnouncementRegion
import com.mikepenz.uisdk.components.listpopup.ItemText
import com.mikepenz.uisdk.components.listpopup.ItemTextState
import com.mikepenz.uisdk.components.listpopup.ListAnnouncement
import com.mikepenz.uisdk.components.listpopup.Option
import com.mikepenz.uisdk.components.listpopup.OptionList
import com.mikepenz.uisdk.components.listpopup.OptionsStatus
import com.mikepenz.uisdk.components.listpopup.Picker
import com.mikepenz.uisdk.components.listpopup.PickerInputState
import com.mikepenz.uisdk.components.listpopup.PickerTextField
import com.mikepenz.uisdk.components.listpopup.Status
import com.mikepenz.uisdk.components.listpopup.StatusState
import com.mikepenz.uisdk.components.listpopup.activeDescendant
import com.mikepenz.uisdk.components.listpopup.fuzzyFilter
import com.mikepenz.uisdk.components.listpopup.highlightOwner
import com.mikepenz.uisdk.components.listpopup.keyboard
import com.mikepenz.uisdk.components.listpopup.orDefault
import com.mikepenz.uisdk.components.listpopup.relayQuery
import com.mikepenz.uisdk.components.listpopup.rememberPicker
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.keys.isKeyDown
import com.mikepenz.uisdk.compose.platform.LocalIsApple
import com.mikepenz.uisdk.compose.platform.ShortcutBinding
import com.mikepenz.uisdk.compose.platform.shortcuts
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListFilter
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.list.ListSeparator
import com.mikepenz.uisdk.core.platform.ariaKeyshortcuts
import com.mikepenz.uisdk.core.platform.formatShortcut
import com.mikepenz.uisdk.core.platform.parseShortcuts
import kotlinx.coroutines.delay

/** Why the highlighted command, the query or the page stack of a [Command] changed (ui-sdk command reasons). */
public enum class CommandReason {
    /** An arrow key (or Page/Cmd+arrow) moved the highlight. */
    ListNavigation,

    /** The pointer moved over an item. */
    ItemHover,

    /** Typing changed the query (and so the best match). */
    InputChange,

    /** An item was chosen (it opened a page). */
    ItemPress,

    /** An item's shortcut ran. */
    Shortcut,

    /** Backspace in an empty search went back a page. */
    Back,

    /** Escape cleared the search or went back a page. */
    EscapeKey,

    /** The highlighted item vanished from the list. */
    ItemRemoved,

    /** The controller (or code) changed it. */
    Imperative,
}

/** One entry of command data: an [CommandAction], a [CommandGroup] or a [CommandSeparator]. */
public sealed interface CommandEntry

/**
 * A command: [value] identifies it, [label] is matched and shown, [keywords] add match terms, [shortcut] (e.g. `"mod+p"`)
 * runs it from anywhere in the [Command] even while hidden, [items] makes it open a page of sub-commands, [onSelect] runs
 * before the command's action (`event.preventDefault()` skips the action and the page change). An [agentHidden] command,
 * with those on its page, is never told to the agent bridge. It may suspend, keeping the
 * command pending; the action does not wait for it, so call `preventDefault()` before the first suspension.
 * [agentSecret] and [agentConfirm] (also for the commands on its page) redact it and ask before running it; its row is
 * lazy, so the `agentX` modifiers fail there.
 */
public class CommandAction(
    public val value: String,
    public val label: String = value,
    public val keywords: List<String> = emptyList(),
    public val disabled: Boolean = false,
    public val shortcut: String? = null,
    public val items: List<CommandEntry>? = null,
    public val agentHidden: Boolean = false,
    public val agentSecret: Boolean = false,
    public val agentConfirm: String? = null,
    public val onSelect: (suspend (SelectEvent) -> Unit)? = null,
) : CommandEntry

/**
 * A labeled group of commands; hidden while none of its commands match. [agentHidden] keeps the group and its commands
 * from the agent bridge; [agentSecret] and [agentConfirm] redact them and ask before running one.
 */
public class CommandGroup(
    public val label: String,
    public val items: List<CommandAction>,
    public val agentHidden: Boolean = false,
    public val agentSecret: Boolean = false,
    public val agentConfirm: String? = null,
) : CommandEntry

/** A separator; only kept between entries that remain after filtering. */
public data object CommandSeparator : CommandEntry

/** Details handed to `onAction`: how the command was run. */
public class CommandActionDetails(public val source: ChangeSource, public val reason: CommandReason)

/** State of a [Command] root: the current [page] (the last page value, `null` on the first) and whether commands are [loading]. */
@Stable
public data class CommandState(val page: String?, val loading: Boolean)

/**
 * State of one command: `data-highlighted`, `data-disabled`, `data-pending` and why its last run failed ([error], until it
 * runs again).
 */
@Stable
public data class CommandItemState(val highlighted: Boolean, val disabled: Boolean, val pending: Boolean, val error: Throwable?)

/** Imperative API of a [Command] (ui-sdk `createCommandController`); setters return `false` when canceled or unchanged. */
@Stable
public class CommandApi internal constructor(private val context: CommandContext) {
    /** The highlighted command, or `null`. */
    public val value: String? get() = context.picker.list.highlighted

    /** Highlights [value]. */
    public fun setValue(value: String?, reason: CommandReason = CommandReason.Imperative): Boolean {
        context.highlightReason[0] = reason
        try {
            return context.picker.list.highlight(value, ChangeSource.Programmatic)
        } finally {
            context.highlightReason[0] = null
        }
    }

    /** The highlighted item, the same as [value]. */
    public val highlighted: String? get() = value

    /** Moves the highlight, like [setValue]. */
    public fun highlight(value: String?): Boolean = setValue(value)

    /** The search text. */
    public val query: String get() = context.entry.text

    /** Sets the search text. */
    public fun setQuery(query: String, reason: CommandReason = CommandReason.Imperative): Boolean = context.writeQuery(query, reason)

    /** The page stack (values of the commands that opened them). */
    public val pages: List<String> get() = context.pages.value

    /** Replaces the page stack. */
    public fun setPages(pages: List<String>, reason: CommandReason = CommandReason.Imperative): Boolean =
        context.pages.change(pages, reason, ChangeSource.Programmatic)

    /** Opens the page of the command [page]. */
    public fun push(page: String, reason: CommandReason = CommandReason.Imperative): Boolean =
        context.pages.change(context.pages.value + page, reason, ChangeSource.Programmatic)

    /** Goes back one page. */
    public fun pop(reason: CommandReason = CommandReason.Imperative): Boolean = context.pop(reason, ChangeSource.Programmatic)

    /** Runs [value] (default: the highlighted command) like Enter would; `false` when missing, disabled or pending. */
    public fun run(value: String? = null, reason: CommandReason = CommandReason.Imperative): Boolean =
        context.run(value ?: context.picker.list.highlighted, ChangeSource.Programmatic, reason)

    /** Moves focus to the search input. */
    public fun focus() {
        context.focusInput()
    }
}

/** Creates the controller handed to a [Command]. */
@Composable
public fun rememberCommandController(): Controller<CommandApi> = rememberController()

@Stable
internal class CommandHooks {
    var override: CommandReason? = null
}

private val LocalCommandAction = compositionLocalOf<CommandAction?> { null }

@Stable
internal class CommandContext(
    val entry: TextEntry,
    val pages: ControllableState<List<String>, CommandReason>,
    val hooks: CommandHooks,
) {
    /** The reason a controller's highlight reports. */
    val highlightReason: Array<CommandReason?> = arrayOfNulls(1)

    lateinit var picker: Picker<String>
    val api: CommandApi = CommandApi(this)
    lateinit var all: () -> List<CommandEntry>
    lateinit var scope: kotlinx.coroutines.CoroutineScope
    var onAction: (suspend (String, CommandActionDetails) -> Unit)? = null
    val inputRequester = FocusRequester()
    var inputFocused: Boolean by mutableStateOf(false)
    val queries = ArrayList<String>()
    var pending: Set<String> by mutableStateOf(emptySet())
    var errors: Map<String, Throwable> by mutableStateOf(emptyMap())

    /** How many search inputs are composed: without one there is no search text for an agent to write. */
    var inputs = 0

    fun focusInput() {
        try {
            inputRequester.requestFocus()
        } catch (_: IllegalStateException) {
            // Not composed.
        }
    }

    fun writeQuery(text: String, reason: CommandReason): Boolean {
        hooks.override = reason
        try {
            return entry.set(text, InputReason.Imperative)
        } finally {
            hooks.override = null
        }
    }

    fun find(value: String, entries: List<CommandEntry> = all()): CommandAction? = allActions(entries).firstOrNull { it.value == value }

    fun push(value: String, reason: CommandReason, source: ChangeSource): Boolean {
        val before = entry.text
        if (!pages.change(pages.value + value, reason, source)) return false
        queries += before
        writeQuery("", reason)
        return true
    }

    fun pop(reason: CommandReason, source: ChangeSource): Boolean {
        if (pages.value.isEmpty()) return false
        if (!pages.change(pages.value.dropLast(1), reason, source)) return false
        val restored = queries.removeLastOrNull().orEmpty()
        writeQuery(restored, reason)
        return true
    }

    /**
     * An agent's `setPages`, which only goes back: [next] is what the stack starts with. A page is opened by running its
     * command (`run`), which names it, so that what hides or guards the command is heeded.
     */
    fun agentSetPages(next: List<String>): String? {
        val now = pages.value
        if (next == now) return null
        if (now.take(next.size) != next) return AgentRefusal.UNAVAILABLE
        val saved = queries.getOrNull(next.size).orEmpty()
        pages.agentRequest(next, CommandReason.Imperative)?.let { return it }
        // As after going back: a left page gets its search again.
        while (queries.size > next.size) queries.removeAt(queries.lastIndex)
        val _ = writeQuery(saved, CommandReason.Imperative)
        return null
    }

    fun run(value: String?, source: ChangeSource, reason: CommandReason): Boolean {
        val action = value?.let { find(it) } ?: return false
        if (action.disabled || action.value in pending) return false
        errors = errors - action.value
        val event = SelectEvent(effectiveSource(source))
        val run = ActionRun(scope)
        action.onSelect?.let { select -> run.call { select(event) } }
        if (!event.defaultPrevented && !run.stopped) {
            if (action.items != null) {
                push(action.value, if (reason == CommandReason.Shortcut) reason else CommandReason.ItemPress, source)
            } else {
                onAction?.let { handler ->
                    val details = CommandActionDetails(effectiveSource(source), reason) // before launching leaves `withSource`
                    run.call { handler(action.value, details) }
                }
            }
        }
        val running = run.then(
            done = { pending = pending - action.value },
            failed = {
                pending = pending - action.value
                errors = errors + (action.value to it)
            },
            aborted = { pending = pending - action.value },
        )
        if (running) pending = pending + action.value
        return true
    }
}

private fun toListEntries(entries: List<CommandEntry>, marks: Map<String, CommandMarks>): List<ListEntry<String>> {
    fun option(action: CommandAction): ListOption<String> {
        val of = marks[action.value] ?: CommandMarks()
        return ListOption(action.value, action.label, action.keywords, action.disabled, of.hidden, of.secret, of.confirm)
    }
    return entries.map {
        when (it) {
            is CommandAction -> option(it)
            is CommandGroup -> ListGroup(it.label, it.items.map(::option), it.agentHidden, it.agentSecret, it.agentConfirm)
            CommandSeparator -> ListSeparator
        }
    }
}

private data class CommandMarks(val hidden: Boolean = false, val secret: Boolean = false, val confirm: String? = null)

/**
 * What the data says of each marked command for the agent bridge: its own marks, those of its group and those of the
 * commands whose pages it is on.
 */
private fun commandMarks(entries: List<CommandEntry>): Map<String, CommandMarks> = buildMap {
    fun visit(list: List<CommandEntry>, under: CommandMarks) {
        fun visit(action: CommandAction, outer: CommandMarks) {
            val own = CommandMarks(
                outer.hidden || action.agentHidden,
                outer.secret || action.agentSecret,
                action.agentConfirm ?: outer.confirm,
            )
            if (own != CommandMarks()) {
                val before = get(action.value) ?: CommandMarks()
                put(action.value, CommandMarks(own.hidden || before.hidden, own.secret || before.secret, own.confirm ?: before.confirm))
            }
            action.items?.let { visit(it, own) }
        }
        for (entry in list) {
            when (entry) {
                is CommandAction -> visit(entry, under)
                is CommandGroup -> {
                    val group = CommandMarks(
                        under.hidden || entry.agentHidden,
                        under.secret || entry.agentSecret,
                        entry.agentConfirm ?: under.confirm,
                    )
                    entry.items.forEach { visit(it, group) }
                }
                CommandSeparator -> Unit
            }
        }
    }
    visit(entries, CommandMarks())
}

/** The named actions of a [Command]; its commands and state are read when one runs. */
private fun commandActions(gate: AgentActionGate, context: CommandContext): List<AgentAction> {
    /** One command of those listed on the current page, not disabled and not still running. */
    fun listed(value: String, run: (String) -> String?): String? {
        val options = context.picker.allOptions().filterNot { context.picker.hidesFromAgent(it.value) }
        val off = options.filter { it.disabled }.mapTo(HashSet()) { it.value }
        return withAgentItem(value, options.map { it.value }, { it in off || it in context.pending }, run)
    }
    return listOf(
        gate.action("run", AgentArg("item", item = true)) { values ->
            listed(values.single()) {
                if (context.run(it, ChangeSource.Agent, CommandReason.Imperative)) null else AgentRefusal.UNAVAILABLE
            }
        },
        gate.action("setValue", AgentArg("item", item = true)) { values ->
            listed(values.single()) { key ->
                val list = context.picker.list
                // Only what matches the search can be highlighted.
                if (list.options().none { it.value == key }) {
                    AgentRefusal.UNAVAILABLE
                } else {
                    agentChange(list.highlighted == key) { list.highlight(key, ChangeSource.Agent) }
                }
            }
        },
        gate.action("setQuery", agentLineArg("query")) { values ->
            val query = values.single()
            if (context.inputs == 0) {
                AgentRefusal.UNAVAILABLE
            } else {
                agentChange(context.entry.text == query) { context.writeQuery(query, CommandReason.Imperative) }
            }
        },
        gate.action("setPages", AgentArg("page", rest = true)) { context.agentSetPages(it) },
    )
}

private fun allActions(entries: List<CommandEntry>): List<CommandAction> = entries.flatMap {
    when (it) {
        is CommandAction -> listOf(it) + allActions(it.items.orEmpty())
        is CommandGroup -> it.items.flatMap { a -> listOf(a) + allActions(a.items.orEmpty()) }
        CommandSeparator -> emptyList()
    }
}

/**
 * ui-sdk `Command`: a command palette — a search input over an always-visible list of commands, with groups, shortcuts and
 * nested pages. Focus stays in the input; the highlight is virtual.
 *
 * - **Items** ([items]: [CommandAction]s, [CommandGroup]s, [CommandSeparator]s) are filtered and ranked by [filter]
 *   (default fuzzy: `"nf"` finds "New file"); [emptyItems] replace them while the first page's search is empty.
 * - **State**: [value] is the highlighted command, [query] the search text, [pages] the stack of opened pages; each is
 *   controlled by a non-null parameter (`value`: `Controlled(null)` highlights nothing, see [Controlled]) and reports through its callback with a [CommandReason] (`details.cancel()` refuses).
 * - **Keys**: typing filters and highlights the best match ([autoHighlight]); arrows move (wrapping unless `loop = false`);
 *   Enter runs the highlighted command; Escape clears the search, then goes back a page; Backspace in an empty search goes
 *   back a page; a command's [CommandAction.shortcut] runs it, even when hidden: while focus is inside the command and, inside a `ShortcutHost`, from anywhere (`a global shortcut binding`).
 * - **Running**: `onSelect` (per command) runs first and can `preventDefault()`; then a command with `items` opens its page, any
 *   other command calls [onAction]. Both may suspend (ui-sdk's promises): the command is pending, and running it again is
 *   ignored, until they returned; an exception is kept in [CommandItemState.error] until the next run.
 * - While the input has focus, the highlighted command's label is announced.
 * - [announcement] speaks match counts once typing pauses, while no `CommandStatus` is composed ([defaultListAnnouncement] by default;
 *   return `null` to say nothing); [pendingAnnouncement] is spoken once a command has been pending for a second
 *   (`""` says nothing).
 *
 * For agents the root declares the named actions `run(item)`, `setValue(item)` (the highlight), `setQuery(query)` and
 * `setPages(page…)`, off until the app's policy lists them (`command.run`). `run` and `setValue` take a command listed on
 * the current page that is not disabled or pending; `setPages` only goes back, to pages the stack starts with (`run`
 * opens a page, as pressing its command does). Changes report [CommandReason.Imperative] and `ChangeSource.Agent`.
 *
 * [CommandAction.agentHidden] or [CommandGroup.agentHidden] keeps a command, with those on its page, from agents whether
 * or not it is composed.
 *
 * The root and every part that emits an element take a `render` that draws it with an element of the app (see
 * [PartRender]), and the part scope carries the [CommandApi] of this instance as `api`, for parts the app writes on it.
 */
@Composable
public fun Command(
    items: List<CommandEntry>,
    modifier: Modifier = Modifier,
    emptyItems: List<CommandEntry>? = null,
    value: Controlled<String?>? = null,
    defaultValue: String? = null,
    onValueChange: ((String?, ChangeDetails<CommandReason>) -> Unit)? = null,
    query: String? = null,
    defaultQuery: String = "",
    onQueryChange: ((String, ChangeDetails<CommandReason>) -> Unit)? = null,
    pages: List<String>? = null,
    defaultPages: List<String> = emptyList(),
    onPagesChange: ((List<String>, ChangeDetails<CommandReason>) -> Unit)? = null,
    onAction: (suspend (String, CommandActionDetails) -> Unit)? = null,
    filter: ListFilter<String> = fuzzyFilter(),
    autoHighlight: AutoHighlight = AutoHighlight.Always,
    loop: Boolean = true,
    status: OptionsStatus = OptionsStatus.Idle,
    onLoadMore: (() -> Unit)? = null,
    announcement: ((ListAnnouncement) -> String?)? = null,
    pendingAnnouncement: String? = null,
    controller: Controller<CommandApi>? = null,
    render: PartRender<CommandState>? = null,
    content: @Composable CommandScope.(CommandState) -> Unit,
) {
    val hooks = remember { CommandHooks() }
    val entry = rememberObservedTextEntry(query, defaultQuery, { text, details ->
        relayQuery(
            text,
            details,
            { r ->
                when (r) {
                    InputReason.InputChange -> CommandReason.InputChange
                    InputReason.ClearPress -> CommandReason.EscapeKey
                    InputReason.Reset -> CommandReason.Imperative
                    InputReason.Restore -> CommandReason.Imperative
                    InputReason.Imperative -> hooks.override ?: CommandReason.Imperative
                }
            },
            onQueryChange,
        )
    }, key = "query")
    val pageState = rememberControllable(pages, defaultPages, onPagesChange)
    pageState.observedKey = "pages"
    val context = remember(entry, pageState, hooks) { CommandContext(entry, pageState, hooks) }
    context.scope = rememberCoroutineScope()
    context.onAction = onAction
    val everything = remember(items, emptyItems) { items + emptyItems.orEmpty() }
    context.all = { everything }
    val page = pageState.value
    val pageEntries = remember(items, emptyItems, page, entry.text) {
        var current: List<CommandEntry> = if (page.isEmpty() && entry.text.isEmpty() && emptyItems != null) emptyItems else items
        for (p in page) current = allActions(current).firstOrNull { it.value == p }?.items.orEmpty()
        current
    }
    val marks = remember(everything) { commandMarks(everything) }
    val listEntries = remember(pageEntries, marks) { toListEntries(pageEntries, marks) }
    val firstRun = remember { BooleanArray(1) { true } }
    val reasons = remember { arrayOfNulls<CommandReason>(1) }
    context.picker = rememberPicker(
        prefix = "command",
        handle = null,
        items = listEntries,
        query = entry.text,
        filter = filter,
        loop = loop,
        status = status,
        inert = false,
        selected = { emptySet() },
        onHighlight = null,
        onLoadMore = onLoadMore,
        highlighted = value,
        onHighlightedChange = { key, details ->
            val reason = context.highlightReason[0] ?: reasons[0] ?: when (details.source) {
                ChangeSource.Mouse, ChangeSource.Touch, ChangeSource.Pen -> CommandReason.ItemHover
                ChangeSource.Keyboard -> CommandReason.ListNavigation
                else -> CommandReason.Imperative
            }
            val change = ChangeDetails(reason, details.source)
            onValueChange?.invoke(key, change)
            if (change.canceled) details.cancel()
        },
        choose = { key, source -> context.run(key, source, CommandReason.ItemPress) },
    )
    controller?.AttachEffect(context.api)
    val list = context.picker.list
    val searched = remember { arrayOfNulls<Any>(1) }
    LaunchedEffect(entry.text, listEntries, autoHighlight) {
        val search = entry.text to page
        val sameSearch = searched[0] == search
        searched[0] = search
        val initial = firstRun[0]
        firstRun[0] = false
        // A controlled value on mount and items that arrive for the same search keep the highlight where it is.
        val mounted = initial && value != null
        if (mounted && list.options().isEmpty()) return@LaunchedEffect
        if ((sameSearch || mounted) && list.options().any { it.value == list.highlighted && !it.disabled }) return@LaunchedEffect
        reasons[0] = CommandReason.InputChange
        try {
            if (initial && defaultValue != null && list.options().any { it.value == defaultValue }) {
                list.highlight(defaultValue)
            } else if (autoHighlight == AutoHighlight.Always || (autoHighlight == AutoHighlight.Typing && entry.text.isNotEmpty())) {
                list.moveToFirst()
            } else {
                val current = list.highlighted
                if (current != null && list.options().none { it.value == current }) list.highlight(null)
            }
        } finally {
            reasons[0] = null
        }
    }
    val apple = LocalIsApple.current
    val bindings = remember(everything) {
        allActions(everything).filter { it.shortcut != null && !it.disabled }.map { a ->
            ShortcutBinding(a.shortcut.orEmpty()) { context.run(a.value, ChangeSource.Keyboard, CommandReason.Shortcut) }
        }.toTypedArray()
    }
    // A key without a modifier is text while the search box has focus.
    val (chords, keys) = remember(bindings, apple) {
        bindings.partition { b -> parseShortcuts(b.spec, apple).all { it.ctrl || it.meta || it.alt } }
    }
    val scope = remember(context) { CommandScope(context) }
    var announcePending by remember { mutableStateOf(false) }
    val pendingAny = context.pending.isNotEmpty()
    LaunchedEffect(pendingAny) {
        announcePending = false
        if (pendingAny) {
            delay(PENDING_ANNOUNCE_DELAY)
            announcePending = true
        }
    }
    val state = CommandState(page.lastOrNull(), status == OptionsStatus.Loading)
    val gate = rememberAgentActionGate(disabled = false, readOnly = false)
    val actions = remember(context, gate) { commandActions(gate, context) }
    PartElement(
        render = render,
        state = state,
        library = modifier,
        wiring = Modifier
            .uiSlot("command")
            .agentPart(items = { context.picker.agentItems { false } })
            .agentActions(actions)
            .shortcuts(*chords.toTypedArray())
            .shortcuts(*keys.toTypedArray(), disabled = context.inputFocused)
            .shortcuts(*bindings.map { ShortcutBinding(it.spec, global = true, action = it.action) }.toTypedArray()),
        content = {
            scope.content(state)
            context.picker.Announcements(announcement.orDefault())
            if (pendingAny) HostedAnnouncementRegion("command-pending", if (announcePending) pendingAnnouncement ?: LocalScreenReaderStrings.current.loading else "")
        },
    )
}

private const val PENDING_ANNOUNCE_DELAY = 1000L

/** The parts of a [Command]. */
@UiPartScope
public class CommandScope internal constructor(private val context: CommandContext) {
    private val picker: Picker<String> get() = context.picker

    /** The imperative API of this command, the one its `controller` gets. */
    public val api: CommandApi get() = context.api

    /**
     * `CommandInput`: the search field. Typing filters; arrows/Enter drive the list; Escape clears the search and then
     * goes back a page; Backspace in an empty search goes back a page. Home/End stay with the field.
     */
    @Composable
    public fun CommandInput(
        modifier: Modifier = Modifier,
        textStyle: TextStyle = TextStyle.Default,
        cursorBrush: Brush = DefaultCursor,
        render: TextPartRender? = null,
        decorationBox: @Composable (inner: @Composable () -> Unit, state: PickerInputState) -> Unit = { inner, _ -> inner() },
    ) {
        val highlighted = picker.list.highlighted
        val activeLabel = highlighted?.let { picker.labelOf(it) }
        val owner = picker.highlightOwner().onFocusChanged { context.inputFocused = it.isFocused }
        DisposableEffect(context) {
            context.inputs++
            onDispose { context.inputs-- }
        }
        PickerTextField(
            slot = "command-input",
            entry = context.entry,
            modifier = modifier,
            render = render,
            wiring = owner
                .focusRequester(context.inputRequester)
                .uiRole(UiRole.Combobox)
                .semantics { activeLabel?.let { activeDescendant = it } }
                .onPreviewKeyEvent { event -> handleKey(event) }
                .then(picker.keyboard { context.entry.state.composition != null }),
            disabled = false,
            readOnly = false,
            required = false,
            open = true,
            textStyle = textStyle,
            cursorBrush = cursorBrush,
            decorationBox = decorationBox,
        )
    }

    private fun handleKey(event: KeyEvent): Boolean {
        if (!event.isKeyDown || context.entry.state.composition != null) return false
        return when (event.key) {
            Key.Escape -> when {
                context.entry.text.isNotEmpty() -> context.writeQuery("", CommandReason.EscapeKey).let { true }
                context.pages.value.isNotEmpty() -> context.pop(CommandReason.EscapeKey, ChangeSource.Keyboard)
                else -> false
            }
            Key.Backspace -> context.entry.text.isEmpty() && context.pop(CommandReason.Back, ChangeSource.Keyboard)
            else -> false
        }
    }

    /**
     * `CommandList`: the listbox as a `LazyColumn`, so only visible options are composed and the highlighted one is scrolled
     * into view; its height follows the options up to what there is room for, so bound it, and give it a width where
     * rows differ. [item] draws an option (call [CommandItem] in it), [groupLabel] a group header and [separator] a
     * separator. [state] is its scroll state and
     * [cacheWindow] says what stays composed beyond what is visible.
     */
    @Composable
    public fun CommandList(
        modifier: Modifier = Modifier,
        state: LazyListState = rememberLazyListState(),
        cacheWindow: LazyLayoutCacheWindow = LazyListDefaults.cacheWindow(state),
        groupLabel: @Composable (String) -> Unit = { label -> CommandGroupLabel { BasicText(label) } },
        separator: @Composable () -> Unit = { CommandSeparator() },
        render: PartRender<Unit>? = null,
        item: @Composable (ListOption<String>) -> Unit,
    ) {
        picker.OptionList(modifier, state, cacheWindow, render, groupLabel, separator, item)
    }

    /** The entries matching the query, in display order: for a list you lay out yourself. */
    public val filteredItems: List<ListEntry<String>> get() = picker.matching.entries

    /** The highlighted value, to scroll your own virtualized list to it. */
    public val highlighted: String? get() = picker.list.highlighted

    /** `CommandItem`: the command [value]; [content] receives its [CommandItemState]. Pressing it runs the command. */
    @Composable
    public fun CommandItem(
        value: String,
        modifier: Modifier = Modifier,
        render: PartRender<CommandItemState>? = null,
        content: @Composable (CommandItemState) -> Unit,
    ) {
        val action = context.find(value)
        val pending = value in context.pending
        val error = context.errors[value]
        CompositionLocalProvider(LocalCommandAction provides action) {
            picker.Option(
                value = value,
                modifier = modifier,
                render = render,
                partState = { CommandItemState(it.highlighted, it.disabled || pending, pending, error) },
                content = content,
            )
        }
    }

    /** `CommandItemText`: the command's label with matched query parts flagged. */
    @Composable
    public fun CommandItemText(
        modifier: Modifier = Modifier,
        render: PartRender<ItemTextState>? = null,
        content: @Composable (ItemTextState) -> Unit = { BasicText(it.text) },
    ) {
        picker.ItemText(modifier, render, content)
    }

    /** `CommandItemIcon`: decorative icon slot of an item. */
    @Composable
    public fun CommandItemIcon(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("command-item-icon"), content = content)
    }

    /**
     * `CommandShortcut`: the keys of the current command's shortcut (or [shortcut]) formatted for the platform
     * (`Ctrl+P` / `⌘P`); [content] receives the text and draws it, by default as text.
     */
    @Composable
    public fun CommandShortcut(
        modifier: Modifier = Modifier,
        shortcut: String? = null,
        render: PartRender<String>? = null,
        content: @Composable (String) -> Unit = { BasicText(it) },
    ) {
        val spec = shortcut ?: LocalCommandAction.current?.shortcut ?: return
        val apple = LocalIsApple.current
        val text = formatShortcut(spec, apple, bidiIsolate = false)
        PartElement(
            render = render,
            state = text,
            library = modifier,
            wiring = Modifier
                .uiSlot("command-shortcut")
                .semantics { this[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription] = listOf(ariaKeyshortcuts(spec, apple)) },
            content = { content(text) },
        )
    }

    /** `CommandGroupLabel`: the header text of a group. */
    @Composable
    public fun CommandGroupLabel(
        modifier: Modifier = Modifier,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("command-group-label"), content = content)
    }

    /** `CommandSeparator`: a divider. */
    @Composable
    public fun CommandSeparator(modifier: Modifier = Modifier, render: PartRender<Unit>? = null) {
        PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("command-separator"), content = {})
    }

    /** `CommandEmpty`: shown only while no command matches. */
    @Composable
    public fun CommandEmpty(
        modifier: Modifier = Modifier,
        render: PartRender<EmptyState>? = null,
        content: @Composable (EmptyState) -> Unit,
    ) {
        picker.Empty(modifier, render, content)
    }

    /** `CommandStatus`: a polite live region with the async status and the number of matches. */
    @Composable
    public fun CommandStatus(
        modifier: Modifier = Modifier,
        render: PartRender<StatusState>? = null,
        content: @Composable (StatusState) -> Unit,
    ) {
        picker.Status(modifier, render, content)
    }
}
