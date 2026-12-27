@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val TEXT_ACTIONS = setOf("input.setValue", "input.clear")

/** The named actions of the text fields, through the bridge. */
abstract class InputActionsTest(private val via: Via) {
    private var title = ""
    private var notes = ""

    @Test
    fun eachFieldHasItsOwnPermissionAndAPasswordHasNone() = agentTest(
        via,
        AgentPolicy(actions = TEXT_ACTIONS),
        content = {
            Column {
                Input(Modifier.size(200.dp, 30.dp).agentLabel("Title"), onValueChange = { v, _ -> title = v })
                Input(multiline = true, modifier = Modifier.size(200.dp, 60.dp).agentLabel("Notes"), onValueChange = { v, _ -> notes = v })
                Input(Modifier.size(200.dp, 30.dp).agentLabel("Password"), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            }
        },
    ) {
        val lines = snapshot().lines().filter { "run=[setValue(text)|clear]" in it }
        assertEquals(2, lines.size, snapshot())
        assertTrue(lines.none { "Password" in it }, snapshot())
        ok(runStep("Title", "setValue", "Shopping"), runStep("Notes", "setValue", "milk\\nbread"))
        assertEquals("Shopping", title)
        assertEquals("milk\nbread", notes)
        assertTrue(act(runStep("Title", "setValue", "a\\nb")).isError)
        assertTrue(act(runStep("Password", "setValue", "secret")).isError)
        ok(runStep("Title", "clear"))
        assertEquals("", title)
    }
}

class SemanticsInputActionsTest : InputActionsTest(Via.Semantics)

class RegistryInputActionsTest : InputActionsTest(Via.Registry)
