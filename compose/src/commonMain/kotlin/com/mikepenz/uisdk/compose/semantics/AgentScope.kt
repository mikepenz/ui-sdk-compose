package com.mikepenz.uisdk.compose.semantics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import com.mikepenz.uisdk.core.InternalUiSdkApi

/**
 * Marks everything declared inside [content] for agents, the way `agentHidden`, `agentSecret` and `agentConfirm` mark an
 * element, but through composition: it also reaches every popup declared inside, whether it has a trigger or not, and it
 * adds no layout node, so it changes nothing on screen. The modifiers on a container reach a popup only through a trigger,
 * input or anchor there, so use this around a controlled `Dialog`, `AlertDialog` or `Drawer`:
 * `AgentScope(confirm = "Deletes the account") { AlertDialog(open = asking) { ... } }`.
 *
 * [hidden] leaves the content out of what an agent sees, [secret] redacts its values, and [confirm] makes acting on it need
 * the policy's approval, giving the reason an agent is told. **Marks only accumulate**: nothing in an inner scope removes
 * what an outer scope or a container says; an inner [confirm] or `agentConfirm` only words the reason for its own content.
 *
 * What it reaches follows the composition, not the call that causes something to be shown:
 * - A toast is shown by its region, and what `Overlays.mount` or `confirm()` shows is composed by the `OverlayHost`. Put
 *   the scope around the region or the host, or inside the mounted content. For one question, see
 *   `ConfirmOptions.agentConfirm`.
 * - SDK parts and elements with an `agent*` modifier take the marks everywhere. The app's other elements (its own text,
 *   `clickable`s and text fields) are read on desktop and Android only, and take them through `LocalViewConfiguration`.
 *   Where that is replaced inside, as in a window of the platform's own (`androidx.compose.ui.window.Dialog` or `Popup`
 *   written by the app), an `AgentScope { }` there, without arguments, brings the marks back for them.
 * - On iOS and the web, put `Modifier.agentSecret()` or `agentHidden()` on a container of plain text that lies within a
 *   component outside the scope, or that component may take the text as its name.
 */
@Composable
public fun AgentScope(
    hidden: Boolean = false,
    secret: Boolean = false,
    confirm: String? = null,
    content: @Composable () -> Unit,
) {
    val outer = LocalAgentMarks.current
    val marks = AgentMarks(outer.hidden || hidden, outer.secret || secret, confirm ?: outer.confirm)
    val current = LocalViewConfiguration.current
    val configuration = remember(current, marks) {
        MarkedViewConfiguration((current as? MarkedViewConfiguration)?.delegate ?: current, marks)
    }
    CompositionLocalProvider(LocalAgentMarks provides marks, LocalViewConfiguration provides configuration, content = content)
}

/**
 * This configuration plus what an [AgentScope] says about an element whose layout has [viewConfiguration]
 * (`SemanticsNode.layoutInfo.viewConfiguration`); this one when there is nothing to add. For what reads a semantics tree,
 * as `:ui-sdk-agent` does.
 */
@InternalUiSdkApi
public fun SemanticsConfiguration.withAgentScope(viewConfiguration: ViewConfiguration): SemanticsConfiguration {
    val marks = (viewConfiguration as? MarkedViewConfiguration)?.marks ?: return this
    if (marks == AgentMarks()) return this
    val copy = SemanticsConfiguration()
    copy.isMergingSemanticsOfDescendants = isMergingSemanticsOfDescendants
    copy.isClearingSemantics = isClearingSemantics
    for ((key, value) in this) {
        @Suppress("UNCHECKED_CAST")
        copy[key as SemanticsPropertyKey<Any?>] = value
    }
    marks.addTo(copy, copy)
    return copy
}

/** What the [AgentScope]s around a place in the composition say together. */
internal data class AgentMarks(val hidden: Boolean = false, val secret: Boolean = false, val confirm: String? = null) {
    /** Writes these to [receiver], whose properties so far are [present]. A reason the element gives itself stays. */
    fun addTo(receiver: SemanticsPropertyReceiver, present: SemanticsConfiguration) {
        if (hidden) receiver[AgentHiddenKey] = Unit
        if (secret) receiver[AgentSecretKey] = Unit
        if (confirm != null && AgentConfirmKey !in present) receiver[AgentConfirmKey] = confirm
    }
}

/** Read by [agentNode]'s node, which is how the marks reach SDK parts where only those are collected (iOS, web). */
internal val LocalAgentMarks = staticCompositionLocalOf { AgentMarks() }

/**
 * Carries [marks] to every layout node composed below, so that a reader of the semantics tree finds them on elements the
 * SDK has no modifier on: a layout node exposes its view configuration.
 */
private data class MarkedViewConfiguration(
    val delegate: ViewConfiguration,
    val marks: AgentMarks,
) : ViewConfiguration by delegate
