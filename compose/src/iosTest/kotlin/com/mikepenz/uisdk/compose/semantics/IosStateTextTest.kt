package com.mikepenz.uisdk.compose.semantics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.tree.rememberTree
import com.mikepenz.uisdk.compose.tree.tree
import com.mikepenz.uisdk.compose.tree.treeItem
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The state text VoiceOver gets for what iOS has no role or trait to say. */
@OptIn(ExperimentalTestApi::class)
class IosStateTextTest {
    private fun ComposeUiTest.stateText(tag: String): String? =
        onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    @Test
    fun checkedStateOfACheckboxAndAMenuItem() = runComposeUiTest {
        setContent {
            Column {
                Box(Modifier.testTag("on").uiRole(UiRole.Checkbox, checked = true))
                Box(Modifier.testTag("off").uiRole(UiRole.MenuItem, checked = false))
                Box(Modifier.testTag("mixed").uiRole(UiRole.Checkbox, mixed = true))
                Box(Modifier.testTag("plain").uiRole(UiRole.MenuItem))
                Box(Modifier.testTag("switch").uiRole(UiRole.Switch, checked = true))
            }
        }
        assertEquals("Checked", stateText("on"))
        assertEquals("Not checked", stateText("off"))
        assertEquals("Mixed", stateText("mixed"))
        assertNull(stateText("plain"))
        assertNull(stateText("switch"))
    }

    @Test
    fun positionNeedsIndexAndCountAndIsLocalized() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalScreenReaderStrings provides ScreenReaderStrings(position = { p, c -> "$p von $c" })) {
                Column {
                    Box(Modifier.testTag("both").uiRole(UiRole.Option, index = 1, count = 5))
                    Box(Modifier.testTag("index").uiRole(UiRole.Option, index = 1))
                }
            }
        }
        assertEquals("2 von 5", stateText("both"))
        assertNull(stateText("index"))
    }

    @Test
    fun aListboxOptionSaysItsPosition() = runComposeUiTest {
        setContent {
            val controller = rememberOptionList(listOf(ListOption("a"), ListOption("b")))
            Column(Modifier.optionList(controller)) {
                controller.options().forEach { Box(Modifier.testTag(it.value).size(80.dp, 20.dp).optionListItem(controller, it.value)) }
            }
        }
        assertEquals("2 of 2", stateText("b"))
    }

    @Test
    fun aTreeRowSaysItsLevelBelowTheFirstAndItsPosition() = runComposeUiTest {
        val data = listOf(TreeItemData("a", "A", children = listOf(TreeItemData("b", "B"))))
        setContent {
            val controller = rememberTree(data, defaultExpanded = listOf("a"))
            Column(Modifier.tree(controller)) {
                controller.rows().forEach { row ->
                    Row(Modifier.testTag(row.item.value).size(80.dp, 20.dp).treeItem(controller, row.item.value)) {}
                }
            }
        }
        assertEquals("expanded, 1 of 1", stateText("a"))
        assertEquals("Level 2, 1 of 1", stateText("b"))
    }
}
