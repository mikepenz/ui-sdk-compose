@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.autocomplete.AutocompleteReason
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val AUTOCOMPLETE_ACTIONS = setOf("autocomplete.setOpen", "autocomplete.setValue", "autocomplete.clear")

/** The named actions of an autocomplete, through the bridge. */
abstract class AutocompleteActionsTest(private val via: Via) {
    private val values = mutableListOf<Triple<String, AutocompleteReason, ChangeSource>>()

    @Composable
    private fun Fruit() {
        Autocomplete(
            items = listOf(ListOption("Apple", "Apple"), ListOption("Banana", "Banana")),
            onValueChange = { v, d -> values += Triple(v, d.reason, d.source) },
        ) {
            AutocompleteInput(Modifier.size(120.dp, 30.dp).agentLabel("Fruit"))
            AutocompleteContent { Column { AutocompleteList { o -> AutocompleteItem(o.value) { BasicText(o.label, Modifier.named(via, o.label)) } } } }
        }
    }

    @Test
    fun theyStayOfferedWhileTheListIsOpen() = agentTest(via, AgentPolicy(actions = AUTOCOMPLETE_ACTIONS), content = { Fruit() }) {
        val row = "run=[setOpen(open)|setValue(text)|clear]"
        assertTrue(row in snapshot(), snapshot())
        ok(runStep("Fruit", "setOpen", "true"))
        assertTrue(row in snapshot(), snapshot())
        ok(runStep("Fruit", "setValue", "Banana"))
        ok(runStep("Fruit", "setOpen", "false"))
        ok(runStep("Fruit", "clear"))
        assertEquals(listOf("Banana", "").map { Triple(it, AutocompleteReason.Imperative, ChangeSource.Agent) }, values)
    }
}

class SemanticsAutocompleteActionsTest : AutocompleteActionsTest(Via.Semantics)

class RegistryAutocompleteActionsTest : AutocompleteActionsTest(Via.Registry)
