package com.mikepenz.uisdk.core.change

/** What [Controllable.request] did with a new value. */
public enum class ChangeResult {
    /** The new value equals the current one: the callback did not run. */
    Unchanged,

    /** The callback canceled the change: nothing was written and nothing is asked of the owner. */
    Refused,

    /** The value was written, or, for controlled state, the owner was asked for it. */
    Requested,
}

/**
 * Holder for a value that is either *controlled* (the owner passes it in via [sync] and decides what happens on
 * change) or *uncontrolled* (this holder owns it, seeded once from `defaultValue`).
 *
 * Mirrors ui-sdk's controlled/uncontrolled semantics: [change] calls [onChange] first; for uncontrolled state an
 * un-canceled change is then written, for controlled state the holder does **not** write (the owner passes the new value
 * back through [sync]); a `cancel()` there only makes [change] report that the change was refused. Keep a holder either
 * controlled or uncontrolled for its lifetime.
 *
 * @param T value type.
 * @param R change reason type (see [ChangeDetails]).
 * @param initialValue the seed: the `defaultValue` when uncontrolled, or the controlled value when [controlled].
 * @param onChange callback invoked with the new value and [ChangeDetails] before any write.
 * @param sourceResolver supplies the [ChangeSource] when [change] is not given one.
 * @param controlled whether the value is owned by the caller from the start.
 */
public class Controllable<T, R : Any>(
    initialValue: T,
    public var onChange: ((T, ChangeDetails<R>) -> Unit)? = null,
    public var sourceResolver: () -> ChangeSource = { ChangeSource.Programmatic },
    controlled: Boolean = false,
) {
    /** The current value (the last synced value when controlled). */
    public var value: T = initialValue
        private set

    /** Whether the value is currently owned by the caller. */
    public var isControlled: Boolean = controlled
        private set

    /**
     * Runs after a change was accepted or, for controlled state, requested and not canceled, with the new value, the one
     * before and its details. Bindings use it to report changes to observers.
     */
    public var onAccepted: ((T, T, ChangeDetails<R>) -> Unit)? = null

    /** Marks the value as controlled and takes [controlledValue] as the current value. */
    public fun sync(controlledValue: T) {
        isControlled = true
        value = controlledValue
    }

    /** Hands ownership back to the holder (uncontrolled), keeping the current value. */
    public fun release() {
        isControlled = false
    }

    /** Updates the stored value silently, without calling [onChange] (ui-sdk `store.set`). */
    public fun set(newValue: T) {
        value = newValue
    }

    /**
     * Requests a change to [newValue] and says what happened: [ChangeResult.Unchanged] when it equals the current value
     * (the callback does not run), [ChangeResult.Refused] when the callback canceled it, else [ChangeResult.Requested].
     * For controlled state the value is never written: the owner must pass the new value back.
     */
    // region link-switch-core
    public fun request(newValue: T, reason: R, source: ChangeSource = sourceResolver()): ChangeResult {
        if (newValue == value) return ChangeResult.Unchanged
        val previous = value
        val details = ChangeDetails(reason, source)
        onChange?.invoke(newValue, details)
        if (details.canceled) return ChangeResult.Refused
        if (!isControlled) value = newValue
        onAccepted?.invoke(newValue, previous, details)
        return ChangeResult.Requested
    }
    // endregion link-switch-core

    /**
     * [request] as a yes or no (ui-sdk `change`): `false` when the value was already [newValue] or the callback canceled
     * the change, controlled or not.
     */
    public fun change(newValue: T, reason: R, source: ChangeSource = sourceResolver()): Boolean =
        request(newValue, reason, source) == ChangeResult.Requested
}
