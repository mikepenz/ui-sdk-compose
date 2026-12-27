package com.mikepenz.uisdk.compose.selection

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.core.selection.SelectionReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class LassoTest {
    private val keys = listOf("a", "b", "c", "d", "e")

    @androidx.compose.runtime.Composable
    private fun Surface(s: com.mikepenz.uisdk.core.selection.SelectionState<String>, lasso: LassoHandle<String>) {
        Column(Modifier.testTag("surface").size(width = 100.dp, height = 100.dp).lassoSelect(lasso).focusable()) {
            keys.forEach { k ->
                Box(Modifier.testTag(k).fillMaxWidth().height(20.dp).selectableItem(s, k).lassoItem(lasso, k))
            }
        }
    }

    @Test
    fun draggingARectangleSelectsTheTouchedItems() = runComposeUiTest {
        var sel: List<String> = emptyList()
        var reason: SelectionReason? = null
        lateinit var lasso: LassoHandle<String>
        setContent {
            val s = rememberSelection(keys, multiple = true, onValueChange = { v, d -> sel = v; reason = d.reason })
            lasso = rememberLasso(s)
            Surface(s, lasso)
        }
        onNodeWithTag("surface").performMouseInput {
            moveTo(Offset(50f, 5f))
            press()
            moveTo(Offset(50f, 30f))
            moveTo(Offset(50f, 50f))
        }
        runOnIdle {
            assertNotNull(lasso.rect)
            assertTrue(lasso.isDragging)
            assertTrue(lasso.touches("a") && lasso.touches("c") && !lasso.touches("e"))
            assertEquals(emptyList(), sel, "nothing is written before release")
        }
        onNodeWithTag("surface").performMouseInput { release() }
        assertEquals(listOf("a", "b", "c"), sel)
        assertEquals(SelectionReason.Lasso, reason)
        runOnIdle {
            assertNull(lasso.rect)
            assertEquals("3 items selected", lasso.announcement)
        }
        onNodeWithTag("c").assertIsSelected()
        onNodeWithTag("d").assertIsNotSelected()
    }

    @Test
    fun theClickAfterADragNeverReachesTheItem() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent {
            val s = rememberSelection(keys, multiple = true, onValueChange = { v, _ -> sel = v })
            Surface(s, rememberLasso(s))
        }
        onNodeWithTag("surface").performMouseInput {
            moveTo(Offset(50f, 50f))
            press()
            moveTo(Offset(50f, 70f))
            release()
        }
        assertEquals(listOf("c", "d"), sel, "the lasso result, not a click on the item under the pointer")
    }

    @Test
    fun belowTheThresholdThePressStaysAClick() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent {
            val s = rememberSelection(keys, multiple = true, onValueChange = { v, _ -> sel = v })
            Surface(s, rememberLasso(s))
        }
        onNodeWithTag("surface").performMouseInput {
            moveTo(Offset(50f, 50f))
            press()
            moveTo(Offset(51f, 51f))
            release()
        }
        assertEquals(listOf("c"), sel)
    }

    @Test
    fun shiftAtTheStartAddsToTheSelection() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent {
            val s = rememberSelection(keys, multiple = true, defaultValue = listOf("e"), onValueChange = { v, _ -> sel = v })
            Surface(s, rememberLasso(s))
        }
        onNodeWithTag("surface").performKeyInput { keyDown(Key.ShiftLeft) }
        onNodeWithTag("surface").performMouseInput {
            moveTo(Offset(50f, 5f))
            press()
            moveTo(Offset(50f, 25f))
            release()
        }
        onNodeWithTag("surface").performKeyInput { keyUp(Key.ShiftLeft) }
        assertEquals(listOf("e", "a", "b"), sel)
    }

    @Test
    fun withoutShiftTheRectangleReplacesTheSelection() = runComposeUiTest {
        var sel: List<String> = listOf("e")
        setContent {
            val s = rememberSelection(keys, multiple = true, defaultValue = listOf("e"), onValueChange = { v, _ -> sel = v })
            Surface(s, rememberLasso(s))
        }
        onNodeWithTag("surface").performMouseInput {
            moveTo(Offset(50f, 5f))
            press()
            moveTo(Offset(50f, 25f))
            release()
        }
        assertEquals(listOf("a", "b"), sel)
    }

    @Test
    fun escapeCancelsTheDragAndKeepsTheSelection() = runComposeUiTest {
        var sel: List<String> = listOf("e")
        lateinit var lasso: LassoHandle<String>
        setContent {
            val s = rememberSelection(keys, multiple = true, defaultValue = listOf("e"), onValueChange = { v, _ -> sel = v })
            lasso = rememberLasso(s)
            Surface(s, lasso)
        }
        onNodeWithTag("surface").requestFocus()
        onNodeWithTag("surface").performMouseInput {
            moveTo(Offset(50f, 5f))
            press()
            moveTo(Offset(50f, 45f))
        }
        runOnIdle { assertTrue(lasso.isDragging) }
        press(Key.Escape)
        runOnIdle { assertNull(lasso.rect) }
        onNodeWithTag("surface").performMouseInput { release() }
        assertEquals(listOf("e"), sel)
    }

    @Test
    fun touchDragDoesNotStartALasso() = runComposeUiTest {
        var sel: List<String> = emptyList()
        lateinit var lasso: LassoHandle<String>
        setContent {
            val s = rememberSelection(keys, multiple = true, onValueChange = { v, _ -> sel = v })
            lasso = rememberLasso(s)
            Surface(s, lasso)
        }
        onNodeWithTag("surface").performTouchInput {
            down(Offset(50f, 5f))
            moveTo(Offset(50f, 60f))
        }
        runOnIdle { assertNull(lasso.rect) }
        onNodeWithTag("surface").performTouchInput { up() }
        assertEquals(emptyList(), sel)
    }

    @Test
    fun customAnnouncementAndUnselectableItems() = runComposeUiTest {
        var sel: List<String> = emptyList()
        lateinit var lasso: LassoHandle<String>
        setContent {
            val s = rememberSelection(keys, multiple = true, selectable = { it != "b" }, onValueChange = { v, _ -> sel = v })
            lasso = rememberLasso(s, selectable = { it != "b" }, message = { "picked $it" })
            Surface(s, lasso)
        }
        onNodeWithTag("surface").performMouseInput {
            moveTo(Offset(50f, 5f))
            press()
            moveTo(Offset(50f, 45f))
            release()
        }
        assertEquals(listOf("a", "c"), sel)
        runOnIdle { assertEquals("picked 2", lasso.announcement) }
    }
}
