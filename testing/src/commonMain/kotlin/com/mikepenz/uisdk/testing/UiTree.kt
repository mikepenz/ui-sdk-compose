package com.mikepenz.uisdk.testing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.listpopup.PickerSemantics
import com.mikepenz.uisdk.components.overlay.UiDescriptionKey
import com.mikepenz.uisdk.components.primitive.UiPartInfo
import com.mikepenz.uisdk.components.primitive.UiPartKey
import com.mikepenz.uisdk.compose.layer.InertKey
import com.mikepenz.uisdk.compose.list.OptionListSemantics
import com.mikepenz.uisdk.compose.popup.PopupSemantics
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentActionsKey
import com.mikepenz.uisdk.compose.semantics.AgentSecretKey
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.UiRoleKey

/**
 * One semantics node as it was when the tree was read (the unmerged tree). Everything a check reads is copied, so two
 * reads can be compared. Nodes a screen reader does not get (not placed, hidden from accessibility, cleared) are left
 * out, unless everything is read.
 */
internal class UiNode(source: SemanticsNode, val parent: UiNode?, everything: Boolean = false) {
    private val config = source.config

    val id: Int = source.id
    val bounds: Rect = source.boundsInRoot
    val width: Int = source.size.width
    val height: Int = source.size.height
    val rtl: Boolean = source.layoutInfo.layoutDirection == LayoutDirection.Rtl

    val role: Role? = config.getOrNull(SemanticsProperties.Role)
    val selected: Boolean? = config.getOrNull(SemanticsProperties.Selected)
    val toggle = config.getOrNull(SemanticsProperties.ToggleableState)
    val range = config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)
    val stateText: String? = config.getOrNull(SemanticsProperties.StateDescription)
    val contentDescription: String? = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")?.ifBlank { null }
    val text: String? = config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }?.ifBlank { null }
    val editableText: String? = config.getOrNull(SemanticsProperties.EditableText)?.text
    val paneTitle: String? = config.getOrNull(SemanticsProperties.PaneTitle)?.ifBlank { null }
    val disabled: Boolean = config.contains(SemanticsProperties.Disabled)
    val focused: Boolean = config.getOrNull(SemanticsProperties.Focused) == true
    val focusable: Boolean = config.contains(SemanticsActions.RequestFocus)
    val clickable: Boolean = config.contains(SemanticsActions.OnClick)
    val heading: Boolean = config.contains(SemanticsProperties.Heading)
    val liveRegion: Boolean = config.contains(SemanticsProperties.LiveRegion)
    val isDialog: Boolean = config.contains(SemanticsProperties.IsDialog)
    val selectableGroup: Boolean = config.contains(SemanticsProperties.SelectableGroup)
    val collectionInfo = config.getOrNull(SemanticsProperties.CollectionInfo)
    val itemInfo = config.getOrNull(SemanticsProperties.CollectionItemInfo)
    val slot: String? = config.getOrNull(UiSlotKey)
    val testTag: String? = config.getOrNull(SemanticsProperties.TestTag)
    val popupExpanded: Boolean? = config.getOrNull(PopupSemantics.Expanded)

    /** Whether a modal layer keeps screen readers off it, or off something around it. */
    val inert: Boolean = parent?.inert == true || config.getOrNull(InertKey) == true
    val hasPopup: String? = config.getOrNull(PopupSemantics.HasPopup)
    val popupRole: String? = config.getOrNull(PopupSemantics.Role)
    val popupModal: Boolean? = config.getOrNull(PopupSemantics.Modal)
    val description: String? = (config.getOrNull(PopupSemantics.Description) ?: config.getOrNull(UiDescriptionKey))?.ifBlank { null }
    val highlighted: Boolean = config.getOrNull(OptionListSemantics.Highlighted) == true
    val activeDescendant: String? = config.getOrNull(PickerSemantics.ActiveDescendant)?.ifBlank { null }

    val uiRole: UiRole? = config.getOrNull(UiRoleKey)
    val part: UiPartInfo? = config.getOrNull(UiPartKey)
    val secret: Boolean = config.contains(AgentSecretKey)
    val actions: List<AgentAction> = config.getOrNull(AgentActionsKey).orEmpty()
    val merging: Boolean = config.isMergingSemanticsOfDescendants

    val expandAction = config.getOrNull(SemanticsActions.Expand)?.action
    val collapseAction = config.getOrNull(SemanticsActions.Collapse)?.action
    val setProgressAction = config.getOrNull(SemanticsActions.SetProgress)?.action

    val center: Offset get() = bounds.center

    val children: List<UiNode> = if (config.isClearingSemantics && !everything) {
        emptyList()
    } else {
        source.children
            .filter { everything || it.layoutInfo.isPlaced && !it.config.contains(SemanticsProperties.HideFromAccessibility) }
            .map { UiNode(it, this, everything) }
    }

    /** This node and everything below it, parents first. */
    fun subtree(): List<UiNode> = buildList { collect(this@UiNode) }

    private fun MutableList<UiNode>.collect(node: UiNode) {
        add(node)
        node.children.forEach { collect(it) }
    }

    fun ancestors(): Sequence<UiNode> = generateSequence(parent) { it.parent }

    fun selfAndAncestors(): Sequence<UiNode> = generateSequence(this) { it.parent }

    fun isWithin(id: Int): Boolean = selfAndAncestors().any { it.id == id }

    /** Takes part in the interaction itself, so its text is not part of the name of what surrounds it. */
    private val interactive: Boolean
        get() = focusable ||
            clickable ||
            editableText != null ||
            selected != null ||
            toggle != null ||
            range != null ||
            (role != null && role != Role.Image)

    /** The name a screen reader reads: the description, the title, the text, or else the text of what it only contains. */
    fun name(): String? = contentDescription ?: paneTitle ?: text ?: innerText().ifBlank { null }

    fun innerText(): String = children.filterNot { it.interactive }
        .mapNotNull { it.contentDescription ?: it.text ?: it.innerText().ifBlank { null } }
        .joinToString(" ")

    /** The text of a live region: its own, else that of everything in it. */
    fun spokenText(): String = contentDescription ?: text ?: children.joinToString(" ") { it.spokenText() }.trim()

    /** How problems name this element. */
    fun describe(): String {
        val what = slot?.let { "slot \"$it\"" } ?: testTag?.let { "tag \"$it\"" } ?: role?.toString() ?: "element"
        val label = name()?.let { " \"${it.take(NAME_LENGTH)}\"" } ?: ""
        return if (slot == null && testTag == null && label.isEmpty()) "$what #$id" else what + label
    }

    /** Everything a key or a press can change, without positions or ids, so two mounts compare. */
    fun stateLine(): String = listOfNotNull(
        selected?.let { "selected=$it" },
        toggle?.let { "toggle=$it" },
        range?.let { "value=${it.current}" },
        stateText?.let { "state=$it" },
        popupExpanded?.let { "expanded=$it" },
        if (highlighted) "highlighted" else null,
        activeDescendant?.let { "active=$it" },
        editableText?.let { "editable=$it" },
        contentDescription?.let { "description=$it" },
        text?.let { "text=$it" },
        if (disabled) "disabled" else null,
        if (expandAction != null) "expandable" else null,
        if (collapseAction != null) "collapsible" else null,
    ).joinToString(" ")

    private companion object {
        const val NAME_LENGTH = 40
    }
}

/** The semantics trees of every window, as they are now. */
internal class UiTree(val roots: List<UiNode>) {
    val all: List<UiNode> = roots.flatMap { it.subtree() }
    private val byId: Map<Int, UiNode> = all.associateBy { it.id }

    /** The innermost focused element, or null when nothing has focus. */
    val focused: UiNode? = all.lastOrNull { it.focused }

    fun node(id: Int): UiNode? = byId[id]

    companion object {
        @OptIn(ExperimentalTestApi::class)
        fun read(test: ComposeUiTest, everything: Boolean = false): UiTree = UiTree(
            test.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().map { UiNode(it, null, everything) },
        )
    }
}
