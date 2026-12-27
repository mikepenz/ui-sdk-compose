package com.mikepenz.uisdk.sample

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class FormFlowsTest {
    private fun androidx.compose.ui.test.ComposeUiTest.task(vm: TasksViewModel, id: String) = vm.tasks.first { it.id == id }

    @Test
    fun selectTypeaheadOnTheClosedTriggerThenChooseFromTheOpenList() = runComposeUiTest {
        val vm = launch()
        clickTag("task-t4") // Medium
        byTag("priority").requestFocus()
        waitForIdle()
        press(Key.C)
        assertEquals("critical", task(vm, "t4").priority, "typing 'c' on the closed trigger selects Critical")
        press(Key.Enter)
        assertTrue(slots("select-content").isNotEmpty(), "Enter opens the list")
        press(Key.H) // typeahead moves the highlight
        press(Key.Enter)
        assertEquals("high", task(vm, "t4").priority)
        assertTrue(slots("select-content").isEmpty(), "the list closed")
        assertEquals("select-trigger", focusedNode()?.slotName(), "focus is back on the trigger")
    }

    @Test
    fun switchCheckboxAndSliderRespondToTheKeyboard() = runComposeUiTest {
        val vm = launch()
        clickTag("task-t4")
        byTag("urgent").requestFocus()
        waitForIdle()
        press(Key.Enter) // Enter must not toggle a switch
        assertFalse(task(vm, "t4").urgent)
        press(Key.Spacebar)
        assertTrue(task(vm, "t4").urgent)
        press(Key.Tab) // to the checkbox
        assertEquals("checkbox", focusedNode()?.slotName())
        press(Key.Spacebar)
        assertTrue(task(vm, "t4").done)
        assertEquals(100.0, task(vm, "t4").progress, "marking done completes the progress")
        slotAt("slider-thumb", 0).requestFocus()
        waitForIdle()
        press(Key.MoveHome)
        assertEquals(0.0, task(vm, "t4").progress)
        repeat(3) { press(Key.DirectionRight) }
        assertEquals(3.0, task(vm, "t4").progress)
        press(Key.PageUp)
        assertTrue(task(vm, "t4").progress > 3.0, "PageUp takes a large step")
        press(Key.MoveEnd)
        assertEquals(100.0, task(vm, "t4").progress)
    }

    @Test
    fun numberInputStepsAndDateInputTakesDigits() = runComposeUiTest {
        val vm = launch()
        clickTag("task-t4")
        slotAt("number-input-control", 0).requestFocus()
        waitForIdle()
        press(Key.DirectionUp)
        press(Key.DirectionUp)
        assertEquals(1.0, task(vm, "t4").hours, "two 0.5 steps")
        press(Key.DirectionDown)
        assertEquals(0.5, task(vm, "t4").hours)
        slotAt("number-input-increment", 0).performMouseInput { click() }
        waitForIdle()
        assertEquals(1.0, task(vm, "t4").hours, "the + button steps too")

        slotAt("date-input-segment", 0).requestFocus()
        waitForIdle()
        "03152026".forEach { c -> press(Key(Key.Zero.keyCode + (c - '0'))) }
        assertEquals("2026-03-15", task(vm, "t4").due)
    }

    @Test
    fun editingTheTitleIsOneUndoStepAndToolbarUndoRedoRestoreIt() = runComposeUiTest {
        val vm = launch()
        clickTag("task-t4")
        clickTag("title")
        typeText(" now")
        assertEquals("Review pull requests now", task(vm, "t4").title)
        assertTrue(vm.canUndo)
        // Toolbar: Undo is the first button and enabled now.
        slotAt("toolbar-button", 0).requestFocus()
        waitForIdle()
        press(Key.Enter)
        assertEquals("Review pull requests", task(vm, "t4").title, "typing was grouped into a single undo step")
        press(Key.DirectionRight) // roving focus: Redo
        press(Key.Enter)
        assertEquals("Review pull requests now", task(vm, "t4").title)
        assertNotEquals(0, vm.tasks.size)
    }

    @Test
    fun clearingTheSelectionAndFilteringByTitleShowsAHintAndTheMatches() = runComposeUiTest {
        val vm = launch()
        clickTag("search")
        typeText("re")
        val expected = vm.tasks.filter { it.title.contains("re", ignoreCase = true) }.map { it.id }
        assertTrue(expected.size in 2..7)
        assertEquals(expected, listedIds())
        replaceText("zzz")
        assertEquals(emptyList(), listedIds())
        assertTrue(textExists("No tasks match. Clear the filter or create one."))
    }
}
