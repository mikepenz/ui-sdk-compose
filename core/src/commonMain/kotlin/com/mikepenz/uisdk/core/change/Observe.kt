package com.mikepenz.uisdk.core.change

/**
 * One change of a component's state, as a [ChangeObserver] sees it (ui-sdk `ObservedChange`).
 *
 * @property ref identifies the control that changed; stable while it stays on screen.
 * @property component the kind of component, when the app or the component named it.
 * @property label the control's readable name, when the app or the component named it.
 * @property key the state key that changed: `value`, `checked`, `expanded`...
 * @property value the requested value. A controlled component reports before its owner passes it back.
 * @property previous the value before.
 * @property reason why it changed, the component's own reason value (see [reasonId]).
 * @property source who changed it.
 * @property redacted whether [value] and [previous] were withheld (passwords, one-time codes).
 * @property restore asks the control to take a value again, or `null` when it can't; returns whether it was accepted.
 */
public class ObservedChange(
    public val ref: String,
    public val component: String?,
    public val label: String?,
    public val key: String,
    public val value: Any?,
    public val previous: Any?,
    public val reason: Any,
    public val source: ChangeSource,
    public val redacted: Boolean = false,
    public val restore: ((Any?) -> Boolean)? = null,
) {
    /** The kebab-case id of [reason]. */
    public val reasonId: String get() = reasonId(reason)

    override fun toString(): String =
        "ObservedChange(ref=$ref, key=$key, value=$value, previous=$previous, reason=$reasonId, source=$source)"
}

/**
 * Hears every change the observed components request (ui-sdk `observe`). Canceled changes are not reported. In Compose,
 * install one with `ObserveChanges`.
 */
public fun interface ChangeObserver {
    /** A control asked for a new value. */
    public fun onChange(change: ObservedChange)

    /** The control [ref] left the screen: its [ObservedChange.restore] no longer does anything useful. */
    public fun onRemoved(ref: String) {}
}

/** A state value that wraps the value people mean, so observers report [unwrapped] and restoring can [rewrap] it. */
public interface ValueWrapper {
    /** The value to report. */
    public val unwrapped: Any?

    /** A wrapper of this kind around [value]. */
    public fun rewrap(value: Any?): Any
}
