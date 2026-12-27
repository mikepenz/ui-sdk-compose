package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics

internal actual fun Modifier.inertPage(): Modifier = semantics {
    hideFromAccessibility()
    inert = true
}

/**
 * Android hides only the node that says so, not what is below it. But Compose drops from the accessibility tree what a
 * later sibling covers completely, if that sibling is important for accessibility: this one is, by a property that adds
 * nothing and gives a screen reader nothing to stop at (an empty list of actions).
 */
@Composable
internal actual fun BoxScope.InertPageCover() {
    Box(Modifier.matchParentSize().semantics { customActions = emptyList() })
}
