@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val ACTIONS = setOf("tree.expand", "tree.setValue")

private val ITEMS = listOf(TreeItemData("s", "Sources", children = listOf(TreeItemData("m", "Main"))), TreeItemData("r", "Readme"))

abstract class TreeActionsTest(private val via: Via) {
    private val changes = mutableListOf<Pair<List<String>, ChangeSource>>()

    @Composable
    private fun Files() {
        Tree(
            ITEMS,
            Modifier.agentLabel("Files"),
            onExpandedChange = { next, details -> changes += next.toList() to details.source },
            onValueChange = { next, details -> changes += listOfNotNull(next) to details.source },
        ) {
            TreeItems { item -> TreeItemLabel(Modifier.size(100.dp, 20.dp).named(via, item.label)) { BasicText(item.label) } }
        }
    }

    @Test
    fun listedActionsRunByTheLabelsOfTheRows() = agentTest(via, AgentPolicy(actions = ACTIONS), content = { Files() }) {
        assertTrue("run=[expand(item)|setValue(item...)]" in snapshot(), snapshot())
        ok(runStep("Files", "expand", "Sources"))
        ok(runStep("Files", "setValue", "Main"))
        assertEquals(listOf(listOf("s") to ChangeSource.Agent, listOf("m") to ChangeSource.Agent), changes)
    }
}

class SemanticsTreeActionsTest : TreeActionsTest(Via.Semantics)

class RegistryTreeActionsTest : TreeActionsTest(Via.Registry)
