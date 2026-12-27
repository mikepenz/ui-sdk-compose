package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.compose.nav.onPreviewNavKey
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.RovingFocusState
import com.mikepenz.uisdk.core.focus.RovingMove
import com.mikepenz.uisdk.core.focus.RovingMoveContext
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.focus.createRovingFocus
import com.mikepenz.uisdk.core.selection.SelectionState

/**
 * Compose binding of a roving focus group (`createRovingFocus`): wraps the core [state] with snapshot-aware reads and
 * moves real Compose focus (a [androidx.compose.ui.focus.FocusRequester] per key) when the tab stop moves.
 *
 * Create it with [rememberRovingFocus], then apply [rovingFocusGroup] to the container and [rovingFocusItem] to each
 * item. Focus requests are safe: they wait for the target item to be composed and focusable, and may scroll it into
 * composition first (see `reveal`), so they also work for items of a virtualized list.
 */
public class RovingFocusHandle<K : Any> internal constructor(
    /** The core behavior: `current`, `tabStop()`, `keydown(...)`. Mutate through the handle to keep Compose in sync. */
    public val state: RovingFocusState<K>,
    internal val targets: FocusTargets<K>,
    private val disabled: (K) -> Boolean,
) {
    internal var selectionHook: SelectionState<K>? = null
    internal var selectOnFocus: Boolean = false

    private var version by mutableIntStateOf(0)
    private var lastSignature: Signature<K>? = null

    // What each item reads, so that a move recomposes the items it concerns and no other. Not `derivedStateOf`: this
    // handle and controlled values write state while composing, and the runtime then loses writes to a scope that reads
    // one (see `DerivedStateInvalidationTest`).
    private val items = HashMap<K, ItemState>()
    private var stop: K? = null

    internal class ItemState {
        var isStop: Boolean by mutableStateOf(false)
        var isDisabled: Boolean by mutableStateOf(false)
    }

    internal fun itemState(key: K): ItemState {
        val item = items[key]
        // An item that is not mounted yet is not published to, so it is brought up to date here.
        if (item != null && targets.isMounted(key)) return item
        return (item ?: ItemState().also { items[key] = it }).also {
            it.isStop = key == stop
            it.isDisabled = disabled(key)
        }
    }

    private fun publish(tabStop: K?) {
        stop = tabStop
        items.forEach { (key, item) ->
            if (targets.isMounted(key)) {
                item.isStop = key == tabStop
                item.isDisabled = disabled(key)
            }
        }
    }

    private fun changed() {
        version++
        publish(state.tabStop())
    }

    private data class Signature<K>(val focusable: List<K>, val tabStop: K?, val disabledMounted: Set<K>)

    /**
     * Called once per composition of the owner, after the latest `keys`, `disabled` and `focusable` are in place.
     * The predicates are plain lambdas (callers allocate fresh ones every recomposition), so what they answer is
     * compared instead: only when the focusable items, the tab stop or the disabled flag of a composed item really
     * changed are readers (the items) invalidated.
     */
    internal fun refresh() {
        val signature = Signature(
            focusable = state.focusableItems(),
            tabStop = state.tabStop(),
            disabledMounted = targets.mountedKeys().filterTo(HashSet()) { disabled(it) },
        )
        val last = lastSignature
        lastSignature = signature
        if (last != null && last != signature) version++
        publish(signature.tabStop)
    }

    /** The key holding the single tab stop (snapshot state: reading it recomposes when it moves), or `null`. */
    public val tabStop: K?
        get() {
            @Suppress("UNUSED_EXPRESSION")
            version
            return state.tabStop()
        }

    /** The key whose item holds focus now (snapshot state), or `null` when focus is elsewhere. */
    public val focusedKey: K? get() = targets.focusedKey

    /** `tabindex` of [key]: `0` for the tab stop, `-1` otherwise. */
    public fun tabIndex(key: K): Int = if (key == tabStop) 0 else -1

    /** Whether [key] is flagged disabled (reachable by arrows, not preferred for the tab stop). */
    public fun isDisabled(key: K): Boolean {
        @Suppress("UNUSED_EXPRESSION")
        version
        return disabled(key)
    }

    /**
     * Gives [key] (default: the tab stop) the stop and focuses its item as soon as it can take focus. Returns the key
     * that was targeted.
     */
    public fun focus(key: K? = null): K? {
        val target = state.focus(key)
        changed()
        if (target != null) targets.request(target)
        return target
    }

    /** Moves the tab stop to [key] without moving focus (what focus entering an item does). */
    public fun remember(key: K) {
        state.remember(key)
        changed()
    }

    /**
     * Handles [event] as the group's key rule; returns `true` if it handled the key (consume it). With a
     * [selection][rovingFocusGroup] the selection follows (`navigate`) and Space/Ctrl+A/Escape reach it.
     *
     * With `selectOnFocus` the target item is selected **before** focus moves (reason `ListNavigation`, source
     * `Keyboard`); items that are disabled or not selectable are skipped, and if the owner cancels the change focus
     * stays where it is (the key is still consumed). Reaching the group with Tab or pressing at an end selects nothing.
     */
    public fun keydown(event: NavEvent): Boolean {
        val from = targets.focusedKey?.takeIf { it in state.focusableItems() }
        val selection = selectionHook
        val follow = if (selectOnFocus) selection else null
        val move = state.peek(event, from, if (follow != null) ({ k -> disabled(k) || !follow.canSelect(k) }) else ({ false }))
        if (move != null) {
            if (follow != null && move.key != move.from && !follow.followFocus(move.key, move.from, move.shift)) return true
            state.commit(move)
            changed()
            if (follow == null) selection?.navigate(move.key, move.from, move.shift)
            targets.request(move.key)
            return true
        }
        return selection?.keydown(event, targets.focusedKey ?: state.tabStop()) ?: false
    }

    /** Re-applies the stop rules after the items changed (drops a remembered key that vanished). */
    public fun check() {
        state.check()
        changed()
    }
}

/**
 * Creates a [RovingFocusHandle] for the items [keys] (all keys in document order, including those not composed).
 *
 * Parameters mirror [com.mikepenz.uisdk.core.focus.createRovingFocus]; [rtl] defaults to the current layout direction.
 * [reveal] is called with the item's index before focusing an item that is not composed. For a `LazyColumn` or
 * `LazyRow` whose items are [keys], `{ virtualizer.scrollToIndex(it) }` of
 * [com.mikepenz.uisdk.compose.list.rememberVirtualizer] scrolls only as far as needed, without animation
 * (`listState.scrollToItem(it)` puts the row at the start). It is also called when Tab enters the group while the tab
 * stop is off screen (see [rovingFocusItem]). [onMove] runs after every handled keyboard move.
 */
@Composable
public fun <K : Any> rememberRovingFocus(
    keys: List<K>,
    orientation: RovingOrientation = RovingOrientation.Vertical,
    loop: Boolean = false,
    rtl: Boolean = LocalLayoutDirection.current == LayoutDirection.Rtl,
    disabled: (K) -> Boolean = { false },
    focusable: (K) -> Boolean = { true },
    remember: Boolean = true,
    preferred: K? = null,
    move: ((NavEvent, RovingMoveContext<K>) -> K?)? = null,
    onMove: ((RovingMove<K>) -> Unit)? = null,
    initial: K? = null,
    reveal: (suspend (index: Int) -> Unit)? = null,
): RovingFocusHandle<K> {
    val preferredNow by rememberUpdatedState(preferred)
    return rememberRovingFocusOf(
        keys = keys,
        orientation = orientation,
        loop = loop,
        rtl = rtl,
        disabled = disabled,
        focusable = focusable,
        remember = remember,
        move = move,
        onMove = onMove,
        initial = initial,
        reveal = reveal,
        preferred = { preferredNow },
    )
}

/** [rememberRovingFocus] with [preferred] asked for where the tab stop is worked out, not while composing. */
@Composable
internal fun <K : Any> rememberRovingFocusOf(
    keys: List<K>,
    orientation: RovingOrientation = RovingOrientation.Vertical,
    loop: Boolean = false,
    rtl: Boolean = LocalLayoutDirection.current == LayoutDirection.Rtl,
    disabled: (K) -> Boolean = { false },
    focusable: (K) -> Boolean = { true },
    remember: Boolean = true,
    preferred: () -> K?,
    move: ((NavEvent, RovingMoveContext<K>) -> K?)? = null,
    onMove: ((RovingMove<K>) -> Unit)? = null,
    initial: K? = null,
    reveal: (suspend (index: Int) -> Unit)? = null,
): RovingFocusHandle<K> {
    val keysNow by rememberUpdatedState(keys)
    val rtlNow by rememberUpdatedState(rtl)
    val preferredNow = rememberLatestRef(preferred)
    // Lambdas are held outside snapshot state: callers allocate fresh ones every recomposition (see LatestRef).
    val disabledNow = rememberLatestRef(disabled)
    val focusableNow = rememberLatestRef(focusable)
    val moveNow = rememberLatestRef(move)
    val onMoveNow = rememberLatestRef(onMove)
    val revealNow = rememberLatestRef(reveal)
    val scope = rememberCoroutineScope()
    val controller = remember(orientation, loop, remember, move != null) {
        val targets = FocusTargets<K>(scope) {
            revealNow.value?.let { r -> { key: K -> r(keysNow.indexOf(key)) } }
        }
        val state = createRovingFocus(
            items = { keysNow },
            orientation = orientation,
            loop = loop,
            rtl = { rtlNow },
            disabled = { disabledNow.value(it) },
            focusable = { focusableNow.value(it) },
            remember = remember,
            preferred = { preferredNow.value() },
            move = if (move != null) { e, c -> moveNow.value?.invoke(e, c) } else null,
            onMove = { onMoveNow.value?.invoke(it) },
            initial = initial,
        )
        targets.singleStop = SingleStop(
            stop = state::tabStop,
            candidates = { placed -> state.focusableItems().filter { it in placed } },
            disabled = { disabledNow.value(it) },
            preferred = { preferredNow.value() },
        )
        RovingFocusHandle(state = state, targets = targets, disabled = { disabledNow.value(it) })
    }
    controller.refresh()
    return controller
}

/**
 * The container of a roving group: a focus group that handles the arrow, Home and End keys per the handle's
 * orientation (consuming them) and moves focus to the target item.
 *
 * With [selection] (a `rememberSelection` result over the same keys) Shift+arrows extend the range, a plain move
 * re-anchors it, and Space toggles, Ctrl/Cmd+A selects all and Escape clears, like a file manager.
 *
 * With [selectOnFocus] (needs a [selection]; default `false` keeps focus and selection independent) selection follows
 * focus like a radio group or tab list: every arrow/Home/End move also chooses the item it lands on
 * (`SelectionReason.ListNavigation`, `ChangeSource.Keyboard`), skipping disabled or unselectable items, and nothing is
 * selected when focus merely enters the group. If a controlled owner cancels the change, focus does not move. In
 * multiple mode Shift+arrow extends the range as before.
 */
@Composable
public fun <K : Any> Modifier.rovingFocusGroup(
    handle: RovingFocusHandle<K>,
    selection: SelectionState<K>? = null,
    selectOnFocus: Boolean = false,
): Modifier {
    handle.selectionHook = selection
    handle.selectOnFocus = selectOnFocus
    return this
        .trackEntry(handle.targets)
        .focusGroup()
        .onPreviewNavKey { handle.keydown(it) }
}

/**
 * One item of a roving group: focusable only while it is the tab stop (so Tab enters the group once), takes focus on
 * press, remembers itself as the stop when focused and exposes `disabled` semantics for keys flagged disabled.
 *
 * The item keeps its place when it leaves composition (virtualized lists): its [key] stays the stop and
 * [RovingFocusHandle.focus] brings it back. Tab and Shift+Tab still enter the group then: an item on screen may
 * take focus in place of the stop (the preferred one, else the first fully visible one). With `reveal` it passes focus
 * straight on to the stop, which is revealed, without becoming the stop or running [onFocus] (an `onFocusChanged` of
 * yours does see it for that moment); without `reveal` it takes over as the stop. Nothing scrolls or takes focus until
 * then, and a request for focus on an item never reveals another.
 *
 * [onFocus] runs when focus enters the item.
 */
@Composable
public fun <K : Any> Modifier.rovingFocusItem(
    handle: RovingFocusHandle<K>,
    key: K,
    onFocus: (() -> Unit)? = null,
): Modifier = rovingFocusTarget(handle, key) { onFocus?.invoke() }

/** [rovingFocusItem] with [onFocused] told whether the item itself (`own`) or something in it took focus. */
@Composable
internal fun <K : Any> Modifier.rovingFocusTarget(
    handle: RovingFocusHandle<K>,
    key: K,
    onFocused: (own: Boolean) -> Unit,
): Modifier {
    val item = handle.itemState(key)
    return focusTargetItem(
        targets = handle.targets,
        key = key,
        tabStop = item.isStop,
        disabled = item.isDisabled,
        onFocused = { own ->
            handle.remember(key)
            onFocused(own)
        },
        onPress = { handle.focus(key) },
    )
}
