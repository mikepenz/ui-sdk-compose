package com.mikepenz.uisdk.components.roving

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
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
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.components.calendar.date
import com.mikepenz.uisdk.components.calendar.day
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.components.toggle.Toggle
import com.mikepenz.uisdk.components.toggle.ToggleGroup
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals

/** Components whose parts live in a lazy list are still entered with Tab after their tab stop scrolled away. */
@OptIn(ExperimentalTestApi::class)
class OffScreenStopTest {
    private val values = (0 until 100).map { "v$it" }
    private val changes = ArrayList<Any?>()

    private lateinit var list: LazyListState
    private lateinit var scope: CoroutineScope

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

    private fun ComposeUiTest.tabIntoAndOut(from: String, expected: () -> Unit) {
        onNodeWithTag(from).requestFocus()
        press(Key.Tab, shift = from == "after")
        expected()
        press(Key.Tab, shift = from == "after")
        onNodeWithTag(if (from == "after") "before" else "after").assertIsFocused()
    }

    @Test
    fun aTreeInALazyColumn() = runComposeUiTest {
        setContent {
            Page {
                Tree(items = values.map { TreeItemData(it, it) }, onValueChange = { v, _ -> changes.add(v) }) {
                    LazyColumn(Modifier.height(100.dp), state = list) {
                        items(values.size, key = { values[it] }) { i ->
                            TreeItem(values[i]) { TreeItemLabel(Modifier.testTag(values[i]).size(20.dp)) { BasicText(values[i]) } }
                        }
                    }
                }
            }
        }
        tabIntoAndOut("before") { onNodeWithTag("v0").assertIsFocused() }
        scrollTo(60)
        tabIntoAndOut("before") { onNodeWithTag("v60").assertIsFocused() }
        scrollTo(20)
        tabIntoAndOut("after") { onNodeWithTag("v20").assertIsFocused() }
        runOnIdle { assertEquals(emptyList(), changes) }
    }

    @Test
    fun anOptionListInALazyColumn() = runComposeUiTest {
        setContent {
            Page {
                val options = rememberOptionList(values.map { ListOption(it, it) }, listState = list)
                LazyColumn(Modifier.height(100.dp).optionList(options), state = list) {
                    optionListItems(options) { BasicText(it.label, Modifier.testTag(it.value).size(20.dp).optionListItem(options, it.value)) }
                }
            }
        }
        tabIntoAndOut("before") { onNodeWithTag("v0").assertIsFocused() }
        scrollTo(60)
        // The list knows its scroll state, so Tab brings the stop back.
        tabIntoAndOut("before") { onNodeWithTag("v0").assertIsFocused() }
        runOnIdle { assertEquals(emptyList(), changes) }
    }

    @Test
    fun tabsInALazyColumn() = runComposeUiTest {
        setContent {
            Page {
                // Controlled: a tab leaving a lazy list counts as removed, which asks the owner for another selection.
                Tabs(value = Controlled("v0")) {
                    TabsList {
                        LazyColumn(Modifier.height(100.dp), state = list) {
                            items(values.size, key = { values[it] }) { i ->
                                TabsTab(values[i], Modifier.testTag(values[i]).size(20.dp)) { BasicText(values[i]) }
                            }
                        }
                    }
                }
            }
        }
        tabIntoAndOut("before") { onNodeWithTag("v0").assertIsFocused() }
        scrollTo(60)
        tabIntoAndOut("before") { onNodeWithTag("v60").assertIsFocused() }
    }

    @Test
    fun aToggleGroupInALazyColumn() = runComposeUiTest {
        setContent {
            Page {
                ToggleGroup<String> {
                    LazyColumn(Modifier.height(100.dp), state = list) {
                        items(values.size, key = { values[it] }) { i ->
                            Toggle(values[i], Modifier.testTag(values[i]).size(20.dp)) {}
                        }
                    }
                }
            }
        }
        tabIntoAndOut("before") { onNodeWithTag("v0").assertIsFocused() }
        scrollTo(60)
        tabIntoAndOut("before") { onNodeWithTag("v60").assertIsFocused() }
    }

    @Test
    fun colorSwatchesInALazyColumn() = runComposeUiTest {
        val colors = (0 until 100).map { "#0000" + it.toString(16).padStart(2, '0') }
        setContent {
            Page {
                ColorPicker {
                    ColorPickerSwatches {
                        LazyColumn(Modifier.height(100.dp), state = list) {
                            items(colors.size, key = { colors[it] }) { i ->
                                ColorPickerSwatchItem(colors[i], Modifier.testTag("v$i").size(20.dp)) {}
                            }
                        }
                    }
                }
            }
        }
        tabIntoAndOut("before") { onNodeWithTag("v0").assertIsFocused() }
        scrollTo(60)
        tabIntoAndOut("before") { onNodeWithTag("v60").assertIsFocused() }
    }

    private val nov = date(2026, 11, 1)

    @Test
    fun aCalendarWhoseMonthsScrollAway() = runComposeUiTest {
        setContent {
            Page {
                Calendar(today = date(2026, 11, 3), defaultMonth = nov, months = 3) {
                    LazyColumn(Modifier.height(150.dp), state = list) {
                        items(3) { offset ->
                            CalendarGrid(offset = offset) { CalendarWeeks { cell -> CalendarDay(cell.date, Modifier.size(28.dp)) { BasicText(it.label) } } }
                        }
                    }
                }
            }
        }
        tabIntoAndOut("before") { day("2026-11-03").assertIsFocused() }
        scrollTo(2)
        tabIntoAndOut("before") { day("2027-01-01").assertIsFocused() }
        // The day that took over is the stop now, and keeps it while its month shows.
        tabIntoAndOut("after") { day("2027-01-01").assertIsFocused() }
        scrollTo(0)
        tabIntoAndOut("before") { day("2026-11-01").assertIsFocused() }
    }

    @Test
    fun aCalendarThatLeavesOutTheDayOfTheStop() = runComposeUiTest {
        setContent {
            Page {
                Calendar(today = date(2026, 11, 1), defaultMonth = nov) {
                    CalendarGrid {
                        CalendarWeeks { cell ->
                            if (cell.date != date(2026, 11, 1)) CalendarDay(cell.date, Modifier.size(28.dp)) { BasicText(it.label) }
                        }
                    }
                }
            }
        }
        tabIntoAndOut("before") { day("2026-11-02").assertIsFocused() }
    }
}
