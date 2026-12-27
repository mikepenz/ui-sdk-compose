package com.mikepenz.uisdk.compose.selection

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.runSynchronously
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class LazySelectionTest {
    private val keys = (0 until 100).map { "k$it" }

    @Test
    fun shiftRangeCoversRowsThatAreNotComposed() = runComposeUiTest {
        var selected: Set<String> by mutableStateOf(emptySet())
        lateinit var scrollTo: suspend (Int) -> Unit
        setContent {
            val list = rememberLazyListState()
            val scope = rememberCoroutineScope()
            scrollTo = { list.scrollToItem(it) }
            val state = rememberSelection(keys, value = selected.toList(), multiple = true, onValueChange = { next, _ -> selected = next.toSet() })
            LazyColumn(Modifier.height(100.dp), state = list) {
                items(keys, key = { it }) { k -> Box(Modifier.testTag(k).size(20.dp).selectableItem(state, k)) }
            }
            scope.launch { }
        }
        onNodeWithTag("k0").performMouseInput { click() }
        runOnIdle { assertEquals(setOf("k0"), selected) }
        runOnUiThread { runSynchronously { scrollTo(60) } }
        waitForIdle()
        onNodeWithTag("k60").performKeyInput { keyDown(Key.ShiftLeft) }
        onNodeWithTag("k60").performMouseInput { click() }
        onNodeWithTag("k60").performKeyInput { keyUp(Key.ShiftLeft) }
        waitForIdle()
        assertEquals(61, selected.size)
        assertTrue((0..60).all { "k$it" in selected }, "every key between anchor and target is selected, composed or not")
        onNodeWithTag("k60").assertIsSelected()
    }

    @Test
    fun aControlledSelectionIsShown() = runComposeUiTest {
        var selected: Set<String> by mutableStateOf(setOf("k3"))
        setContent {
            val state = rememberSelection(keys, value = selected.toList(), multiple = true, onValueChange = { next, _ -> selected = next.toSet() })
            LazyColumn(Modifier.height(100.dp)) {
                items(keys.take(5), key = { it }) { k -> Box(Modifier.testTag(k).size(20.dp).selectableItem(state, k)) }
            }
        }
        onNodeWithTag("k3").assertIsSelected()
        onNodeWithTag("k1").performMouseInput { click() }
        assertEquals(setOf("k1"), selected)
    }
}
