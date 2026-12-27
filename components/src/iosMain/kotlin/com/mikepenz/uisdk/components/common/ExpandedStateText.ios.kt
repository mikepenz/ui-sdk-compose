package com.mikepenz.uisdk.components.common

import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.stateDescription

internal actual fun SemanticsPropertyReceiver.expandedStateText(text: String) {
    stateDescription = text
}
