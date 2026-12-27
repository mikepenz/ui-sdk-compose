package com.mikepenz.uisdk.compose.semantics

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test

/** A row a `LazyColumn` has taken away can still be asked for its semantics, when what they read changes. */
@OptIn(ExperimentalTestApi::class)
class DetachedSemanticsTest {
    private fun ComposeUiTest.scrollAndSelect(row: Modifier) {
        val state = LazyListState()
        var lit by mutableStateOf(0)
        setContent {
            LazyColumn(Modifier.height(100.dp), state) {
                items(100) { i -> BasicText("$i", Modifier.height(20.dp).semantics { selected = lit == i }.then(row)) }
            }
        }
        for (n in listOf(10, 20, 30, 40, 0, 50, 5, 60)) {
            runOnIdle {
                state.requestScrollToItem(n)
                lit = n
            }
            onNodeWithText("$n").assertIsSelected()
        }
    }

    @Test
    fun agentNodeOfARecycledRow() = runComposeUiTest { scrollAndSelect(Modifier.agentNode()) }

    @Test
    fun platformRoleOfARecycledRow() = runComposeUiTest { scrollAndSelect(Modifier.platformRole(RoleInfo(UiRole.Option))) }
}
