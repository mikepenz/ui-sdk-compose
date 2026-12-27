@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.stepper.Stepper
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

abstract class StepperActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<String?, ChangeSource>>()

    @Composable
    private fun Demo() {
        Stepper(Modifier.agentLabel("Choice"), onValueChange = { next, details -> changes += next to details.source }) {
            StepperList {
                listOf("first" to "One", "second" to "Two").forEach { (v, label) -> StepperItem(v) { StepperTrigger(Modifier.size(100.dp, 20.dp).named(via, label)) { BasicText(label) } } }
            }
        }
    }

    @Test
    fun theListedActionTakesAnOptionByItsLabel() =
        agentTest(via, AgentPolicy(actions = setOf("stepper.setValue")), content = { Demo() }) {
            assertTrue("run=[setValue(item)]" in snapshot(), snapshot())
            ok(runStep("Choice", "setValue", "second"))
            assertEquals(listOf<Pair<String?, ChangeSource>>("second" to ChangeSource.Agent), changes)
        }
}

class SemanticsStepperActionsTest : StepperActionsTest(Via.Semantics)

class RegistryStepperActionsTest : StepperActionsTest(Via.Registry)
