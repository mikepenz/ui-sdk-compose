@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.resizable.Resizable
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val ACTIONS = setOf("resizable.setLayout")

abstract class ResizableActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<List<Double>, ChangeSource>>()

    @Composable
    private fun Demo() {
        Resizable(
            Modifier.size(200.dp, 100.dp).agentLabel("Editor"),
            onLayoutChange = { next, details -> changes += next to details.source },
        ) {
            ResizablePanel(id = "files") {}
            ResizableHandle(Modifier.width(4.dp).fillMaxHeight())
            ResizablePanel(id = "code") {}
        }
    }

    @Test
    fun theListedActionSetsEveryPanel() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Demo() }) {
        val before = snapshot()
        assertTrue("run=[setLayout(size...)]" in before, before)
        assertTrue("files 50%, code 50%" in before, before)
        ok(runStep("Editor", "setLayout", "25", "75"))
        assertEquals(listOf(listOf(25.0, 75.0) to ChangeSource.Agent), changes)
    }
}

class SemanticsResizableActionsTest : ResizableActionsTest(Via.Semantics)

class RegistryResizableActionsTest : ResizableActionsTest(Via.Registry)
