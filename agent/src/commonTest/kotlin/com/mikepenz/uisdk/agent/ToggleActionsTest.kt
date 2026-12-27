@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.toggle.MultiToggleGroup
import com.mikepenz.uisdk.components.toggle.Toggle
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val ACTIONS = setOf("toggle.setPressed", "toggle-group.setValue", "toggle-group.toggle")

abstract class ToggleActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<Set<String>, ChangeSource>>()
    private val pressed = mutableListOf<Pair<Boolean, ChangeSource>>()

    @Composable
    private fun Editor(hidden: Boolean = false) {
        Column {
            Toggle(
                Modifier.size(100.dp, 20.dp).named(via, "Mute"),
                onPressedChange = { next, details -> pressed += next to details.source },
            ) { BasicText("Mute") }
            MultiToggleGroup<String>(
                Modifier.agentLabel("Style"),
                onValueChange = { next, details -> changes += next to details.source },
            ) {
                listOf("bold", "italic").forEach { v ->
                    val mark = if (hidden && v == "italic") Modifier.agentHidden() else Modifier
                    val name = v.replaceFirstChar { it.uppercase() } + " text"
                    Toggle(v, mark.size(100.dp, 20.dp).named(via, name)) { BasicText(name) }
                }
            }
        }
    }

    @Test
    fun listedActionsRunAsTheAgent() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Editor() }) {
        val screen = snapshot()
        assertTrue("run=[setValue(item...)|toggle(item)]" in screen && "=bold" in screen, screen)
        ok(runStep("Mute", "setPressed", "true"))
        ok(runStep("Style", "toggle", "italic"))
        ok(runStep("Style", "setValue", "Bold text", "italic"))
        assertEquals(listOf(true to ChangeSource.Agent), pressed)
        assertEquals(listOf(setOf("italic") to ChangeSource.Agent, setOf("bold", "italic") to ChangeSource.Agent), changes)
    }

    @Test
    fun aHiddenToggleCannotBeNamedByLabelOrValue() =
        agentTest(via, AgentPolicy(actions = ACTIONS), content = { Editor(hidden = true) }) {
            refusedStep(runStep("Style", "toggle", "italic"), "names no option")
            refusedStep(runStep("Style", "toggle", "Italic text"), "names no option")
            refusedStep(runStep("Style", "setValue", "bold", "italic"), "names no option")
            assertEquals(emptyList(), changes)
        }
}

class SemanticsToggleActionsTest : ToggleActionsTest(Via.Semantics)

class RegistryToggleActionsTest : ToggleActionsTest(Via.Registry)
