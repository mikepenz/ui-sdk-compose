@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.select.SelectReason
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val SELECT_ACTIONS = setOf("select.setOpen", "select.setValue", "select.clear", "select.setQuery")

/** The named actions of a select, through the bridge. */
abstract class SelectActionsTest(private val via: Via) {
    private val values = mutableListOf<Triple<List<String>, SelectReason, ChangeSource>>()

    @Composable
    private fun Fruit() {
        Select(
            items = listOf(ListOption("apple", "Apple"), ListOption("banana", "Banana")),
            onValueChange = { v, d -> values += Triple(listOfNotNull(v), d.reason, d.source) },
        ) {
            SelectTrigger(Modifier.size(120.dp, 30.dp).agentLabel("Fruit")) { SelectValue(placeholder = "None") }
            SelectContent {
                Column {
                    SelectInput(Modifier.size(120.dp, 30.dp).named(via, "Search"))
                    SelectList { o -> SelectItem(o.value) { BasicText(o.label, Modifier.named(via, o.label)) } }
                }
            }
        }
    }

    @Test
    fun theyStayOfferedWhileTheListIsOpen() = agentTest(via, AgentPolicy(actions = SELECT_ACTIONS), content = { Fruit() }) {
        val row = "run=[setOpen(open)|setValue(item...)|clear|setQuery(query)]"
        assertTrue(row in snapshot(), snapshot())
        ok(runStep("Fruit", "setOpen", "true"))
        assertTrue(row in snapshot(), snapshot())
        ok(runStep("Fruit", "setValue", "banana"))
        ok(runStep("Fruit", "setOpen", "false"))
        ok(runStep("Fruit", "clear"))
        assertEquals(
            listOf(listOf("banana"), emptyList()).map { Triple(it, SelectReason.Imperative, ChangeSource.Agent) },
            values,
        )
    }

    @Test
    fun anOptionOfAClosedListIsChosen() = agentTest(via, AgentPolicy(actions = SELECT_ACTIONS), content = { Fruit() }) {
        ok(runStep("Fruit", "setValue", "Banana"))
        assertEquals(listOf(Triple(listOf("banana"), SelectReason.Imperative, ChangeSource.Agent)), values)
    }
}

class SemanticsSelectActionsTest : SelectActionsTest(Via.Semantics)

class RegistrySelectActionsTest : SelectActionsTest(Via.Registry)
