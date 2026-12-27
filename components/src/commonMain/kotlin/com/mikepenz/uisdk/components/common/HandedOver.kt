package com.mikepenz.uisdk.components.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** Static, so that a new value recomposes everything below it, skipping nothing. */
private val LocalApplied = staticCompositionLocalOf { false }

/**
 * Place this around the call of a composable lambda that a part left to be composed somewhere else (a viewport, a sheet
 * header, the overlay host): [content] is composed again, completely, once its first composition has been applied.
 *
 * Compose drops the invalidation of a lambda's caller that is composed but not applied yet, so a call site in a
 * composition of its own that recomposes in that frame would leave the caller with the old data. The popup and layer
 * content of `:ui-sdk-compose` does the same for itself; this covers what appears inside such content later.
 *
 * Needed only for a lambda your component stores and composes elsewhere, inside content that is itself composed apart
 * from its call site. A composable lambda called where it is written needs nothing.
 */
@Composable
public fun HandedOver(content: @Composable () -> Unit) {
    var applied by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalApplied provides applied, content = content)
    SideEffect { applied = true }
}
