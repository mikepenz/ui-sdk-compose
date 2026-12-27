package com.mikepenz.uisdk.components.tree

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TreePartsTest {
    private val parts = ReplacedParts()
    private var held: TreeApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) { assertReplaceable("tree", "tree-item", "tree-item-label", "tree-item-indicator", "tree-item-checkbox") }
    }

    @Test
    fun ownPartsAreTheSameTree() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        onNodeWithText("+src").performMouseInput { click() }
        onNodeWithText("main").assertExists()
        assertEquals(setOf("src"), held?.expanded)
        onNodeWithText("main").performMouseInput { click() }
        press(Key.Spacebar)
        assertEquals(setOf("main"), held?.value)
        assertEquals(setOf("main"), held?.checked)
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Tree(
            items = listOf(TreeItemData("src", "src", children = listOf(TreeItemData("main", "main")))),
            modifier = parts.modifier("tree"),
            checkable = true,
            render = parts.render("tree") { modifier, _, content -> Column(modifier) { content() } },
        ) {
            held = api
            for (row in rows) {
                val value = row.item.value
                TreeItem(value, parts.modifier("tree-item"), render = parts.render("tree-item")) { state ->
                    TreeItemLabel(parts.modifier("tree-item-label"), render = parts.render("tree-item-label")) {
                        Row {
                            if (state.branch) {
                                TreeItemIndicator(parts.modifier("tree-item-indicator"), render = parts.render("tree-item-indicator")) {
                                    BasicText("+$value")
                                }
                            }
                            TreeItemCheckbox(parts.modifier("tree-item-checkbox"), render = parts.render("tree-item-checkbox")) {
                                Box(Modifier.size(10.dp))
                            }
                            BasicText(state.label)
                        }
                    }
                }
            }
        }
    }
}
