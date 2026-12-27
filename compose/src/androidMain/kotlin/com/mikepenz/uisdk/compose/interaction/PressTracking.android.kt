package com.mikepenz.uisdk.compose.interaction

import android.view.ViewConfiguration
import android.view.ViewGroup
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalView

internal actual val tapIndicationDelayMillis: Long = ViewConfiguration.getTapTimeout().toLong()

internal actual fun CompositionLocalConsumerModifierNode.isInScrollingHost(): Boolean {
    var parent = currentValueOf(LocalView).parent
    while (parent is ViewGroup) {
        if (parent.shouldDelayChildPressedState()) return true
        parent = parent.parent
    }
    return false
}
