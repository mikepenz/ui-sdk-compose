package com.mikepenz.uisdk.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.list.OptionListHandle
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlin.test.Test
import kotlin.test.assertTrue

/** One arrow key recomposes the item left and the item entered, not every item of the collection. */
@OptIn(ExperimentalTestApi::class, InternalComposeTracingApi::class)
class RecompositionTest {
    private val values = List(ITEMS) { "v$it" }

    private class Counter(private val part: String) : CompositionTracer {
        var runs = 0

        override fun isTraceInProgress(): Boolean = true

        override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
            if (info.substringBefore(" (").endsWith(".$part")) runs++
        }

        override fun traceEventEnd() = Unit
    }

    private fun ComposeUiTest.assertArrowRecomposesTwo(part: String, key: Key = Key.DirectionDown) {
        onNodeWithTag("v0").requestFocus()
        waitForIdle()
        // Settles what changes for all once: the direction tabs report after their first move.
        press(key)
        onNodeWithTag("v1").assertIsFocused()
        waitForIdle()
        val counter = Counter(part)
        Composer.setTracer(counter)
        try {
            press(key)
        } finally {
            Composer.setTracer(null)
        }
        onNodeWithTag("v2").assertIsFocused()
        println("$part: ${counter.runs} runs of $ITEMS items")
        assertTrue(counter.runs in 1..MAX_RUNS, "$part ran ${counter.runs} times for one arrow key over $ITEMS items")
    }

    private fun item(value: String): Modifier = Modifier.testTag(value).size(10.dp)

    @Test
    fun radio() = runComposeUiTest {
        setContent {
            RadioGroup<String>(defaultValue = "v0") { Column { values.forEach { Radio(it, item(it)) {} } } }
        }
        assertArrowRecomposesTwo("Radio")
    }

    @Test
    fun optionList() = runComposeUiTest {
        val options = values.map { ListOption(it) }
        setContent { Options(options, follow = false) }
        assertArrowRecomposesTwo("Option")
    }

    @Test
    fun optionListSelectionFollowingFocus() = runComposeUiTest {
        val options = values.map { ListOption(it) }
        setContent { Options(options, follow = true) }
        assertArrowRecomposesTwo("Option")
    }

    @Composable
    private fun Options(options: List<ListOption<String>>, follow: Boolean) {
        val selection = rememberSelection(values)
        val list = rememberOptionList(options, selection = selection, selectionFollowsFocus = follow)
        LazyColumn(Modifier.height(400.dp).optionList(list), list.listState) {
            optionListItems(list) { Option(list, it.value) }
        }
    }

    @Composable
    private fun Option(list: OptionListHandle<String>, value: String) {
        Box(item(value).optionListItem(list, value))
    }

    @Test
    fun menu() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Menu(open = true, onOpenChange = { _, _ -> }) {
                    MenuTrigger(Modifier.size(10.dp)) {}
                    MenuContent { Column { values.forEach { MenuItem(it, item(it)) {} } } }
                }
            }
        }
        waitForIdle()
        assertArrowRecomposesTwo("MenuItemBase")
    }

    @Test
    fun tabs() = runComposeUiTest {
        setContent {
            Tabs<String>(defaultValue = "v0") { TabsList { values.forEach { TabsTab(it, item(it)) {} } } }
        }
        assertArrowRecomposesTwo("TabsTab", Key.DirectionRight)
    }

    @Test
    fun tree() = runComposeUiTest {
        val items = values.map { TreeItemData(it, it) }
        setContent { Tree(items) { TreeItems { TreeItemLabel(item(it.value)) {} } } }
        assertArrowRecomposesTwo("TreeItem")
    }

    private companion object {
        const val ITEMS = 20

        // Old and new item, each at most twice: focus and selection may land in different frames.
        const val MAX_RUNS = 4
    }
}
