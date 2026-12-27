package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility

// Only the node that says it is hidden is, not what is below it, so the page's semantics are cleared: readers then find no
// children. The merged semantics tree of a test has none either; the unmerged one still does.
internal actual fun Modifier.inertPage(): Modifier = clearAndSetSemantics {
    hideFromAccessibility()
    inert = true
}

@Composable
internal actual fun BoxScope.InertPageCover(): Unit = Unit
