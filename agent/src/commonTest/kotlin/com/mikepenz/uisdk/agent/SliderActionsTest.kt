@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val ACTIONS = setOf("slider.setValue")

abstract class SliderActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<Any?, ChangeSource>>()

    @Composable
    private fun Demo() {
        Slider(Modifier.agentLabel("Volume"), onValueChange = { next, details -> changes += next to details.source }) {}
    }

    @Test
    fun listedActionsRunAsTheAgent() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Demo() }) {
        assertTrue("run=[setValue(number...)]" in snapshot(), snapshot())
        ok(runStep("Volume", "setValue", "40"))
        assertEquals(listOf<Any?>(40.0), changes.map { it.first })
        assertTrue(changes.all { it.second == ChangeSource.Agent }, "$changes")
    }
}

class SemanticsSliderActionsTest : SliderActionsTest(Via.Semantics)

class RegistrySliderActionsTest : SliderActionsTest(Via.Registry)
