package com.mikepenz.uisdk.compose.popup

import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import com.mikepenz.uisdk.compose.layer.LayerHost
import com.mikepenz.uisdk.compose.layer.LocalLayerHost

/**
 * Marks this element as one a popup can hand focus back to: a popup opened while it has focus (from its press, a
 * shortcut, code) returns there when it closes or its owner leaves the composition, however many focus groups the element
 * sits in. Without it the host restores focus one focus group deep only, which misses a button in a nested group or a
 * scrolling container.
 *
 * [com.mikepenz.uisdk.compose.interaction.interactionTracking], [com.mikepenz.uisdk.compose.interaction.press] and every
 * library part built on them apply it already. Add it to your own `clickable`/`focusable`, **before** that modifier.
 */
public fun Modifier.popupReturnTarget(): Modifier = this then PopupReturnTargetElement

private data object PopupReturnTargetElement : ModifierNodeElement<PopupReturnTargetNode>() {
    override fun create(): PopupReturnTargetNode = PopupReturnTargetNode()

    override fun update(node: PopupReturnTargetNode): Unit = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "popupReturnTarget"
    }
}

/** Tells the host which element has focus while the element below it does. */
internal class PopupReturnTargetNode :
    Modifier.Node(),
    FocusRequesterModifierNode,
    FocusEventModifierNode,
    CompositionLocalConsumerModifierNode {
    private var host: LayerHost? = null

    override fun onFocusEvent(focusState: FocusState) {
        if (!focusState.isFocused) {
            forget()
            return
        }
        val current = currentValueOf(LocalLayerHost) ?: return
        host = current
        // Events travel outwards from the focused element: the innermost marker is the precise one.
        if (current.focusedTarget?.node?.isAttached != true) current.focusedTarget = this
    }

    override fun onDetach() {
        forget()
    }

    private fun forget() {
        if (host?.focusedTarget === this) host?.focusedTarget = null
    }

    /** Moves focus back here; false when the element is gone or cannot take focus. */
    fun focus(): Boolean = isAttached && requestFocus()
}
