@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val NUMBER_ACTIONS = setOf("number-input.setValue", "number-input.increment", "number-input.decrement")

/** The named actions of a number input, through the bridge. */
abstract class NumberInputActionsTest(private val via: Via) {
    private var value: Double? = null

    @Test
    fun theyAreOfferedAndRun() = agentTest(
        via,
        AgentPolicy(actions = NUMBER_ACTIONS),
        content = {
            NumberInput(Modifier.agentLabel("Guests"), defaultValue = 1.0, onValueChange = { v, _ -> value = v }) {
                NumberInputControl(Modifier.size(100.dp, 30.dp))
            }
        },
    ) {
        assertTrue("run=[setValue(number)|increment|decrement]" in snapshot(), snapshot())
        ok(runStep("Guests", "setValue", "3"), runStep("Guests", "increment"))
        assertEquals(4.0, value)
        ok(runStep("Guests", "decrement"))
        assertEquals(3.0, value)
    }
}

class SemanticsNumberInputActionsTest : NumberInputActionsTest(Via.Semantics)

class RegistryNumberInputActionsTest : NumberInputActionsTest(Via.Registry)
