package com.mikepenz.uisdk.components.controlsupport

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentActionsKey

/** What part [slot] declares for agents, one `name(arg,item*,rest...)+` per action. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.actionRow(slot: String): List<String> = slot(slot).prop(AgentActionsKey).orEmpty().map { action ->
    val args = action.spec.args.joinToString(",", "(", ")") { it.name + (if (it.item) "*" else "") + (if (it.rest) "..." else "") }
    action.spec.name + args + (if (action.spec.allItems) "+" else "")
}

/** Runs action [name] of the part that [matcher] finds, as an agent does; `null` is done, else why not. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.runAction(matcher: SemanticsMatcher, name: String, vararg values: String): String? {
    val action: AgentAction = onNode(matcher).prop(AgentActionsKey).orEmpty().single { it.spec.name == name }
    return runOnIdle { action.run(values.toList()) }.also { waitForIdle() }
}

/** [runAction] on part [slot]. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.runAction(slot: String, name: String, vararg values: String): String? = runAction(hasSlot(slot), name, *values)
