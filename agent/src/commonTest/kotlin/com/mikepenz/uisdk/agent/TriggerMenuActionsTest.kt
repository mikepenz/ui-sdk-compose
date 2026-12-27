@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.triggermenu.TriggerDefinition
import com.mikepenz.uisdk.components.triggermenu.TriggerItem
import com.mikepenz.uisdk.components.triggermenu.TriggerMenu
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val TRIGGER_MENU_ACTIONS = setOf("trigger-menu.setOpen", "trigger-menu.insert", "trigger-menu.choose")

/** The named actions of a trigger menu, through the bridge. */
abstract class TriggerMenuActionsTest(private val via: Via) {
    private val text = TextFieldState()

    @Composable
    private fun Editor() {
        TriggerMenu(triggers = listOf(TriggerDefinition("@", items = listOf(TriggerItem("alice", "Alice")))), textState = text) {
            TriggerMenuInput(Modifier.size(200.dp, 30.dp).agentLabel("Message"))
            TriggerMenuContent { TriggerMenuList { o -> TriggerMenuItem(o.value) { BasicText(o.label, Modifier.named(via, o.label)) } } }
        }
    }

    @Test
    fun theyStayOfferedWhileTheMenuIsOpen() = agentTest(via, AgentPolicy(actions = TRIGGER_MENU_ACTIONS), content = { Editor() }) {
        val row = "run=[setOpen(open)|insert(text)|choose(item)]"
        assertTrue(row in snapshot(), snapshot())
        ok(runStep("Message", "insert", "@"))
        assertTrue(row in snapshot(), snapshot())
        ok(runStep("Message", "choose", "Alice"))
        assertEquals("@Alice ", text.text.toString())
    }
}

class SemanticsTriggerMenuActionsTest : TriggerMenuActionsTest(Via.Semantics)

class RegistryTriggerMenuActionsTest : TriggerMenuActionsTest(Via.Registry)
