package com.mikepenz.uisdk.core.focus

/** Which arrow keys move focus in a roving group (ui-sdk `orientation`). */
public enum class RovingOrientation { Horizontal, Vertical, Both }

/** The result of a handled move: the key now holding focus, the key it left and whether Shift was held. */
public class RovingMove<K>(public val key: K, public val from: K?, public val shift: Boolean)

/** Input of a custom [RovingFocusState] `move` function: the focused key, the focusable items in order and RTL. */
public class RovingMoveContext<K>(public val from: K?, public val items: List<K>, public val rtl: Boolean)

/**
 * Pure key -> next item rule of `createRovingFocus`.
 *
 * [items] are the focusable items in document order. Disabled items are *not* skipped here: arrows still reach them
 * (the group only prefers enabled items for the Tab stop). Returns `null` when [event] is not a movement key for the
 * given [orientation] (or carries Alt/Ctrl/Cmd). At an end without [loop] the result is [from] itself: the key is
 * handled, focus stays. Left/Right swap in [rtl]. When [from] is not part of [items] forward keys land on the first
 * item and backward keys on the last.
 */
public fun <K> rovingTarget(
    items: List<K>,
    from: K?,
    event: NavEvent,
    orientation: RovingOrientation = RovingOrientation.Vertical,
    loop: Boolean = false,
    rtl: Boolean = false,
): K? {
    if (items.isEmpty() || event.alt || event.primary) return null
    val fromIndex = if (from == null) -1 else items.indexOf(from)
    val step = when (event.key) {
        NavKey.Home -> return items.first()
        NavKey.End -> return items.last()
        NavKey.ArrowDown -> if (orientation == RovingOrientation.Horizontal) return null else 1
        NavKey.ArrowUp -> if (orientation == RovingOrientation.Horizontal) return null else -1
        NavKey.ArrowRight -> if (orientation == RovingOrientation.Vertical) return null else if (rtl) -1 else 1
        NavKey.ArrowLeft -> if (orientation == RovingOrientation.Vertical) return null else if (rtl) 1 else -1
        else -> return null
    }
    if (fromIndex < 0) return if (step > 0) items.first() else items.last()
    val next = fromIndex + step
    return when {
        next in items.indices -> items[next]
        loop -> if (step > 0) items.first() else items.last()
        else -> items[fromIndex]
    }
}

/**
 * Kotlin equivalent of `createRovingFocus`: a group has exactly one tab stop and arrow keys move it.
 *
 * - [items] lists the item keys in document order; [focusable] drops items that cannot take focus now (they are never
 *   candidates); [disabled] items can be reached by arrows but are not preferred for the tab stop (if every item is
 *   disabled one still gets it).
 * - With [remember] (default) the last focused item keeps the stop; with `remember = false` the [preferred] item
 *   (e.g. the selected tab) does and [remember] calls are ignored.
 * - [move] replaces the default arrow/Home/End/wrap rules (see [spatialMove]); Alt presses
 *   never reach it. [onMove] runs after every handled keyboard move.
 */
public class RovingFocusState<K : Any> internal constructor(
    private val items: () -> List<K>,
    private val orientation: RovingOrientation = RovingOrientation.Vertical,
    private val loop: Boolean = false,
    private val rtl: () -> Boolean = { false },
    private val disabled: (K) -> Boolean = { false },
    private val focusable: (K) -> Boolean = { true },
    private val remember: Boolean = true,
    private val preferred: () -> K? = { null },
    private val move: ((NavEvent, RovingMoveContext<K>) -> K?)? = null,
    private val onMove: ((RovingMove<K>) -> Unit)? = null,
    initial: K? = null,
) {
    private var stored: K? = initial

    /** The remembered (last focused) key, regardless of [remember]; `null` until focus entered the group. */
    public val current: K? get() = stored

    /** The focusable items in document order (`roving.items()`). */
    public fun focusableItems(): List<K> = items().filter(focusable)

    /** The key holding the single Tab stop right now, or `null` if the group has no focusable item. */
    public fun tabStop(): K? {
        val list = focusableItems()
        if (list.isEmpty()) return null
        val s = stored
        if (remember && s != null && s in list) return s
        return stopFor(list) ?: list.firstOrNull { !disabled(it) } ?: list.first()
    }

    /** The key the stop would move to if [preferred] is focusable, else `null` (`stopFor(preferred)`). */
    public fun stopFor(list: List<K> = focusableItems()): K? {
        val p = preferred() ?: return null
        return if (p in list) p else null
    }

    /** `tabindex` of [key]: `0` for the single tab stop, `-1` otherwise. */
    public fun tabIndex(key: K): Int = if (key == tabStop()) 0 else -1

    /** Handles a key press moving from [from] (default: the tab stop); returns the [RovingMove] or `null` when not handled. */
    public fun keydown(event: NavEvent, from: K? = null): RovingMove<K>? {
        val result = peek(event, from) ?: return null
        return commit(result)
    }

    /**
     * Resolves the move [event] would make from [from] (default: the tab stop) **without** applying it: the tab stop,
     * [current] and `onMove` stay untouched, so the caller can veto the move (e.g. a controlled selection that refuses
     * the change) and only then [commit] it. Returns `null` when the key is not a movement key.
     *
     * Items for which [skip] answers `true` are not candidates (they are skipped by arrows, Home and End), except
     * [from] itself, which stays in place so the move has an origin. Use it to step over disabled radios.
     */
    public fun peek(event: NavEvent, from: K? = null, skip: (K) -> Boolean = { false }): RovingMove<K>? {
        if (event.defaultPrevented || event.alt) return null
        val origin = from ?: tabStop()
        val list = focusableItems().filter { it == origin || !skip(it) }
        val target = if (move != null) {
            move.invoke(event, RovingMoveContext(origin, list, rtl()))
        } else {
            rovingTarget(list, origin, event, orientation, loop, rtl())
        } ?: return null
        return RovingMove(target, origin, event.shift)
    }

    /** Applies a move returned by [peek]: stores its key as the stop and runs `onMove`. Returns [move]. */
    public fun commit(move: RovingMove<K>): RovingMove<K> {
        stored = move.key
        onMove?.invoke(move)
        return move
    }

    /**
     * Focuses [key] (or the tab stop / first item without a key) and records it; may be called before the item exists.
     * Returns the key that was focused.
     */
    public fun focus(key: K? = null): K? {
        val target = key ?: tabStop() ?: focusableItems().firstOrNull()
        if (target != null) stored = target
        return target
    }

    /** Moves the tab stop without moving focus (ignored when the group was created with `remember = false`). */
    public fun remember(key: K) {
        if (remember) stored = key
    }

    /** Re-applies the stop rules: drops the remembered key if it is no longer a focusable item. */
    public fun check() {
        val s = stored ?: return
        if (s !in focusableItems()) stored = null
    }
}

/** Kotlin equivalent of `createRovingFocus(...)`. */
public fun <K : Any> createRovingFocus(
    items: () -> List<K>,
    orientation: RovingOrientation = RovingOrientation.Vertical,
    loop: Boolean = false,
    rtl: () -> Boolean = { false },
    disabled: (K) -> Boolean = { false },
    focusable: (K) -> Boolean = { true },
    remember: Boolean = true,
    preferred: () -> K? = { null },
    move: ((NavEvent, RovingMoveContext<K>) -> K?)? = null,
    onMove: ((RovingMove<K>) -> Unit)? = null,
    initial: K? = null,
): RovingFocusState<K> =
    RovingFocusState(items, orientation, loop, rtl, disabled, focusable, remember, preferred, move, onMove, initial)
