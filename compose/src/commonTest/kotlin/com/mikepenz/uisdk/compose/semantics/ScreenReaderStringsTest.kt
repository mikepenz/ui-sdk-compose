package com.mikepenz.uisdk.compose.semantics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.hasExpandedState
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.tree.rememberTree
import com.mikepenz.uisdk.compose.tree.tree
import com.mikepenz.uisdk.compose.tree.treeItem
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlin.test.Test
import kotlin.test.assertEquals

/** The words of [LocalScreenReaderStrings] wherever every platform reads them, and what wins over them. */
@OptIn(ExperimentalTestApi::class)
class ScreenReaderStringsTest {
    private val german = ScreenReaderStrings(expanded = "Offen", collapsed = "Zu", level = { "Ebene $it" })

    private fun ComposeUiTest.stateText(tag: String): String? =
        onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    @Test
    fun aRoleTreeItemFollowsTheStringsAlsoWhenTheyChange() = runComposeUiTest {
        var strings by mutableStateOf(german)
        setContent {
            CompositionLocalProvider(LocalScreenReaderStrings provides strings) {
                Box(Modifier.testTag("n").uiRole(UiRole.TreeItem, expanded = true, level = 2))
            }
        }
        assertEquals("Offen, Ebene 2", stateText("n"))
        strings = ScreenReaderStrings()
        waitForIdle()
        assertEquals("Expanded, Level 2", stateText("n"))
    }

    @Test
    fun theWordsOfACallWinOverTheStrings() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalScreenReaderStrings provides german) {
                Box(Modifier.testTag("n").uiRole(UiRole.TreeItem, expanded = false, collapsedText = "Geschlossen"))
            }
        }
        assertEquals("Geschlossen", stateText("n"))
    }

    @Test
    fun aStateTextOfTheElementItselfWins() = runComposeUiTest {
        setContent {
            Column {
                Box(Modifier.testTag("param").uiRole(UiRole.TreeItem, level = 2, stateDescription = "busy"))
                Box(Modifier.testTag("after").uiRole(UiRole.TreeItem, level = 2).semantics { stateDescription = "busy" })
                Box(Modifier.testTag("before").semantics { stateDescription = "busy" }.uiRole(UiRole.TreeItem, level = 2))
                Box(Modifier.testTag("box").uiRole(UiRole.Checkbox, checked = true).semantics { stateDescription = "busy" })
                Box(Modifier.testTag("item").uiRole(UiRole.MenuItem, checked = true, index = 0, count = 2).semantics { stateDescription = "busy" })
            }
        }
        listOf("param", "after", "before", "box", "item").forEach { assertEquals("busy", stateText(it), it) }
    }

    @Test
    fun aPopupTriggerSaysItsStateInTheStrings() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalScreenReaderStrings provides german) {
                PopupHost {
                    val popup = rememberPopup(popoverPreset)
                    Box(Modifier.size(40.dp).testTag("trigger").popupTrigger(popup))
                }
            }
        }
        onNodeWithTag("trigger").assert(hasExpandedState("Zu", false))
    }

    @Test
    fun aTreeRowSaysItsStateInTheStringsInLowerCase() = runComposeUiTest {
        val data = listOf(TreeItemData("a", "A", children = listOf(TreeItemData("b", "B"))))
        setContent {
            CompositionLocalProvider(LocalScreenReaderStrings provides german) {
                val controller = rememberTree(data)
                Column(Modifier.tree(controller)) {
                    controller.rows().forEach { row ->
                        Row(Modifier.testTag(row.item.value).size(80.dp, 20.dp).treeItem(controller, row.item.value)) {}
                    }
                }
            }
        }
        onNodeWithTag("a").assert(hasExpandedState("zu", false))
    }
}
