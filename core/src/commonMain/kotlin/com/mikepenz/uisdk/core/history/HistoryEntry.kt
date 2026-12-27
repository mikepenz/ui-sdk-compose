package com.mikepenz.uisdk.core.history

import com.mikepenz.uisdk.core.change.ChangeSource

/** Marker shown instead of the original value of a redacted field. */
public const val REDACTED_VALUE: String = "[redacted]"

/** Default state keys recorded by [History] (ui-sdk records `value`, `checked` and `pressed`). */
public val DEFAULT_HISTORY_KEYS: Set<String> = setOf("value", "checked", "pressed")

/** Reasons whose consecutive entries are never coalesced. */
private val neverCoalesced: Set<String> = setOf("item-press", "imperative")

/**
 * One recorded change of a control's state.
 *
 * [ref] identifies the component, [label] is its human name, [key] the state key (`"value"`, `"checked"`...),
 * [value] the new and [previous] the old value. [redacted] entries (passwords, card numbers, one-time codes) cannot be
 * restored; [reverted] entries were put back by [History.undoSource].
 */
public data class HistoryEntry(
    val id: Long,
    val ref: String,
    val label: String,
    val key: String,
    val value: Any?,
    val previous: Any?,
    val source: ChangeSource,
    val reason: String,
    val redacted: Boolean = false,
    val reverted: Boolean = false,
)

/** A change to record, before it receives an id. */
public data class HistoryChange(
    val ref: String,
    val label: String,
    val key: String,
    val value: Any?,
    val previous: Any?,
    val source: ChangeSource,
    val reason: String,
    val redacted: Boolean = false,
)

/** A restoration that could not be applied: the control [ref], state [key] and the [value] that should have been set. */
public data class RestoreFailure(val ref: String, val key: String, val value: Any?)

/** Applies recorded values back to the controls (ui-sdk goes through `agent.act`). Returns `false` if refused. */
public fun interface HistoryRestorer {
    /** Sets [key] of the control [ref] to [value]. */
    public suspend fun restore(ref: String, key: String, value: Any?): Boolean
}

/**
 * Short sentence for an entry (ui-sdk `describeEntry`), e.g. `"Agent set Project name to Atlas"`. The actor is
 * `Agent`, `App` for programmatic changes, `You` for people. A redacted value is replaced by [REDACTED_VALUE]; an empty
 * label falls back to the ref.
 */
public fun describeEntry(entry: HistoryEntry): String {
    val actor = when (entry.source) {
        ChangeSource.Agent -> "Agent"
        ChangeSource.Programmatic -> "App"
        else -> "You"
    }
    val name = entry.label.ifBlank { entry.ref }
    val value = if (entry.redacted) REDACTED_VALUE else entry.value.toString()
    return "$actor set $name to $value"
}

internal fun canCoalesce(last: HistoryEntry, next: HistoryChange): Boolean =
    last.ref == next.ref &&
        last.key == next.key &&
        last.source == next.source &&
        last.reason == next.reason &&
        next.reason !in neverCoalesced &&
    !last.reverted
