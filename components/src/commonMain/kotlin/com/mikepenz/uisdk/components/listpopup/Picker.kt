package com.mikepenz.uisdk.components.listpopup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiGroup
import com.mikepenz.uisdk.components.common.agentOption
import com.mikepenz.uisdk.components.common.detachedLocals
import com.mikepenz.uisdk.components.common.uiGroup
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.controlsupport.uiPress
import com.mikepenz.uisdk.components.overlay.OverlayArrowState
import com.mikepenz.uisdk.components.overlay.sheetSwipe
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.list.OptionListHandle
import com.mikepenz.uisdk.compose.list.optionHighlighted
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.optionListKeyboard
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.list.rememberStableEntries
import com.mikepenz.uisdk.compose.platform.AnnouncementRegion
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.PopupFinalFocus
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.popup.PopupPressBlocker
import com.mikepenz.uisdk.compose.semantics.AGENT_HIDDEN_REASON
import com.mikepenz.uisdk.compose.semantics.AgentItem
import com.mikepenz.uisdk.compose.semantics.AgentRowContent
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentDataMarks
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.agentRow
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListFilter
import com.mikepenz.uisdk.core.list.ListFocus
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListHighlightDetails
import com.mikepenz.uisdk.core.list.ListHighlightReason
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.list.ListSeparator
import com.mikepenz.uisdk.core.list.options
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import com.mikepenz.uisdk.core.text.MatchMode
import com.mikepenz.uisdk.core.text.matchRanges
import com.mikepenz.uisdk.core.text.matchSegments
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The item an option part is rendering, so `ItemText` and `ItemIndicator` find their label and state. */
@Stable
internal class OptionInfo(val label: String, val state: OptionState, val query: String)

internal val LocalOptionInfo = compositionLocalOf<OptionInfo?> { null }

/**
 * The engine shared by Select, Combobox, Autocomplete and Command: a popup handle (unused by Command), a listbox with a
 * *virtual* highlight (real focus stays in the input / on the content container) and the generic option parts.
 */
@Stable
internal class Picker<K : Any>(
    val prefix: String,
    val handle: PopupHandle?,
    val list: OptionListHandle<K>,
    private val entries: () -> List<ListEntry<K>>,
    val query: () -> String,
    val status: () -> OptionsStatus,
    val isSelected: (K) -> Boolean,
    val choose: (K, ChangeSource) -> Unit,
    val inert: () -> Boolean,
) {
    /** What the loose parts say about their component; null for one with a root of its own (Command). */
    var group: UiGroup? = null

    private var matched: Matching<K>? = null

    /**
     * The entries and options that match the query, filtered once per change. Not a `derivedStateOf`: the query and the
     * items are written while composing, and a scope that reads one and other state then stops being invalidated.
     */
    val matching: Matching<K>
        get() {
            val entries = list.matchingEntries
            return matched?.takeIf { it.entries === entries } ?: Matching(entries).also { matched = it }
        }

    /** The option standing for "create what was typed" (Combobox): not a result, drawn by its own part. */
    var createKey: K? by mutableStateOf(null)

    var loop: Boolean = true

    var onLoadMore: (() -> Unit)? = null

    // Selection per key, written by [SelectionFlags]: a choice recomposes the options it concerns and no other.
    private val selectedFlags = HashMap<K, MutableState<Boolean>>()

    fun observedSelected(key: K): Boolean {
        val _ = selectedFlags.getOrPut(key) { mutableStateOf(Snapshot.withoutReadObservation { isSelected(key) }) }.value
        return Snapshot.withoutReadObservation { isSelected(key) }
    }

    fun mirrorSelection(selected: Collection<K>) {
        val set = selected.toHashSet()
        selectedFlags.forEach { (key, flag) -> flag.value = key in set }
    }

    /** The scroll state of the composed list part. */
    var listState: LazyListState? by mutableStateOf(null)

    /** The list is a `LazyColumn`, whose scroll state says where its end is. */
    var lazy: Boolean = false
    private var endCount = 0
    private var endInView = true

    /** Asks for the next page as the last option is scrolled into view; reaching it by highlight asks on its own. */
    fun endScrolled(inView: Boolean) {
        val count = matching.options.size
        val scrolledTo = inView && !endInView && count == endCount
        endCount = count
        endInView = inView
        if (scrolledTo && status() != OptionsStatus.Loading && list.highlighted != matching.options.lastOrNull()?.value) {
            onLoadMore?.invoke()
        }
    }

    /** Toggles everything while a select-all part is composed and usable; the arrow keys reach it before the first option. */
    var selectAll: (() -> Unit)? = null
    var selectAllWanted: Boolean by mutableStateOf(false)
    val onSelectAll: Boolean get() = selectAllWanted && list.highlighted == null

    /** Space chooses the highlighted option where no text field takes it. */
    var spaceChooses: Boolean = false

    /** How many Status parts are composed; while none is, the root announces the changes itself. */
    var statusParts: Int by mutableIntStateOf(0)

    /** How many of the elements that move the highlight hold focus, see [highlightOwner]. */
    var focusedOwners: Int by mutableIntStateOf(0)

    /** How many Empty parts are composed: each says "no match" itself, in the app's words. */
    var emptyParts: Int = 0

    /** Records where the selected option sits (Select `alignItemWithTrigger`). */
    var trackSelected: Boolean = false
    var selectedBounds: Rect? by mutableStateOf(null)

    /** Matching options without the create row. */
    fun resultCount(): Int = matching.options.size - if (createKey != null && createKey in matching.index) 1 else 0

    /** Every option of the source data (unfiltered), in order. */
    fun allOptions(): List<ListOption<K>> = entries().options()

    private var hidden: Pair<List<ListEntry<K>>, Set<K>>? = null

    /** Whether the data keeps the option [key] from agents (see [ListOption.agentHidden]), composed or not. */
    fun hidesFromAgent(key: K): Boolean {
        val all = entries()
        val known = hidden?.takeIf { it.first === all } ?: (all to all.options().agentHiddenKeys()).also { hidden = it }
        return key in known.second
    }

    fun option(key: K): ListOption<K>? = allOptions().firstOrNull { it.value == key }

    fun labelOf(key: K): String = option(key)?.label ?: key.toString()

    /** [allOptions] as an agent is told about them. */
    fun agentItems(selected: (K) -> Boolean): List<AgentItem> =
        allOptions().let { options ->
            // A key that is marked anywhere in the data is marked everywhere.
            val secret = options.filter { it.agentSecret }.mapTo(HashSet()) { it.value }
            val confirm = options.filter { it.agentConfirm != null }.associate { it.value to it.agentConfirm }
            options.map {
                AgentItem(
                    it.value.toString(),
                    it.label,
                    it.disabled,
                    selected(it.value),
                    confirm = confirm[it.value],
                    hidden = hidesFromAgent(it.value),
                    secret = it.value in secret,
                )
            }
        }

    /** Why choosing or unchoosing [keys] needs approval, as the data says. */
    fun confirmReasons(keys: Collection<K>): List<String> {
        val changed = keys.toHashSet()
        return allOptions().filter { it.value in changed }.mapNotNull { option ->
            option.agentConfirm?.let { if (hidesFromAgent(option.value)) AGENT_HIDDEN_REASON else it }
        }.distinct()
    }

    /** The lazy item the picker as a whole is in, if any. */
    var pinnedAt: PinnableContainer? = null

    /** What the data calls an option of this list, for the error on a mark modifier. */
    val dataName: String
        get() = when (prefix) {
            "command" -> "CommandAction (or its CommandGroup)"
            "trigger-menu" -> "TriggerItem"
            else -> "ListOption (or its ListGroup)"
        }
}

/** A key that is marked anywhere in the data is hidden, also where another entry of it is not marked. */
internal fun <K : Any> List<ListOption<K>>.agentHiddenKeys(): Set<K> = filter { it.agentHidden }.mapTo(HashSet()) { it.value }

/** The filtered [entries] with their [options] in display order and each value's position. */
@Stable
internal class Matching<K : Any>(val entries: List<ListEntry<K>>) {
    val options: List<ListOption<K>> = entries.options()
    val index: Map<K, Int> = buildMap { options.forEachIndexed { i, o -> if (o.value !in this) put(o.value, i) } }
}

@Composable
internal fun <K : Any> rememberPicker(
    prefix: String,
    handle: PopupHandle?,
    items: List<ListEntry<K>>,
    query: String,
    filter: ListFilter<K>,
    loop: Boolean,
    status: OptionsStatus,
    inert: Boolean,
    selected: () -> Collection<K>,
    onHighlight: ((K?, ListHighlightDetails) -> Unit)?,
    onLoadMore: (() -> Unit)?,
    lookup: List<ListEntry<K>> = items,
    highlighted: Controlled<K?>? = null,
    onHighlightedChange: ((K?, ChangeDetails<ListHighlightReason>) -> Unit)? = null,
    choose: (K, ChangeSource) -> Unit,
): Picker<K> {
    val chooseNow by rememberUpdatedState(choose)
    val itemsNow by rememberStableEntries(lookup)
    val queryNow by rememberUpdatedState(query)
    val statusNow by rememberUpdatedState(status)
    val inertNow by rememberUpdatedState(inert)
    val selectedNow by rememberUpdatedState(selected)
    val own = rememberLazyListState()
    val pinnedAt = LocalPinnableContainer.current
    val given = remember { mutableStateOf<Picker<K>?>(null) }
    val list = rememberOptionList(
        listState = given.value?.listState ?: own,
        items = items,
        query = query,
        filter = filter,
        loop = loop,
        focus = ListFocus.Virtual,
        onHighlight = onHighlight,
        onEnd = onLoadMore,
        onAction = { chooseNow(it, ChangeSource.Keyboard) },
        highlighted = highlighted,
        onHighlightedChange = onHighlightedChange,
    )
    return remember(handle, list, prefix) {
        Picker(
            prefix, handle, list,
            entries = { itemsNow },
            query = { queryNow },
            status = { statusNow },
            isSelected = { it in selectedNow() },
            choose = { k, s -> chooseNow(k, s) },
            inert = { inertNow },
        )
    }.also {
        it.loop = loop
        it.onLoadMore = onLoadMore
        it.pinnedAt = pinnedAt
        given.value = it
        SelectionFlags(it, selected)
    }
}

/** Key handling of the virtual highlight: arrows, Page keys, Cmd+arrows and Enter (see [OptionListHandle.keydown]). */
internal fun <K : Any> Picker<K>.keyboard(composing: () -> Boolean = { false }): Modifier =
    Modifier.onPreviewKeyEvent { !composing() && selectAllKey(it) }.optionListKeyboard(list, composing)

private fun <K : Any> Picker<K>.selectAllKey(event: KeyEvent): Boolean {
    val toggle = selectAll ?: return false
    if (event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return false
    val enabled = matching.options.filter { !it.disabled }
    fun go(key: K?) {
        selectAllWanted = key == null
        val _ = list.highlight(key, ChangeSource.Keyboard)
    }
    if (!onSelectAll) {
        val at = list.highlighted
        val up = event.key == Key.DirectionUp && (at == null || at == enabled.firstOrNull()?.value)
        val wraps = event.key == Key.DirectionDown && loop && at != null && at == enabled.lastOrNull()?.value
        if (up || wraps) go(null)
        return up || wraps
    }
    when (event.key) {
        Key.Enter, Key.NumPadEnter -> toggle()
        Key.Spacebar -> if (spaceChooses) toggle() else return false
        Key.DirectionDown -> go(enabled.firstOrNull()?.value)
        Key.DirectionUp -> if (loop) go(enabled.lastOrNull()?.value)
        else -> return false
    }
    return true
}

/** What makes a select-all part reachable by the arrow keys and highlighted like an option. */
@Composable
internal fun <K : Any> Picker<K>.selectAllPart(enabled: Boolean, toggle: () -> Unit): Modifier {
    SideEffect { selectAll = toggle.takeIf { enabled } }
    DisposableEffect(this) {
        onDispose {
            selectAll = null
            selectAllWanted = false
        }
    }
    val highlighted = list.highlighted
    LaunchedEffect(highlighted) { if (highlighted != null) selectAllWanted = false }
    val on = onSelectAll
    return Modifier
        .pointerInput(this, enabled) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val moved = event.type == PointerEventType.Move || event.type == PointerEventType.Enter
                    if (moved && enabled && event.changes.all { it.type == PointerType.Mouse }) {
                        selectAllWanted = true
                        val _ = list.highlight(null, ChangeSource.Mouse)
                    }
                }
            }
        }
        .semantics { if (on) optionHighlighted = true }
}

/**
 * One option: highlight on mouse hover, choose on press, semantics (`option`, selected, disabled, highlighted).
 * [partState] is what the part hands to [render] and [content].
 */
@Composable
internal fun <K : Any, S> Picker<K>.Option(
    value: K,
    modifier: Modifier,
    render: PartRender<S>?,
    partState: (OptionState) -> S,
    content: @Composable (S) -> Unit,
) {
    val current = matching
    val index = current.index[value] ?: return
    val option = current.options[index]
    val highlighted = list.isHighlighted(value)
    val disabled = option.disabled || inert()
    val selected = observedSelected(value)
    val interaction = rememberInteractionState(disabled = disabled, selected = selected)
    val state = OptionState(selected, highlighted, disabled, index, interaction.value)
    val part = partState(state)
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(highlighted) { if (highlighted) bring.bringIntoView() }
    // Around the element, so an element of the app can place the item's parts outside the content it was given.
    CompositionLocalProvider(LocalOptionInfo provides OptionInfo(option.label, state, query())) {
        PartElement(
            render = render,
            state = part,
            library = modifier.agentDataMarks(hidesFromAgent(value), option.agentSecret, option.agentConfirm),
            wiring = Modifier
                .agentRow(dataName, pinnedAt)
                .uiSlot("$prefix-item")
                .uiGroup(group)
                .agentPart(name = option.label, value = value.toString())
                .agentOption(list, value)
                .bringIntoViewRequester(bring)
                .then(
                    if (onLoadMore != null && !lazy && index == current.options.lastIndex) {
                        Modifier.onGloballyPositioned { endScrolled(it.boundsInRoot().height >= it.size.height - 1) }
                    } else {
                        Modifier
                    },
                )
                .then(if (trackSelected && state.selected) Modifier.onGloballyPositioned { selectedBounds = it.boundsInRoot() } else Modifier)
                .pointerInput(value, disabled) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val moved = event.type == PointerEventType.Move || event.type == PointerEventType.Enter
                            if (moved && !disabled && event.changes.all { it.type == PointerType.Mouse }) {
                                list.highlight(value, ChangeSource.Mouse)
                            }
                        }
                    }
                }
                .uiPress(enabled = !disabled, focusEnabled = false) { source -> choose(value, source) }
                .interactionTracking(interaction, focusable = false)
                .uiRole(
                    UiRole.Option,
                    selected = state.selected,
                    disabled = disabled,
                    index = index,
                    count = current.options.size,
                )
                .semantics { if (highlighted) optionHighlighted = true },
            content = { AgentRowContent { content(part) } },
        )
    }
}

private fun <K : Any> Picker<K>.listSemantics(modifier: Modifier): Modifier = modifier
    .uiSlot("$prefix-list")
    .uiGroup(group)
    .uiRole(UiRole.Listbox, count = matching.options.size)
    .semantics { if (status() == OptionsStatus.Loading) liveRegion = LiveRegionMode.Polite }

/** Publishes the selection per key in a scope of its own, so that a choice does not recompose the root. */
@Composable
private fun <K : Any> SelectionFlags(picker: Picker<K>, selected: () -> Collection<K>) {
    val now = selected()
    SideEffect { picker.mirrorSelection(now) }
}

/**
 * The list: a `LazyColumn`, so only the visible rows are composed (10k options), and the highlighted option is scrolled
 * into view even when it was not composed. [item] draws an option, [groupLabel] a group header and [separator] a
 * separator; group headers and separators are rows of their own.
 */
@Composable
internal fun <K : Any> Picker<K>.OptionList(
    modifier: Modifier,
    state: LazyListState,
    cacheWindow: LazyLayoutCacheWindow,
    render: PartRender<Unit>?,
    groupLabel: @Composable (String) -> Unit,
    separator: @Composable () -> Unit,
    item: @Composable (ListOption<K>) -> Unit,
) {
    SideEffect { listState = state }
    lazy = true
    LaunchedEffect(this, state) {
        snapshotFlow {
            val info = state.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()
            // Nothing laid out yet counts as at the end, so that opening a short list asks for nothing.
            last == null || (last.index == info.totalItemsCount - 1 && last.offset + last.size <= info.viewportEndOffset)
        }.collect { endScrolled(it) }
    }
    val rows: @Composable (Modifier) -> Unit = { wired ->
        // A list that cannot scroll leaves drags to what is around it, such as a sheet swiped away.
        val scrolls = state.canScrollForward || state.canScrollBackward
        LazyColumn(wired, state = state, userScrollEnabled = scrolls, cacheWindow = cacheWindow) {
            optionListItems(
                list,
                header = { group ->
                    val marks = Modifier.agentDataMarks(group.agentHidden, group.agentSecret, group.agentConfirm)
                    if (marks === Modifier) groupLabel(group.label) else Box(marks) { groupLabel(group.label) }
                },
                separator = { separator() },
                // Drawn by its own part; it is the last option, so the rows before it keep their index.
                item = { option -> if (option.value != createKey) item(option) },
            )
        }
    }
    PartElement(
        render = render,
        state = Unit,
        library = modifier,
        wiring = Modifier
            .uiSlot("$prefix-list")
            .uiGroup(group)
            .uiRole(UiRole.Listbox, count = matching.options.size)
            .semantics { if (status() == OptionsStatus.Loading) liveRegion = LiveRegionMode.Polite },
        content = { rows(Modifier) },
        element = { wired, _ -> rows(wired) },
    )
}

/** The arrow of a list popup: where the placement put it along the edge facing the anchor. */
@Composable
internal fun Picker<*>.Arrow(modifier: Modifier, render: PartRender<OverlayArrowState>?, content: @Composable (OverlayArrowState) -> Unit) {
    val placement = handle?.placement
    val state = OverlayArrowState(
        side = placement?.side ?: Side.Bottom,
        align = placement?.align ?: Align.Center,
        offset = placement?.arrowOffset ?: 0.0,
        clamped = placement?.arrowClamped ?: false,
    )
    PartElement(render, state, library = modifier, wiring = Modifier.uiSlot("$prefix-arrow"), content = { content(state) })
}

/**
 * The [AnnouncementRegion] of a picker or menu part, named [slot]: above every layer of the `PopupHost`, a toast
 * composed later included, so Android does not take it from a screen reader.
 */
@Composable
internal fun HostedAnnouncementRegion(slot: String, text: String) {
    AnnouncementRegion(text, Modifier.uiSlot(slot))
}

/**
 * For the element that keeps focus while the highlight moves (the input, or the content of a select): while it has it,
 * [HighlightAnnouncement] speaks the highlighted option. Put it before the element's focus target.
 */
@Composable
internal fun Picker<*>.highlightOwner(): Modifier {
    var focused by remember(this) { mutableStateOf(false) }
    if (focused) {
        DisposableEffect(this) {
            focusedOwners++
            onDispose { focusedOwners-- }
        }
    }
    return Modifier.onFocusChanged { focused = it.hasFocus }
}

/**
 * Speaks the highlighted option's label as it changes: focus stays on the [highlightOwner], so a screen reader does not
 * follow the highlight by itself. Agents skip it and read the highlight from the option itself.
 */
@Composable
internal fun <K : Any> Picker<K>.HighlightAnnouncement() {
    val highlighted = if (focusedOwners > 0 && handle?.open != false) list.highlighted else null
    val label = highlighted?.let { matching.index[it] }?.let { matching.options[it].label }
    HostedAnnouncementRegion("$prefix-highlight-announcement", label.orEmpty())
}

/** How long typing must pause before match counts are announced (ui-sdk `ANNOUNCE_DELAY`). */
internal const val RESULTS_ANNOUNCE_DELAY_MS: Long = 500

/**
 * Speaks [announcement] for the matches of an open list that has no Status part ([counts] `false` leaves them out), once
 * typing paused: never for a list that only opened, nor for an empty search. Results still loading are said again when
 * they arrive. [removed] (a chip's label) is said at once, in place of the count.
 */
@Composable
internal fun Picker<*>.Announcements(
    announcement: (ListAnnouncement) -> String?,
    removed: String? = null,
    counts: Boolean = true,
) {
    var results by remember(this) { mutableStateOf("") }
    val latest by rememberUpdatedState(announcement)
    val counting by rememberUpdatedState(counts)
    LaunchedEffect(this) {
        var previousQuery = query()
        var previousLoading = status() == OptionsStatus.Loading
        var previousOpen = handle?.open != false
        var waiting = false
        var pause: Job? = null
        snapshotFlow { Triple(query(), status() == OptionsStatus.Loading, handle?.open != false) }.collect { (text, loading, open) ->
            val typed = text != previousQuery
            val arrived = previousLoading && !loading && waiting
            val closed = previousOpen && !open
            previousQuery = text
            previousLoading = loading
            previousOpen = open
            // Cleared first, so the same count after more typing is a change again, and a reopened list says nothing.
            if (typed || arrived || closed) results = ""
            // A closing list drops what was still to be said, the query it puts back included.
            if (closed) pause?.cancel()
            if (closed || (!typed && !arrived)) return@collect
            pause?.cancel()
            pause = launch {
                delay(RESULTS_ANNOUNCE_DELAY_MS)
                // An empty search shows everything, or suggestions, which are no results to count.
                if (!counting || handle?.open == false || statusParts > 0 || query().isBlank()) return@launch
                val change = ListAnnouncement.Results(resultCount(), query(), status() == OptionsStatus.Loading)
                waiting = change.loading
                if (change.count == 0 && !change.loading && emptyParts > 0) return@launch
                results = latest(change).orEmpty()
            }
        }
    }
    val text = if (removed != null) latest(ListAnnouncement.Removed(removed)).orEmpty() else results
    HostedAnnouncementRegion("$prefix-announcement", text)
    HighlightAnnouncement()
}

@Composable
internal fun Picker<*>.Empty(modifier: Modifier, render: PartRender<EmptyState>?, content: @Composable (EmptyState) -> Unit) {
    if (resultCount() > 0) return
    val loading = status() == OptionsStatus.Loading
    DisposableEffect(this) {
        emptyParts++
        onDispose { emptyParts-- }
    }
    val state = EmptyState(loading = loading, empty = true, query = query())
    PartElement(
        render = render,
        state = state,
        library = modifier,
        wiring = Modifier.uiSlot("$prefix-empty").uiGroup(group).semantics { liveRegion = LiveRegionMode.Polite },
        content = { content(state) },
    )
}

@Composable
internal fun Picker<*>.Status(modifier: Modifier, render: PartRender<StatusState>?, content: @Composable (StatusState) -> Unit) {
    val status = status()
    DisposableEffect(this) {
        statusParts++
        onDispose { statusParts-- }
    }
    val state = StatusState(status, status == OptionsStatus.Loading, resultCount())
    PartElement(
        render = render,
        state = state,
        library = modifier,
        wiring = Modifier.uiSlot("$prefix-status").uiGroup(group).semantics { liveRegion = LiveRegionMode.Polite },
        content = { content(state) },
    )
}

@Composable
internal fun Picker<*>.ItemText(modifier: Modifier, render: PartRender<ItemTextState>?, content: @Composable (ItemTextState) -> Unit) {
    val info = LocalOptionInfo.current ?: return
    val ranges = if (info.query.isEmpty()) emptyList() else matchRanges(info.label, info.query, MatchMode.Contains)
    val state = ItemTextState(info.label, matchSegments(info.label, ranges), ranges.isNotEmpty())
    PartElement(render, state, library = modifier, wiring = Modifier.uiSlot("$prefix-item-text"), content = { content(state) })
}

@Composable
internal fun Picker<*>.ItemIndicator(modifier: Modifier, keepMounted: Boolean, render: PartRender<Unit>?, content: @Composable () -> Unit) {
    val info = LocalOptionInfo.current ?: return
    if (!info.state.selected && !keepMounted) return
    PartElement(render, Unit, library = modifier, wiring = Modifier.uiSlot("$prefix-item-indicator"), content = content)
}

@Composable
internal fun Picker<*>.DefaultText(state: ItemTextState) {
    BasicText(state.text)
}

/**
 * The popup content: anchored beside the trigger/input (or a bottom sheet), key handling from [keys], state handed to
 * [content]. [blockOutside] makes a press outside only close the popup; [backdrop] draws behind the content. The box of
 * the popup is always the library's (slot, keys, semantics, modality); [render] draws a surface inside it.
 */
@Composable
internal fun Picker<*>.Content(
    modifier: Modifier,
    side: Side?,
    align: Align?,
    sideOffset: Dp,
    alignOffset: Dp,
    collisionPadding: Dp,
    initialFocus: PopupInitialFocus,
    keys: Modifier,
    anchor: PopupAnchor = PopupAnchor.Trigger,
    finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
    arrowSize: DpSize? = null,
    arrowPadding: Dp = 6.dp,
    keepMounted: Boolean = false,
    blockOutside: Boolean = false,
    backdrop: (@Composable () -> Unit)? = null,
    render: PartRender<ListPopupState>?,
    content: @Composable (ListPopupState) -> Unit,
) {
    val popup = handle ?: return
    val sheet = popup.presentedAsSheet
    PopupContent(
        popup,
        modifier = Modifier.uiSlot("$prefix-content").agentPart(owner = popup).then(if (sheet) Modifier.sheetSwipe(popup) else Modifier).then(keys).then(modifier),
        anchor = anchor,
        side = side,
        align = align,
        sideOffset = sideOffset,
        alignOffset = alignOffset,
        collisionPadding = collisionPadding,
        arrowSize = arrowSize,
        arrowPadding = arrowPadding,
        initialFocus = initialFocus,
        finalFocus = finalFocus,
        keepMounted = keepMounted,
        providers = detachedLocals(),
        backdrop = if (blockOutside || backdrop != null) {
            { h ->
                if (blockOutside && h.open) PopupPressBlocker(h)
                backdrop?.invoke()
            }
        } else {
            null
        },
    ) { h ->
        val p = h.placement
        val state = ListPopupState(
            open = h.open,
            side = p?.side,
            align = p?.align,
            anchorWidth = p?.anchorWidth?.toFloat() ?: 0f,
            anchorHeight = p?.anchorHeight?.toFloat() ?: 0f,
            availableWidth = p?.availableWidth?.toFloat() ?: 0f,
            availableHeight = p?.availableHeight?.toFloat() ?: 0f,
            startingStyle = h.startingStyle,
            endingStyle = h.endingStyle,
            sheet = h.presentedAsSheet,
        )
        if (render == null) Column { content(state) } else render(Modifier, state) { content(state) }
    }
}

/** [items] with every option [disabledWhen] returns `true` for flagged disabled (for `maxSelected`). */
internal fun <K : Any> withDisabled(items: List<ListEntry<K>>, disabledWhen: (K) -> Boolean): List<ListEntry<K>> {
    fun flag(o: ListOption<K>) = if (!o.disabled && disabledWhen(o.value)) o.copy(disabled = true) else o
    return items.map {
        when (it) {
            is ListOption<K> -> flag(it)
            is ListGroup<K> -> it.copy(items = it.items.map(::flag))
            ListSeparator -> it
        }
    }
}
