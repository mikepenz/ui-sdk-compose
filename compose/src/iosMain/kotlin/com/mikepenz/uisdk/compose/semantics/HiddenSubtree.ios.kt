package com.mikepenz.uisdk.compose.semantics

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility

// Only the node that says it is hidden is, not what is below it: cleared, readers find no children.
public actual fun Modifier.hideSubtreeFromAccessibility(properties: SemanticsPropertyReceiver.() -> Unit): Modifier =
    // The agent node comes first, so that it is told of the clearing.
    agentNode().clearAndSetSemantics {
        hideFromAccessibility()
        properties()
    }
