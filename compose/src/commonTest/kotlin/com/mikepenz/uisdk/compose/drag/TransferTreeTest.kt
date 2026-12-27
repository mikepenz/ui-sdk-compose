package com.mikepenz.uisdk.compose.drag

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.center
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.drag.TreeReorderRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TransferTreeTest {
    @Test
    fun pointerDragMovesAnItemToAnotherListAndReportsTheChangeOnce() = runComposeUiTest {
        lateinit var handle: TransferHandle
        val changes = mutableListOf<String>()
        setContent {
            val h = rememberTransfer(
                defaultValue = mapOf("todo" to listOf("a", "b"), "done" to listOf("c")),
                order = listOf("todo", "done"),
                onValueChange = { _, c -> changes += "${c.key}:${c.from}->${c.to}@${c.index}:${c.details.reason.id}" },
            )
            handle = h
            PopupHost(Modifier.fillMaxSize()) {
                Row(Modifier.transferBoard(h)) {
                    for (list in listOf("todo", "done")) {
                        Column(Modifier.size(120.dp, 300.dp).testTag("list-$list").transferList(h, list)) {
                            for (k in h.lists.getValue(list)) key(k) { Box(Modifier.testTag(k).size(100.dp, 50.dp).transferItem(h, k)) }
                        }
                    }
                }
            }
        }
        onNodeWithTag("a").performMouseInput {
            moveTo(center); press(); moveBy(Offset(60f, 10f)); moveBy(Offset(80f, 10f))
        }
        waitForIdle()
        assertEquals(listOf("b"), handle.lists.getValue("todo"))
        assertTrue("a" in handle.lists.getValue("done"))
        onNodeWithTag("list-done").performMouseInput { release() }
        waitForIdle()
        assertEquals(1, changes.size)
        assertTrue(changes.single().startsWith("a:todo->done@"))
        assertTrue(changes.single().endsWith(":drag"))
        assertEquals(listOf("b"), handle.value.getValue("todo"))
    }

    @Test
    fun keyboardMovesAnItemToTheNextListWithTheArrowKeys() = runComposeUiTest {
        lateinit var handle: TransferHandle
        setContent {
            val h = rememberTransfer(
                defaultValue = mapOf("todo" to listOf("a", "b"), "done" to listOf("c")),
                order = listOf("todo", "done"),
            )
            handle = h
            PopupHost(Modifier.fillMaxSize()) {
                Row(Modifier.transferBoard(h)) {
                    for (list in listOf("todo", "done")) {
                        Column(Modifier.size(120.dp, 300.dp).transferList(h, list)) {
                            for (k in h.lists.getValue(list)) key(k) { Box(Modifier.testTag(k).size(100.dp, 50.dp).transferItem(h, k)) }
                        }
                    }
                }
            }
        }
        onNodeWithTag("b").requestFocus()
        onNodeWithTag("b").performKeyInput { pressKey(Key.Spacebar) }
        onNodeWithTag("b").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertTrue("b" in handle.lists.getValue("done"))
        onNodeWithTag("b").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf("a", "b"), handle.lists.getValue("todo"))
    }

    @Test
    fun stepWrapsEveryChangeTheListsShow() = runComposeUiTest {
        lateinit var handle: TransferHandle
        var steps = 0
        setContent {
            val h = rememberTransfer(
                defaultValue = mapOf("todo" to listOf("a", "b"), "done" to listOf("c")),
                order = listOf("todo", "done"),
                step = { commit ->
                    steps++
                    commit()
                },
            )
            handle = h
            PopupHost(Modifier.fillMaxSize()) {
                Row(Modifier.transferBoard(h)) {
                    for (list in listOf("todo", "done")) {
                        Column(Modifier.size(120.dp, 300.dp).transferList(h, list)) {
                            for (k in h.lists.getValue(list)) key(k) { Box(Modifier.testTag(k).size(100.dp, 50.dp).transferItem(h, k)) }
                        }
                    }
                }
            }
        }
        onNodeWithTag("b").requestFocus()
        onNodeWithTag("b").performKeyInput { pressKey(Key.Spacebar) }
        onNodeWithTag("b").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertTrue("b" in handle.lists.getValue("done"))
        assertTrue(steps > 0)
    }

    @Test
    fun treeRowsMoveWithTheirChildrenAndChangeLevelByKeyboard() = runComposeUiTest {
        lateinit var handle: TreeReorderHandle
        val changes = mutableListOf<String>()
        val rows = listOf(
            TreeReorderRow("a", 0), TreeReorderRow("a1", 1), TreeReorderRow("b", 0), TreeReorderRow("c", 0),
        )
        setContent {
            val h = rememberTreeReorder(defaultValue = rows, onValueChange = { r, c -> changes += "${c.key}:${c.parent}:${c.index}:" + r.joinToString(",") { "${it.key}${it.depth}" } })
            handle = h
            PopupHost(Modifier.fillMaxSize()) {
                Column {
                    for (row in h.rows) key(row.key) { Box(Modifier.testTag(row.key).size(100.dp, 40.dp).treeReorderItem(h, row.key)) }
                }
            }
        }
        onNodeWithTag("a").requestFocus()
        onNodeWithTag("a").performKeyInput { pressKey(Key.Spacebar) }
        onNodeWithTag("a").performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        assertEquals(listOf("b", "a", "a1", "c"), handle.rows.map { it.key }, "the child travels with its parent")
        onNodeWithTag("a").performKeyInput { pressKey(Key.Spacebar) }
        waitForIdle()
        assertEquals(1, changes.size)
        assertEquals("a:null:1:b0,a0,a11,c0", changes.single())
        onNodeWithTag("c").requestFocus()
        onNodeWithTag("c").performKeyInput { pressKey(Key.Spacebar) }
        onNodeWithTag("c").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(1, handle.rows.first { it.key == "c" }.depth, "Right nests it one level under the row above")
        onNodeWithTag("c").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(0, handle.rows.first { it.key == "c" }.depth)
    }
}
