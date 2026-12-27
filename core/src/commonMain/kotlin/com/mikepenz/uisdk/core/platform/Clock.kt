package com.mikepenz.uisdk.core.platform

import kotlin.time.TimeSource

private val origin = TimeSource.Monotonic.markNow()

/**
 * Milliseconds on a monotonic clock, relative to an arbitrary origin.
 *
 * This is the default clock of time-dependent behaviors (typeahead buffer, undo grouping, announcement clearing).
 * Every such behavior accepts an injected `() -> Long` clock so tests stay deterministic.
 */
public fun monotonicMillis(): Long = origin.elapsedNow().inWholeMilliseconds
