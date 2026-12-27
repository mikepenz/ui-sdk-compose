package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.center
import androidx.compose.ui.test.click
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.drag.rememberReorder
import com.mikepenz.uisdk.compose.drag.reorderItem
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals

/** The container's keys act on the listbox's options only; nested interactive content keeps its keys, focus and pointer. */
@OptIn(ExperimentalTestApi::class)
class OptionListNestedTest {
    private val fruit: List<ListEntry<String>> = listOf(ListOption("apple"), ListOption("banana"), ListOption("cherry"))

    @Composable
    private fun Rows(c: OptionListHandle<String>, keys: MutableList<Key>, clicks: MutableList<String>) {
        Column(Modifier.optionList(c)) {
            c.options().forEach { o ->
                key(o.value) {
                    Row(Modifier.testTag(o.value).size(120.dp, 30.dp).optionListItem(c, o.value)) {
                        Box(
                            Modifier.testTag("field-${o.value}").size(40.dp, 20.dp)
                                .onKeyEvent { if (it.type == KeyEventType.KeyDown) keys += it.key; true }
                                .focusable(),
                        )
                        Box(Modifier.testTag("btn-${o.value}").size(40.dp, 20.dp).clickable { clicks += o.value })
                    }
                }
            }
        }
    }

    @Test
    fun aNestedControlKeepsEnterSpaceArrowsAndTypedCharacters() = runComposeUiTest {
        lateinit var c: OptionListHandle<String>
        val keys = mutableListOf<Key>()
        val chosen = mutableListOf<List<String>>()
        setContent {
            val s = rememberSelection(fruit.map { (it as ListOption<String>).value }, onValueChange = { v, _ -> chosen += v })
            c = rememberOptionList(fruit, selection = s)
            Rows(c, keys, mutableListOf())
        }
        onNodeWithTag("apple").requestFocus().assertIsFocused()
        runOnIdle { assertEquals("apple", c.highlighted) }
        onNodeWithTag("field-banana").requestFocus().assertIsFocused()
        val typed = listOf(Key.B, Key.Enter, Key.Spacebar, Key.DirectionDown, Key.MoveEnd)
        for (k in typed) press(k)
        assertEquals(typed, keys)
        assertEquals(emptyList(), chosen)
        runOnIdle { assertEquals("apple", c.highlighted, "focus in a nested control does not move the highlight") }
        onNodeWithTag("field-banana").assertIsFocused()
    }

    @Test
    fun focusingANestedControlDoesNotHighlightItsOptionButTheOptionKeysStillWork() = runComposeUiTest {
        lateinit var c: OptionListHandle<String>
        val keys = mutableListOf<Key>()
        setContent {
            c = rememberOptionList(fruit)
            Rows(c, keys, mutableListOf())
        }
        onNodeWithTag("field-cherry").requestFocus().assertIsFocused()
        runOnIdle { assertEquals(null, c.highlighted) }
        onNodeWithTag("apple").requestFocus().assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("banana").assertIsFocused()
        runOnIdle { assertEquals("banana", c.highlighted) }
        assertEquals(emptyList(), keys)
    }

    @Test
    fun clickingANestedButtonOnlyRunsItsOwnClick() = runComposeUiTest {
        val clicks = mutableListOf<String>()
        val chosen = mutableListOf<List<String>>()
        setContent {
            val s = rememberSelection(fruit.map { (it as ListOption<String>).value }, onValueChange = { v, _ -> chosen += v })
            Rows(rememberOptionList(fruit, selection = s), mutableListOf(), clicks)
        }
        onNodeWithTag("btn-banana").performMouseInput { click() }
        assertEquals(listOf("banana"), clicks)
        assertEquals(emptyList(), chosen)
    }

    @Composable
    private fun Grips(orders: MutableList<List<String>>, chosen: MutableList<List<String>>) {
        var current by remember { mutableStateOf(listOf("a", "b", "c", "d")) }
        val reorder = rememberReorder(value = current, onValueChange = { next, _ -> orders += next; current = next })
        val order = reorder.order
        // ListOption is not a data class: keep the instances stable between compositions.
        val entries = remember(order) { order.map { ListOption(it) } }
        val s = rememberSelection(current, onValueChange = { v, _ -> chosen += v })
        val c = rememberOptionList(entries, selection = s)
        Column(Modifier.optionList(c)) {
            entries.forEach { o ->
                key(o.value) {
                    Box(Modifier.testTag(o.value).size(160.dp, 50.dp).optionListItem(c, o.value)) {
                        Box(Modifier.testTag("grip-${o.value}").size(30.dp).reorderItem(reorder, o.value, translate = false))
                    }
                }
            }
        }
    }

    @Test
    fun aGripInsideAnOptionDragsAndDoesNotSelect() = runComposeUiTest {
        val orders = mutableListOf<List<String>>()
        val chosen = mutableListOf<List<String>>()
        setContent { Grips(orders, chosen) }
        onNodeWithTag("grip-a").performMouseInput {
            moveTo(center); press()
            moveBy(Offset(0f, 20f)); moveBy(Offset(0f, 40f)); moveBy(Offset(0f, 50f))
            release()
        }
        waitForIdle()
        assertEquals(listOf(listOf("b", "c", "a", "d")), orders)
        assertEquals(emptyList(), chosen)
    }

    @Test
    fun aPlainClickOnTheOptionStillSelects() = runComposeUiTest {
        val orders = mutableListOf<List<String>>()
        val chosen = mutableListOf<List<String>>()
        setContent { Grips(orders, chosen) }
        onNodeWithTag("b").performMouseInput { moveTo(Offset(140f, 10f)); press(); release() }
        waitForIdle()
        assertEquals(listOf(listOf("b")), chosen)
        assertEquals(emptyList(), orders)
    }
}
