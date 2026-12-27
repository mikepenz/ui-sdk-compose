package com.mikepenz.uisdk.compose.layer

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
 * Place this around every call of a composable lambda that may belong to another composition than this one (popup, layer
 * and mounted content): [content] is composed again, completely, once its first composition has been applied.
 *
 * Compose invalidates the callers of a composable lambda when the composition that made it gives it a new body, and drops
 * that invalidation while the caller is composed but not applied yet. A call site in a composition of its own
 * (BoxWithConstraints, a lazy item, a navigation entry) can recompose in exactly that frame, and the caller would skip the
 * lambda from then on, keeping the old data.
 */
@Composable
internal fun HandedOver(content: @Composable () -> Unit) {
    var applied by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalApplied provides applied, content = content)
    SideEffect { applied = true }
}
