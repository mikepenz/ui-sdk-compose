package com.mikepenz.uisdk.core.drag

import com.mikepenz.uisdk.core.gesture.ScheduledTask
import com.mikepenz.uisdk.core.gesture.Scheduler
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The wait [settleDraft] started. */
public class DraftSettle internal constructor(
    private val clear: () -> Unit,
    private val changed: () -> Boolean,
) {
    private var task: ScheduledTask? = null
    private var done = false

    internal fun attach(task: ScheduledTask) {
        this.task = task
    }

    /** Whether the draft was cleared or the wait stopped. */
    public val isDone: Boolean get() = done

    /** Tell it the committed value may have changed: clears the draft if it did. */
    public fun check() {
        if (!done && changed()) finish(runClear = true)
    }

    internal fun timeout() {
        finish(runClear = true)
    }

    /** Stops the wait without clearing, for when the owner is destroyed. */
    public fun stop() {
        finish(runClear = false)
    }

    internal fun finish(runClear: Boolean) {
        if (done) return
        done = true
        task?.cancel()
        if (runClear) clear()
    }
}

/**
 * Keeps a draft on screen while a value the parent controls catches up (ui-sdk `settleDraft`). Call it after committing
 * a draft with the value from [before] the commit. [clear] runs once: now when [value] already differs from [before], when the
 * owner reports the new value with [DraftSettle.check], or [timeout] later if it never arrives.
 */
public fun <T> settleDraft(
    scheduler: Scheduler,
    value: () -> T,
    before: T,
    timeout: Duration = 1.seconds,
    clear: () -> Unit,
): DraftSettle {
    val settle = DraftSettle(clear) { value() != before }
    if (value() != before) {
        settle.finish(runClear = true)
        return settle
    }
    settle.attach(scheduler.schedule(timeout.inWholeMilliseconds) { settle.timeout() })
    return settle
}
