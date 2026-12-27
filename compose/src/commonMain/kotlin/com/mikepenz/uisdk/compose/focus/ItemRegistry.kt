package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.mikepenz.uisdk.core.typeahead.Typeahead
import com.mikepenz.uisdk.core.typeahead.createTypeahead

/** How an [ItemRegistry] orders its items. */
public enum class ItemOrder {
    /**
     * By on-screen position: top to bottom, then left to right (a vertical menu, a menu bar, a wrapped row). The order
     * follows the layout, so items that compose lazily, conditionally or in any slot still resolve in the order the
     * user sees. Items that have not been laid out yet come last, in registration order. This is the default.
     */
    Position,

    /**
     * By registration order: the order in which the items entered composition. Cheap and layout independent, but an
     * item that appears later (a conditional entry) is placed after the existing ones, wherever it is drawn.
     */
    Composition,
}

/**
 * An immutable view of an [ItemRegistry] in item order: parallel [keys], [labels] and [disabled] lists, ready for the
 * core [Typeahead] (`type(codePoint, snapshot.labels, snapshot.indexOf(current), snapshot::isDisabled)`).
 */
public class ItemSnapshot<K : Any>(
    /** The item keys in order. */
    public val keys: List<K>,
    /** The item labels in order (same indices as [keys]). */
    public val labels: List<String>,
    /** The disabled flags in order (same indices as [keys]). */
    public val disabled: List<Boolean>,
) {
    /** Number of registered items. */
    public val size: Int get() = keys.size

    /** Index of [key], or `-1`. */
    public fun indexOf(key: K?): Int = if (key == null) -1 else keys.indexOf(key)

    /** Whether the item at [index] is disabled. */
    public fun isDisabled(index: Int): Boolean = disabled.getOrElse(index) { false }
}

/**
 * Collects the items of a slot based widget (a menu whose rows live in slot lambdas) as they compose, so that
 * typeahead and arrow keys, which work on an ordered list, can be turned into real focus requests.
 *
 * Create it with [rememberItemRegistry] and mark every item with [registeredItem]. Items register when they enter
 * composition and unregister when they leave, so lazily or conditionally composed items are always accounted for.
 * The order is defined by [ItemOrder].
 */
public class ItemRegistry<K : Any> internal constructor(
    private val targets: FocusTargets<K>,
    /** The ordering rule used by [snapshot]. */
    public val order: ItemOrder,
    /** The core typeahead buffer used by [typeahead]. */
    public val typeahead: Typeahead,
) {
    internal class Entry<K : Any>(val key: K, val seq: Long) {
        var label: String = ""
        var disabled: Boolean = false
        var focusAction: (() -> Unit)? = null
        var top: Float = Float.NaN
        var left: Float = Float.NaN
    }

    private val entries = LinkedHashMap<K, Entry<K>>()
    private var seq = 0L

    internal fun nextSeq(): Long = seq++

    internal fun register(entry: Entry<K>) {
        entries[entry.key] = entry
        targets.attach(entry.key)
    }

    internal fun unregister(entry: Entry<K>) {
        if (entries[entry.key] === entry) entries.remove(entry.key)
        targets.detach(entry.key)
    }

    internal fun requesterFor(key: K) = targets.requesterFor(key)

    internal fun onFocused(key: K, focused: Boolean) {
        if (focused) {
            targets.focusedKey = key
        } else if (targets.focusedKey == key) {
            targets.focusedKey = null
        }
    }

    /** The key of the item that holds focus now (snapshot state), or `null` when focus is elsewhere. */
    public val focusedKey: K? get() = targets.focusedKey

    private fun ordered(): List<Entry<K>> {
        val all = entries.values.toList()
        if (order == ItemOrder.Composition) return all.sortedBy { it.seq }
        return all.sortedWith(
            compareBy<Entry<K>> { it.top.isNaN() }
                .thenBy { if (it.top.isNaN()) 0f else it.top }
                .thenBy { if (it.left.isNaN()) 0f else it.left }
                .thenBy { it.seq },
        )
    }

    /** The registered items in order: keys, labels and disabled flags. Cheap; call it per key press. */
    public fun snapshot(): ItemSnapshot<K> {
        val list = ordered()
        return ItemSnapshot(list.map { it.key }, list.map { it.label }, list.map { it.disabled })
    }

    /** Whether [key] is registered (its item is composed). */
    public fun contains(key: K): Boolean = key in entries

    /**
     * Requests focus for the item [key]. Disabled items are refused unless [allowDisabled]. Returns `true` when a
     * request was issued; it is retried over the next frames until the item can take focus (see [FocusTargets]), so
     * an item that was composed in the same frame still gets it. A custom `focus` action of the item is used instead
     * when given to [registeredItem].
     */
    public fun focus(key: K, allowDisabled: Boolean = false): Boolean {
        val entry = entries[key] ?: return false
        if (entry.disabled && !allowDisabled) return false
        val action = entry.focusAction
        if (action != null) action() else targets.request(key)
        return true
    }

    /** Focuses the item at [index] of the current order ([focus] rules). `false` if out of range. */
    public fun focusIndex(index: Int, allowDisabled: Boolean = false): Boolean {
        val keys = snapshot().keys
        return keys.getOrNull(index)?.let { focus(it, allowDisabled) } ?: false
    }

    /** Focuses the first enabled item. Returns the focused key or `null`. */
    public fun focusFirst(): K? = focusStep(-1, 1, loop = false)

    /** Focuses the last enabled item. Returns the focused key or `null`. */
    public fun focusLast(): K? = focusStep(snapshot().size, -1, loop = false)

    /**
     * Moves focus [step] items (`1` next, `-1` previous) from [from] (default: the focused item; with none, forward
     * starts at the first and backward at the last), skipping disabled items. At an end it wraps when [loop], else stays.
     * Returns the key that was focused or `null`.
     */
    public fun focusRelative(step: Int, loop: Boolean = false, from: K? = focusedKey): K? {
        val snap = snapshot()
        val start = snap.indexOf(from).let { if (it >= 0) it else if (step > 0) -1 else snap.size }
        return focusStep(start, if (step >= 0) 1 else -1, loop)
    }

    private fun focusStep(start: Int, direction: Int, loop: Boolean): K? {
        val snap = snapshot()
        val n = snap.size
        if (n == 0) return null
        var i = start
        repeat(n) {
            i += direction
            if (i !in 0 until n) {
                if (!loop) return null
                i = if (direction > 0) 0 else n - 1
            }
            if (!snap.isDisabled(i)) {
                val key = snap.keys[i]
                focus(key)
                return key
            }
        }
        return null
    }

    /**
     * Feeds the typed character [codePoint] to the core [typeahead] over the registered labels and focuses the
     * matching item (disabled items are skipped by the match). [current] is the item the search continues from
     * (default: the focused one). Returns the key that was focused, or `null` when nothing matched.
     */
    public fun typeahead(codePoint: Int, current: K? = focusedKey, isComposing: Boolean = false): K? {
        val snap = snapshot()
        val index = typeahead.type(codePoint, snap.labels, snap.indexOf(current), snap::isDisabled, isComposing)
        if (index < 0) return null
        val key = snap.keys[index]
        return if (focus(key)) key else null
    }
}

/**
 * Remembers an [ItemRegistry] for items marked with [registeredItem]. [order] defines how items are ordered
 * ([ItemOrder.Position] by default); [typeahead] is the buffer used by [ItemRegistry.typeahead] (inject a clock in
 * tests with `createTypeahead(clock = ...)`).
 */
@Composable
public fun <K : Any> rememberItemRegistry(
    order: ItemOrder = ItemOrder.Position,
    typeahead: Typeahead? = null,
): ItemRegistry<K> {
    val scope = rememberCoroutineScope()
    return remember(order, typeahead) {
        ItemRegistry(FocusTargets(scope) { null }, order, typeahead ?: createTypeahead())
    }
}

/**
 * Registers this item with [registry] under [key] while it is composed, so typeahead and arrow targets can be
 * resolved to it: [label] feeds typeahead, [disabled] excludes the item from matches and [ItemRegistry.focusRelative].
 * The latest [label] and [disabled] are always used. The modifier supplies the focus requester and position the
 * registry needs, and tracks which item holds focus ([ItemRegistry.focusedKey]).
 *
 * The item must be focusable for focus requests to land: set [focusable] (adds `Modifier.focusable()`), or place the
 * modifier before a focusable one such as `clickable` (the requester attaches to the next focus target on the
 * right). Alternatively pass [focus], a custom focus action used by [ItemRegistry.focus] instead of the requester.
 * [onFocus] runs when focus enters the item.
 */
@Composable
public fun <K : Any> Modifier.registeredItem(
    registry: ItemRegistry<K>,
    key: K,
    label: String,
    disabled: Boolean = false,
    focusable: Boolean = false,
    focus: (() -> Unit)? = null,
    onFocus: (() -> Unit)? = null,
): Modifier {
    val entry = remember(registry, key) { ItemRegistry.Entry(key, registry.nextSeq()) }
    entry.label = label
    entry.disabled = disabled
    entry.focusAction = focus
    DisposableEffect(registry, entry) {
        registry.register(entry)
        onDispose { registry.unregister(entry) }
    }
    val onFocusNow by rememberUpdatedState(onFocus)
    return this
        .onGloballyPositioned {
            val bounds = it.boundsInRoot()
            entry.top = bounds.top
            entry.left = bounds.left
        }
        .focusRequester(registry.requesterFor(key))
        .onFocusChanged {
            registry.onFocused(key, it.hasFocus)
            if (it.hasFocus) onFocusNow?.invoke()
        }
        .then(if (focusable) Modifier.focusable() else Modifier)
}
