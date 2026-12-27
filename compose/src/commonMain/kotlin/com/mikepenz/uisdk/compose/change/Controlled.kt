package com.mikepenz.uisdk.compose.change

import androidx.compose.runtime.Immutable

/**
 * A value the caller owns, for parameters where `null` is itself a value ("nothing chosen"): a `null` parameter leaves
 * the component uncontrolled, `Controlled(null)` keeps it controlled and empty.
 *
 * Do not write `selected?.let(::Controlled)`: an empty `selected` then gives `null`, which hands the value back to the
 * component. Write `Controlled(selected)`.
 */
@Immutable
public data class Controlled<out T>(public val value: T)
