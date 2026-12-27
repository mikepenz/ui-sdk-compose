package com.mikepenz.uisdk.components.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds

/**
 * How long a controlled text, number, date, code or token field waits for its owner to answer a typed value before it
 * takes the silence for a refusal and writes the owner's value back. The wait is what an owner that answers late has, such
 * as one whose value goes through a flow, and counts from the last key or the last answer heard. It only runs while a
 * reported value is unanswered: an owner that answers in the callback never waits, and `details.cancel()` or a different
 * value refuses at once.
 *
 * [Duration.INFINITE] never takes silence for a refusal, so late answers cannot cost typed text however long they take; an
 * owner then has to refuse with `details.cancel()` or by passing another value. [Duration.ZERO] gives an owner two frames,
 * as does a change made by an agent, so that its caller learns at once whether the value took.
 *
 * ```
 * CompositionLocalProvider(LocalOwnerAnswerTimeout provides 3.seconds) { AccountForm() }
 * ```
 */
public val LocalOwnerAnswerTimeout: ProvidableCompositionLocal<Duration> = compositionLocalOf { 500.milliseconds }

/** The reports remembered for an owner that never answers. */
private const val UNANSWERED_MAX = 1000

/**
 * For a control of your own that shows what is typed before its owner answers: tells the owner's own changes from late
 * echoes of what the control reported. An owner can answer several keys behind (its value was read before the last key,
 * or comes through a flow), and writing such an answer back would drop the keys typed since.
 *
 * A value the control reported is left alone when it comes back ([takes]). Any other new value is the owner's and wins.
 * An owner that has not answered [LocalOwnerAnswerTimeout] after the last report has refused it: [Settle] writes its value
 * back.
 *
 * Wiring, with `val echo = remember { ControlledEcho<String>() }` next to the state the control shows:
 *
 * 1. after the user changed what is shown, and the callback did not cancel: `echo.report(next)`;
 * 2. in a `SideEffect`, while controlled: `if (echo.takes(value, shown, restore = false))` show `value`;
 *    while uncontrolled: `echo.release()`;
 * 3. once in the composition: `echo.Settle { owner -> ... }`, showing `owner` if the control holds something else.
 *
 * The shipped text, number, date, code and token fields are built on it.
 */
@Stable
public class ControlledEcho<T> {
    private val unanswered = ArrayDeque<T>()
    private var owner: Any? = Unknown

    /** Counts the answers heard: each gives a slow owner its whole wait again. */
    private var answers = 0

    /** Whether the last report was an agent's, which is told within two frames whether it took. */
    private var byAgent = false

    /** Counts the reports: a new one restarts the wait of [Settle]. */
    private var reports by mutableIntStateOf(0)

    /** The owner was asked for [value] (and did not cancel). */
    public fun report(value: T) {
        unanswered.addLast(value)
        if (unanswered.size > UNANSWERED_MAX) unanswered.removeFirst()
        // What a ChangeDetails made now would report.
        byAgent = ChangeDetails(Unit, ChangeSource.Keyboard).source == ChangeSource.Agent
        reports++
    }

    /** The owner does not control the value (any more). */
    public fun release() {
        owner = Unknown
        unanswered.clear()
    }

    /**
     * Called with the owner's [value] while the control holds [current]: whether [value] has to be written. With
     * [restore], a control that drifted from an unchanged value without having reported anything is written too.
     */
    public fun takes(value: T, current: T, restore: Boolean): Boolean {
        val changed = owner == Unknown || owner != value
        owner = value
        if (value == current) {
            // An owner still holding its old value, which the control has returned to, has not said anything.
            if (changed) answered(value)
            return false
        }
        if (!changed) return restore && unanswered.isEmpty()
        if (answered(value)) return false
        unanswered.clear()
        return true
    }

    private fun answered(value: T): Boolean {
        val index = unanswered.indexOf(value)
        if (index < 0) return false
        repeat(index + 1) { unanswered.removeFirst() }
        answers++
        return true
    }

    /**
     * Once the owner has answered everything reported, or has been silent for [LocalOwnerAnswerTimeout] (at least two
     * frames), hands its value to [write], which puts it into the control if it differs.
     */
    @Composable
    public fun Settle(write: (T) -> Unit) {
        val latest by rememberUpdatedState(write)
        val timeout by rememberUpdatedState(LocalOwnerAnswerTimeout.current)
        val pending = reports
        LaunchedEffect(pending) {
            if (pending == 0) return@LaunchedEffect
            // Let the owner recompose with its answer first.
            var since = withFrameNanos { it }
            var now = withFrameNanos { it }
            var heard = answers
            // A report made since has its own wait.
            while (reports == pending && unanswered.isNotEmpty()) {
                if (heard != answers) {
                    heard = answers
                    since = now
                }
                val wait = if (byAgent) Duration.ZERO else timeout
                if (wait.isInfinite()) return@LaunchedEffect
                if ((now - since).nanoseconds >= wait) break
                now = withFrameNanos { it }
            }
            if (reports != pending) return@LaunchedEffect
            unanswered.clear()
            @Suppress("UNCHECKED_CAST")
            if (owner != Unknown) latest(owner as T)
        }
    }

    private object Unknown
}
