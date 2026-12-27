@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.waterfall.Waterfall
import com.mikepenz.uisdk.components.waterfall.WaterfallItem
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val ACTIONS = setOf("waterfall.setValue")

abstract class WaterfallActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<String?, ChangeSource>>()

    @Composable
    private fun Timing() {
        Waterfall(
            listOf(WaterfallItem("dns", "lookup", 0.0, 1.0), WaterfallItem("resp", "response", 1.0, 1.0)),
            Modifier.agentLabel("Timing"),
            onValueChange = { next, details -> changes += next to details.source },
        ) {
            WaterfallRows(rowModifier = { Modifier.size(100.dp, 20.dp).named(via, it.item.label) }) { row ->
                WaterfallRowHeader { BasicText(row.label) }
            }
        }
    }

    @Test
    fun theListedActionTakesARowByItsLabel() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Timing() }) {
        assertTrue("run=[setValue(item)]" in snapshot(), snapshot())
        ok(runStep("Timing", "setValue", "response"))
        assertEquals(listOf<Pair<String?, ChangeSource>>("resp" to ChangeSource.Agent), changes)
    }
}

class SemanticsWaterfallActionsTest : WaterfallActionsTest(Via.Semantics)

class RegistryWaterfallActionsTest : WaterfallActionsTest(Via.Registry)
