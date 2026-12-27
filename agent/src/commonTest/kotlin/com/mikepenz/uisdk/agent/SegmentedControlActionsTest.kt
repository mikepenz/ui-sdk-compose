@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControl
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

abstract class SegmentedControlActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<String?, ChangeSource>>()

    @Composable
    private fun Demo() {
        SegmentedControl<String>(Modifier.agentLabel("Choice"), onValueChange = { next, details -> changes += next to details.source }) {
            Row {
                listOf("first" to "One", "second" to "Two").forEach { (v, label) -> SegmentedControlItem(v, Modifier.size(100.dp, 20.dp).named(via, label)) { BasicText(label) } }
            }
        }
    }

    @Test
    fun theListedActionTakesAnOptionByItsLabel() =
        agentTest(via, AgentPolicy(actions = setOf("segmented-control.setValue")), content = { Demo() }) {
            assertTrue("run=[setValue(item)]" in snapshot(), snapshot())
            ok(runStep("Choice", "setValue", "Two"))
            assertEquals(listOf<Pair<String?, ChangeSource>>("second" to ChangeSource.Agent), changes)
        }
}

class SemanticsSegmentedControlActionsTest : SegmentedControlActionsTest(Via.Semantics)

class RegistrySegmentedControlActionsTest : SegmentedControlActionsTest(Via.Registry)
