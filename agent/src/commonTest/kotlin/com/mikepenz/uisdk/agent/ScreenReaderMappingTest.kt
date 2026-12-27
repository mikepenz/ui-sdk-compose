package com.mikepenz.uisdk.agent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.compose.tree.rememberTree
import com.mikepenz.uisdk.compose.tree.tree
import com.mikepenz.uisdk.compose.tree.treeItem
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the screen reader mapping adds to an element (class name, AWT role, state text) changes nothing an agent reads. */
class ScreenReaderMappingTest {
    private val words = ScreenReaderStrings(
        expanded = "XX", collapsed = "XX", checked = "XX", notChecked = "XX", mixed = "XX",
        level = { "XX" }, position = { _, _ -> "XX" },
    )
    private val tree = listOf(TreeItemData("src", "src", children = listOf(TreeItemData("app", "app", children = listOf(TreeItemData("main", "main.kt"))))))

    @Composable
    private fun Widgets() {
        Column {
            BasicText("Wrap", Modifier.clickable {}.uiRole(UiRole.Checkbox, checked = true))
            BasicText("Ruler", Modifier.clickable {}.uiRole(UiRole.MenuItem, checked = false, index = 0, count = 2))
            BasicText("Docs", Modifier.clickable {}.uiRole(UiRole.TreeItem, expanded = true, level = 2, index = 0, count = 3))
            BasicText("Red", Modifier.clickable {}.uiRole(UiRole.Option, selected = true, index = 0, count = 2))
            BasicText("Hours", Modifier.clickable {}.uiRole(UiRole.Spinner, valueNow = 3f, valueRange = 0f..9f, stateDescription = "three"))
            val popup = rememberPopup(popoverPreset)
            BasicText("More", Modifier.popupTrigger(popup))
            val controller = rememberTree(tree, defaultExpanded = listOf("src", "app"))
            Column(Modifier.tree(controller)) {
                controller.rows().forEach { row ->
                    Row(Modifier.size(120.dp, 20.dp).treeItem(controller, row.item.value)) { BasicText(row.item.label) }
                }
            }
        }
    }

    private fun sameScreen(strings: ScreenReaderStrings) =
        agentTest(Via.Semantics, content = { CompositionLocalProvider(LocalScreenReaderStrings provides strings) { Widgets() } }) {
            assertEquals(SCREEN, snapshot())
        }

    @Test
    fun theAgentSeesTheScreen() = sameScreen(ScreenReaderStrings())

    @Test
    fun otherWordsForScreenReadersChangeNothingForTheAgent() = sameScreen(words)

    private companion object {
        val SCREEN = listOf(
            "e1 checkbox \"Wrap\" checked",
            "e2 checkbox \"Ruler\" unchecked",
            "e3 button \"Docs\" open",
            "e4 button \"Red\" selected",
            "e5 picker \"Hours\" =three",
            "e6 button \"More\"",
            "e7 button \"src\" open",
            "e8 button \"app\" open",
            "e9 button \"main.kt\"",
        ).joinToString("\n")
    }
}
