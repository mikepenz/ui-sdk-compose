package com.mikepenz.uisdk.components.tooltip

import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import com.mikepenz.uisdk.components.common.OfferedName
import com.mikepenz.uisdk.components.overlay.uiDescription

/** How a tooltip with [type] relates to a trigger that [showsText] of its own, or not. */
internal fun tooltipType(type: TooltipType?, showsText: Boolean): TooltipType =
    type ?: if (showsText) TooltipType.Description else TooltipType.Label

/**
 * Names or describes a tooltip's trigger with [text]. Without a [type] it names a trigger that shows no text of its own
 * and describes any other. Compose gives no way to read the semantics of the children here, so "text of its own" is
 * what has a text baseline; [showsText] is told what was found. Once a control inside took the name from [offered], the
 * trigger does not say it too.
 */
internal fun Modifier.tooltipText(text: String, type: TooltipType?, showsText: MutableState<Boolean>, offered: OfferedName?): Modifier =
    this then TooltipTextElement(text, type, showsText, offered)

private data class TooltipTextElement(
    val text: String,
    val type: TooltipType?,
    val showsText: MutableState<Boolean>,
    val offered: OfferedName?,
) : ModifierNodeElement<TooltipTextNode>() {
    override fun create(): TooltipTextNode = TooltipTextNode(text, type, showsText, offered)

    override fun update(node: TooltipTextNode) {
        node.text = text
        node.type = type
        node.showsText = showsText
        node.offered = offered
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "tooltipText"
    }
}

private class TooltipTextNode(
    var text: String,
    var type: TooltipType?,
    var showsText: MutableState<Boolean>,
    var offered: OfferedName?,
) : Modifier.Node(),
    LayoutModifierNode,
    SemanticsModifierNode {
    private var taken = false

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        val shows = placeable[FirstBaseline] != AlignmentLine.Unspecified
        if (shows != showsText.value) {
            showsText.value = shows
            invalidateSemantics()
        }
        val given = offered?.let { it.taken && it.name != null } == true
        if (given != taken) {
            taken = given
            invalidateSemantics()
        }
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    override fun SemanticsPropertyReceiver.applySemantics() {
        if (tooltipType(type, showsText.value) != TooltipType.Label) {
            uiDescription = text
        } else if (!taken) {
            contentDescription = text
        }
    }
}
