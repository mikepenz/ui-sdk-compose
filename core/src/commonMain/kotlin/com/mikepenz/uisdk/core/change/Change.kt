package com.mikepenz.uisdk.core.change

/**
 * Reports value changes on a [Controllable] (ui-sdk `createChange` result). Invoke it as `change(value, reason)`.
 */
public class Change<T, R : Any>(
    private val controllable: Controllable<T, R>,
    private val sourceResolver: (() -> ChangeSource)? = null,
) {
    /** See [Controllable.change]; [source] defaults to the resolver passed to [createChange]. */
    public operator fun invoke(value: T, reason: R, source: ChangeSource? = null): Boolean =
        controllable.change(value, reason, source ?: sourceResolver?.invoke() ?: controllable.sourceResolver())
}

/**
 * Creates a [Change] function bound to [controllable] (ui-sdk `createChange`). The optional [sourceResolver] supplies
 * the [ChangeSource] for changes that do not name one, e.g. `{ ChangeSource.Programmatic }`.
 */
public fun <T, R : Any> createChange(
    controllable: Controllable<T, R>,
    sourceResolver: (() -> ChangeSource)? = null,
): Change<T, R> = Change(controllable, sourceResolver)

/**
 * Reports the end of an interaction (ui-sdk `createCommit` result). Commits never write state and cannot be canceled.
 */
public class Commit<T, R : Any>(
    /** Callback receiving the committed value; may be replaced to track the latest lambda. */
    public var onCommit: ((T, CommitDetails<R>) -> Unit)?,
    private val sourceResolver: () -> ChangeSource = { ChangeSource.Programmatic },
) {
    /** Calls [onCommit] with [value] and [CommitDetails] built from [reason] and [source]. */
    public operator fun invoke(value: T, reason: R, source: ChangeSource? = null) {
        onCommit?.invoke(value, CommitDetails(reason, source ?: sourceResolver()))
    }
}

/** Creates a [Commit] reporting to [onCommit] (ui-sdk `createCommit`). */
public fun <T, R : Any> createCommit(
    onCommit: ((T, CommitDetails<R>) -> Unit)?,
    sourceResolver: () -> ChangeSource = { ChangeSource.Programmatic },
): Commit<T, R> = Commit(onCommit, sourceResolver)

/**
 * Calls [callback] with fresh [ChangeDetails] (ui-sdk `dispatch`, no arguments). Returns `true` when the callback
 * canceled the action; use it for actions that are not state, such as deletion.
 */
public fun <R : Any> dispatch(
    callback: ((ChangeDetails<R>) -> Unit)?,
    reason: R,
    source: ChangeSource = ChangeSource.Programmatic,
): Boolean {
    val details = ChangeDetails(reason, source)
    callback?.invoke(details)
    return details.canceled
}

/** Like the no-argument [dispatch], passing [arg] as the callback's first argument. */
public fun <A, R : Any> dispatch(
    callback: ((A, ChangeDetails<R>) -> Unit)?,
    arg: A,
    reason: R,
    source: ChangeSource = ChangeSource.Programmatic,
): Boolean {
    val details = ChangeDetails(reason, source)
    callback?.invoke(arg, details)
    return details.canceled
}
