package com.mikepenz.uisdk.core.history

import com.mikepenz.uisdk.core.change.ChangeObserver
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.ObservedChange

/**
 * A [History] that records by itself and can put values back: install it as the [ChangeObserver] (in Compose,
 * `ObserveChanges(recorder) { ... }`) and call [undo], [redo] or [undoSource] (ui-sdk `createHistory`).
 *
 * Only controls that report a [ObservedChange.restore] and are still on screen can be restored; others come back as
 * [RestoreFailure]s.
 */
public class HistoryRecorder(
    /** The timeline this recorder feeds. */
    public val history: History = History(),
) : ChangeObserver, HistoryRestorer {
    private val restorers = HashMap<String, MutableMap<String, (Any?) -> Boolean>>()

    override fun onChange(change: ObservedChange) {
        val restore = change.restore
        if (restore != null) restorers.getOrPut(change.ref) { HashMap() }[change.key] = restore
        history.record(
            HistoryChange(
                ref = change.ref,
                label = change.label.orEmpty(),
                key = change.key,
                value = change.value,
                previous = change.previous,
                source = change.source,
                reason = change.reasonId,
                redacted = change.redacted,
            ),
        )
    }

    override fun onRemoved(ref: String) {
        restorers.remove(ref)
    }

    override suspend fun restore(ref: String, key: String, value: Any?): Boolean = restorers[ref]?.get(key)?.invoke(value) ?: false

    /** Goes one entry back. */
    public suspend fun undo(): List<RestoreFailure> = history.seek(history.position() - 1, this)

    /** Goes one entry forward. */
    public suspend fun redo(): List<RestoreFailure> = history.seek(history.position() + 1, this)

    /** Removes the effect of everything [source] changed, for example [ChangeSource.Agent]. */
    public suspend fun undoSource(source: ChangeSource): List<RestoreFailure> = history.undoSource(source, this)
}
