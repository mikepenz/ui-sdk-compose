package com.mikepenz.uisdk.compose.semantics

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics

// Desktop leaves out everything below a hidden node.
public actual fun Modifier.hideSubtreeFromAccessibility(properties: SemanticsPropertyReceiver.() -> Unit): Modifier =
    semantics {
        hideFromAccessibility()
        properties()
    }.agentNode()
