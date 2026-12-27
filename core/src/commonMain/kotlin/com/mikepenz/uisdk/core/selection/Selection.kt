package com.mikepenz.uisdk.core.selection

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.layer.ChangeReason

/** Why a selection changed (ui-sdk `item-press`, `list-navigation`, `select-all`, `escape-key`, `lasso`, `imperative`). */
public enum class SelectionReason : ChangeReason {
    ItemPress,
    ListNavigation,
    SelectAll,
    EscapeKey,
    Lasso,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/**
 * Kotlin equivalent of `createSelection`: tracks selected keys for single or multiple selection with Shift ranges
 * from an anchor, Ctrl/Cmd toggling (file manager style), select-all and clear.
 *
 * - **Controlled / uncontrolled**: pass [controlled] (a getter) to control the value, or [defaultValue] for internal
 *   state. [onValueChange] is called first with the requested value; if its [ChangeDetails] was not canceled and the
 *   state is uncontrolled, the value is written. Every mutating call returns whether the change was accepted; a
 *   no-op returns `false`.
 * - **Keys**: [order] lists all keys in list order (include unrendered keys for virtualized lists). Use
 *   [createSelectionBy] to derive it from items and a key function.
 * - **Disabled items**: [selectable] keys cannot be chosen, toggled or added to ranges or select-all. Replacing the
 *   selection can still remove them.
 * - **Toggle on press**: with [toggleOnPress] (checkbox lists) a plain press toggles the pressed key in multiple mode
 *   instead of choosing it; Shift still extends, Ctrl/Cmd still toggles. Single mode is unaffected.
 * - **Anchor/ranges**: the anchor is the last key chosen or toggled without Shift. A range keeps the selection from
 *   when the anchor was set and adds the keys between anchor and target; extending again from the same anchor replaces
 *   the range. A selection written from outside starts a fresh range.
 */
public class SelectionState<K : Any> internal constructor(
    private val order: () -> List<K>,
    private val multiple: () -> Boolean = { false },
    private val selectable: (K) -> Boolean = { true },
    private val controlled: (() -> List<K>)? = null,
    defaultValue: List<K> = emptyList(),
    private val onValueChange: ((List<K>, ChangeDetails<SelectionReason>) -> Unit)? = null,
    private val toggleOnPress: () -> Boolean = { false },
) {
    private var rejected = false
    private var internal: List<K> = defaultValue
    private var anchorKey: K? = null
    private var rangeBase: List<K> = defaultValue
    private var rangeResult: List<K> = defaultValue

    /** The selected keys (selection order: earlier picks first). */
    public val selected: List<K> get() = controlled?.invoke() ?: internal

    /** `true` when more than one key may be selected. */
    public val isMultiple: Boolean get() = multiple()

    /** `true` when a plain [press] toggles the key in multiple mode (checkbox lists); see [press]. */
    public val isToggleOnPress: Boolean get() = toggleOnPress()

    /** Whether [key] may be chosen, toggled or added to ranges (the `selectable` predicate). */
    public fun canSelect(key: K): Boolean = selectable(key)

    /** Whether [key] is selected. */
    public fun isSelected(key: K): Boolean = key in selected

    /** The anchor key of the next range, or `null`. */
    public fun anchor(): K? = anchorKey

    /** Moves the anchor and keeps the selection; `null` clears the anchor. Starts the next range from here. */
    public fun setAnchor(key: K?) {
        anchorKey = key
        rangeBase = selected
        rangeResult = rangeBase
    }

    /** Selects only [key] and starts the next range there. Returns whether the selection changed. */
    public fun choose(key: K, reason: SelectionReason = SelectionReason.ItemPress, source: ChangeSource = ChangeSource.Programmatic): Boolean {
        if (!selectable(key)) return false
        val next = listOf(key)
        val changed = write(next, reason, source)
        if (changed || selected == next) {
            anchorKey = key
            rangeBase = next
            rangeResult = next
        }
        return changed
    }

    /** Adds or removes [key] and starts the next range there. In single mode it selects or clears. */
    public fun toggle(key: K, reason: SelectionReason = SelectionReason.ItemPress, source: ChangeSource = ChangeSource.Programmatic): Boolean {
        if (!selectable(key)) return false
        val current = selected
        val next = when {
            key in current -> if (multiple()) current - key else emptyList()
            multiple() -> current + key
            else -> listOf(key)
        }
        val changed = write(next, reason, source)
        if (changed) {
            anchorKey = key
            rangeBase = next
            rangeResult = next
        }
        return changed
    }

    /**
     * Selects the keys from the anchor to [key]. [from] is used when there is no anchor yet (the key focus left);
     * with neither, [key] is the anchor. With [additive] (default) the selection from when the anchor was set is kept;
     * `false` selects only the range. In single mode this chooses [key].
     */
    public fun extend(
        key: K,
        from: K? = null,
        additive: Boolean = true,
        reason: SelectionReason = SelectionReason.ListNavigation,
        source: ChangeSource = ChangeSource.Programmatic,
    ): Boolean {
        if (!multiple()) return choose(key, reason, source)
        val keys = order()
        val targetIndex = keys.indexOf(key)
        if (targetIndex < 0) return false
        if (anchorKey == null || selected != rangeResult) {
            if (anchorKey == null) anchorKey = from ?: key
            rangeBase = selected
        }
        var anchorIndex = keys.indexOf(anchorKey)
        if (anchorIndex < 0) {
            anchorKey = key
            anchorIndex = targetIndex
        }
        val lo = minOf(anchorIndex, targetIndex)
        val hi = maxOf(anchorIndex, targetIndex)
        val base = if (additive) rangeBase else emptyList()
        val next = base + keys.subList(lo, hi + 1).filter { selectable(it) && it !in base }
        val changed = write(next, reason, source)
        if (changed || selected == next) rangeResult = next
        return changed
    }

    /**
     * Selects every selectable key in [order], or deselects them when all are selected. Does nothing in single mode.
     */
    public fun toggleAll(reason: SelectionReason = SelectionReason.SelectAll, source: ChangeSource = ChangeSource.Programmatic): Boolean {
        if (!multiple()) return false
        val keys = order().filter { selectable(it) }
        if (keys.isEmpty()) return false
        val current = selected
        val next = if (keys.all { it in current }) current.filter { it !in keys } else current + keys.filter { it !in current }
        return write(next, reason, source)
    }

    /** Clears the selection and the anchor. */
    public fun clear(reason: SelectionReason = SelectionReason.EscapeKey, source: ChangeSource = ChangeSource.Programmatic): Boolean {
        val changed = write(emptyList(), reason, source)
        if (changed) {
            anchorKey = null
            rangeBase = emptyList()
            rangeResult = emptyList()
        }
        return changed
    }

    /** Replaces the selection with [keys] as is (used by lasso, imperative changes); starts a fresh range. */
    public fun select(keys: List<K>, reason: SelectionReason = SelectionReason.Imperative, source: ChangeSource = ChangeSource.Programmatic): Boolean =
        write(if (multiple()) keys.distinct() else keys.take(1), reason, source)

    /**
     * Pointer rule: touch toggles (no Shift/Ctrl on touch); Shift extends from the anchor (multiple mode); Ctrl/Cmd
     * ([primary]) toggles; otherwise a plain press chooses, or toggles when [toggleOnPress] is on and the state is
     * multiple (checkbox lists; single mode always chooses, so a radio cannot be unchecked by clicking it).
     * [toggleOnPress] defaults to the state's own option.
     */
    public fun press(
        key: K,
        shift: Boolean = false,
        primary: Boolean = false,
        touch: Boolean = false,
        source: ChangeSource = if (touch) ChangeSource.Touch else ChangeSource.Mouse,
        toggleOnPress: Boolean = this.toggleOnPress(),
    ): Boolean = when {
        touch -> toggle(key, SelectionReason.ItemPress, source)
        shift && multiple() -> extend(key, null, true, SelectionReason.ItemPress, source)
        primary -> toggle(key, SelectionReason.ItemPress, source)
        toggleOnPress && multiple() -> toggle(key, SelectionReason.ItemPress, source)
        else -> choose(key, SelectionReason.ItemPress, source)
    }

    /**
     * Selection follows focus (radio groups, tabs): a keyboard focus move to [key] selects it with reason
     * [SelectionReason.ListNavigation] and source [ChangeSource.Keyboard]; with [shift] in multiple mode the range from
     * the anchor ([from] as fallback) is selected instead. Returns `false` when the move must not happen: [key] is not
     * selectable or the change was refused (canceled by `onValueChange`). Returns `true` when the selection changed or
     * already is as requested, so focus may move.
     */
    public fun followFocus(key: K, from: K? = null, shift: Boolean = false): Boolean {
        if (!selectable(key)) return false
        rejected = false
        if (shift && multiple()) {
            extend(key, from, true, SelectionReason.ListNavigation, ChangeSource.Keyboard)
        } else {
            choose(key, SelectionReason.ListNavigation, ChangeSource.Keyboard)
        }
        return !rejected
    }

    /**
     * Keyboard rule for a focus move: with Shift (multiple mode) extend to [key] using [from] as fallback anchor;
     * otherwise just move the anchor so the next range starts at [key].
     */
    public fun navigate(key: K, from: K? = null, shift: Boolean = false): Boolean {
        if (shift && multiple()) return extend(key, from, true, SelectionReason.ListNavigation, ChangeSource.Keyboard)
        setAnchor(key)
        return false
    }

    /**
     * Handles Space (toggle [focused]), Ctrl/Cmd+A (toggle all) and Escape (clear). Returns `true` if the key was
     * handled and should be consumed.
     */
    public fun keydown(event: NavEvent, focused: K?): Boolean {
        if (event.defaultPrevented || event.alt) return false
        return when {
            event.key == NavKey.Space && !event.primary && focused != null -> {
                toggle(focused, SelectionReason.ItemPress, ChangeSource.Keyboard)
                true
            }
            event.primary && event.isChar('a') && multiple() -> {
                toggleAll(SelectionReason.SelectAll, ChangeSource.Keyboard)
                true
            }
            event.key == NavKey.Escape && selected.isNotEmpty() -> {
                clear(SelectionReason.EscapeKey, ChangeSource.Keyboard)
                true
            }
            else -> false
        }
    }

    private fun write(next: List<K>, reason: SelectionReason, source: ChangeSource): Boolean {
        if (next == selected) return false
        val details = ChangeDetails(reason, source)
        onValueChange?.invoke(next, details)
        if (details.canceled) {
            rejected = true
            return false
        }
        if (controlled == null) internal = next
        return true
    }
}

/** Kotlin equivalent of `createSelection(...)`. */
public fun <K : Any> createSelection(
    order: () -> List<K>,
    multiple: () -> Boolean = { false },
    selectable: (K) -> Boolean = { true },
    value: (() -> List<K>)? = null,
    defaultValue: List<K> = emptyList(),
    onValueChange: ((List<K>, ChangeDetails<SelectionReason>) -> Unit)? = null,
    toggleOnPress: () -> Boolean = { false },
): SelectionState<K> = SelectionState(order, multiple, selectable, value, defaultValue, onValueChange, toggleOnPress)

/** `createSelection` for items with a key function: [order] is `items().map(key)`. */
public fun <T, K : Any> createSelectionBy(
    items: () -> List<T>,
    key: (T) -> K,
    multiple: () -> Boolean = { false },
    selectable: (K) -> Boolean = { true },
    value: (() -> List<K>)? = null,
    defaultValue: List<K> = emptyList(),
    onValueChange: ((List<K>, ChangeDetails<SelectionReason>) -> Unit)? = null,
    toggleOnPress: () -> Boolean = { false },
): SelectionState<K> = SelectionState({ items().map(key) }, multiple, selectable, value, defaultValue, onValueChange, toggleOnPress)
