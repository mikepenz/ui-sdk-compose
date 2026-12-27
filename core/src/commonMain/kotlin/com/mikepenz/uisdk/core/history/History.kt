package com.mikepenz.uisdk.core.history

import com.mikepenz.uisdk.core.change.ChangeSource

/**
 * Timeline of control changes, including those made by an agent (ui-sdk `createHistory`, experimental). Feed it with
 * [record]; step through it with [seek] and [undoSource]. Pure model: the DOM/agent bridge is replaced by a
 * [HistoryRestorer] and by whoever calls [record].
 *
 * @param keys state keys that are recorded; other keys are ignored.
 * @param coalesce merge consecutive changes with the same ref, key, source and reason (except `item-press` and
 * `imperative`) into one entry; the merged entry keeps the first `previous`.
 */
public class History(
    private val keys: Set<String> = DEFAULT_HISTORY_KEYS,
    private val coalesce: Boolean = true,
) {
    private val list = ArrayList<HistoryEntry>()
    private var pos = 0
    private var nextId = 1L
    private var destroyed = false
    private val listeners = ArrayList<() -> Unit>()
    private val restoring = HashSet<Pair<String, String>>()

    /** Entries from oldest to newest. */
    public fun entries(): List<HistoryEntry> = list.toList()

    /** Current position: `0` is before the first entry, `entries().size` the end. */
    public fun position(): Int = pos

    /** Calls [listener] when entries or position change; returns an unsubscribe function. */
    public fun subscribe(listener: () -> Unit): () -> Unit {
        listeners.add(listener)
        return { listeners.remove(listener) }
    }

    private fun notifyChanged() {
        listeners.toList().forEach { it() }
    }

    /**
     * Records [change]. Ignored after [destroy], for keys outside the recorded set, and for the restorations this
     * history is performing itself. Recording after seeking back drops the entries after the position (as in an editor).
     * Returns the stored entry, or `null` when ignored.
     */
    public fun record(change: HistoryChange): HistoryEntry? {
        if (destroyed || change.key !in keys || (change.ref to change.key) in restoring) return null
        while (list.size > pos) list.removeAt(list.lastIndex)
        val last = list.lastOrNull()
        val entry = if (coalesce && last != null && canCoalesce(last, change)) {
            last.copy(value = change.value, label = change.label).also { list[list.lastIndex] = it }
        } else {
            HistoryEntry(
                nextId++, change.ref, change.label, change.key, change.value, change.previous,
                change.source, change.reason, change.redacted,
            ).also { list.add(it) }
        }
        pos = list.size
        notifyChanged()
        return entry
    }

    /** Forgets all entries; control values are left as they are. */
    public fun clear() {
        list.clear()
        pos = 0
        notifyChanged()
    }

    /** Stops recording and removes all listeners. */
    public fun destroy() {
        destroyed = true
        listeners.clear()
    }

    private suspend fun restoreOne(restorer: HistoryRestorer, ref: String, key: String, value: Any?): Boolean {
        val id = ref to key
        restoring.add(id)
        return try {
            restorer.restore(ref, key, value)
        } finally {
            restoring.remove(id)
        }
    }

    /**
     * Moves to [position] (clamped), restoring recorded values one control at a time: going back restores each
     * control's earliest `previous` among the undone entries, going forward its latest `value`. Reverted entries are
     * skipped; redacted ones cannot be restored. A refused control does not stop the others. Returns the failures; if
     * restorations were attempted and none succeeded the position does not change.
     */
    public suspend fun seek(position: Int, restorer: HistoryRestorer): List<RestoreFailure> {
        val target = position.coerceIn(0, list.size)
        if (target == pos) return emptyList()
        val back = target < pos
        val range = if (back) list.subList(target, pos).asReversed() else list.subList(pos, target)
        val plan = LinkedHashMap<Pair<String, String>, HistoryEntry>()
        for (e in range) {
            if (e.reverted) continue
            // going back: keep overwriting so the earliest entry wins; forward: the latest wins.
            plan[e.ref to e.key] = e
        }
        val failures = ArrayList<RestoreFailure>()
        var ok = 0
        for ((id, e) in plan) {
            val value = if (back) e.previous else e.value
            if (e.redacted || !restoreOne(restorer, id.first, id.second, value)) {
                failures.add(RestoreFailure(id.first, id.second, if (e.redacted) REDACTED_VALUE else value))
            } else {
                ok++
            }
        }
        if (plan.isEmpty() || ok > 0) {
            pos = target
            notifyChanged()
        }
        return failures
    }

    /**
     * Removes the effect of [source]: each affected control returns to its latest value from other sources, or to its
     * starting value when there is none (later edits by others stay). Restored entries stay in the list marked
     * `reverted`, and [seek] skips them. Entries whose control could not be restored stay applied.
     */
    public suspend fun undoSource(source: ChangeSource, restorer: HistoryRestorer): List<RestoreFailure> {
        val applied = list.subList(0, pos)
        val affected = applied.filter { it.source == source && !it.reverted }.map { it.ref to it.key }.distinct()
        val failures = ArrayList<RestoreFailure>()
        var changedAny = false
        for ((ref, key) in affected) {
            val forControl = applied.filter { it.ref == ref && it.key == key }
            val others = forControl.lastOrNull { it.source != source && !it.reverted }
            val target = if (others != null) others.value else forControl.first().previous
            val redacted = forControl.any { it.source == source && !it.reverted && it.redacted }
            if (redacted || !restoreOne(restorer, ref, key, target)) {
                failures.add(RestoreFailure(ref, key, if (redacted) REDACTED_VALUE else target))
            } else {
                for (i in list.indices) {
                    val e = list[i]
                    if (i < pos && e.ref == ref && e.key == key && e.source == source && !e.reverted) {
                        list[i] = e.copy(reverted = true)
                    }
                }
                changedAny = true
            }
        }
        if (changedAny) notifyChanged()
        return failures
    }
}
