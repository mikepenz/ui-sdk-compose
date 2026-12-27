package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.PopupReturnTargetNode
import com.mikepenz.uisdk.compose.semantics.agentHidden

/**
 * Where focus was when a host got suppressed: the marked element ([target]), else what the [popup] or the [page] that held
 * it remembers of its own.
 */
internal class SuppressedFocus(val target: PopupReturnTargetNode?, val popup: PopupHandle?, val page: Boolean)

private class HiddenFocus(private val host: LayerHost) {
    private var focused = false

    fun set(has: Boolean) {
        if (has == focused) return
        focused = has
        host.layerFocusCount += if (has) 1 else -1
    }
}

/**
 * Keeps the element composed while [host] is suppressed without showing it: not placed (so neither drawn nor hit), closed
 * to focus and left out of the semantics and of what an agent reads. The structure is the same either way, so the content
 * keeps its state. Semantics set earlier in the chain of the same element are not cleared; its place in the tree is.
 */
internal fun Modifier.suppressible(host: LayerHost): Modifier = composed {
    val hidden = host.suppressed
    val focus = remember(host) { HiddenFocus(host) }
    DisposableEffect(focus) { onDispose { focus.set(false) } }
    Modifier
        .onFocusChanged { focus.set(it.hasFocus) }
        .focusProperties { onEnter = { if (host.suppressed) cancelFocusChange() } }
        .focusGroup()
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { if (!host.suppressed) placeable.place(0, 0) }
        }
        // agentHidden first: clearing drops the properties of the modifiers after it.
        .then(if (hidden) Modifier.agentHidden().clearAndSetSemantics { } else Modifier)
}
