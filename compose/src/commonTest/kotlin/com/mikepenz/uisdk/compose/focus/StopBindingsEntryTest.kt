package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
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
import com.mikepenz.uisdk.compose.list.OptionListHandle
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.compose.selection.cellRangeGroup
import com.mikepenz.uisdk.compose.selection.cellRangeItem
import com.mikepenz.uisdk.compose.selection.rememberCellRange
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.compose.tree.rememberTree
import com.mikepenz.uisdk.compose.tree.tree
import com.mikepenz.uisdk.compose.tree.treeItem
import com.mikepenz.uisdk.core.focus.GridCell
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals

/** Keyboard entry after the tab stop scrolled away, for the other bindings built on the single tab stop. */
@OptIn(ExperimentalTestApi::class)
class StopBindingsEntryTest {
    private val keys = (0 until 100).map { "k$it" }

    private lateinit var list: LazyListState
    private lateinit var scope: CoroutineScope
    private val highlights = ArrayList<String?>()
    private val selections = ArrayList<List<String>>()

    @Composable
    private fun Page(content: @Composable () -> Unit) {
        list = rememberLazyListState()
        scope = rememberCoroutineScope()
        Column {
            Box(Modifier.testTag("before").size(20.dp).focusable())
            content()
            Box(Modifier.testTag("after").size(20.dp).focusable())
        }
    }

    private fun ComposeUiTest.scrollTo(index: Int) {
        runOnIdle { scope.launch { list.scrollToItem(index) } }
        waitForIdle()
    }

    /** Tabs into the group (focusing [first]), back out and scrolls the stop away. */
    private fun ComposeUiTest.enterAndScrollAway(first: String) {
        onNodeWithTag("before").requestFocus()
        press(Key.Tab)
        onNodeWithTag(first).assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("before").assertIsFocused()
        scrollTo(60)
    }

    private fun ComposeUiTest.listboxScene(reveal: Boolean): () -> OptionListHandle<String> {
        lateinit var controller: OptionListHandle<String>
        setContent {
            Page {
                val selection = rememberSelection(keys, onValueChange = { v, _ -> selections.add(v) })
                val c = rememberOptionList(
                    items = keys.map { ListOption(it, it) },
                    selection = selection,
                    selectionFollowsFocus = true,
                    onHighlight = { k, _ -> highlights.add(k) },
                    listState = if (reveal) list else rememberLazyListState(),
                )
                controller = c
                LazyColumn(Modifier.height(100.dp).optionList(c), state = list) {
                    items(keys, key = { it }) { k -> Box(Modifier.testTag(k).fillMaxWidth().height(20.dp).optionListItem(c, k)) }
                }
            }
        }
        return { controller }
    }

    @Test
    fun aListboxRevealsItsStopWithoutHighlightingTheStandIn() = runComposeUiTest {
        val c = listboxScene(reveal = true)
        enterAndScrollAway("k0")
        runOnIdle { highlights.clear() }
        press(Key.Tab)
        onNodeWithTag("k0").assertIsFocused()
        runOnIdle {
            assertEquals("k0", c().highlighted)
            assertEquals(emptyList(), highlights)
            assertEquals(emptyList(), selections)
        }
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun aListboxWithoutRevealHighlightsTheItemThatTakesOverAndSelectsNothing() = runComposeUiTest {
        val c = listboxScene(reveal = false)
        enterAndScrollAway("k0")
        press(Key.Tab)
        onNodeWithTag("k60").assertIsFocused()
        runOnIdle {
            assertEquals("k60", c().highlighted)
            assertEquals(emptyList(), selections)
        }
        press(Key.DirectionDown)
        onNodeWithTag("k61").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun anOptionListWithoutItsListStateHighlightsTheStandIn() = runComposeUiTest {
        lateinit var controller: OptionListHandle<String>
        setContent {
            Page {
                val c = rememberOptionList(items = keys.map { ListOption(it, it) })
                controller = c
                LazyColumn(Modifier.height(100.dp).optionList(c), state = list) {
                    items(keys, key = { it }) { k -> Box(Modifier.testTag(k).fillMaxWidth().height(20.dp).optionListItem(c, k)) }
                }
            }
        }
        enterAndScrollAway("k0")
        press(Key.Tab)
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        onNodeWithTag("k60").assertIsFocused()
        runOnIdle { assertEquals("k60", controller.highlighted) }
    }

    private fun ComposeUiTest.gridScene(reveal: Boolean) = setContent {
        Page {
            val c = rememberGridFocus(
                rows = 100,
                cols = 3,
                reveal = if (reveal) ({ list.scrollToItem(it.row) }) else null,
            )
            LazyColumn(Modifier.height(100.dp).gridFocusGroup(c), state = list) {
                items((0 until 100).toList()) { r ->
                    Row { repeat(3) { col -> Box(Modifier.testTag("$r-$col").size(20.dp).gridFocusItem(c, GridCell(r, col))) } }
                }
            }
        }
    }

    @Test
    fun aGridRevealsItsStop() = runComposeUiTest {
        gridScene(reveal = true)
        enterAndScrollAway("0-0")
        press(Key.Tab)
        onNodeWithTag("0-0").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        scrollTo(60)
        press(Key.Tab, shift = true)
        onNodeWithTag("0-0").assertIsFocused()
    }

    @Test
    fun aGridWithoutRevealHandsItsStopToACellOnScreen() = runComposeUiTest {
        gridScene(reveal = false)
        enterAndScrollAway("0-0")
        press(Key.Tab, shift = false)
        onNodeWithTag("60-0").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("60-1").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun aCellRangeGridIsEnteredToo() = runComposeUiTest {
        setContent {
            Page {
                val grid = rememberGridFocus(rows = 100, cols = 2, reveal = { list.scrollToItem(it.row) })
                val range = rememberCellRange(grid)
                LazyColumn(Modifier.height(100.dp).cellRangeGroup(range), state = list) {
                    items((0 until 100).toList()) { r ->
                        Row { repeat(2) { col -> Box(Modifier.testTag("$r-$col").size(20.dp).cellRangeItem(range, GridCell(r, col))) } }
                    }
                }
            }
        }
        enterAndScrollAway("0-0")
        press(Key.Tab)
        onNodeWithTag("0-0").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }

    private fun ComposeUiTest.treeScene(reveal: Boolean) = setContent {
        Page {
            val c = rememberTree(keys.map { TreeItemData(it, it) }, reveal = if (reveal) ({ list.scrollToItem(it) }) else null)
            val rows = c.rows()
            LazyColumn(Modifier.height(100.dp).tree(c), state = list) {
                items(rows, key = { it.item.value }) { row ->
                    Box(Modifier.testTag(row.item.value).fillMaxWidth().height(20.dp).treeItem(c, row.item.value))
                }
            }
        }
    }

    @Test
    fun aTreeRevealsItsStop() = runComposeUiTest {
        treeScene(reveal = true)
        enterAndScrollAway("k0")
        press(Key.Tab)
        onNodeWithTag("k0").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun aTreeWithoutRevealHandsItsStopToARowOnScreen() = runComposeUiTest {
        treeScene(reveal = false)
        enterAndScrollAway("k0")
        press(Key.Tab)
        onNodeWithTag("k60").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("k61").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }
}
