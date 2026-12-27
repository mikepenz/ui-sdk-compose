package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.nav.press
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class LazyRovingFocusTest {
    private val keys = (0 until 100).map { "k$it" }

    @Test
    fun endAndHomeFocusItemsThatAreNotComposed() = runComposeUiTest {
        setContent {
            val list = rememberLazyListState()
            val c = rememberRovingFocus(keys, reveal = { list.scrollToItem(it) })
            LazyColumn(Modifier.height(100.dp).rovingFocusGroup(c), state = list) {
                items(keys, key = { it }) { k -> Box(Modifier.testTag(k).fillMaxWidth().height(20.dp).rovingFocusItem(c, k)) }
            }
        }
        onNodeWithTag("k0").requestFocus().assertIsFocused()
        onNodeWithTag("k99").assertDoesNotExist()
        press(Key.MoveEnd)
        onNodeWithTag("k99").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("k0").assertIsFocused()
    }

    @Test
    fun arrowsScrollTheNextItemIntoCompositionAndFocusIt() = runComposeUiTest {
        setContent {
            val list = rememberLazyListState()
            val c = rememberRovingFocus(keys, reveal = { list.scrollToItem(it) })
            LazyColumn(Modifier.height(100.dp).rovingFocusGroup(c), state = list) {
                items(keys, key = { it }) { k -> Box(Modifier.testTag(k).fillMaxWidth().height(20.dp).rovingFocusItem(c, k)) }
            }
        }
        onNodeWithTag("k0").requestFocus()
        repeat(12) { press(Key.DirectionDown) }
        onNodeWithTag("k12").assertIsFocused()
    }

    @Test
    fun anItemScrolledOutOfCompositionIsRefocusedAndKeepsTheStop() = runComposeUiTest {
        lateinit var controller: RovingFocusHandle<String>
        lateinit var list: LazyListState
        lateinit var scope: CoroutineScope
        setContent {
            list = rememberLazyListState()
            scope = rememberCoroutineScope()
            val c = rememberRovingFocus(keys, reveal = { list.scrollToItem(it) })
            controller = c
            Column {
                LazyColumn(Modifier.height(100.dp).rovingFocusGroup(c), state = list) {
                    items(keys, key = { it }) { k -> Box(Modifier.testTag(k).fillMaxWidth().height(20.dp).rovingFocusItem(c, k)) }
                }
                Box(Modifier.testTag("outside").size(20.dp).focusable())
            }
        }
        onNodeWithTag("k0").requestFocus().assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("outside").assertIsFocused()
        runOnIdle { scope.launch { list.scrollToItem(60) } }
        waitForIdle()
        onNodeWithTag("k0").assertDoesNotExist()
        runOnIdle {
            assertEquals("k0", controller.tabStop, "the vanished item keeps the stop")
            assertEquals(null, controller.focusedKey, "nothing in the group is focused while it is gone")
        }
        runOnIdle { controller.focus("k0") }
        waitForIdle()
        onNodeWithTag("k0").assertIsFocused()
        onNodeWithTag("outside").assertIsNotFocused()
        runOnIdle { assertEquals("k0", controller.focusedKey) }
        press(Key.DirectionDown)
        onNodeWithTag("k1").assertIsFocused()
    }

    @Test
    fun theFocusedItemStaysComposedWhileTheListScrollsAway() = runComposeUiTest {
        lateinit var list: LazyListState
        lateinit var scope: CoroutineScope
        setContent {
            list = rememberLazyListState()
            scope = rememberCoroutineScope()
            val c = rememberRovingFocus(keys, reveal = { list.scrollToItem(it) })
            LazyColumn(Modifier.height(100.dp).rovingFocusGroup(c), state = list) {
                items(keys, key = { it }) { k -> Box(Modifier.testTag(k).fillMaxWidth().height(20.dp).rovingFocusItem(c, k)) }
            }
        }
        onNodeWithTag("k0").requestFocus()
        runOnIdle { scope.launch { list.scrollToItem(60) } }
        waitForIdle()
        onNodeWithTag("k0").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("k1").assertIsFocused()
    }

    @Test
    fun focusRequestForAnUnknownKeyDoesNothing() = runComposeUiTest {
        lateinit var controller: RovingFocusHandle<String>
        setContent {
            val c = rememberRovingFocus(keys.take(3))
            controller = c
            Column(Modifier.rovingFocusGroup(c)) {
                keys.take(3).forEach { k -> Box(Modifier.testTag(k).height(20.dp).fillMaxWidth().rovingFocusItem(c, k)) }
            }
        }
        onNodeWithTag("k0").requestFocus()
        runOnIdle { controller.focus("nope") }
        waitForIdle()
        onNodeWithTag("k1").assertIsNotFocused()
    }
}
