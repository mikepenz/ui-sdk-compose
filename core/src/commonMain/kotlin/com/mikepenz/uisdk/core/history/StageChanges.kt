package com.mikepenz.uisdk.core.history

/** A requested change: set [key] (default `"value"`; `"checked"` for checkboxes) of the control [ref] to [value]. */
public data class StageChange(val ref: String, val value: Any?, val key: String = "value")

/** What a [StageBridge] reports about a control's current state. [redacted] fields cannot be restored. */
public data class StageRead(val value: Any?, val redacted: Boolean = false)

/** A change that was applied: the control's [before] value (`"[redacted]"` for redacted fields) and new [value]. */
public data class AppliedChange(val ref: String, val key: String, val before: Any?, val value: Any?)

/** Access to the controls that [stageChanges] previews (ui-sdk goes through the agent bridge snapshot/act). */
public interface StageBridge {
    /** Current state of [key] on [ref], or `null` when the control is missing or does not expose the key. */
    public suspend fun read(ref: String, key: String): StageRead?

    /** Sets [key] on [ref]; returns `false` when the action is unavailable or refused. */
    public suspend fun act(ref: String, key: String, value: Any?): Boolean
}

/** Result of [stageChanges]: the changes that went through and a one-shot [revert]. */
public class StagedChanges internal constructor(
    /** Changes applied successfully, in order. */
    public val applied: List<AppliedChange>,
    private val bridge: StageBridge,
    private val redactedRefs: Set<Pair<String, String>>,
) {
    private var reverted = false

    /**
     * Restores the staged controls in reverse order, even if the person edited them since the preview. Runs once; later
     * calls return an empty list. Resolves with the [applied] entries that could not be restored (redacted fields
     * always stay as staged).
     */
    public suspend fun revert(): List<AppliedChange> {
        if (reverted) return emptyList()
        reverted = true
        val failed = ArrayList<AppliedChange>()
        for (change in applied.asReversed()) {
            val restorable = (change.ref to change.key) !in redactedRefs
            if (!restorable || !bridge.act(change.ref, change.key, change.before)) failed.add(change)
        }
        return failed.asReversed()
    }
}

/**
 * Previews [changes] on live controls (ui-sdk `stageChanges`). Missing controls, unavailable setters and refused
 * actions are skipped while the rest are still attempted. A successful `act` does not prove a controlled owner accepted
 * the value; read the component state to verify.
 */
public suspend fun stageChanges(bridge: StageBridge, changes: List<StageChange>): StagedChanges {
    val applied = ArrayList<AppliedChange>()
    val redacted = HashSet<Pair<String, String>>()
    for (c in changes) {
        val read = bridge.read(c.ref, c.key) ?: continue
        if (!bridge.act(c.ref, c.key, c.value)) continue
        if (read.redacted) redacted.add(c.ref to c.key)
        applied.add(AppliedChange(c.ref, c.key, if (read.redacted) REDACTED_VALUE else read.value, c.value))
    }
    return StagedChanges(applied, bridge, redacted)
}
