package com.mikepenz.uisdk.sample

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.center
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MoreFlowsTest {
    @Test
    fun settingsDarkSwitchRetintsTheWholeApp() = runComposeUiTest {
        val vm = launch()
        vm.screen = Screen.Settings
        waitForIdle()
        assertEquals("light", byTag("app-root").fetchSemanticsNode().theme())
        slotAt("switch", 0).requestFocus() // "Dark theme"
        waitForIdle()
        assertEquals("Dark theme", slots("switch")[0].description())
        press(Key.Spacebar)
        assertTrue(vm.dark)
        assertEquals("dark", byTag("app-root").fetchSemanticsNode().theme())
        press(Key.Spacebar)
        assertFalse(vm.dark)
    }

    @Test
    fun createTaskWithTabAndEnterOnTheCreateButton() = runComposeUiTest {
        val vm = launch()
        press(Key.N, ctrl = true)
        typeText("Pay rent")
        press(Key.Tab) // Cancel
        press(Key.Tab) // Create
        assertEquals("dialog-close", focusedNode()?.slotName())
        press(Key.Enter)
        assertEquals("Pay rent", vm.tasks.first().title)
        assertEquals(9, vm.tasks.size)
        assertTrue(slots("dialog-content").isEmpty())
    }

    @Test
    fun enterOnARowMenuTriggerInsideAnOptionOpensTheMenuNotTheListAction() = runComposeUiTest {
        val vm = launch()
        assertTrue(vm.selected.isEmpty())
        byTag("menu-t3").requestFocus()
        waitForIdle()
        assertTrue(isFocused("menu-t3"), "the trigger inside the option holds focus")
        press(Key.Enter)
        assertTrue(slots("menu-content").isNotEmpty(), "Enter opens the row menu")
        assertTrue(vm.selected.isEmpty(), "…and does not choose the option the trigger sits in")
        press(Key.DirectionDown) // the first item is highlighted on open; this is "Mark as done"
        press(Key.Enter)
        assertTrue(vm.tasks.first { it.id == "t3" }.done)
        assertEquals("menu-trigger", focusedNode()?.slotName(), "focus returns to the trigger")
        assertTrue(vm.selected.isEmpty())
    }

    @Test
    fun theListKeysStillWorkOnTheRowItselfNextToItsNestedControls() = runComposeUiTest {
        val vm = launch()
        byTag("task-t1").requestFocus()
        waitForIdle()
        press(Key.DirectionDown)
        assertTrue(isFocused("task-t2"), "arrows move between rows")
        press(Key.Spacebar)
        assertEquals(listOf("t2"), vm.selected, "Space on the row selects it")
        press(Key.DirectionDown)
        assertTrue(isFocused("task-t3"))
    }

    @Test
    fun typingInsideAFieldNestedInAnOptionIsNotEaten() = runComposeUiTest {
        val field = TextFieldState()
        var chosen = setOf<String>()
        setContent {
            val selection = rememberSelection(listOf("a", "b"), multiple = true, value = chosen.toList(), onValueChange = { v, _ -> chosen = v.toSet() })
            val list = rememberOptionList(listOf(ListOption("a", "Alpha"), ListOption("b", "Beta")), selection = selection)
            LazyColumn(Modifier.height(200.dp).optionList(list), list.listState) {
                optionListItems(list) { option ->
                            Row(Modifier.testTag("opt-${option.value}").optionListItem(list, option.value)) {
                                BasicText(option.label)
                                BasicTextField(field, Modifier.testTag("field-${option.value}"))
                            }
                }
            }
        }
        waitForIdle()
        byTag("field-a").requestFocus()
        waitForIdle()
        typeText("bar baz")
        press(Key.Spacebar)
        press(Key.Enter)
        press(Key.DirectionDown)
        assertTrue(field.text.startsWith("bar baz"), "typed characters and Space reach the field: '${field.text}'")
        assertTrue(chosen.isEmpty(), "nothing was chosen by those keys")
        assertTrue(isFocused("field-a"), "arrows move the caret and do not leave the field")
    }

    @Test
    fun draggingAGripReordersWithoutSelectingTheRow() = runComposeUiTest {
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
        assertEquals(2, vm.tasks.map { it.id }.indexOf("t1"), "t1 was dragged below t3")
        assertTrue(vm.selected.isEmpty(), "the drag did not select a row: ${vm.selected}")
    }

    @Test
    fun theGripInsideTheRowReordersFromTheKeyboardWithoutSelecting() = runComposeUiTest {
        val vm = launch()
        byTag("grip-t1").requestFocus()
        waitForIdle()
        press(Key.Spacebar)
        press(Key.DirectionDown)
        press(Key.Spacebar)
        assertEquals("t2", vm.tasks.first().id)
        assertTrue(vm.selected.isEmpty(), "Space on the grip picks it up, it does not select the row")
    }

    @Test
    fun closingThePaletteRestoresFocusSoTheRootShortcutWorksAgain() = runComposeUiTest {
        val vm = launch()
        press(Key.K, ctrl = true)
        assertTrue(vm.paletteOpen)
        typeText("settings")
        press(Key.Enter)
        assertFalse(vm.paletteOpen, "running a command closes the palette")
        assertEquals(Screen.Settings, vm.screen)
        assertTrue(slots("dialog-content").isEmpty())
        press(Key.K, ctrl = true)
        assertTrue(vm.paletteOpen, "focus is back inside the app, so Ctrl+K reaches the root shortcut")
        press(Key.Escape)
        assertFalse(vm.paletteOpen)
        press(Key.K, ctrl = true)
        assertTrue(vm.paletteOpen, "Escape restores focus as well")
    }

    @Test
    fun paletteUndoBringsBackADeletedTaskAndFocusReturnsToTheApp() = runComposeUiTest {
        val vm = launch()
        vm.selected = listOf("t1")
        vm.delete(vm.selected)
        waitForIdle()
        assertEquals(7, vm.tasks.size)
        press(Key.K, ctrl = true)
        typeText("undo")
        press(Key.Enter)
        assertEquals(8, vm.tasks.size)
        assertTrue(exists("task-t1"))
        // The palette hands focus back: the shortcut still works.
        press(Key.K, ctrl = true)
        assertTrue(vm.paletteOpen)
    }

    @Test
    fun deletingFromTheConfirmationWithTheKeyboardFocusesCancelFirst() = runComposeUiTest {
        val vm = launch()
        vm.requestDelete(listOf("t1", "t2"))
        waitForIdle()
        assertTrue(textExists("Delete 2 tasks?"))
        assertEquals("alert-dialog-close", focusedNode()?.slotName())
        assertTrue(focusedNode()!!.allTexts().contains("Cancel"), "the safe action has initial focus")
        press(Key.Tab)
        press(Key.Enter) // Delete
        assertEquals(6, vm.tasks.size)
        assertTrue(textExists("2 tasks deleted"))
    }
}
