package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics

// Desktop leaves out everything below a hidden node.
internal actual fun Modifier.inertPage(): Modifier = semantics {
    hideFromAccessibility()
    inert = true
}

@Composable
internal actual fun BoxScope.InertPageCover(): Unit = Unit
