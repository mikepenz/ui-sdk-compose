package com.mikepenz.uisdk.components.menubar

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.menu.MenuLog
import com.mikepenz.uisdk.components.menu.exists
import com.mikepenz.uisdk.components.menu.press
import com.mikepenz.uisdk.components.menu.row
import com.mikepenz.uisdk.compose.layer.PopupHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MenubarTest {
    @Composable
    private fun Bar(
        log: MenuLog,
        orientation: Orientation = Orientation.Horizontal,
        loop: Boolean = true,
        disabled: Boolean = false,
        editDisabled: Boolean = false,
        controller: com.mikepenz.uisdk.core.change.Controller<MenubarApi>? = null,
        onState: (MenubarState) -> Unit = {},
    ) {
        PopupHost(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.offset(600.dp, 500.dp).size(60.dp).testTag("outside"))
                Box(Modifier.offset(500.dp, 300.dp).size(30.dp).testTag("after").focusable())
                Menubar(
                    Modifier.offset(20.dp, 20.dp).testTag("bar"),
                    orientation = orientation,
                    loop = loop,
                    disabled = disabled,
                    controller = controller,
                ) { state ->
                    SideEffect { onState(state) }
                    menu(log, "file", "File", listOf("new", "open"))
                    menu(log, "edit", "Edit", listOf("undo", "redo"), triggerDisabled = editDisabled)
                    menu(log, "view", "View", listOf("zoom", "fullscreen"))
                }
            }
        }
    }

    @Composable
    private fun menu(log: MenuLog, id: String, label: String, items: List<String>, triggerDisabled: Boolean = false) {
        Menu(
            onOpenChange = { o, d -> log.opens += "$id:$o:${d.reason.id}" },
            onAction = { v, _ -> log.actions += v },
        ) {
            MenuTrigger(Modifier.size(80.dp, 30.dp).testTag("t-$id"), disabled = triggerDisabled, label = label) {}
            MenuContent(Modifier.width(100.dp).testTag("content-$id")) {
                Column { items.forEach { MenuItem(it, Modifier.row(it)) {} } }
            }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.focusTrigger(id: String) {
        onNodeWithTag("t-$id").focus()
        waitForIdle()
    }

    @Test
    fun theBarIsOneTabStopThatRemembersTheLastTrigger() = runComposeUiTest {
        setContent { Bar(MenuLog()) }
        focusTrigger("file")
        press(Key.DirectionRight)
        onNodeWithTag("t-edit").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("t-edit").assertIsFocused()
        assertEquals(false, runCatching { onNodeWithTag("t-view").assertIsFocused() }.isSuccess)
    }

    @Test
    fun leftRightHomeEndMoveBetweenTriggersAndLoop() = runComposeUiTest {
        setContent { Bar(MenuLog()) }
        focusTrigger("file")
        press(Key.DirectionLeft)
        onNodeWithTag("t-view").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("t-file").assertIsFocused()
        press(Key.MoveEnd)
        onNodeWithTag("t-view").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("t-file").assertIsFocused()
    }

    @Test
    fun withoutLoopTheArrowsStopAtTheEnds() = runComposeUiTest {
        setContent { Bar(MenuLog(), loop = false) }
        focusTrigger("file")
        press(Key.DirectionLeft)
        onNodeWithTag("t-file").assertIsFocused()
        press(Key.MoveEnd)
        press(Key.DirectionRight)
        onNodeWithTag("t-view").assertIsFocused()
    }

    @Test
    fun typingALetterFindsATriggerByItsLabel() = runComposeUiTest {
        setContent { Bar(MenuLog()) }
        focusTrigger("file")
        press(Key.V)
        onNodeWithTag("t-view").assertIsFocused()
    }

    @Test
    fun downEnterAndSpaceOpenAtTheFirstItemUpAtTheLast() = runComposeUiTest {
        val log = MenuLog()
        setContent { Bar(log) }
        focusTrigger("file")
        press(Key.DirectionDown)
        assertTrue(exists("content-file"))
        onNodeWithTag("new").assertIsFocused()
        press(Key.Escape)
        onNodeWithTag("t-file").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("open").assertIsFocused()
        press(Key.Escape)
        press(Key.Enter)
        onNodeWithTag("new").assertIsFocused()
        press(Key.Escape)
        press(Key.Spacebar)
        onNodeWithTag("new").assertIsFocused()
        assertEquals("file:true:trigger-press", log.opens.first())
    }

    @Test
    fun leftAndRightInAnOpenMenuSwitchToTheNeighbouringMenu() = runComposeUiTest {
        val log = MenuLog()
        setContent { Bar(log) }
        focusTrigger("file")
        press(Key.Enter)
        press(Key.DirectionRight)
        assertFalse(exists("content-file"))
        assertTrue(exists("content-edit"))
        onNodeWithTag("undo").assertIsFocused()
        assertEquals(listOf("file:true:trigger-press", "file:false:submenu-switch", "edit:true:trigger-press"), log.opens)
        press(Key.DirectionLeft)
        assertTrue(exists("content-file"))
        onNodeWithTag("new").assertIsFocused()
        press(Key.DirectionLeft)
        assertTrue(exists("content-view"), "wraps around")
    }

    @Test
    fun switchingSkipsDisabledTriggers() = runComposeUiTest {
        setContent { Bar(MenuLog(), editDisabled = true) }
        focusTrigger("file")
        press(Key.Enter)
        press(Key.DirectionRight)
        assertTrue(exists("content-view"))
        assertFalse(exists("content-edit"))
    }

    @Test
    fun withoutLoopTheOpenMenuStaysAtTheEnds() = runComposeUiTest {
        setContent { Bar(MenuLog(), loop = false) }
        focusTrigger("file")
        press(Key.Enter)
        press(Key.DirectionLeft)
        assertTrue(exists("content-file"))
    }

    @Test
    fun escapeClosesAndReturnsFocusToTheTriggerThenArrowsKeepWorking() = runComposeUiTest {
        val log = MenuLog()
        setContent { Bar(log) }
        focusTrigger("file")
        press(Key.Enter)
        press(Key.DirectionRight)
        press(Key.Escape)
        assertFalse(exists("content-edit"))
        onNodeWithTag("t-edit").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("t-view").assertIsFocused()
    }

    @Test
    fun choosingAnItemRunsItClosesAndFocusesTheTrigger() = runComposeUiTest {
        val log = MenuLog()
        setContent { Bar(log) }
        focusTrigger("file")
        press(Key.Enter)
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals(listOf("open"), log.actions)
        assertFalse(exists("content-file"))
        onNodeWithTag("t-file").assertIsFocused()
    }

    @Test
    fun tabClosesTheOpenMenu() = runComposeUiTest {
        val log = MenuLog()
        setContent { Bar(log) }
        focusTrigger("file")
        press(Key.Enter)
        press(Key.Tab)
        assertFalse(exists("content-file"))
        assertEquals("file:false:focus-out", log.opens.last())
    }

    @Test
    fun outsidePressClosesTheOpenMenu() = runComposeUiTest {
        val log = MenuLog()
        setContent { Bar(log) }
        onNodeWithTag("t-file").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content-file"))
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content-file"))
        assertEquals("file:false:outside-press", log.opens.last())
    }

    @Test
    fun clickingAnotherTriggerWhileOpenSwitchesMenus() = runComposeUiTest {
        setContent { Bar(MenuLog()) }
        onNodeWithTag("t-file").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("t-edit").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content-file"))
        assertTrue(exists("content-edit"))
    }

    @Test
    fun pointingAtAnotherTriggerSwitchesAfterRestingThereButCrossingDoesNot() = runComposeUiTest {
        val log = MenuLog()
        setContent { Bar(log) }
        onNodeWithTag("t-file").performMouseInput { click() }
        waitForIdle()
        mainClock.autoAdvance = false
        onNodeWithTag("t-edit").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(40)
        onNodeWithTag("t-view").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(40)
        assertTrue(exists("content-file"), "crossing triggers quickly does not switch")
        assertFalse(exists("content-edit"))
        assertFalse(exists("content-view"))
        mainClock.advanceTimeBy(200)
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(exists("content-file"))
        assertTrue(exists("content-view"))
        assertTrue("file:false:submenu-switch" in log.opens)
        assertEquals("view:true:trigger-hover", log.opens.last())
    }

    @Test
    fun hoveringATriggerWithNothingOpenDoesNotOpenAMenu() = runComposeUiTest {
        setContent { Bar(MenuLog()) }
        mainClock.autoAdvance = false
        onNodeWithTag("t-file").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(500)
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(exists("content-file"))
    }

    @Test
    fun pointingAtADisabledTriggerClosesTheOpenMenuWithoutOpeningAnother() = runComposeUiTest {
        setContent { Bar(MenuLog(), editDisabled = true) }
        onNodeWithTag("t-file").performMouseInput { click() }
        waitForIdle()
        mainClock.autoAdvance = false
        onNodeWithTag("t-edit").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(300)
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(exists("content-file"))
        assertFalse(exists("content-edit"))
    }

    @Test
    fun aDisabledTriggerStaysFocusableButNeverOpens() = runComposeUiTest {
        setContent { Bar(MenuLog(), editDisabled = true) }
        focusTrigger("file")
        press(Key.DirectionRight)
        onNodeWithTag("t-edit").assertIsFocused()
        assertNotNull(onNodeWithTag("t-edit").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Disabled))
        press(Key.Enter)
        press(Key.DirectionDown)
        assertFalse(exists("content-edit"))
        onNodeWithTag("t-edit").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content-edit"))
    }

    @Test
    fun aDisabledBarKeepsItsTabStopAndOpensNothing() = runComposeUiTest {
        val states = mutableListOf<MenubarState>()
        setContent { Bar(MenuLog(), disabled = true, onState = { states += it }) }
        focusTrigger("file")
        onNodeWithTag("t-file").assertIsFocused()
        press(Key.DirectionDown)
        assertFalse(exists("content-file"))
        focusTrigger("file") // on Android the unused arrow moved focus itself
        press(Key.Enter)
        assertFalse(exists("content-file"))
        press(Key.DirectionRight)
        onNodeWithTag("t-edit").assertIsFocused()
        assertTrue(states.last().disabled)
    }

    @Test
    fun verticalBarsUseUpDownBetweenTriggersAndRightOpensLeftReturns() = runComposeUiTest {
        val log = MenuLog()
        setContent { Bar(log, orientation = Orientation.Vertical) }
        focusTrigger("file")
        press(Key.DirectionDown)
        onNodeWithTag("t-edit").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("t-file").assertIsFocused()
        press(Key.DirectionRight)
        assertTrue(exists("content-file"))
        onNodeWithTag("new").assertIsFocused()
        press(Key.DirectionLeft)
        assertFalse(exists("content-file"))
        onNodeWithTag("t-file").assertIsFocused()
        assertEquals(listOf("file:true:trigger-press", "file:false:escape-key"), log.opens)
    }

    @Test
    fun controllerFocusesTheTabStopReportsOpenAndCloses() = runComposeUiTest {
        val log = MenuLog()
        lateinit var api: MenubarApi
        setContent {
            val controller = rememberMenubarController()
            Bar(log, controller = controller)
            SideEffect { controller.target?.let { api = it } }
        }
        waitForIdle()
        runOnIdle { api.focus() }
        waitForIdle()
        onNodeWithTag("t-file").assertIsFocused()
        assertFalse(api.isOpen)
        press(Key.Enter)
        assertTrue(api.isOpen)
        runOnIdle { assertTrue(api.close()) }
        waitForIdle()
        assertFalse(api.isOpen)
        assertEquals("file:false:imperative", log.opens.last())
        assertFalse(api.close())
    }

    @Test
    fun stateAndSlotsDescribeTheBar() = runComposeUiTest {
        val states = mutableListOf<MenubarState>()
        setContent { Bar(MenuLog(), onState = { states += it }) }
        slot("menubar").assertExists()
        assertEquals(Orientation.Horizontal, states.last().orientation)
        assertFalse(states.last().open)
        focusTrigger("file")
        press(Key.Enter)
        assertTrue(states.last().open)
        assertEquals(3, onAllNodes(com.mikepenz.uisdk.components.controlsupport.hasSlot("menu-trigger")).fetchSemanticsNodes().size)
    }
}
