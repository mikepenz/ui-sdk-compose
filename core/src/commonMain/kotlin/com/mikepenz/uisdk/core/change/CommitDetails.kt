package com.mikepenz.uisdk.core.change

/**
 * Passed as the second argument of `onXCommit(value, details)` callbacks (ui-sdk `CommitDetails`): the interaction that
 * produced the value has ended (e.g. a slider drag released). A commit does not write state and cannot be canceled.
 */
public class CommitDetails<out R : Any>(
    public val reason: R,
    source: ChangeSource = ChangeSource.Programmatic,
) {
    /** Where the change came from. The source of an enclosing [withSource] block wins. */
    public val source: ChangeSource = ChangeContext.source ?: source

    /** The kebab-case id of [reason], like `item-press` (see [reasonId]). */
    public val reasonId: String get() = reasonId(reason)

    override fun toString(): String = "CommitDetails(reason=$reason, source=$source)"
}
