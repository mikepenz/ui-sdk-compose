package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.focus.RovingFocusHandle
import com.mikepenz.uisdk.compose.focus.rememberRovingFocusOf
import com.mikepenz.uisdk.compose.focus.rovingFocusTarget
import com.mikepenz.uisdk.compose.focus.trackEntry
import com.mikepenz.uisdk.compose.layer.LayerHost
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.nav.toNavEvent
import com.mikepenz.uisdk.compose.selection.selectableItem
import com.mikepenz.uisdk.compose.semantics.AgentLazyRow
import com.mikepenz.uisdk.compose.semantics.AgentPartKey
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.AgentPartSpec
import com.mikepenz.uisdk.compose.semantics.RoleInfo
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.agentDataMarks
import com.mikepenz.uisdk.compose.semantics.agentNode
import com.mikepenz.uisdk.compose.semantics.agentRow
import com.mikepenz.uisdk.compose.semantics.platformRole
import com.mikepenz.uisdk.compose.typeahead.rememberTypeahead
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.withChangeEvent
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListFilter
import com.mikepenz.uisdk.core.list.ListFocus
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListHighlightDetails
import com.mikepenz.uisdk.core.list.ListHighlightReason
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.list.ListSeparator
import com.mikepenz.uisdk.core.list.OptionListState
import com.mikepenz.uisdk.core.list.containsFilter
import com.mikepenz.uisdk.core.list.createOptionList
import com.mikepenz.uisdk.core.list.options
import com.mikepenz.uisdk.core.selection.SelectionReason
import com.mikepenz.uisdk.core.selection.SelectionState
import com.mikepenz.uisdk.core.typeahead.Typeahead
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first

/** Semantics keys of an option list for what no Compose property carries. */
public object OptionListSemantics {
    /**
     * `true` on the highlighted option (ui-sdk `data-highlighted`), absent on the others. No screen reader says it: a
     * state description would be said in place of "selected" or "not selected". Read it in tests or an accessibility
     * bridge.
     */
    public val Highlighted: SemanticsPropertyKey<Boolean> = SemanticsPropertyKey("UiSdkHighlighted")
}

// What the agent bridge reads a list and its options as.
private val ListAgentPart = AgentPartSpec(AgentPartRole.Group, "option-list", "listbox")
private val OptionAgentPart = AgentPartSpec(AgentPartRole.Item, "option-list", "option")

/** Writes [OptionListSemantics.Highlighted]. */
public var SemanticsPropertyReceiver.optionHighlighted: Boolean by OptionListSemantics.Highlighted

/** One row of an option list as a lazy list shows it: a group header, an option or a separator. */
public sealed interface OptionRow<K : Any> {
    /** An option. */
    public data class Option<K : Any>(public val option: ListOption<K>) : OptionRow<K>

    /** The header of a group; the rows of its options follow. */
    public data class Header<K : Any>(public val group: ListGroup<K>) : OptionRow<K>

    /** A separator. */
    public class Separator<K : Any> : OptionRow<K> {
        override fun equals(other: Any?): Boolean = other is Separator<*>

        override fun hashCode(): Int = 0
    }
}

/**
 * A list of options for a `LazyColumn`: options as data, filtered, with a highlight moved by the keyboard (scrolled into
 * view, Page keys move by what is visible), typeahead, a roving tab stop (real focus follows the highlight in
 * [ListFocus.Real]) and an optional [SelectionState]. A move of the highlight or the selection recomposes the options it
 * concerns and no other.
 *
 * Create it with [rememberOptionList], give [listState] to the `LazyColumn` and [optionList] to its modifier, emit the
 * rows with [optionListItems] and apply [optionListItem] to every option. With [ListFocus.Virtual] apply
 * [optionListKeyboard] to the input that keeps focus.
 */
@Stable
public class OptionListHandle<K : Any> internal constructor(
    /** The core behavior (filtering, highlight). Prefer the handle's functions, which keep Compose in sync. */
    public val state: OptionListState<K>,
    /** The roving focus of the options (tab stop = highlighted option, else the first selected, else the first). */
    public val roving: RovingFocusHandle<K>,
    /** The selection the list drives, if any. */
    public val selection: SelectionState<K>?,
    internal val focusMode: ListFocus,
    private val mirrorState: MutableState<K?>,
    private val onAction: () -> ((K) -> Unit)?,
    initialListState: LazyListState,
) {
    internal val isRealFocus: Boolean get() = focusMode == ListFocus.Real

    internal var listStateNow: LazyListState by mutableStateOf(initialListState)

    /** The lazy item the list as a whole is in, if any, see `agentRow`. */
    internal var pinnedAt: PinnableContainer? = null

    /** The scroll state to give the `LazyColumn`. */
    public val listState: LazyListState get() = listStateNow

    private var highlightedState by mirrorState

    // Per key, so that a move of the highlight recomposes the option it leaves and the one it enters, no other.
    private val highlightFlags = HashMap<K, MutableState<Boolean>>()
    private var flagged: K? = Snapshot.withoutReadObservation { mirrorState.value }

    // Likewise per key for the selection, written by [SelectionFlags].
    private val selectedFlags = HashMap<K, MutableState<Boolean>>()
    private var selectedNow: Set<K> = emptySet()

    internal fun mirrorSelection(selected: Set<K>) {
        selectedNow = selected
        selectedFlags.forEach { (key, flag) -> flag.value = key in selected }
    }

    // The entries of the last composition by key, so that an option finds itself without filtering the list again.
    internal var lookup: OptionLookup<K> by mutableStateOf(OptionLookup(emptyList()))

    /** The matching entries of the last composition (snapshot state): what a list that renders them itself reads. */
    public val matchingEntries: List<ListEntry<K>> get() = lookup.entries

    /** The rows of the matching entries, in display order (snapshot state). */
    public val rows: List<OptionRow<K>> get() = lookup.rows

    /** The index in [rows] of the option [key], or `-1` when it does not match. */
    public fun rowIndexOf(key: K): Int = lookup.rowOf(key)

    /** Whether [key] is selected; read it per option, so that a choice recomposes only the options it concerns. */
    public fun isSelected(key: K): Boolean {
        val chosen = selection ?: return false
        // Observed per key; the answer is read afresh, also between a change and the next composition.
        val _ = selectedFlags.getOrPut(key) {
            mutableStateOf(Snapshot.withoutReadObservation { chosen.isSelected(key) })
        }.value
        return Snapshot.withoutReadObservation { chosen.isSelected(key) }
    }

    /** How many options a Page key moves by: one less than are completely visible, `10` before the list is laid out. */
    internal fun pageSize(): Int = Snapshot.withoutReadObservation {
        val info = listState.layoutInfo
        val visible = info.visibleItemsInfo.count {
            it.offset >= info.viewportStartOffset && it.offset + it.size <= info.viewportEndOffset && rows.getOrNull(it.index) is OptionRow.Option
        }
        if (visible == 0) 10 else (visible - 1).coerceAtLeast(1)
    }

    internal fun mirror(key: K?) {
        highlightedState = key
        if (key == flagged) return
        flagged?.let { highlightFlags[it]?.value = false }
        key?.let { highlightFlags[it]?.value = true }
        flagged = key
    }

    /** The key a change was last asked for, until the highlight changes. */
    internal var requested: K? = null
    private var syncing = false

    /**
     * Whether real focus goes to the newly highlighted [key]. A key the owner of a controlled highlight chose on its own
     * moves focus only when an option has it already, so that it is not taken from elsewhere on the screen.
     */
    internal fun focusFollows(key: K): Boolean = !syncing || requested == key || optionHasFocus

    internal fun sync(controlled: Boolean, highlighted: K?) {
        val before = state.highlighted
        syncing = true
        try {
            if (controlled) state.sync(highlighted) else state.release()
        } finally {
            syncing = false
        }
        if (state.highlighted != before) requested = null
    }

    /** The highlighted option key (snapshot state), or `null`. */
    public val highlighted: K? get() = highlightedState

    /** The options that match the query, in display order (disabled included). Read in composition to render them. */
    public fun options(): List<ListOption<K>> = state.options()

    /** The entries (options, groups, separators) that match the query, for rendering group headers and separators. */
    public fun entries(): List<ListEntry<K>> = state.items()

    /** Number of matching options. */
    public val count: Int get() = state.count()

    /** Whether [key] is the highlighted option. */
    public fun isHighlighted(key: K): Boolean = highlightFlags.getOrPut(key) { mutableStateOf(key == flagged) }.value

    /** Whether the option with [key] is flagged disabled. */
    public fun isDisabled(key: K): Boolean = state.options().firstOrNull { it.value == key }?.disabled == true

    /**
     * Highlights [key]; in [ListFocus.Real] mode focus follows. Returns whether the highlight changed or, when
     * controlled, whether the change was asked of the owner; `false` when `onHighlightedChange` canceled it.
     */
    public fun highlight(key: K?, source: ChangeSource = ChangeSource.Programmatic): Boolean = state.highlight(key, source)

    /** Highlights the first enabled option; call after the query changed. */
    public fun moveToFirst(source: ChangeSource = ChangeSource.Programmatic): K? = state.moveToFirst(source)

    /**
     * Handles [event]: highlight movement per the core rules, Enter chooses the highlighted option (and runs the
     * `onAction` callback), and in [ListFocus.Real] Space/Ctrl+A/Escape reach the selection. Returns `true` when the
     * key was handled (consume it).
     */
    public fun keydown(event: NavEvent): Boolean {
        focusToSkip = null
        if (event.defaultPrevented) return false
        if (state.keydown(event) != null) return true
        val current = highlightedState
        if (event.key == NavKey.Enter && !event.alt && !event.primary && current != null && !isDisabled(current)) {
            selection?.choose(current, SelectionReason.ItemPress, ChangeSource.Keyboard)
            onAction()?.invoke(current)
            return true
        }
        return focusMode == ListFocus.Real && selection?.keydown(event, current) == true
    }

    private var focusedOption: K? = null
    private var optionHasFocus = false

    /** Whether one of the options itself (not something nested in it) holds focus: the container's keys apply then. */
    internal val keysApply: Boolean get() = !isRealFocus || optionHasFocus

    internal fun optionFocusChanged(key: K, focused: Boolean) {
        if (focused) {
            focusedOption = key
            optionHasFocus = true
        } else if (optionHasFocus && focusedOption == key) {
            focusedOption = null
            optionHasFocus = false
        }
    }

    // A press on an option both focuses it and clicks it, in either order. Whichever comes first asks for the
    // highlight and the other does not ask again, so that a refused change is asked for once.

    /** The option a pointer is down on. */
    private var pointerOn: K? = null

    /** The option whose focus, arriving while the pointer was down, has asked. */
    private var askedByFocus: K? = null

    /** The option whose click has asked and whose focus is still to come. */
    private var focusToSkip: K? = null

    internal fun pointerDown(key: K) {
        pointerOn = key
        askedByFocus = null
        focusToSkip = null
    }

    internal fun pointerGone() {
        pointerOn = null
        askedByFocus = null
    }

    internal fun focusEntered(key: K) {
        if (focusToSkip == key) {
            focusToSkip = null
            return
        }
        if (highlightedState == key || isDisabled(key)) return
        if (pointerOn == key) {
            askedByFocus = key
            state.highlight(key, ChangeSource.Mouse, ListHighlightReason.ItemPress)
        } else {
            state.highlight(key, ChangeSource.Keyboard, ListHighlightReason.ItemFocus)
        }
    }

    internal fun pressed(key: K) {
        if (isDisabled(key)) return
        val asked = askedByFocus == key
        if (!asked) state.highlight(key, ChangeSource.Mouse, ListHighlightReason.ItemPress)
        if (focusMode == ListFocus.Real) {
            if (!asked && roving.focusedKey != key) focusToSkip = key
            roving.focus(key)
        }
    }
}

/** Tells [handle] while a pointer is down on the option [key], including the click that ends the press. */
/** The matching entries, flat. Equal by [entries], so an unchanged list invalidates nothing. */
internal data class OptionLookup<K : Any>(val entries: List<ListEntry<K>>) {
    val options: List<ListOption<K>> = entries.options()
    val rows: List<OptionRow<K>> = buildList {
        var at = 0
        for (entry in entries) {
            when (entry) {
                is ListOption<K> -> add(OptionRow.Option(options[at++]))
                is ListGroup<K> -> {
                    add(OptionRow.Header(entry))
                    repeat(entry.items.size) { add(OptionRow.Option(options[at++])) }
                }
                ListSeparator -> add(OptionRow.Separator())
            }
        }
    }

    private val indices: Map<K, Int> by lazy {
        HashMap<K, Int>(options.size).also { map -> options.forEachIndexed { i, o -> if (o.value !in map) map[o.value] = i } }
    }
    private val rowIndices: Map<K, Int> by lazy {
        HashMap<K, Int>(options.size).also { map ->
            rows.forEachIndexed { i, row -> if (row is OptionRow.Option && row.option.value !in map) map[row.option.value] = i }
        }
    }

    fun indexOf(key: K): Int = indices[key] ?: -1

    fun rowOf(key: K): Int = rowIndices[key] ?: -1

    fun isDisabled(key: K): Boolean = indices[key]?.let { options[it].disabled } == true
}

/** Scrolls the least needed to show row [index] completely; waits until the list is laid out. */
private suspend fun LazyListState.reveal(index: Int) {
    val info = layoutInfo
    val visible = info.visibleItemsInfo
    val item = visible.firstOrNull { it.index == index }
    if (item != null && item.offset >= info.viewportStartOffset && item.offset + item.size <= info.viewportEndOffset) return
    val first = visible.firstOrNull()?.index ?: 0
    if (index <= first) {
        scrollToItem(index)
    } else {
        val size = item?.size ?: visible.lastOrNull()?.size ?: 0
        scrollToItem(index, -(info.viewportEndOffset - info.viewportStartOffset - size).coerceAtLeast(0))
    }
}

/** Moves the tab stop with the highlight and the selection, in a scope of its own. */
@Composable
private fun <K : Any> TabStop(roving: RovingFocusHandle<K>, highlighted: State<K?>, selection: SelectionState<K>?) {
    val _ = highlighted.value
    val _ = selection?.selected?.firstOrNull()
    SideEffect { roving.refresh() }
}

/** Publishes the selection per key. A scope of its own, so that a choice recomposes neither the caller nor the list. */
@Composable
private fun <K : Any> SelectionFlags(handle: OptionListHandle<K>, selection: SelectionState<K>) {
    val selected = selection.selected.toHashSet()
    SideEffect { handle.mirrorSelection(selected) }
}

/**
 * Emits the rows of [list] into a `LazyColumn`: [item] draws an option (apply [optionListItem] to its element),
 * [header] the header of a group and [separator] a separator.
 * Give [key] where rows move (a reordered list); it has to be a type a `LazyColumn` takes as a key.
 */
public fun <K : Any> LazyListScope.optionListItems(
    list: OptionListHandle<K>,
    header: @Composable LazyItemScope.(ListGroup<K>) -> Unit = {},
    separator: @Composable LazyItemScope.() -> Unit = {},
    key: ((ListOption<K>) -> Any)? = null,
    item: @Composable LazyItemScope.(ListOption<K>) -> Unit,
) {
    val rows = list.rows
    items(
        count = rows.size,
        key = key?.let { of -> { i -> (rows[i] as? OptionRow.Option)?.let { of(it.option) } ?: "uisdk-row-$i" } },
        contentType = { i ->
            when (rows[i]) {
                is OptionRow.Option -> 0
                is OptionRow.Header -> 1
                is OptionRow.Separator -> 2
            }
        },
    ) { i ->
        AgentLazyRow {
            when (val row = rows[i]) {
                is OptionRow.Option -> item(row.option)
                is OptionRow.Header -> header(row.group)
                is OptionRow.Separator -> separator()
            }
        }
    }
}

private fun <K : Any> Modifier.trackPointer(handle: OptionListHandle<K>, key: K): Modifier = pointerInput(handle, key) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        handle.pointerDown(key)
        try {
            // Final pass: the click of the release has been handled by then.
            do {
                val event = awaitPointerEvent(PointerEventPass.Final)
            } while (event.changes.any { it.pressed })
        } finally {
            handle.pointerGone()
        }
    }
}

/**
 * Creates a [OptionListHandle] over [items] (options, groups, separators), narrowed by [query] and [filter].
 *
 * - [focus] chooses where focus lives: on the highlighted option ([ListFocus.Real], default) or in an input beside the
 *   list ([ListFocus.Virtual]).
 * - [selection] (from `rememberSelection`) with [selectionFollowsFocus] chooses the highlighted option on keyboard
 *   moves; without it Enter and Space choose. [onAction] runs on Enter for the highlighted option.
 * - [typeahead] collects typed characters and highlights the option they spell ([ListFocus.Real]; `null` switches it
 *   off). [onHighlight] and [onEnd] report highlight changes and reaching the last option.
 * - [listState] is the scroll state of the `LazyColumn`: the highlighted option is scrolled into view through it, the
 *   Page keys move by what it shows, and Tab into a list whose tab stop is off screen brings it back.
 * - After changing [query] call [OptionListHandle.moveToFirst].
 * - [highlighted] says who owns the highlight. `null`: the list does, starting at [initialHighlighted]. Controlled, it is
 *   always the given key, `Controlled(null)` for nothing highlighted, as for a search with an empty query ([Controlled]).
 * - [onHighlightedChange] runs before every change the list or the handle asks for, once per user action:
 *   uncontrolled, `details.cancel()` refuses it; controlled, the highlight stays until [highlighted] is the new key.
 */
@Composable
public fun <K : Any> rememberOptionList(
    items: List<ListEntry<K>>,
    query: String = "",
    filter: ListFilter<K> = containsFilter(),
    loop: Boolean = true,
    focus: ListFocus = ListFocus.Real,
    typeahead: Typeahead? = rememberTypeahead(),
    selection: SelectionState<K>? = null,
    selectionFollowsFocus: Boolean = false,
    ctrlNavigation: Boolean = false,
    onHighlight: ((K?, ListHighlightDetails) -> Unit)? = null,
    onEnd: (() -> Unit)? = null,
    onAction: ((K) -> Unit)? = null,
    initialHighlighted: K? = null,
    highlighted: Controlled<K?>? = null,
    onHighlightedChange: ((K?, ChangeDetails<ListHighlightReason>) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
): OptionListHandle<K> {
    val pinnedAt = LocalPinnableContainer.current
    val itemsNow by rememberStableEntries(items)
    val queryNow by rememberUpdatedState(query)
    val filterNow by rememberUpdatedState(filter)
    val loopNow by rememberUpdatedState(loop)
    val typeaheadNow by rememberUpdatedState(typeahead)
    val highlightNow by rememberUpdatedState(onHighlight)
    val changeNow by rememberUpdatedState(onHighlightedChange)
    val endNow by rememberUpdatedState(onEnd)
    val actionNow by rememberUpdatedState(onAction)
    val holder = remember { arrayOfNulls<OptionListHandle<K>>(1) }
    val controlled = highlighted != null
    val mirror = remember { mutableStateOf(if (highlighted != null) highlighted.value else initialHighlighted) }
    val state = remember(focus, selection, selectionFollowsFocus, ctrlNavigation, typeahead != null) {
        createOptionList(
            items = { itemsNow },
            query = { queryNow },
            filter = { filterNow },
            loop = { loopNow },
            focus = focus,
            typeahead = if (typeahead != null) { e, o, h -> typeaheadNow?.match(e, o, h) } else null,
            selection = selection,
            selectionFollowsFocus = selectionFollowsFocus,
            ctrlNavigation = ctrlNavigation,
            page = { holder[0]?.pageSize() ?: 10 },
            onHighlight = { key, details ->
                holder[0]?.let { c ->
                    c.mirror(key)
                    val moves = key != null && focus == ListFocus.Real && details.source != ChangeSource.Mouse
                    if (moves && c.focusFollows(key)) c.roving.focus(key)
                }
                highlightNow?.invoke(key, details)
            },
            onEnd = { endNow?.invoke() },
            // What is shown now, also for a state made anew: a change from here goes through `sync` below.
            initialHighlighted = mirror.value,
            onHighlightedChange = { key, details ->
                changeNow?.invoke(key, details)
                if (!details.canceled) holder[0]?.requested = key
            },
        ).also { if (controlled) it.sync(mirror.value) }
    }
    val entries = state.items()
    val options = entries.options()
    val keys = stableValue(options.map { it.value })
    val disabledKeys = stableValue(options.filter { it.disabled }.map { it.value }.toSet())
    // One lambda instance per distinct set: Compose compares captured collections by identity, and the roving focus
    // keeps the latest lambda in snapshot state, so a fresh instance each composition would recompose forever.
    val isDisabled = remember(disabledKeys) { { key: K -> key in disabledKeys } }
    val keysNow = rememberUpdatedState(keys)
    // Read without observation here and watched by [TabStop]: a move must not recompose the caller.
    val preferred = {
        Snapshot.withoutReadObservation { mirror.value ?: selection?.selected?.firstOrNull { it in keysNow.value } }
    }
    val roving = rememberRovingFocusOf(
        keys = keys,
        orientation = RovingOrientation.Vertical,
        loop = loop,
        disabled = isDisabled,
        remember = false,
        preferred = preferred,
        reveal = { index ->
            holder[0]?.let { list ->
                val row = options.getOrNull(index)?.let { list.rowIndexOf(it.value) } ?: -1
                // Only a laid out list can scroll to the row; waiting for one would hold the move forever.
                if (row >= 0 && list.listState.layoutInfo.totalItemsCount > 0) list.listState.reveal(row)
            }
        },
    )
    val controller = remember(state, roving) {
        OptionListHandle(state, roving, selection, focus, mirror, { actionNow }, listState).also { holder[0] = it }
    }
    controller.listStateNow = listState
    TabStop(roving, mirror, selection)
    controller.lookup = OptionLookup(entries)
    if (selection != null) SelectionFlags(controller, selection)
    // Collected, not read while composing: a highlight move must not recompose the list.
    LaunchedEffect(controller, listState) {
        snapshotFlow { controller.highlighted?.let { controller.rowIndexOf(it) } ?: -1 }.collectLatest { row ->
            if (row < 0) return@collectLatest
            // Before its first layout a list shows nothing to measure from: the row would go to the top, past its header.
            snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
            listState.reveal(row)
        }
    }
    SideEffect { controller.sync(controlled, highlighted?.value) }
    return controller
}

/**
 * The container of an option list (on Android a `ListView`, on desktop an AWT list, see
 * [com.mikepenz.uisdk.compose.semantics.uiRole]): a focus group with collection semantics (row count) whose key events drive
 * [OptionListHandle.keydown] (arrows, Page keys, Home/End, Cmd/Ctrl navigation, typeahead, Enter, Space, Escape).
 * The keys apply while an option holds focus; interactive content nested in an option (a menu trigger, a reorder
 * grip, a text field) keeps its own keys. In [ListFocus.Virtual] mode use [optionListKeyboard] on the input instead.
 */
@Composable
public fun <K : Any> Modifier.optionList(handle: OptionListHandle<K>): Modifier {
    val count = handle.lookup.options.size
    return this
        .platformRole(RoleInfo(UiRole.Listbox))
        .semantics { this[AgentPartKey] = ListAgentPart }
        .agentNode()
        .semantics { collectionInfo = CollectionInfo(rowCount = count, columnCount = 1) }
        .trackEntry(handle.roving.targets)
        .focusGroup()
        .onPreviewKeyEvent { event -> handle.keysApply && handle.handles(event) }
}

/**
 * Routes key presses to [OptionListHandle.keydown] and consumes the handled ones. While [composing] returns `true`, keys are
 * left to the input method: on a text field pass `{ state.composition != null }`. Below a `PopupHost` that includes the
 * Escape which would otherwise close a popup.
 */
public fun <K : Any> Modifier.optionListKeyboard(handle: OptionListHandle<K>, composing: () -> Boolean = { false }): Modifier =
    then(ComposingElement(composing)).onPreviewKeyEvent { !composing() && handle.handles(it) }

private data class ComposingElement(private val composing: () -> Boolean) : ModifierNodeElement<ComposingNode>() {
    override fun create(): ComposingNode = ComposingNode(composing)

    override fun update(node: ComposingNode) {
        node.composing = composing
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "listboxComposing"
    }
}

/** Tells the [LayerHost] above, which sees Escape first, when an input method holds the keys. */
private class ComposingNode(var composing: () -> Boolean) : Modifier.Node(), CompositionLocalConsumerModifierNode {
    private val check: () -> Boolean = { composing() }
    private var host: LayerHost? = null

    override fun onAttach() {
        host = currentValueOf(LocalLayerHost)?.also { it.composing.add(check) }
    }

    override fun onDetach() {
        val _ = host?.composing?.remove(check)
    }
}

/** [OptionListHandle.keydown] for a key press, so that the changes it makes report the event. */
private fun <K : Any> OptionListHandle<K>.handles(event: KeyEvent): Boolean {
    val nav = event.toNavEvent() ?: return false
    return withChangeEvent(event) { keydown(nav) }
}

/**
 * One option of an option list: carries the roving tab stop and focus (in [ListFocus.Real] mode), highlights and
 * selects on press (Shift/Ctrl/touch rules of the selection), and exposes `selected`, `disabled`, the option's
 * position and, when highlighted, [OptionListSemantics.Highlighted]. On desktop it is an AWT list item, and on iOS its
 * state text is its position (`"2 of 5"`, from [com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings]). Focus entering the option itself (Tab, click)
 * highlights it; focus on something nested in the option does not.
 *
 * The listbox reads disabled flags from [ListOption.disabled]; also pass `selectable = { !disabled }` to
 * `rememberSelection` so disabled options cannot be selected.
 */
@Composable
public fun <K : Any> Modifier.optionListItem(handle: OptionListHandle<K>, key: K): Modifier {
    val lookup = handle.lookup
    val index = lookup.indexOf(key)
    val highlighted = handle.isHighlighted(key)
    val disabled = lookup.isDisabled(key)
    val option = lookup.options.getOrNull(index)
    val withFocus = this
        .platformRole(RoleInfo(UiRole.Option, index = index, count = lookup.options.size))
        .semantics {
            collectionItemInfo = CollectionItemInfo(rowIndex = index, rowSpan = 1, columnIndex = 0, columnSpan = 1)
            if (highlighted) optionHighlighted = true
            this[AgentPartKey] = OptionAgentPart
        }
        .agentNode()
        .agentRow("ListOption (or its ListGroup)", handle.pinnedAt)
        .agentDataMarks(option?.agentHidden == true, option?.agentSecret == true, option?.agentConfirm)
        .let {
            if (handle.isRealFocus) {
                it
                    .onFocusChanged { state -> handle.optionFocusChanged(key, state.isFocused) }
                    .trackPointer(handle, key)
                    // Not from onFocusChanged: an option standing in for the stop must not highlight itself.
                    .rovingFocusTarget(handle.roving, key) { own -> if (own) handle.focusEntered(key) }
            } else {
                it
            }
        }
    val selection = handle.selection
    return if (selection != null) {
        withFocus.selectableItem(selection, key, handle.isSelected(key), disabled, { handle.pressed(key) }, null)
    } else {
        withFocus
            .semantics {
                if (disabled) disabled()
                onClick {
                    if (!disabled) handle.pressed(key)
                    !disabled
                }
            }
            .pointerInput(handle, key) { detectTapGestures { handle.pressed(key) } }
    }
}

/**
 * Holds [items] as snapshot state that changes only when the entries really differ (options compare by their fields),
 * so callers may allocate a fresh list every recomposition: writing an equal list would invalidate the composition
 * that reads it, forever.
 */
@Composable
public fun <K : Any> rememberStableEntries(items: List<ListEntry<K>>): State<List<ListEntry<K>>> {
    val state = remember { mutableStateOf(items) }
    if (!sameEntries(state.value, items)) state.value = items
    return state
}

/** Whether [a] and [b] describe the same entries (options compare by their fields, so fresh equal lists are equal). */
internal fun <K : Any> sameEntries(a: List<ListEntry<K>>, b: List<ListEntry<K>>): Boolean {
    if (a === b) return true
    if (a.size != b.size) return false
    for (i in a.indices) if (!sameEntry(a[i], b[i])) return false
    return true
}

private fun <K : Any> sameEntry(a: ListEntry<K>, b: ListEntry<K>): Boolean = when {
    a === b -> true
    a is ListOption && b is ListOption ->
        a.value == b.value &&
            a.label == b.label &&
            a.disabled == b.disabled &&
            a.keywords == b.keywords &&
            a.agentHidden == b.agentHidden &&
            a.agentSecret == b.agentSecret &&
        a.agentConfirm == b.agentConfirm
    a is ListGroup && b is ListGroup ->
        a.label == b.label &&
            a.agentHidden == b.agentHidden &&
            a.agentSecret == b.agentSecret &&
            a.agentConfirm == b.agentConfirm &&
            a.items.size == b.items.size &&
            a.items.indices.all { sameEntry(a.items[it], b.items[it]) }
    else -> a == b
}

/** Returns the previously remembered value while [value] is equal to it, so downstream state sees no change. */
@Composable
private fun <T : Any> stableValue(value: T): T {
    val last = remember { arrayOfNulls<Any>(1) }
    val kept = last[0]
    @Suppress("UNCHECKED_CAST")
    if (kept != null && kept == value) return kept as T
    last[0] = value
    return value
}

private fun <K : Any> Typeahead.match(event: NavEvent, options: List<ListOption<K>>, current: K?): K? {
    if (!accepts(event.codePoint, event.ctrl, event.meta, event.alt)) return null
    val index = type(event.codePoint, options.map { it.label }, options.indexOfFirst { it.value == current })
    return options.getOrNull(index)?.value
}
