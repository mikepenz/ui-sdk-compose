@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.semantics.AgentScope
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentSecret
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LazyRowMarkModifierTest {
    private val options = listOf(ListOption("a", "Apple"))

    private fun fails(field: String, content: @Composable () -> Unit) {
        val error = assertFailsWith<IllegalStateException> {
            runComposeUiTest {
                setContent(content)
                waitForIdle()
            }
        }
        assertTrue(field in error.message.orEmpty(), error.message)
    }

    @Composable
    private fun LazySelect(item: @Composable com.mikepenz.uisdk.components.select.SelectContentScope<String>.() -> Unit) {
        Select(items = options, defaultOpen = true) {
            SelectTrigger(Modifier.size(100.dp, 30.dp)) { BasicText("one") }
            SelectContent { item() }
        }
    }

    @Test
    fun aMarkOnASelectRowFails() = fails("agentHidden = true") {
        LazySelect { SelectList(Modifier.height(100.dp)) { SelectItem(it.value, Modifier.agentHidden()) { BasicText("x") } } }
    }

    @Test
    fun aMarkAroundASelectRowFails() = fails("agentSecret = true") {
        LazySelect { SelectList(Modifier.height(100.dp)) { Box(Modifier.agentSecret()) { SelectItem(it.value) { BasicText("x") } } } }
    }

    @Test
    fun aScopeAroundASelectRowFails() = fails("ListOption") {
        LazySelect { SelectList(Modifier.height(100.dp)) { AgentScope(hidden = true) { SelectItem(it.value) { BasicText("x") } } } }
    }

    @Composable
    private fun OwnList(modifier: (Modifier) -> Modifier) {
        val list = rememberOptionList(options)
        LazyColumn(Modifier.height(100.dp).optionList(list), state = list.listState) {
            optionListItems(list) { Box(modifier(Modifier).size(50.dp)) { BasicText(it.label) } }
        }
    }

    @Test
    fun aMarkBeforeOptionListItemFails() = fails("agentConfirm") {
        val list = rememberOptionList(options)
        LazyColumn(Modifier.height(100.dp).optionList(list), state = list.listState) {
            optionListItems(list) { Box(Modifier.agentConfirm("x").padding(1.dp).optionListItem(list, it.value)) { BasicText(it.label) } }
        }
    }

    @Test
    fun aMarkAfterOptionListItemFails() = fails("agentHidden = true") {
        val list = rememberOptionList(options)
        LazyColumn(Modifier.height(100.dp).optionList(list), state = list.listState) {
            optionListItems(list) { Box(Modifier.optionListItem(list, it.value).padding(1.dp).agentHidden()) { BasicText(it.label) } }
        }
    }

    @Test
    fun aMarkOnALazyTreeRowFails() = fails("TreeItemData") {
        Tree(listOf(TreeItemData("a", "Apple"))) {
            TreeItems(Modifier.height(100.dp)) { TreeItemLabel(Modifier.agentHidden()) { BasicText(it.label) } }
        }
    }

    @Test
    fun aMarkOnARowOfALazyListOfTheAppsOwnFails() = fails("TreeItemData") {
        Tree(listOf(TreeItemData("a", "Apple"))) {
            LazyColumn(Modifier.height(100.dp)) {
                items(rows.size) { i ->
                    TreeItem(rows[i].item.value, Modifier.agentConfirm("x")) { TreeItemLabel { BasicText(it.label) } }
                }
            }
        }
    }

    @Test
    fun marksElsewhereWork() = runComposeUiTest {
        var late by mutableStateOf<Modifier>(Modifier)
        setContent {
            // A container, and what is inside a row.
            Box(Modifier.agentConfirm("container")) {
                LazySelect {
                    SelectList(Modifier.height(100.dp).then(late)) {
                        SelectItem(it.value) { BasicText("x", Modifier.agentSecret()) }
                    }
                }
            }
            // Eager rows may be marked.
            Tree(listOf(TreeItemData("a", "Apple"))) {
                rows.forEach { row -> TreeItem(row.item.value, Modifier.agentHidden()) { TreeItemLabel { BasicText(it.label) } } }
            }
            Select(items = options, defaultOpen = true) {
                SelectContent { SelectItem("a", Modifier.agentHidden()) { BasicText("eager") } }
            }
            // An eager group as a whole in a lazy list of the app.
            LazyColumn(Modifier.height(100.dp)) {
                item {
                    Tree(listOf(TreeItemData("a", "Apple"))) {
                        rows.forEach { row -> TreeItem(row.item.value, Modifier.agentHidden()) { TreeItemLabel { BasicText(it.label) } } }
                    }
                }
            }
        }
        waitForIdle()
        late = Modifier.agentHidden()
        waitForIdle()
    }
}
