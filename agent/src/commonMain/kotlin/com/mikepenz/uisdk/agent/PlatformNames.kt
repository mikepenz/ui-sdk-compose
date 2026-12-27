package com.mikepenz.uisdk.agent

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.overlay.UiDescriptionKey
import com.mikepenz.uisdk.compose.popup.PopupSemantics
import com.mikepenz.uisdk.compose.semantics.AgentLabelKey
import com.mikepenz.uisdk.compose.semantics.AgentNameKey
import com.mikepenz.uisdk.compose.semantics.AgentPopupKey
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode
import kotlin.math.abs

/*
 * Where the semantics tree cannot be reached (iOS, web) the registry knows the parts but not what the app draws inside
 * them. Compose mirrors the whole tree, text included, into the platform's accessibility tree; its elements are matched
 * to the parts by their place in the window.
 */

/** Text the platform's accessibility tree shows at a place in the window, in px. */
internal class PlatformText(val bounds: Rect, val text: String)

/** Rounding between px, dp and CSS px. */
private const val TOLERANCE = 2.5f

private val NAMED_ROLES = setOf(Role.Control, Role.Item, Role.Trigger, Role.Label, Role.Text, Role.Action)

/**
 * A tooltip's description, when this is the element of its own that carries it to screen readers. It names nothing, so it
 * is left out of the names built from what is inside a control.
 */
internal fun SemanticsConfiguration.spokenDescription(): String? = getOrNull(UiDescriptionKey)
    ?.takeIf { UiSlotKey !in this && getOrNull(SemanticsProperties.ContentDescription) == listOf(it) }

/** Where text may not be read from: a hidden or secret element, in the popup content it is in (none: the page). */
private class Shield(val bounds: Rect, val popups: List<Any>)

/**
 * The names read before, by node id. A page behind a modal is not in the platform's accessibility tree, so its parts keep
 * the names they had, from the moment the modal opens until the platform shows them again (it lags behind the UI).
 */
internal class KnownNames {
    class Name(val text: String, var hidden: Boolean)

    val byNode: HashMap<Long, Name> = HashMap()
}

/**
 * A copy of these trees in which the parts without a name of their own carry the [texts] found where they are. Text where a
 * hidden or secret element lies names nothing. What lies behind a modal is named as [known] has it.
 */
internal fun List<AgentTreeNode>.namedBy(texts: List<PlatformText>, known: KnownNames = KnownNames()): List<AgentTreeNode> {
    if (texts.isEmpty() && known.byNode.isEmpty()) return this
    val popups = popupMarks()
    val shields = mutableListOf<Shield>()

    fun AgentTreeNode.marks(above: Marks): Marks = (config.getOrNull(AgentPopupKey)?.let { popups[it] }?.within(above) ?: above).at(this)

    fun AgentTreeNode.layer(above: List<Any>): List<Any> = config.getOrNull(AgentPopupKey)?.let { above + it } ?: above

    fun shield(node: AgentTreeNode, above: Marks, layer: List<Any>) {
        val marks = node.marks(above)
        val inside = node.layer(layer)
        if (marks.hidden || marks.secret) shields += Shield(node.unclippedBounds, inside)
        node.children.forEach { shield(it, marks, inside) }
    }
    forEach { shield(it, Marks(), emptyList()) }

    val spoken = mutableListOf<PlatformText>()
    fun describe(node: AgentTreeNode) {
        node.config.spokenDescription()?.let { spoken += PlatformText(node.unclippedBounds, it) }
        node.children.forEach(::describe)
    }
    forEach(::describe)
    val named = texts.filterNot { text -> spoken.any { it.text == text.text && text.bounds.isAt(it.bounds) } }

    val covered = behindModal()
    val seen = HashSet<Long>()
    fun name(node: AgentTreeNode, above: Marks, layer: List<Any>, toast: Boolean): AgentTreeNode {
        seen += node.id
        val marks = node.marks(above)
        // Nothing below a secret is named: its text may be the secret.
        if (marks.hidden || marks.secret) return node
        val inside = node.layer(layer)
        val inToast = toast || node.config.getOrNull(UiSlotKey)?.let { SLOTS[it]?.family } == "toast"
        var label: String? = null
        if (node.wantsName()) {
            val before = known.byNode[node.id]
            if (node.id in covered && !inToast) {
                // Whatever text the platform shows here now is the modal's, or left from before it opened.
                before?.hidden = true
                label = before?.text
            } else {
                // What lies over the page is no part of a popup's content, so it takes nothing from a popup's names.
                val near = shields.filter { it.popups.size >= inside.size && it.popups.subList(0, inside.size) == inside }
                    .map { it.bounds }
                    .filter { it.overlapsBeyondRounding(node.unclippedBounds) }
                label = node.textIn(named, near)
                when {
                    label != null -> known.byNode[node.id] = KnownNames.Name(label, hidden = false)
                    before?.hidden == true -> label = before.text
                    else -> known.byNode.remove(node.id)
                }
            }
        }
        return AgentTreeNode(
            id = node.id,
            config = if (label == null) node.config else node.config.withText(label),
            bounds = node.bounds,
            size = node.size,
            children = node.children.map { name(it, marks, inside, inToast) },
            unclippedBounds = node.unclippedBounds,
            isPlaced = node.isPlaced,
        )
    }
    val out = map { name(it, Marks(), emptyList(), toast = false) }
    known.byNode.keys.retainAll(seen)
    return out
}

/** The ids of what the topmost modal covers, by the rule `Screen` goes by: all that comes before it in the tree. */
private fun List<AgentTreeNode>.behindModal(): Set<Long> {
    val all = mutableListOf<AgentTreeNode>()
    fun visit(node: AgentTreeNode) {
        if (node.isKeptFromReaders) return
        all += node
        if (!node.clearsBelow) node.children.forEach(::visit)
    }
    forEach(::visit)
    val modal = all.indexOfLast { it.config.getOrNull(PopupSemantics.Modal) == true }
    return all.take(maxOf(modal, 0)).mapTo(HashSet()) { it.id }
}

private fun Rect.overlapsBeyondRounding(other: Rect): Boolean = !isEmpty && deflate(TOLERANCE).overlaps(other)

private fun AgentTreeNode.wantsName(): Boolean {
    // The text of a field is its value, not its name.
    if (SemanticsActions.SetText in config || SemanticsProperties.EditableText in config) return false
    if (AgentLabelKey in config || AgentNameKey in config || SemanticsProperties.Text in config) return false
    if (config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.isNotBlank() } == true) return false
    val role = config.spec()?.role
    return role in NAMED_ROLES || SemanticsActions.OnClick in config
}

private fun AgentTreeNode.textIn(texts: List<PlatformText>, shielded: List<Rect>): String? {
    // The element that is this part: the platform tree merges a control with what is inside it, also what it may not tell.
    val own = texts.firstOrNull { it.bounds.isAt(unclippedBounds) || it.bounds.isAt(bounds) }
    if (own != null && shielded.isEmpty()) return own.text
    // Else the elements inside it, in reading order (a title around a text).
    val area = unclippedBounds.inflate(TOLERANCE)
    return texts
        .filter { it.bounds.left >= area.left && it.bounds.top >= area.top && it.bounds.right <= area.right && it.bounds.bottom <= area.bottom }
        .filter { text -> shielded.none { it.overlapsBeyondRounding(text.bounds) } }
        .sortedWith(compareBy({ it.bounds.top }, { it.bounds.left }))
        .map { it.text }
        .distinct()
        .joinToString(" ")
        .ifEmpty { null }
}

private fun Rect.isAt(other: Rect): Boolean = !other.isEmpty &&
    abs(left - other.left) <= TOLERANCE &&
    abs(top - other.top) <= TOLERANCE &&
    abs(right - other.right) <= TOLERANCE &&
    abs(bottom - other.bottom) <= TOLERANCE

/** This configuration, its actions included, saying [text]. */
private fun SemanticsConfiguration.withText(text: String): SemanticsConfiguration {
    val copy = SemanticsConfiguration()
    copy.isMergingSemanticsOfDescendants = isMergingSemanticsOfDescendants
    copy.isClearingSemantics = isClearingSemantics
    for ((key, value) in this) {
        @Suppress("UNCHECKED_CAST")
        copy[key as SemanticsPropertyKey<Any?>] = value
    }
    copy[SemanticsProperties.Text] = listOf(AnnotatedString(text))
    return copy
}
