package com.mikepenz.uisdk.components.common

import com.mikepenz.uisdk.compose.change.ChangeReporter
import com.mikepenz.uisdk.core.change.ChangeDetails

/**
 * Tells observers about a change a core state machine asked its owner for, after the owner's callback ran. [apply]
 * writes a value back (undo) and returns whether the owner accepted it; [current] is what the control holds now.
 */
internal fun <T> ChangeReporter.reportRequest(
    value: T,
    previous: T,
    details: ChangeDetails<Any>,
    current: () -> T,
    apply: (T) -> Boolean,
    key: String = "value",
) {
    report(value, previous, details, key) { restored ->
        @Suppress("UNCHECKED_CAST")
        val target = restored as T
        current() == target || apply(target)
    }
}
