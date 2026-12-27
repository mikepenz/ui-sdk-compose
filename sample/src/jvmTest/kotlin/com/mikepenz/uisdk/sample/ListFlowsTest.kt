package com.mikepenz.uisdk.sample

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.center
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ListFlowsTest {
    private val all = listOf("t1", "t2", "t3", "t4", "t5", "t6", "t7", "t8")

    @Test
    fun shiftArrowsExtendARangeAndCtrlASelectsEverything() = runComposeUiTest {
        val vm = launch()
        byTag("task-t1").requestFocus()
        waitForIdle()
        press(Key.Spacebar) // select t1
        assertEquals(listOf("t1"), vm.selected)
        press(Key.DirectionDown, shift = true)
        press(Key.DirectionDown, shift = true)
        assertEquals(setOf("t1", "t2", "t3"), vm.selected.toSet(), "Shift+Arrow extends the range")
        press(Key.DirectionUp, shift = true)
        assertEquals(setOf("t1", "t2"), vm.selected.toSet(), "…and shrinks it again")
        press(Key.A, ctrl = true)
        assertEquals(all.toSet(), vm.selected.toSet())
        press(Key.A, ctrl = true)
        assertTrue(vm.selected.isEmpty(), "a second Ctrl+A clears")
    }

    @Test
    fun clickCtrlClickAndShiftClickBuildTheSelection() = runComposeUiTest {
        val vm = launch()
        clickTag("task-t2")
        assertEquals(listOf("t2"), vm.selected)
        byTag("task-t5").performKeyInput { keyDown(Key.CtrlLeft) }
        clickTag("task-t5")
        byTag("task-t5").performKeyInput { keyUp(Key.CtrlLeft) }
        assertEquals(setOf("t2", "t5"), vm.selected.toSet(), "Ctrl+click adds")
        byTag("task-t7").performKeyInput { keyDown(Key.ShiftLeft) }
        clickTag("task-t7")
        byTag("task-t7").performKeyInput { keyUp(Key.ShiftLeft) }
        listOf("t5", "t6", "t7").forEach { byTag("task-$it").assertIsSelected() }
    }

    @Test
    fun typeaheadMovesFocusToTheNextMatchingTask() = runComposeUiTest {
        launch()
        byTag("task-t1").requestFocus()
        waitForIdle()
        press(Key.P)
        assertTrue(isFocused("task-t6"), "'p' jumps to Plan sprint")
        press(Key.MoveHome)
        assertTrue(isFocused("task-t1"))
        press(Key.MoveEnd)
        assertTrue(isFocused("task-t8"))
    }

    @Test
    fun keyboardReorderPicksUpMovesAndDrops() = runComposeUiTest {
        val vm = launch()
        byTag("grip-t1").requestFocus()
        waitForIdle()
        press(Key.Spacebar)
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        press(Key.Spacebar)
        assertEquals(listOf("t2", "t3", "t1", "t4", "t5", "t6", "t7", "t8"), vm.tasks.map { it.id })
        assertEquals(vm.tasks.map { it.id }, listedIds(), "the list renders the new order")
        // Undo restores the old order (reorder is an undo step).
        vm.undo()
        waitForIdle()
        assertEquals(all, listedIds())
    }

    @Test
    fun pointerDragReordersTasks() = runComposeUiTest {
        val vm = launch()
        val from = byTag("grip-t1").fetchSemanticsNode().boundsInRoot
        val to = byTag("grip-t3").fetchSemanticsNode().boundsInRoot
        val dy = to.center.y - from.center.y + 8f
        byTag("grip-t1").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(0f, 6f))
            moveBy(Offset(0f, dy / 2))
            moveTo(Offset(center.x, center.y + dy))
            release()
        }
        waitForIdle()
        val order = vm.tasks.map { it.id }
        assertEquals(2, order.indexOf("t1"), "t1 was dragged below t3: $order")
        assertEquals(setOf("t1", "t2", "t3", "t4", "t5", "t6", "t7", "t8"), order.toSet())
        assertEquals(order, listedIds())
    }
}
