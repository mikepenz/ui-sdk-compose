package com.mikepenz.uisdk.components.menu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.mainRoot
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Suspending callbacks, outside presses, the held press on a trigger and items as data. */
@OptIn(ExperimentalTestApi::class)
class MenuActionTest {
    private val states = mutableMapOf<String, MenuItemState>()

    @Composable
    private fun Single(
        onAction: (suspend (String) -> Unit)? = null,
        content: @Composable MenuContentScope.() -> Unit,
    ) {
        PopupHost(Modifier.fillMaxSize()) {
            Menu(onAction = onAction?.let { action -> { value, _ -> action(value) } }) {
                MenuTrigger(Modifier.size(80.dp, 30.dp).testTag("trigger")) { BasicText("File") }
                MenuContent(Modifier.width(120.dp).testTag("content")) { Column { content() } }
            }
        }
    }

    private fun ComposeUiTest.tap(tag: String) {
        onNodeWithTag(tag).performMouseInput { click() }
        waitForIdle()
    }

    private fun ComposeUiTest.center(tag: String): Offset = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.center

    @Test
    fun onSelectAndOnActionSuspendSideBySide() = runComposeUiTest {
        val select = CompletableDeferred<Unit>()
        val action = CompletableDeferred<Unit>()
        val actions = mutableListOf<String>()
        setContent {
            Single(onAction = {
                actions += it
                action.await()
            }) {
                MenuItem("save", Modifier.row("save"), onSelect = { select.await() }) { states["save"] = it }
            }
        }
        tap("trigger")
        tap("save")
        assertEquals(listOf("save"), actions, "onAction does not wait for onSelect")
        assertTrue(states.getValue("save").pending)
        action.complete(Unit)
        waitForIdle()
        assertTrue(exists("content"), "onSelect still runs")
        select.complete(Unit)
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun preventDefaultBeforeSuspendingSkipsOnActionAndKeepsTheMenuOpen() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        val actions = mutableListOf<String>()
        setContent {
            Single(onAction = { actions += it }) {
                MenuItem("copy", Modifier.row("copy"), onSelect = {
                    it.preventDefault()
                    gate.await()
                }) { states["copy"] = it }
            }
        }
        tap("trigger")
        tap("copy")
        assertTrue(states.getValue("copy").pending)
        gate.complete(Unit)
        waitForIdle()
        assertTrue(exists("content"))
        assertFalse(states.getValue("copy").pending)
        assertEquals(emptyList(), actions)
    }

    @Test
    fun aFailureStaysUntilTheItemIsChosenAgain() = runComposeUiTest {
        var runs = 0
        setContent {
            Single(onAction = { if (runs++ == 0) error("disk full") }) {
                MenuItem("save", Modifier.row("save")) { states["save"] = it }
            }
        }
        tap("trigger")
        tap("save")
        assertTrue(exists("content"), "a failure keeps it open")
        assertEquals("disk full", states.getValue("save").error?.message)
        press(Key.Escape)
        tap("trigger")
        assertEquals("disk full", states.getValue("save").error?.message)
        tap("save")
        assertFalse(exists("content"))
        tap("trigger")
        assertEquals(null, states.getValue("save").error)
    }

    @Test
    fun aTimeoutIsAFailureNotACancellation() = runComposeUiTest {
        // A timeout with a duration may wait on the real clock, which a wasm test never yields to: time out on demand.
        val gate = CompletableDeferred<Unit>()
        setContent {
            Single {
                MenuItem("slow", Modifier.row("slow"), onSelect = {
                    gate.await()
                    withTimeout(0) { awaitCancellation() }
                }) { states["slow"] = it }
            }
        }
        tap("trigger")
        tap("slow")
        assertTrue(states.getValue("slow").pending)
        gate.complete(Unit)
        waitForIdle()
        assertIs<TimeoutCancellationException>(states.getValue("slow").error)
        assertFalse(states.getValue("slow").pending)
        assertTrue(exists("content"))
    }

    @Test
    fun aCheckboxTogglesAtOnceAndPendsWhileItsOnSelectRuns() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        var runs = 0
        setContent {
            Single {
                MenuCheckboxItem("wrap", Modifier.row("wrap"), onSelect = {
                    runs++
                    gate.await()
                }) { states["wrap"] = it }
            }
        }
        tap("trigger")
        tap("wrap")
        tap("wrap")
        assertEquals(1, runs)
        assertEquals(true, states.getValue("wrap").checked)
        assertTrue(states.getValue("wrap").pending)
        gate.complete(Unit)
        waitForIdle()
        assertFalse(states.getValue("wrap").pending)
        assertTrue(exists("content"), "checkbox items stay open")
    }

    // ---- outside presses -------------------------------------------------------------------------------------------

    private var behind = 0

    @Composable
    private fun BesideButton(modal: OverlayModal? = null, consume: Boolean? = null) {
        PopupHost(Modifier.fillMaxSize()) {
            Box(Modifier.offset(300.dp, 0.dp).size(60.dp).testTag("behind").clickable { behind++ })
            Menu(modal = modal, consumeOutsidePress = consume) {
                MenuTrigger(Modifier.size(80.dp, 30.dp).testTag("trigger")) { BasicText("File") }
                MenuContent(Modifier.width(120.dp).testTag("content")) { MenuItem("x", Modifier.row("x")) {} }
            }
        }
    }

    private fun ComposeUiTest.pressBehind() {
        tap("trigger")
        val point = center("behind")
        mainRoot().performMouseInput { click(point) }
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun byDefaultAPressOutsideOnlyClosesTheMenu() = runComposeUiTest {
        setContent { BesideButton() }
        pressBehind()
        assertEquals(0, behind)
    }

    @Test
    fun modalFalseLetsAPressOutsideReachItsTarget() = runComposeUiTest {
        setContent { BesideButton(modal = OverlayModal.False) }
        pressBehind()
        assertEquals(1, behind)
    }

    @Test
    fun consumeOutsidePressFalseLetsItThroughToo() = runComposeUiTest {
        setContent { BesideButton(consume = false) }
        pressBehind()
        assertEquals(1, behind)
    }

    @Test
    fun aRightClickElsewhereInTheAreaMovesTheOpenContextMenu() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Menu {
                    MenuContextTrigger(Modifier.size(400.dp, 300.dp).testTag("area")) { BasicText("Area") }
                    MenuContent(Modifier.width(80.dp).testTag("content")) { MenuItem("x", Modifier.row("x")) {} }
                }
            }
        }
        onNodeWithTag("area").performMouseInput { rightClick(Offset(20f, 20f)) }
        waitForIdle()
        val first = center("content")
        mainRoot().performMouseInput { rightClick(Offset(250f, 200f)) }
        waitForIdle()
        assertTrue(exists("content"))
        val second = center("content")
        assertTrue(second.x > first.x + 100f && second.y > first.y + 100f, "$first -> $second")
    }

    // ---- press, drag, release --------------------------------------------------------------------------------------

    private fun ComposeUiTest.holdTrigger() {
        onNodeWithTag("trigger").performMouseInput {
            moveTo(center)
            press()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.releaseAt(point: () -> Offset) {
        val target = point()
        mainRoot().performMouseInput {
            advanceEventTime(300)
            moveTo(target)
        }
        waitForIdle()
        mainRoot().performMouseInput { release() }
        waitForIdle()
    }

    @Test
    fun aMousePressOpensAtOnceAndAReleaseOverAnItemChoosesIt() = runComposeUiTest {
        val log = MenuLog()
        setContent { StandardMenu(log) }
        holdTrigger()
        assertTrue(exists("content"), "open while held")
        releaseAt { center("open") }
        assertEquals(listOf("open"), log.actions)
        assertEquals(listOf("true:trigger-press", "false:item-press"), log.opens)
    }

    @Test
    fun aHeldPressReleasedOutsideClosesWithTriggerRelease() = runComposeUiTest {
        val log = MenuLog()
        setContent { StandardMenu(log) }
        holdTrigger()
        releaseAt { Offset(700f, 100f) }
        assertFalse(exists("content"))
        assertEquals(emptyList(), log.actions)
        assertEquals("false:${PopupReason.TriggerRelease.id}", log.opens.last())
    }

    @Test
    fun aQuickReleaseOrOneOnTheTriggerOrADisabledItemKeepsTheMenuOpen() = runComposeUiTest {
        val log = MenuLog()
        setContent { StandardMenu(log) }
        holdTrigger()
        mainRoot().performMouseInput {
            moveTo(Offset(700f, 100f))
            release()
        }
        waitForIdle()
        assertTrue(exists("content"), "released before the hold")
        press(Key.Escape)
        holdTrigger()
        releaseAt { center("trigger") }
        assertTrue(exists("content"), "released on the trigger without moving")
        press(Key.Escape)
        holdTrigger()
        releaseAt { center("archive") }
        assertTrue(exists("content"), "released on a disabled item")
        assertEquals(emptyList(), log.actions)
    }

    @Test
    fun aHeldPressOpensSubmenusOnTheWay() = runComposeUiTest {
        val log = MenuLog()
        setContent { StandardMenu(log) }
        holdTrigger()
        val share = center("share")
        mainRoot().performMouseInput { moveTo(share) }
        waitForIdle()
        mainClock.advanceTimeBy(500)
        waitForIdle()
        assertTrue(exists("subcontent"))
        releaseAt { center("email") }
        assertEquals(listOf("email"), log.actions)
        assertFalse(exists("content"))
    }

    @Test
    fun aFingerStillOpensOnRelease() = runComposeUiTest {
        val log = MenuLog()
        setContent { StandardMenu(log) }
        onNodeWithTag("trigger").performTouchInput { down(center) }
        waitForIdle()
        assertFalse(exists("content"))
        onNodeWithTag("trigger").performTouchInput { up() }
        waitForIdle()
        assertTrue(exists("content"))
    }

    @Test
    fun aControlInsideTheTriggerKeepsItsOwnPress() = runComposeUiTest {
        var cleared = 0
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Menu {
                    MenuTrigger(Modifier.size(80.dp, 30.dp).testTag("trigger")) {
                        Box(Modifier.size(20.dp).testTag("clear").clickable { cleared++ })
                    }
                    MenuContent(Modifier.width(120.dp).testTag("content")) { MenuItem("x", Modifier.row("x")) {} }
                }
            }
        }
        tap("clear")
        assertEquals(1, cleared)
        assertFalse(exists("content"))
    }

    // ---- items as data ---------------------------------------------------------------------------------------------

    @Test
    fun itemsGivenToTheMenuRenderInAPlainMenuContent() = runComposeUiTest {
        val actions = mutableListOf<String>()
        var checked: Boolean? = null
        val items = listOf(
            MenuData.Item("new", "New"),
            MenuData.Checkbox("wrap", "Wrap"),
            MenuData.Submenu("Share", listOf(MenuData.Item("mail", "Mail"))),
        )
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Menu(items = items, onAction = { v, _ -> actions += v }, onCheckedChange = { c, _ -> checked = c }) {
                    MenuTrigger(Modifier.size(80.dp, 30.dp).testTag("trigger")) { BasicText("File") }
                    MenuContent()
                }
            }
        }
        tap("trigger")
        onNodeWithText("Wrap").performMouseInput { click() }
        waitForIdle()
        assertEquals(true, checked)
        onNodeWithText("Share").performMouseInput { click() }
        waitForIdle()
        onNodeWithText("Mail").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("mail"), actions)
    }
}
