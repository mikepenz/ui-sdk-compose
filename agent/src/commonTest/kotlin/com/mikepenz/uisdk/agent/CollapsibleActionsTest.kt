@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.collapsible.Collapsible
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val ACTIONS = setOf("collapsible.setOpen")

abstract class CollapsibleActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<Boolean, ChangeSource>>()

    @Composable
    private fun Details(mark: Modifier = Modifier) {
        Collapsible(Modifier.agentLabel("Details"), onOpenChange = { next, details -> changes += next to details.source }) {
            CollapsibleTrigger(mark.size(100.dp, 20.dp).named(via, "Show details")) { BasicText("Show details") }
            CollapsiblePanel { BasicText("The details") }
        }
    }

    @Test
    fun aListedActionOpensIt() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Details() }) {
        assertTrue("run=[setOpen(open)]" in snapshot(), snapshot())
        ok(runStep("Details", "setOpen", "true"))
        assertEquals(listOf(true to ChangeSource.Agent), changes)
    }

    @Test
    fun aMarkedTriggerNeedsAPerson() =
        agentTest(via, AgentPolicy(actions = ACTIONS), content = { Details(Modifier.agentConfirm("costs money")) }) {
            val reply = act(runStep("Details", "setOpen", "true"))
            assertTrue(reply.isError && "needs a person" in reply.text, reply.text)
            assertEquals(emptyList(), changes)
        }
}

class SemanticsCollapsibleActionsTest : CollapsibleActionsTest(Via.Semantics)

class RegistryCollapsibleActionsTest : CollapsibleActionsTest(Via.Registry)
