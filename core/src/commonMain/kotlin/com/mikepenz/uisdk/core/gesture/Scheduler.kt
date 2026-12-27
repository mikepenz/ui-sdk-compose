package com.mikepenz.uisdk.core.gesture

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

/** A scheduled piece of work that can be canceled before it runs. */
public fun interface ScheduledTask {
    /** Prevents the task from running if it hasn't yet. Safe to call repeatedly. */
    public fun cancel()
}

/**
 * The injected clock and timer used by every time based behavior (hover delays, hold and repeat, draft settling),
 * so they stay deterministic and testable. Use [ManualScheduler] in tests and [CoroutineScheduler] in apps.
 */
public interface Scheduler {
    /** A monotonic clock reading in milliseconds. */
    public fun nowMillis(): Long

    /** Runs [task] once, [delayMillis] from now. */
    public fun schedule(delayMillis: Long, task: () -> Unit): ScheduledTask
}

/** A [Scheduler] driven by hand: time only moves when [advanceBy] is called. */
public class ManualScheduler : Scheduler {
    private class Entry(val at: Long, val order: Long, val task: () -> Unit) {
        var canceled = false
    }

    private val entries = mutableListOf<Entry>()
    private var counter = 0L
    private var now = 0L

    override fun nowMillis(): Long = now

    override fun schedule(delayMillis: Long, task: () -> Unit): ScheduledTask {
        val entry = Entry(now + maxOf(0L, delayMillis), counter++, task)
        entries += entry
        return ScheduledTask { entry.canceled = true; entries.remove(entry) }
    }

    /** How many tasks are still waiting. */
    public val pendingCount: Int get() = entries.count { !it.canceled }

    /** Moves the clock forward by [millis], running every task that comes due, in order, including ones they schedule. */
    public fun advanceBy(millis: Long) {
        val target = now + millis
        while (true) {
            val next = entries.filter { !it.canceled && it.at <= target }.minWithOrNull(compareBy({ it.at }, { it.order })) ?: break
            entries.remove(next)
            now = maxOf(now, next.at)
            next.task()
        }
        now = target
    }
}

/** A [Scheduler] backed by coroutines on [scope] and a monotonic time source. */
public class CoroutineScheduler(private val scope: CoroutineScope) : Scheduler {
    private val origin = TimeSource.Monotonic.markNow()

    override fun nowMillis(): Long = origin.elapsedNow().inWholeMilliseconds

    override fun schedule(delayMillis: Long, task: () -> Unit): ScheduledTask {
        val job: Job = scope.launch {
            delay(delayMillis)
            task()
        }
        return ScheduledTask { job.cancel() }
    }
}

/** A keyboard event reduced to what the behaviors need, using DOM style `key` names (`"ArrowUp"`, `"Escape"`, `" "`). */
public data class KeyInput(
    val key: String,
    val shift: Boolean = false,
    val alt: Boolean = false,
    val ctrl: Boolean = false,
    val meta: Boolean = false,
    val isComposing: Boolean = false,
    val repeat: Boolean = false,
) {
    /** Whether Alt, Control or Meta is held, which leaves a key to the app. */
    val hasShortcutModifier: Boolean get() = alt || ctrl || meta

    /** Whether this is Space or Enter, the activation keys. */
    val isActivation: Boolean get() = key == " " || key == "Enter"
}

/** The kind of pointer behind an interaction. */
public enum class PointerKind { Mouse, Touch, Pen }
