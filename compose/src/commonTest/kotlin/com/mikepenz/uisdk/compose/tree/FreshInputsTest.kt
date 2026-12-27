package com.mikepenz.uisdk.compose.tree

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Callers must not have to memoize the items, lists or callbacks they pass to `rememberTree`. */
@OptIn(ExperimentalTestApi::class)
class FreshInputsTest {
    private fun data() = listOf(
        TreeItemData(
            "fruits",
            "Fruits",
            children = listOf(
                TreeItemData("apple", "Apple"),
                TreeItemData("banana", "Banana", disabled = true),
                TreeItemData("cherry", "Cherry"),
            ),
        ),
        TreeItemData("veg", "Vegetables", children = listOf(TreeItemData("carrot", "Carrot"))),
    )

    @Test
    fun freshItemsListAndCallbacksDoNotLoopRecomposition() = runComposeUiTest {
        var compositions = 0
        var expanded by mutableStateOf(listOf("fruits"))
        lateinit var c: TreeHandle
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val seen = mutableListOf<String>()
            c = rememberTree(
                items = data(),
                expanded = expanded.toList(),
                onExpandedChange = { next, _ -> expanded = next },
                value = emptyList(),
                onValueChange = { next, _ -> seen += next },
                checked = emptyList(),
                onCheckedChange = { next, _ -> seen += next },
                onAction = { seen += it },
                typeahead = { _, _, _ -> null },
                reveal = { },
            )
            Column(Modifier.tree(c)) {
                c.rows().forEach { Box(Modifier.testTag(it.item.value).size(20.dp).treeItem(c, it.item.value)) }
            }
        }
        waitForIdle()
        assertTrue(compositions < 6, "recomposed $compositions times with identical inputs")
        assertEquals(listOf("fruits", "apple", "banana", "cherry", "veg"), c.rows().map { it.item.value })
        onNodeWithTag("banana").assertIsNotEnabled()
        onNodeWithTag("fruits").requestFocus().assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("apple").assertIsFocused()
        press(Key.DirectionLeft)
        onNodeWithTag("fruits").assertIsFocused()
        press(Key.DirectionLeft)
        runOnIdle { assertEquals(emptyList(), expanded) }
        assertTrue(compositions < 40, "recomposed $compositions times")
    }

    @Test
    fun uncontrolledTreeWithFreshItemsSettlesAndPicksUpRealChanges() = runComposeUiTest {
        var compositions = 0
        var extra by mutableStateOf(false)
        lateinit var c: TreeHandle
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val items = if (extra) data() + TreeItemData("nuts", "Nuts") else data()
            c = rememberTree(items = items, defaultExpanded = listOf("fruits"), disabled = false)
            Column(Modifier.tree(c)) {
                c.rows().forEach { Box(Modifier.testTag(it.item.value).size(20.dp).treeItem(c, it.item.value)) }
            }
        }
        waitForIdle()
        assertTrue(compositions < 6, "recomposed $compositions times")
        extra = true
        waitForIdle()
        assertEquals("nuts", c.rows().last().item.value, "a genuinely different tree is picked up")
        assertTrue(compositions < 20, "recomposed $compositions times")
    }
}
