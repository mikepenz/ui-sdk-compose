package com.mikepenz.uisdk.compose.semantics

import androidx.compose.ui.Modifier
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.stateDescription

/** What the platform mapping of a [UiRole] needs beside the semantics already on the element. */
internal data class RoleInfo(
    val role: UiRole,
    val expanded: Boolean? = null,
    val level: Int? = null,
    val index: Int? = null,
    val count: Int? = null,
    val expandedText: String? = null,
    val collapsedText: String? = null,
)

/**
 * Says what Compose has no property for with what a platform offers: the class name on Android, the AWT role on desktop
 * and state text on iOS. The web gets nothing beyond what Compose derives.
 *
 * Call it *before* the `semantics` that describe the element: it reads what they wrote, and writes only what is missing.
 */
internal fun Modifier.platformRole(info: RoleInfo): Modifier = this then PlatformRoleElement(info)

private data class PlatformRoleElement(val info: RoleInfo) : ModifierNodeElement<PlatformRoleNode>() {
    override fun create(): PlatformRoleNode = PlatformRoleNode(info)

    override fun update(node: PlatformRoleNode) {
        node.info = info
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "platformRole"
        properties["role"] = info.role
    }
}

private class PlatformRoleNode(var info: RoleInfo) : Modifier.Node(), SemanticsModifierNode, CompositionLocalConsumerModifierNode {
    override fun SemanticsPropertyReceiver.applySemantics() {
        // As for agentNode: a recycled row is asked while detached, where no local can be read.
        if (!isAttached) return
        val strings = currentValueOf(LocalScreenReaderStrings)
        val parts = mutableListOf<String>()
        if (info.role == UiRole.TreeItem) {
            info.expanded?.let {
                parts += if (it) info.expandedText ?: strings.expanded else info.collapsedText ?: strings.collapsed
            }
            info.level?.let { parts += strings.level(it) }
        }
        parts += platformStateParts(info, strings)
        // A state text given by the element itself says more than one made up here.
        if (parts.isNotEmpty() && written?.contains(SemanticsProperties.StateDescription) != true) {
            stateDescription = parts.joinToString(", ")
        }
        platformRoleMapping(info.role)
    }
}

/** What the modifiers applied before this one (the inner ones) wrote. */
internal val SemanticsPropertyReceiver.written: SemanticsConfiguration? get() = this as? SemanticsConfiguration

/** A text field keeps its own class name and role, which say that it takes text. */
internal val SemanticsConfiguration.isTextField: Boolean
    get() = contains(SemanticsProperties.EditableText) || contains(SemanticsActions.SetText)

/** The platform's own role for [role], where it has one that Compose's `Role` cannot name. */
internal expect fun SemanticsPropertyReceiver.platformRoleMapping(role: UiRole)

/** State text for what no role of the platform says: position and checked state on iOS, nothing elsewhere. */
internal expect fun SemanticsPropertyReceiver.platformStateParts(info: RoleInfo, strings: ScreenReaderStrings): List<String>

/** The level a tree row puts into its state text: on iOS below the first level, else `null`. */
internal expect fun platformRowLevel(level: Int, strings: ScreenReaderStrings): String?

/** The position a tree row puts into its state text, [index] counted from `0`: on iOS, else `null`. */
internal expect fun platformRowPosition(index: Int, count: Int, strings: ScreenReaderStrings): String?
