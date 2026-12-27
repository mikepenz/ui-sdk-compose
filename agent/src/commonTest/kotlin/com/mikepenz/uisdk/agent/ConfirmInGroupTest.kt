package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.checkbox.CheckboxGroup
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class Guarded {
    var chosen by mutableStateOf(emptySet<String>())
    var wiped = 0
}

@Composable
private fun GuardedScreen(s: Guarded, via: Via) {
    Column {
        CheckboxGroup(value = s.chosen, onValueChange = { next, _ -> s.chosen = next }) {
            Row {
                Checkbox(Modifier.size(20.dp), value = "logs") {}
                BasicText("Logs", Modifier.named(via, "Logs"))
                Checkbox(Modifier.size(20.dp).agentConfirm("Shares your data"), value = "share") {}
                BasicText("Share", Modifier.named(via, "Share"))
            }
        }
        Menu(onAction = { value, _ -> if (value == "wipe") s.wiped++ }) {
            MenuTrigger(Modifier.agentLabel("Actions")) { BasicText("Actions") }
            MenuContent {
                Column {
                    MenuItem("wipe", Modifier.agentConfirm("Wipes everything"), label = "Wipe") { BasicText("Wipe") }
                }
            }
        }
    }
}

/** A confirm-marked control stays guarded when a step reaches it through the group or menu that holds it. */
abstract class ConfirmInGroupTest(private val via: Via) {
    private val s = Guarded()

    private fun guarded(policy: AgentPolicy = AgentPolicy(), block: suspend AgentHarness.() -> Unit) =
        agentTest(via, policy, { GuardedScreen(s, via) }, block)

    @Test
    fun settingAGroupDoesNotTickAConfirmCheckboxWithoutAPolicy() = guarded {
        val group = ref("checkbox-group")
        val reply = act(set(group, "[\"Share\"]"))
        assertTrue(reply.isError && "Shares your data" in reply.text, reply.text)
        assertEquals(emptySet(), s.chosen)
    }

    @Test
    fun settingAGroupAsksThePolicyAboutAConfirmCheckbox(): TestResult {
        val asked = mutableListOf<AgentStep>()
        return guarded(AgentPolicy(allow = { asked += it; it.confirm == null })) {
            val reply = act(set(ref("checkbox-group"), "[\"Share\"]"))
            assertTrue(reply.isError && "not approved" in reply.text, reply.text)
            assertEquals("Shares your data", asked.last().confirm)
            assertEquals(emptySet(), s.chosen)
        }
    }

    @Test
    fun choosingAConfirmMenuItemAsksThePolicy(): TestResult {
        val asked = mutableListOf<AgentStep>()
        return guarded(AgentPolicy(allow = { asked += it; it.confirm == null })) {
            for (step in listOf(set("Actions", str("Wipe")), click("Wipe"))) {
                val reply = act(step)
                assertTrue(reply.isError && "not approved" in reply.text, step + "\n" + reply.text)
                assertEquals("Wipes everything", asked.last().confirm)
                assertEquals(0, s.wiped)
            }
        }
    }

    @Test
    fun anApprovedConfirmMenuItemRunsOnce(): TestResult {
        val asked = mutableListOf<AgentStep>()
        return guarded(AgentPolicy(allow = { asked += it; true })) {
            ok(set("Actions", str("Wipe")))
            assertEquals(1, s.wiped)
            assertEquals(listOf("Wipes everything"), asked.mapNotNull { it.confirm })
        }
    }
}

class SemanticsConfirmInGroupTest : ConfirmInGroupTest(Via.Semantics)

class RegistryConfirmInGroupTest : ConfirmInGroupTest(Via.Registry)
