package com.mikepenz.uisdk.sample

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TasksFlowsTest {
    @Test
    fun createTaskWithKeyboardOnly() = runComposeUiTest {
        val vm = launch()
        press(Key.N, ctrl = true)
        assertTrue(exists("palette-input").not())
        assertTrue(slot("dialog-content").fetchSemanticsNode().children.isNotEmpty(), "Ctrl+N opens the New task dialog")
        val focused = focusedNode()
        assertEquals("input", focused?.slotName(), "the title input is focused first, got ${focused?.slotName()}")
        typeText("Buy milk")
        press(Key.Enter)
        assertEquals("Buy milk", vm.tasks.first().title)
        assertEquals(9, vm.tasks.size)
        assertEquals(listOf(vm.tasks.first().id), vm.selected)
        assertTrue(exists("task-${vm.tasks.first().id}"))
        assertEquals("dialog-trigger", focusedNode()?.slotName(), "focus returns to the trigger")
    }

    @Test
    fun filterAndChooseWithComboboxTyping() = runComposeUiTest {
        val vm = launch()
        clickTag("task-t4")
        waitForIdle()
        assertEquals("t4", vm.active?.id)
        clickTag("assignee")
        replaceText("mar")
        assertTrue(textExists("Margaret Hamilton"), "typing filters to the match")
        assertFalse(textExists("Ada Lovelace"), "non-matching options are filtered out")
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals("margaret", vm.tasks.first { it.id == "t4" }.assignee)
        clickTag("labels")
        typeText("bu")
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals(listOf("bug"), vm.tasks.first { it.id == "t4" }.labels)
        assertTrue(textExists("Bug"))
    }

    @Test
    fun shiftSelectThreeThenBulkDeleteThroughMenuAndUndoFromTheToast() = runComposeUiTest {
        val vm = launch()
        val original = vm.tasks.map { it.id }
        clickTag("task-t1")
        byTag("task-t3").performKeyInput { keyDown(Key.ShiftLeft) }
        clickTag("task-t3")
        byTag("task-t3").performKeyInput { keyUp(Key.ShiftLeft) }
        waitForIdle()
        assertEquals(listOf("t1", "t2", "t3"), vm.selected.sorted())
        listOf("t1", "t2", "t3").forEach { byTag("task-$it").assertIsSelected() }
        clickText("Bulk actions ▾")
        clickText("Delete selected (3)")
        assertTrue(textExists("Delete 3 tasks?"), "the alert dialog asks first")
        assertEquals(8, vm.tasks.size, "nothing is deleted before confirming")
        clickText("Delete")
        assertEquals(listOf("t4", "t5", "t6", "t7", "t8"), vm.tasks.map { it.id })
        assertTrue(textExists("3 tasks deleted"))
        assertFalse(exists("task-t1"))
        clickText("Undo")
        assertEquals(original, vm.tasks.map { it.id }, "Undo from the toast restores all three in place")
        assertTrue(exists("task-t1") && exists("task-t2") && exists("task-t3"))
    }

    @Test
    fun rowMenuRunsAnActionAndEscapeCancelsTheDeleteConfirmation() = runComposeUiTest {
        val vm = launch()
        byTag("menu-t2").performKeyInput { }
        clickTag("menu-t2")
        assertTrue(textExists("Mark as done"), "the row menu opens")
        press(Key.DirectionDown) // Edit details
        press(Key.DirectionDown) // Mark as done
        press(Key.Enter)
        assertTrue(vm.tasks.first { it.id == "t2" }.done, "the highlighted item ran")
        assertFalse(textExists("Mark as done"), "choosing closes the menu")
        clickTag("menu-t2")
        clickText("Delete…")
        assertTrue(textExists("Delete 1 task?"))
        press(Key.Escape)
        assertEquals(8, vm.tasks.size)
        assertFalse(textExists("Delete 1 task?"))
    }
}
