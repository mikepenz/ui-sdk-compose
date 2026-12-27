package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.core.focus.RovingMove
import com.mikepenz.uisdk.core.focus.RovingOrientation
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class RovingFocusTest {
    private val keys = listOf("a", "b", "c", "d")

    @Composable
    private fun Item(c: RovingFocusHandle<String>, key: String) {
        Box(Modifier.testTag(key).size(20.dp).rovingFocusItem(c, key))
    }

    @Test
    fun arrowKeysMoveRealFocusAndStopAtTheEnds() = runComposeUiTest {
        setContent {
            val c = rememberRovingFocus(keys)
            Column(Modifier.rovingFocusGroup(c)) { keys.forEach { Item(c, it) } }
        }
        onNodeWithTag("a").requestFocus().assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("b").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("c").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("b").assertIsFocused()
        press(Key.MoveEnd)
        onNodeWithTag("d").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("d").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("a").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun loopWrapsAtBothEnds() = runComposeUiTest {
        setContent {
            val c = rememberRovingFocus(keys, loop = true)
            Column(Modifier.rovingFocusGroup(c)) { keys.forEach { Item(c, it) } }
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionUp)
        onNodeWithTag("d").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun horizontalOrientationIgnoresVerticalArrows() = runComposeUiTest {
        setContent {
            val c = rememberRovingFocus(keys, orientation = RovingOrientation.Horizontal)
            Row(Modifier.rovingFocusGroup(c)) { keys.forEach { Item(c, it) } }
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("a").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("b").assertIsFocused()
        press(Key.DirectionLeft)
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun rtlSwapsLeftAndRight() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                val c = rememberRovingFocus(keys, orientation = RovingOrientation.Horizontal)
                Row(Modifier.rovingFocusGroup(c)) { keys.forEach { Item(c, it) } }
            }
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionLeft)
        onNodeWithTag("b").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun groupIsExactlyOneTabStopAndRemembersTheLastItem() = runComposeUiTest {
        setContent {
            val c = rememberRovingFocus(keys)
            Column {
                Column(Modifier.rovingFocusGroup(c)) { keys.forEach { Item(c, it) } }
                Box(Modifier.testTag("after").size(20.dp).focusable())
            }
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("b").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("b").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("b").assertIsNotFocused()
    }

    @Test
    fun disabledItemIsReachableByArrowsButNotTheInitialStop() = runComposeUiTest {
        lateinit var controller: RovingFocusHandle<String>
        setContent {
            val c = rememberRovingFocus(keys, disabled = { it == "a" })
            controller = c
            Column(Modifier.rovingFocusGroup(c)) { keys.forEach { Item(c, it) } }
        }
        runOnIdle { assertEquals("b", controller.tabStop) }
        onNodeWithTag("a").assertIsNotEnabled()
        onNodeWithTag("b").requestFocus()
        press(Key.DirectionUp)
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun preferredItemHoldsTheStopWithoutRemember() = runComposeUiTest {
        lateinit var controller: RovingFocusHandle<String>
        setContent {
            val c = rememberRovingFocus(keys, remember = false, preferred = "c")
            controller = c
            Column(Modifier.rovingFocusGroup(c)) { keys.forEach { Item(c, it) } }
        }
        runOnIdle { assertEquals("c", controller.tabStop) }
        onNodeWithTag("c").requestFocus()
        press(Key.DirectionUp)
        onNodeWithTag("b").assertIsFocused()
        runOnIdle { assertEquals("c", controller.tabStop, "preferred keeps the stop; focus does not move it") }
    }

    @Test
    fun clickingAnItemMovesTheStopAndFocus() = runComposeUiTest {
        setContent {
            val c = rememberRovingFocus(keys)
            Column(Modifier.rovingFocusGroup(c)) { keys.forEach { Item(c, it) } }
        }
        onNodeWithTag("c").performMouseInput { click() }
        onNodeWithTag("c").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("d").assertIsFocused()
    }

    @Test
    fun onMoveReportsEachKeyboardMove() = runComposeUiTest {
        val moves = mutableListOf<RovingMove<String>>()
        setContent {
            val c = rememberRovingFocus(keys, onMove = { moves += it })
            Column(Modifier.rovingFocusGroup(c)) { keys.forEach { Item(c, it) } }
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        press(Key.DirectionDown, shift = true)
        assertEquals(listOf("b", "c"), moves.map { it.key })
        assertEquals(listOf("a", "b"), moves.map { it.from })
        assertEquals(listOf(false, true), moves.map { it.shift })
    }

    @Test
    fun selectionFollowsShiftArrowsAndSpaceToggles() = runComposeUiTest {
        var picked: List<String> = emptyList()
        setContent {
            val s = rememberSelection(keys, multiple = true, onValueChange = { v, _ -> picked = v })
            val c = rememberRovingFocus(keys)
            Column(Modifier.rovingFocusGroup(c, s)) { keys.forEach { Item(c, it) } }
        }
        onNodeWithTag("a").requestFocus()
        press(Key.Spacebar)
        assertEquals(listOf("a"), picked)
        press(Key.DirectionDown, shift = true)
        press(Key.DirectionDown, shift = true)
        assertEquals(listOf("a", "b", "c"), picked)
        press(Key.DirectionDown)
        onNodeWithTag("d").assertIsFocused()
        assertEquals(listOf("a", "b", "c"), picked, "a plain move keeps the selection")
        press(Key.A, ctrl = true)
        assertEquals(keys, picked.sorted())
        press(Key.Escape)
        assertEquals(emptyList(), picked)
    }

    @Test
    fun spatialMoveFollowsTheScreenLayout() = runComposeUiTest {
        val grid = listOf(listOf("a", "b"), listOf("c", "d"))
        setContent {
            val bounds = rememberSpatialBounds<String>()
            val c = rememberRovingFocus(keys, orientation = RovingOrientation.Both, move = bounds.move)
            Column(Modifier.rovingFocusGroup(c)) {
                grid.forEach { row ->
                    Row { row.forEach { k -> Box(Modifier.testTag(k).size(20.dp).spatialItem(bounds, k).rovingFocusItem(c, k)) } }
                }
            }
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("c").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("d").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("b").assertIsFocused()
        press(Key.DirectionLeft)
        onNodeWithTag("a").assertIsFocused()
        press(Key.DirectionLeft)
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun itemsThatVanishFromTheKeyListAreDroppedFromTheStop() = runComposeUiTest {
        lateinit var controller: RovingFocusHandle<String>
        var list by mutableStateOf(keys)
        setContent {
            val c = rememberRovingFocus(list)
            controller = c
            Column(Modifier.rovingFocusGroup(c)) { list.forEach { Item(c, it) } }
        }
        onNodeWithTag("c").performMouseInput { click() }
        runOnIdle { assertEquals("c", controller.tabStop) }
        list = listOf("a", "b")
        waitForIdle()
        runOnIdle {
            controller.check()
            assertEquals("a", controller.tabStop)
        }
    }
}
