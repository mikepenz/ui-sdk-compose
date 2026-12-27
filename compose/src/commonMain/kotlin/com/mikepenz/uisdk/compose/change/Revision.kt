package com.mikepenz.uisdk.compose.change

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Makes a plain `:core` state holder observable: call [bump] after changing it, and [read] in every composable that
 * shows it. The components with such a holder (rating, calendar, slider, token input, ...) work this way.
 */
@Stable
public class Revision {
    private var version by mutableIntStateOf(0)

    /** Subscribes the calling scope to later [bump]s. */
    public fun read(): Int = version

    /** Invalidates every reader. */
    public fun bump() {
        version++
    }
}

/** Remembers a [Revision] for a `:core` state holder. */
@Composable
public fun rememberRevision(): Revision = remember { Revision() }
