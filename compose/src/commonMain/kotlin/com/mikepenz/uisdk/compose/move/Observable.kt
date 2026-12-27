package com.mikepenz.uisdk.compose.move

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Makes a plain core state holder observable: every call that may change it goes through [track] (or [touch]) and every
 * read of its public properties goes through [observe], so composition recomposes exactly when something changed.
 */
internal open class Observable {
    private var version by mutableIntStateOf(0)

    private var lastSignature: Any? = Never

    fun touch() {
        version++
    }

    /**
     * Bumps only when [signature] differs from the one at the last bump. Pointer handlers call this after every event:
     * Compose re-sends a synthetic move when layout changes under a still pointer, so an unconditional bump would relayout forever.
     */
    fun touchIfChanged(signature: () -> Any?) {
        val next = signature()
        if (next != lastSignature) {
            lastSignature = next
            version++
        }
    }

    fun <T> track(block: () -> T): T = block().also { version++ }

    fun <T> observe(block: () -> T): T {
        @Suppress("UNUSED_VARIABLE")
        val read = version
        return block()
    }
}

private object Never
