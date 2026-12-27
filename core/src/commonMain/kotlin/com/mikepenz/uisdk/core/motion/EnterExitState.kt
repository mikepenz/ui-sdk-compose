package com.mikepenz.uisdk.core.motion

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Lifecycle phase of an [EnterExitState]. */
public enum class EnterExitPhase {
    /** At rest in its normal look. */
    Rest,

    /** First frame of an entrance (`data-starting-style`). */
    Starting,

    /** Entrance transition running. */
    Entering,

    /** Exit transition running (`data-ending-style`, `inert`). */
    Exiting,

    /** The exit finished and `done` ran; the element is expected to be removed. */
    Exited,
}

/** Extra time added to the longest transition before an exit is forcibly finished, in ms. */
public val EXIT_GRACE: Duration = 50.milliseconds

/**
 * Pure model of `animateIn` / `animateOut` for one element.
 *
 * You tell it how long the element's animations run (the longest transition/animation duration plus delay, `0` when
 * nothing runs or motion is reduced); it exposes the attributes to render and when to call back:
 * - [animateIn]: [startingStyle] for one [frame], then [EnterExitPhase.Entering] until [animationsFinished] or the
 *   wait elapses; then `done` runs. A stopped entrance never calls `done`. Calling it on an exiting element eases back
 *   (no starting frame); on a resting element it replays the full entrance.
 * - [animateOut]: [endingStyle] and [inert] are set; once everything finished (or `wait + 50 ms` passed, a hard limit)
 *   `done` runs. With nothing running `done` runs synchronously and both attributes are already gone. If the element
 *   is still mounted two [frame]s later the attributes are removed again.
 * - [stop] reverses an exit (attributes removed) or abandons an entrance.
 * - A pre-existing `inert` ([initiallyInert]) is preserved.
 */
public class EnterExitState internal constructor(private val initiallyInert: Boolean = false) {
    /** Current phase. */
    public var phase: EnterExitPhase = EnterExitPhase.Rest
        private set

    private var pendingDone: (() -> Unit)? = null
    private var waitedMs: Long = 0L
    private var limitMs: Long = 0L
    private var retainedFrames: Int = 0

    /** `data-starting-style`: the first frame of an entrance. */
    public val startingStyle: Boolean get() = phase == EnterExitPhase.Starting

    /** `data-ending-style`: exiting (or finished exit still mounted). */
    public val endingStyle: Boolean get() = phase == EnterExitPhase.Exiting || phase == EnterExitPhase.Exited

    /** `inert`: set with the ending style; a pre-existing inert stays. */
    public val inert: Boolean get() = initiallyInert || endingStyle

    private var entranceWaitMs: Long = 0L

    /**
     * Plays the entrance. [wait] is the longest running transition (0 = nothing to wait for, e.g. reduced motion);
     * [done] runs once the entrance finished.
     */
    public fun animateIn(wait: Duration = Duration.ZERO, done: (() -> Unit)? = null) {
        val waitMs = wait.inWholeMilliseconds
        val wasExiting = phase == EnterExitPhase.Exiting || phase == EnterExitPhase.Exited
        pendingDone = done
        entranceWaitMs = waitMs
        waitedMs = 0L
        limitMs = waitMs + EXIT_GRACE.inWholeMilliseconds
        retainedFrames = 0
        phase = if (wasExiting) EnterExitPhase.Entering else EnterExitPhase.Starting
        if (wasExiting && waitMs <= 0L) finishEntrance()
    }

    /** One animation frame passed: ends the starting frame and counts retention frames after a finished exit. */
    public fun frame() {
        when (phase) {
            EnterExitPhase.Starting -> {
                phase = EnterExitPhase.Entering
                if (entranceWaitMs <= 0L) finishEntrance()
            }
            EnterExitPhase.Exited -> {
                retainedFrames++
                if (retainedFrames >= 2) {
                    phase = EnterExitPhase.Rest
                    retainedFrames = 0
                }
            }
            else -> Unit
        }
    }

    /** Time passed while a transition runs; at `wait + 50 ms` the wait ends (hard limit). */
    public fun elapse(ms: Long) {
        if (phase != EnterExitPhase.Entering && phase != EnterExitPhase.Exiting) return
        waitedMs += ms
        if (waitedMs >= limitMs) animationsFinished()
    }

    /** Every animation of the element and its descendants finished. */
    public fun animationsFinished() {
        when (phase) {
            EnterExitPhase.Entering -> finishEntrance()
            EnterExitPhase.Exiting -> finishExit()
            else -> Unit
        }
    }

    private fun finishEntrance() {
        phase = EnterExitPhase.Rest
        val done = pendingDone
        pendingDone = null
        done?.invoke()
    }

    private fun finishExit() {
        phase = EnterExitPhase.Exited
        retainedFrames = 0
        val done = pendingDone
        pendingDone = null
        done?.invoke()
    }

    /**
     * Plays the exit: [wait] is the longest running transition/animation including delay (0 = nothing running);
     * [done] (usually removes the element) runs when it finishes. Returns false if an exit is already running.
     */
    public fun animateOut(wait: Duration, done: () -> Unit): Boolean {
        val waitMs = wait.inWholeMilliseconds
        if (phase == EnterExitPhase.Exiting) return false
        pendingDone = done
        waitedMs = 0L
        limitMs = waitMs + EXIT_GRACE.inWholeMilliseconds
        if (waitMs <= 0L) {
            phase = EnterExitPhase.Rest
            pendingDone = null
            done()
            return true
        }
        phase = EnterExitPhase.Exiting
        return true
    }

    /** Reverses an exit (attributes removed) or abandons an entrance without calling `done`. */
    public fun stop() {
        pendingDone = null
        phase = EnterExitPhase.Rest
        retainedFrames = 0
    }

    /** The element was removed: forget everything. */
    public fun removed() {
        stop()
    }
}

/** A new [EnterExitState]; the parameters are those it documents. */
public fun createEnterExit(
    initiallyInert: Boolean = false,
): EnterExitState = EnterExitState(initiallyInert)
