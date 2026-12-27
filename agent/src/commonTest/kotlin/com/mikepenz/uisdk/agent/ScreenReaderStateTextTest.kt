@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.collapsible.Collapsible
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.navigationmenu.NavigationMenu
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlinx.coroutines.awaitCancellation
import kotlin.test.Test
import kotlin.test.assertEquals

/** The components' state text is in the app's words; what an agent reads as busy and open does not depend on them. */
class ScreenReaderStateTextTest {
    private val words = ScreenReaderStrings(expanded = "XX", collapsed = "XX", busy = "XX", loading = "XX")
    private val tree = listOf(TreeItemData("src", "src", children = listOf(TreeItemData("main", "main.kt"))))

    @Composable
    private fun Widgets() {
        Column {
            Button(onClick = { awaitCancellation() }, modifier = Modifier.testTag("save").size(80.dp, 30.dp)) { BasicText("Save") }
            Collapsible(defaultOpen = true) {
                CollapsibleTrigger(Modifier.size(80.dp, 30.dp)) { BasicText("More") }
            }
            NavigationMenu {
                NavigationMenuList {
                    NavigationMenuItem("products") {
                        NavigationMenuTrigger(Modifier.size(80.dp, 30.dp)) { BasicText("Products") }
                    }
                }
            }
            Tree(items = tree) {
                TreeItems { _ -> TreeItemLabel(Modifier.size(80.dp, 20.dp)) { BasicText("src") } }
            }
        }
    }

    private fun sameScreen(strings: ScreenReaderStrings) =
        agentTest(Via.Semantics, content = { CompositionLocalProvider(LocalScreenReaderStrings provides strings) { Widgets() } }) {
            test.onNodeWithTag("save").performClick()
            test.waitForIdle()
            assertEquals(SCREEN, snapshot())
        }

    @Test
    fun theAgentSeesBusyAndOpen() = sameScreen(ScreenReaderStrings())

    @Test
    fun otherWordsForScreenReadersChangeNothingForTheAgent() = sameScreen(words)

    /** The highlighted option is announced for screen readers; an agent has it from the option and reads it once. */
    @Test
    fun theAnnouncedHighlightAddsNothingToTheScreen() = agentTest(
        Via.Semantics,
        content = {
            Combobox(items = listOf(ListOption("apple", "Apple"))) {
                ComboboxInput(Modifier.testTag("input").size(200.dp, 30.dp))
                ComboboxContent { ComboboxList { _ -> ComboboxItem("apple") { ComboboxItemText() } } }
            }
        },
    ) {
        test.onNodeWithTag("input").performSemanticsAction(SemanticsActions.RequestFocus)
        test.onNodeWithTag("input").performKeyInput { pressKey(Key.DirectionDown) }
        test.waitForIdle()
        test.onNodeWithContentDescription("Apple").assertExists()
        assertEquals("e1 combobox open [Apple]", snapshot())
    }

    private companion object {
        val SCREEN = listOf(
            "e1 button \"Save\" busy",
            "e2 section \"More\" open",
            "e3 navigation",
            "  e4 button \"Products\"",
            "e5 tree [+src]",
        ).joinToString("\n")
    }
}
