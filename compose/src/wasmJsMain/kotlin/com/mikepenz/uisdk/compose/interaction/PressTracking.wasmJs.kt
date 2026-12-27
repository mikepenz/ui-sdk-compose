package com.mikepenz.uisdk.compose.interaction

import androidx.compose.ui.node.CompositionLocalConsumerModifierNode

// Foundation's value on this platform.
internal actual val tapIndicationDelayMillis: Long = 150L

internal actual fun CompositionLocalConsumerModifierNode.isInScrollingHost(): Boolean = false
