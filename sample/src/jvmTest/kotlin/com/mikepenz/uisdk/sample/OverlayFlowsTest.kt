package com.mikepenz.uisdk.sample

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.center
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.sample.design.DarkColors
import com.mikepenz.uisdk.sample.design.LightColors
import com.mikepenz.uisdk.sample.design.toArgbLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class OverlayFlowsTest {
    private fun androidx.compose.ui.test.ComposeUiTest.rootNode() = byTag("app-root").fetchSemanticsNode()

    @Test
    fun commandPaletteDarkEnterTogglesTheThemeAndTheTokensChange() = runComposeUiTest {
        val vm = launch()
        assertEquals("light", rootNode().theme())
        assertEquals(LightColors.background.toArgbLong(), rootNode().paint())
        val lightButton = slots("dialog-trigger").first().allPaints().first()
        assertEquals(LightColors.accent.toArgbLong(), lightButton)

        press(Key.K, ctrl = true)
        assertTrue(vm.paletteOpen, "Ctrl+K opens the palette")
        assertTrue(slots("command-input").isNotEmpty() || slots("command").isNotEmpty())
        typeText("dark")
        assertTrue(textExists("Toggle dark theme"))
        assertFalse(textExists("Go to Settings"), "the list is filtered by the query")
        press(Key.Enter)

        assertTrue(vm.dark)
        assertFalse(vm.paletteOpen, "running a command closes the palette")
        assertEquals("dark", rootNode().theme())
        assertEquals(DarkColors.background.toArgbLong(), rootNode().paint())
        val darkButton = slots("dialog-trigger").first().allPaints().first()
        assertEquals(DarkColors.accent.toArgbLong(), darkButton)
        assertNotEquals(lightButton, darkButton)
        // The same shortcut toggles it back through the palette.
        press(Key.K, ctrl = true)
        typeText("dark")
        press(Key.Enter)
        assertFalse(vm.dark)
        assertEquals("light", rootNode().theme())
    }

    @Test
    fun commandPaletteRunsNavigationAndEscapeClosesIt() = runComposeUiTest {
        val vm = launch()
        press(Key.K, ctrl = true)
        typeText("proj")
        press(Key.Enter)
        assertEquals(Screen.Projects, vm.screen)
        press(Key.K, ctrl = true)
        assertTrue(vm.paletteOpen)
        press(Key.Escape)
        assertFalse(vm.paletteOpen)
    }

    @Test
    fun dialogTrapsFocusAndEscapeReturnsItToTheTrigger() = runComposeUiTest {
        launch()
        clickTag("task-t1") // somewhere else first
        val trigger = slots("dialog-trigger").first()
        assertEquals("New task", trigger.description())
        slotAt("dialog-trigger", 0).requestFocus()
        waitForIdle()
        press(Key.Enter)
        assertTrue(slots("dialog-content").isNotEmpty(), "Enter on the trigger opens the dialog")
        assertTrue(textExists("New task") && textExists("Give the task a short title."))
        assertTrue(focusedNode()!!.insideSlot("dialog-content"), "focus moved into the dialog")
        repeat(6) {
            press(Key.Tab)
            assertTrue(focusedNode()!!.insideSlot("dialog-content"), "Tab #${it + 1} stays inside the dialog")
        }
        repeat(3) {
            press(Key.Tab, shift = true)
            assertTrue(focusedNode()!!.insideSlot("dialog-content"), "Shift+Tab #${it + 1} stays inside the dialog")
        }
        press(Key.Escape)
        assertTrue(slots("dialog-content").isEmpty(), "Escape closes it")
        assertEquals("dialog-trigger", focusedNode()?.slotName(), "focus is restored to the trigger")
    }

    @Test
    fun tooltipOpensAfterTheHoverDelayAndAtOnceOnKeyboardFocus() = runComposeUiTest {
        mainClock.autoAdvance = false
        launch()
        val target = byTag("app-root") // keep the API handy
        assertTrue(target.fetchSemanticsNode().children.isNotEmpty())
        val palette = slotAt("toolbar-button", 3) // "Command palette"
        palette.performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(500)
        assertTrue(slots("tooltip-content").isEmpty(), "not before the 600 ms delay")
        mainClock.advanceTimeBy(200)
        assertTrue(slots("tooltip-content").isNotEmpty(), "open after the delay")
        assertTrue(slots("tooltip-content").first().allTexts().contains("Command palette"))
        palette.performMouseInput { moveTo(Offset(-300f, -300f)) }
        mainClock.advanceTimeBy(50)
        assertTrue(slots("tooltip-content").isEmpty(), "closed when the pointer leaves")
        mainClock.autoAdvance = true
        // Keyboard focus opens it immediately.
        slotAt("toolbar-button", 3).requestFocus()
        waitForIdle()
        assertTrue(slots("tooltip-content").isNotEmpty(), "keyboard focus opens it at once")
        press(Key.Escape)
        assertTrue(slots("tooltip-content").isEmpty(), "Escape dismisses it")
    }
}
