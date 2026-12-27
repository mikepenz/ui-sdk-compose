@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.listpopup

import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentActionSpec
import com.mikepenz.uisdk.compose.semantics.AgentActionsKey
import com.mikepenz.uisdk.compose.semantics.AgentArg

/** The named actions the part [on] declares; none when it declares nothing. */
internal fun ComposeUiTest.actions(on: String): List<AgentAction> = slot(on).prop(AgentActionsKey).orEmpty()

/** Runs the action [name] of the part [on] as a direct caller would: no policy, no confirmation. */
internal fun ComposeUiTest.act(on: String, name: String, vararg values: String): String? {
    val action = actions(on).single { it.spec.name == name }
    return runOnIdle { action.run(values.toList()) }
}

/** How often each action name is declared anywhere on screen. */
internal fun ComposeUiTest.declarations(): Map<String, Int> {
    fun androidx.compose.ui.semantics.SemanticsNode.all(): List<AgentAction> =
        config.getOrNull(AgentActionsKey).orEmpty() + children.flatMap { it.all() }
    return onAllNodes(androidx.compose.ui.test.isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
        .flatMap { it.all() }.groupingBy { it.spec.name }.eachCount()
}

/** The spec of an action, as short as the table that lists them. */
internal fun spec(name: String, vararg args: AgentArg): AgentActionSpec = AgentActionSpec(name, args.toList())

internal fun item(name: String = "item", rest: Boolean = false): AgentArg = AgentArg(name, item = true, rest = rest)
