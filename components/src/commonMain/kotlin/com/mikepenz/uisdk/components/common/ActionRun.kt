package com.mikepenz.uisdk.components.common

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch

/**
 * The suspending callbacks of one activation, run the way ui-sdk treats the promises its callbacks return: each starts at
 * once and runs up to its first suspension before [call] returns (so `preventDefault()` and the change source of the
 * event reach it), they run side by side, the activation is pending until all of them returned, and the first one that
 * throws ends it with that failure.
 */
internal class ActionRun(private val scope: CoroutineScope) {
    private var running = 0
    private var failure: Throwable? = null
    private var canceled = false
    private var report: (() -> Unit)? = null

    /** A call already threw or was canceled: what would follow it does not run. */
    val stopped: Boolean get() = failure != null || canceled

    /** Every call returned, or one of them ended the run. */
    val finished: Boolean get() = running == 0 || failure != null

    fun call(block: suspend () -> Unit) {
        running++
        val _ = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                block()
            } catch (e: TimeoutCancellationException) {
                if (failure == null) failure = e
            } catch (e: CancellationException) {
                canceled = true
                throw e
            } catch (e: Exception) {
                if (failure == null) failure = e
            } finally {
                running--
                if (finished) flush()
            }
        }
    }

    /**
     * Reports the outcome once, at once when it is already there: [done] after success, [failed] with the first
     * exception, [aborted] when a call was canceled. Returns whether the run is still pending.
     */
    fun then(done: () -> Unit, failed: (Throwable) -> Unit, aborted: () -> Unit = {}): Boolean {
        report = {
            val error = failure
            when {
                error != null -> failed(error)
                canceled -> aborted()
                else -> done()
            }
        }
        if (!finished) return true
        flush()
        return false
    }

    private fun flush() {
        val outcome = report ?: return
        report = null
        outcome()
    }
}
