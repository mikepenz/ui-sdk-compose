@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.checkbox.CheckboxGroup
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.number.CheckedState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val ACTIONS = setOf("checkbox.setChecked", "checkbox-group.setValue", "checkbox-group.setAll")

abstract class CheckboxActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<Set<String>, ChangeSource>>()
    private val checked = mutableListOf<Pair<CheckedState, ChangeSource>>()

    @Composable
    private fun Toppings(confirm: Boolean = false, hidden: Boolean = false) {
        Column {
            Checkbox(
                Modifier.size(100.dp, 20.dp).named(via, "Newsletter"),
                onCheckedChange = { next, details -> checked += next to details.source },
            ) { BasicText("Newsletter") }
            CheckboxGroup<String>(Modifier.agentLabel("Toppings"), onValueChange = { next, details -> changes += next to details.source }) {
                Column {
                    listOf("cheese", "basil").forEach { topping ->
                        val mark = when {
                            topping != "basil" -> Modifier
                            confirm -> Modifier.agentConfirm("costs money")
                            hidden -> Modifier.agentHidden()
                            else -> Modifier
                        }
                        val name = topping.replaceFirstChar { it.uppercase() } + " topping"
                        Checkbox(mark.size(100.dp, 20.dp).named(via, name), value = topping) { BasicText(name) }
                    }
                }
            }
        }
    }

    @Test
    fun listedActionsRunAsTheAgent() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Toppings() }) {
        val screen = snapshot()
        assertTrue("run=[setValue(item...)|setAll(checked)]" in screen && "=cheese" in screen, screen)
        ok(runStep("Newsletter", "setChecked", "true"))
        ok(runStep("Toppings", "setValue", "basil"))
        ok(runStep("Toppings", "setAll", "true"))
        assertEquals(listOf(CheckedState.Checked to ChangeSource.Agent), checked)
        assertEquals(listOf(setOf("basil") to ChangeSource.Agent, setOf("cheese", "basil") to ChangeSource.Agent), changes)
    }

    @Test
    fun aBoxOfTheGroupIsAlsoNamedByItsLabel() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Toppings() }) {
        ok(runStep("Toppings", "setValue", "Basil topping"))
        assertEquals(listOf(setOf("basil") to ChangeSource.Agent), changes)
    }

    @Test
    fun aHiddenBoxCannotBeNamedByLabelOrValue() =
        agentTest(via, AgentPolicy(actions = ACTIONS), content = { Toppings(hidden = true) }) {
            refusedStep(runStep("Toppings", "setValue", "basil"), "names no option")
            refusedStep(runStep("Toppings", "setValue", "Basil topping"), "names no option")
            refusedStep(runStep("Toppings", "setValue", "cheese", "basil"), "names no option")
            assertEquals(emptyList(), changes)
        }

    @Test
    fun aMarkedCheckboxOfTheGroupNeedsAPerson() =
        agentTest(via, AgentPolicy(actions = ACTIONS), content = { Toppings(confirm = true) }) {
            val reply = act(runStep("Toppings", "setAll", "true"))
            assertTrue(reply.isError && "needs a person" in reply.text, reply.text)
            assertEquals(emptyList(), changes)
        }
}

class SemanticsCheckboxActionsTest : CheckboxActionsTest(Via.Semantics)

class RegistryCheckboxActionsTest : CheckboxActionsTest(Via.Registry)
