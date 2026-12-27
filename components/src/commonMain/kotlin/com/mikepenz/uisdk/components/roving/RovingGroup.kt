package com.mikepenz.uisdk.components.roving

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.change.rememberControllable
import com.mikepenz.uisdk.compose.focus.RovingFocusHandle
import com.mikepenz.uisdk.compose.focus.rememberRovingFocus
import com.mikepenz.uisdk.compose.focus.rovingFocusGroup
import com.mikepenz.uisdk.compose.focus.rovingFocusItem
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ValueWrapper
import com.mikepenz.uisdk.core.focus.RovingMove
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.focus.rovingTarget
import kotlinx.coroutines.launch

/**
 * A roving focus group whose items register themselves (parts declared inside a content lambda cannot be listed up
 * front): [registry] knows the items in document order, [handle] is the `rememberRovingFocus` binding over them.
 */
@Stable
internal class RovingGroup(val registry: ItemRegistry, val handle: RovingFocusHandle<Any>, val orientation: RovingOrientation) {
    /** Index of [token] in document order, or `-1`. */
    fun indexOf(token: Any): Int = registry.ordered().indexOfFirst { it.token === token }

    /** Whether the tab stop is an item that hosts its own focus target ([rovingHostedItem]). */
    fun fieldHoldsStop(): Boolean = handle.state.tabStop()?.let { registry.entryOf(it) }?.focusSelf != null

    /** Focuses the item [entry] (making it the tab stop). */
    fun focus(entry: ItemEntry?) {
        val target = handle.focus(entry?.token)
        if (target != null) registry.entryOf(target)?.focusSelf?.invoke()
    }
}

/**
 * Creates a [RovingGroup].
 *
 * - [preferredBy] picks the preferred entry from the items in document order (first pressed toggle...).
 * - [preferredValue]: the value of the item that holds the tab stop when no item was focused yet (selected tab, checked
 *   radio); with `remember = false` it always does.
 * - Items flagged `disabled` stay reachable by arrows and are not preferred for the tab stop; items flagged
 *   not `focusable` are skipped completely.
 * - [onMove] runs after every handled arrow/Home/End move with the entry now focused.
 * - Fields (items with `keepKey`) keep the keys that belong to their caret.
 */
@Composable
internal fun rememberRovingGroup(
    orientation: RovingOrientation,
    loop: Boolean,
    remember: Boolean = true,
    preferredValue: Any? = null,
    preferredBy: ((List<ItemEntry>) -> ItemEntry?)? = null,
    rtl: Boolean = LocalLayoutDirection.current == LayoutDirection.Rtl,
    onMove: ((RovingMove<Any>, ItemEntry?) -> Unit)? = null,
): RovingGroup {
    val orientationNow by rememberUpdatedState(orientation)
    val rtlNow by rememberUpdatedState(rtl)
    val moveNow by rememberUpdatedState(onMove)
    val registry = remember {
        ItemRegistry(
            axis = {
                when (orientationNow) {
                    RovingOrientation.Horizontal -> OrderAxis.Horizontal
                    RovingOrientation.Vertical -> OrderAxis.Vertical
                    RovingOrientation.Both -> OrderAxis.Rows
                }
            },
            rtl = { rtlNow },
        )
    }
    val tokens = registry.ordered().map { it.token }
    val controller = rememberRovingFocus(
        keys = tokens,
        orientation = orientation,
        loop = loop,
        rtl = rtl,
        disabled = { registry.entryOf(it)?.disabled == true },
        focusable = { registry.entryOf(it)?.focusable != false },
        remember = remember,
        preferred = registry.tokenOfValue(preferredValue) ?: preferredBy?.invoke(registry.ordered())?.token,
        move = { event, ctx ->
            val keep = registry.entryOf(ctx.from ?: return@rememberRovingFocus rovingTarget(ctx.items, null, event, orientation, loop, ctx.rtl))
                ?.keepKey?.invoke(event) == true
            if (keep) null else rovingTarget(ctx.items, ctx.from, event, orientation, loop, ctx.rtl)
        },
        onMove = { m ->
            val entry = registry.entryOf(m.key)
            val order = registry.ordered().map { it.token }
            val forward = m.from == null || order.indexOf(m.key) >= order.indexOf(m.from)
            entry?.entered?.invoke(forward)
            entry?.focusSelf?.invoke()
            moveNow?.invoke(m, entry)
        },
    )
    return remember(registry, controller) { RovingGroup(registry, controller, orientation) }
}

/** The container of a [RovingGroup]: a focus group that handles arrows, Home and End. */
@Composable
internal fun Modifier.rovingGroup(group: RovingGroup): Modifier = rovingFocusGroup(group.handle)

/**
 * One item of a [RovingGroup]: registers [entry], reports its layout position (document order) and takes part in
 * the roving tab stop unless the entry is not focusable. [onFocus] runs when focus enters the item.
 */
@Composable
internal fun Modifier.rovingItem(group: RovingGroup, entry: ItemEntry, onFocus: (() -> Unit)? = null): Modifier {
    DisposableEffect(group.registry, entry) {
        group.registry.register(entry)
        onDispose { group.registry.unregister(entry) }
    }
    val placed = this.onGloballyPositioned { group.registry.placed(entry, it.boundsInRoot()) }
    if (!entry.focusable) return placed
    // A field hosts its own focus target, which the controller does not see: it would take that stop to be off screen
    // and let this item stand in for it. Farther focus properties win, so this overrides the item's own.
    return placed
        .focusProperties { if (group.fieldHoldsStop()) canFocus = false }
        .rovingFocusItem(group.handle, entry.token, onFocus)
}

/** Remembers an [ItemEntry] holding [value] (kept current each composition). */
@Composable
internal fun rememberEntry(value: Any?, disabled: Boolean = false, focusable: Boolean = true): ItemEntry {
    val entry = remember { ItemEntry() }
    entry.value = value
    entry.disabled = disabled
    entry.focusable = focusable
    return entry
}

/** A controlled/uncontrolled value that may itself be `null` ("nothing chosen"); [controlled] says who owns it. */
internal data class Opt<T>(val value: T?) : ValueWrapper {
    override val unwrapped: Any? get() = value

    @Suppress("UNCHECKED_CAST")
    override fun rewrap(value: Any?): Any = Opt(value as T?)
}

/** Controllable `T?` where an explicit `null` is a legitimate controlled value ([Controlled]). */
@Composable
internal fun <T : Any, R : Any> rememberOptionalControllable(
    value: Controlled<T?>?,
    defaultValue: T?,
    onChange: ((T?, ChangeDetails<R>) -> Unit)?,
): ControllableState<Opt<T>, R> = rememberControllable(
    value = value?.let { Opt(it.value) },
    defaultValue = Opt(defaultValue),
    onChange = onChange?.let { cb -> { v: Opt<T>, d: ChangeDetails<R> -> cb(v.value, d) } },
)

/**
 * An item that hosts its own focus target (a text field, a number input): instead of adding a second `focusable`,
 * the returned modifier gives the hosted target a focus requester, makes it focusable only while it is the group's
 * tab stop (or being moved to) and reports focus to the group. Apply it to the element **before** its own focus logic,
 * i.e. pass it as the `modifier` of the text field.
 */
@Composable
internal fun Modifier.rovingHostedItem(group: RovingGroup, entry: ItemEntry, onFocus: (() -> Unit)? = null): Modifier {
    DisposableEffect(group.registry, entry) {
        group.registry.register(entry)
        onDispose {
            group.registry.unregister(entry)
            entry.focusSelf = null
        }
    }
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val onFocusNow by rememberUpdatedState(onFocus)
    entry.focusSelf = {
        moving = true
        scope.launch {
            try {
                repeat(FOCUS_FRAMES) {
                    withFrameNanos { }
                    if (focused) return@launch
                    try {
                        requester.requestFocus()
                    } catch (_: IllegalStateException) {
                        // not attached or not focusable yet: retry next frame
                    }
                }
            } finally {
                moving = false
            }
        }
    }
    val allowed = entry.focusable && (group.handle.tabStop == entry.token || moving || focused)
    return this
        .onGloballyPositioned { group.registry.placed(entry, it.boundsInRoot()) }
        .pointerInput(entry) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (entry.focusable) entry.focusSelf?.invoke()
            }
        }
        .focusRequester(requester)
        .focusProperties { canFocus = allowed }
        .onFocusChanged {
            focused = it.isFocused
            if (it.isFocused) {
                group.handle.remember(entry.token)
                onFocusNow?.invoke()
            }
        }
        .semantics { if (entry.disabled) disabled() }
}

private const val FOCUS_FRAMES = 12
