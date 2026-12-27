package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.center
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ScrollPickerTest {
    private val picked = mutableListOf<String>()
    private lateinit var handle: ScrollPickerHandle
    private var value by mutableStateOf(3)

    private fun androidx.compose.ui.test.ComposeUiTest.scene() = setContent {
        val state = rememberLazyListState()
        handle = rememberScrollPicker(
            state,
            count = 20,
            value = value,
            onValueChange = { next, details ->
                picked += "${details.reason.id}:$next"
                value = next
            },
        )
        LazyColumn(
            Modifier.testTag("list").size(100.dp, 200.dp).scrollPicker(handle).focusable(),
            state = state,
            contentPadding = PaddingValues(vertical = 80.dp),
        ) {
            items(20) { Box(Modifier.testTag("row$it").size(100.dp, 40.dp)) }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.middleOf(index: Int): Float =
        onNodeWithTag("row$index").fetchSemanticsNode().boundsInRoot.center.y

    @Test
    fun theSelectedRowStartsInTheMiddleAndFollowsOutsideChanges() = runComposeUiTest {
        scene()
        waitForIdle()
        assertEquals(100f, middleOf(3), 1f)
        assertEquals(1f, handle.offsetOf(4), 0.05f)
        runOnIdle { value = 6 }
        waitForIdle()
        assertEquals(100f, middleOf(6), 1f)
        assertEquals(emptyList<String>(), picked)
    }

    @Test
    fun aMouseDragSpinsItSelectsTheCenterRowAndSettles() = runComposeUiTest {
        scene()
        waitForIdle()
        onNodeWithTag("list").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(0f, -30f))
            moveBy(Offset(0f, -30f))
            moveBy(Offset(0f, -35f))
            release()
        }
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        runOnIdle {
            assertEquals(5, value)
            assertTrue(picked.all { it.startsWith("drag:") }, picked.toString())
        }
        assertEquals(100f, middleOf(5), 1f)
    }

    @Test
    fun pageDownMovesAScreenful() = runComposeUiTest {
        scene()
        waitForIdle()
        onNodeWithTag("list").requestFocus()
        onNodeWithTag("list").performKeyInput { pressKey(Key.PageDown) }
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        runOnIdle { assertTrue(value > 4, "value $value") }
        assertEquals(100f, middleOf(value), 1f)
    }
}
