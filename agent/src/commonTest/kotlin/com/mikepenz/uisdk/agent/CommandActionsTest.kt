@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.command.CommandReason
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val COMMAND_ACTIONS = setOf("command.run", "command.setValue", "command.setQuery", "command.setPages")

/** The named actions of a command palette, through the bridge. */
abstract class CommandActionsTest(private val via: Via) {
    private val ran = mutableListOf<Triple<String, CommandReason, ChangeSource>>()

    @Composable
    private fun Palette() {
        Command(
            items = listOf(
                CommandAction("new", "New file"),
                CommandAction("theme", "Theme", items = listOf(CommandAction("dark", "Dark"))),
            ),
            modifier = Modifier.agentLabel("Palette"),
            onAction = { v, d -> ran += Triple(v, d.reason, d.source) },
        ) {
            CommandInput(Modifier.size(120.dp, 30.dp).named(via, "Search"))
            CommandList { o -> CommandItem(o.value) { BasicText(o.label, Modifier.named(via, o.label)) } }
        }
    }

    @Test
    fun theyAreOfferedAndRunOnTheCurrentPage() = agentTest(via, AgentPolicy(actions = COMMAND_ACTIONS), content = { Palette() }) {
        assertTrue("run=[run(item)|setValue(item)|setQuery(query)|setPages(page...)]" in snapshot(), snapshot())
        ok(runStep("Palette", "run", "New file"))
        ok(runStep("Palette", "run", "Theme"))
        ok(runStep("Palette", "setValue", "Dark"))
        ok(runStep("Palette", "run", "dark"))
        ok(runStep("Palette", "setPages"))
        assertEquals(listOf("new", "dark").map { Triple(it, CommandReason.Imperative, ChangeSource.Agent) }, ran)
    }

    /** `setPages` names no command, so what hides or asks about one could not be heeded if it opened pages. */
    @Test
    fun aHiddenCommandsPageIsNotOpened() = agentTest(
        via,
        AgentPolicy(actions = COMMAND_ACTIONS),
        content = {
            Command(
                items = listOf(CommandAction("admin", "Admin", items = listOf(CommandAction("wipe", "Wipe data")), agentHidden = true)),
                modifier = Modifier.agentLabel("Palette"),
            ) {
                CommandList { o -> CommandItem(o.value) { BasicText(o.label) } }
            }
        },
    ) {
        refusedStep(runStep("Palette", "setPages", "admin"), "not possible")
        refusedStep(runStep("Palette", "run", "admin"), "no option")
        assertTrue("Wipe data" !in snapshot(), snapshot())
    }
}

class SemanticsCommandActionsTest : CommandActionsTest(Via.Semantics)

class RegistryCommandActionsTest : CommandActionsTest(Via.Registry)
