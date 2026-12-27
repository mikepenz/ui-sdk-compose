@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.combobox.ComboboxReason
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val COMBOBOX_ACTIONS = setOf("combobox.setOpen", "combobox.setValue", "combobox.clear", "combobox.setQuery")

private const val ROW = "run=[setOpen(open)|setValue(item...)|clear|setQuery(query)]"

/** The named actions of a combobox, through the bridge. */
abstract class ComboboxActionsTest(private val via: Via) {
    private val values = mutableListOf<Triple<List<String>, ComboboxReason, ChangeSource>>()

    @Composable
    private fun Fruit(trigger: Boolean) {
        Combobox(
            items = listOf(ListOption("apple", "Apple"), ListOption("banana", "Banana")),
            onValueChange = { v, d -> values += Triple(listOfNotNull(v), d.reason, d.source) },
        ) {
            ComboboxInput(Modifier.size(120.dp, 30.dp).agentLabel("Fruit"))
            if (trigger) ComboboxTrigger(Modifier.size(30.dp)) { BasicText("v", Modifier.named(via, "Show fruit")) }
            ComboboxContent { Column { ComboboxList { o -> ComboboxItem(o.value) { BasicText(o.label, Modifier.named(via, o.label)) } } } }
        }
    }

    private fun theyStayOfferedAndRun(trigger: Boolean) =
        agentTest(via, AgentPolicy(actions = COMBOBOX_ACTIONS), content = { Fruit(trigger) }) {
            assertTrue(ROW in snapshot(), snapshot())
            ok(runStep("Fruit", "setOpen", "true"))
            assertTrue(ROW in snapshot(), snapshot())
            ok(runStep("Fruit", "setValue", "Banana"))
            ok(runStep("Fruit", "setQuery", "app"))
            assertTrue(ROW in snapshot(), snapshot())
            ok(runStep("Fruit", "setOpen", "false"))
            ok(runStep("Fruit", "clear"))
            assertEquals(
                listOf(listOf("banana"), emptyList()).map { Triple(it, ComboboxReason.Imperative, ChangeSource.Agent) },
                values,
            )
        }

    @Test
    fun theyStayOfferedWhileTheListIsOpen() = theyStayOfferedAndRun(trigger = false)

    @Test
    fun alsoWithATrigger() = theyStayOfferedAndRun(trigger = true)
}

class SemanticsComboboxActionsTest : ComboboxActionsTest(Via.Semantics)

class RegistryComboboxActionsTest : ComboboxActionsTest(Via.Registry)
