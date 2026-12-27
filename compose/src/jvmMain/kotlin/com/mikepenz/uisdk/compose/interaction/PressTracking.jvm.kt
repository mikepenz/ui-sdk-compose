package com.mikepenz.uisdk.compose.interaction

import androidx.compose.ui.node.CompositionLocalConsumerModifierNode

// Desktop's `clickable` waits for nothing, but a desktop reports fingers as a mouse; this is Android's tap timeout.
internal actual val tapIndicationDelayMillis: Long = 100L

internal actual fun CompositionLocalConsumerModifierNode.isInScrollingHost(): Boolean = false
