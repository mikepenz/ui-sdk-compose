package com.mikepenz.uisdk.components.menu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.mainRoot
import com.mikepenz.uisdk.components.listpopup.hasPart
import com.mikepenz.uisdk.components.listpopup.hasTag
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.shortcuts
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.Presentation
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MenuExtrasTest {
    private val data = listOf(
        MenuData.Item("new", "New", shortcut = "ctrl+n"),
        MenuData.Checkbox("wrap", "Wrap"),
        MenuData.RadioGroup("size", listOf(MenuData.Choice("s", "Small"), MenuData.Choice("l", "Large")), defaultValue = "s"),
        MenuData.Separator,
        MenuData.Group("Danger", listOf(MenuData.Item("delete", "Delete", destructive = true))),
        MenuData.Submenu("Share", listOf(MenuData.Item("mail", "Mail"))),
    )

    @Test
    fun dataRendersPartsRunsShortcutsAndKeepsCheckedState() = runComposeUiTest {
        val actions = mutableListOf<String>()
        val checked = mutableListOf<String>()
        val radios = mutableListOf<String?>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val bindings = remember { data.shortcutBindings { actions += "closed:$it" } }
                Box(Modifier.shortcuts(*bindings.toTypedArray())) {
                    Menu(
                        onAction = { v, _ -> actions += v },
                        onCheckedChange = { c, d -> checked += "${d.value}=$c" },
                        onValueChange = { v, _ -> radios += v },
                    ) {
                        MenuTrigger(Modifier.testTag("trigger").size(80.dp, 30.dp)) { BasicText("File") }
                        MenuContent(Modifier.testTag("menu")) { Column { MenuItems(data) } }
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithText("Danger").assertExists()
        onNodeWithText("Wrap").performMouseInput { click() }
        onNodeWithText("Large").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("wrap=true"), checked)
        assertEquals(listOf<String?>("l"), radios)
        press(Key.Escape)
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        // Still checked after closing: choosing again unchecks.
        onNodeWithText("Wrap", substring = true).performMouseInput { click() }
        waitForIdle()
        assertEquals("wrap=false", checked.last())
        mainRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.N) } }
        waitForIdle()
        assertEquals(listOf("new"), actions)
        assertTrue(!hasPart("menu-content"), "the shortcut chose the item")
        // Closed: the page-level bindings run it.
        mainRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.N) } }
        waitForIdle()
        assertEquals("closed:new", actions.last())
    }

    @Test
    fun suspendingActionKeepsTheMenuOpenUntilItFinishes() = runComposeUiTest {
        var gate = CompletableDeferred<Unit>()
        var runs = 0
        var state: MenuItemState? = null
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Menu {
                    MenuTrigger(Modifier.testTag("trigger").size(80.dp, 30.dp)) { BasicText("File") }
                    MenuContent {
                        MenuItem(
                            "save",
                            Modifier.testTag("save").size(80.dp, 30.dp),
                            onSelect = {
                                runs++
                                gate.await()
                            },
                        ) { state = it }
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("save").performMouseInput { click() }
        waitForIdle()
        assertEquals(true, state?.pending)
        onNodeWithTag("save").performMouseInput { click() }
        waitForIdle()
        assertEquals(1, runs)
        mainClock.advanceTimeBy(1100)
        onNode(hasContentDescription("Loading")).assertExists()
        gate.completeExceptionally(IllegalStateException("disk full"))
        waitForIdle()
        assertTrue(hasPart("menu-content"), "a failure keeps it open")
        assertEquals("disk full", state?.error?.message)
        assertEquals(false, state?.pending)
        gate = CompletableDeferred()
        onNodeWithTag("save").performMouseInput { click() }
        waitForIdle()
        gate.complete(Unit)
        waitForIdle()
        assertTrue(!hasPart("menu-content"))
    }

    @Test
    fun menuWideSuspendingActionAlsoPends() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        val heard = mutableListOf<String>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Menu(
                    defaultOpen = true,
                    onAction = { v, _ ->
                        heard += v
                        gate.await()
                    },
                ) {
                    MenuTrigger(Modifier.size(80.dp, 30.dp)) { BasicText("File") }
                    MenuContent { MenuItem("sync", Modifier.testTag("sync").size(80.dp, 30.dp)) { } }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("sync").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("sync"), heard)
        assertTrue(hasTag("sync"))
        gate.complete(Unit)
        waitForIdle()
        assertTrue(!hasTag("sync"))
    }

    @Test
    fun payloadChangesReportTheirReasonAndCanBeRefused() = runComposeUiTest {
        val sources = mutableListOf<ChangeSource>()
        val seen = mutableListOf<Pair<Any?, PopupReason>>()
        var payload: Any? = null
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Menu(
                    modal = OverlayModal.False,
                    onPayloadChange = { next, details ->
                        sources += details.source
                        seen += next to details.reason
                        if (next == "no") details.cancel()
                    },
                ) {
                    MenuTrigger(Modifier.testTag("a").size(80.dp, 30.dp), payload = "a") { BasicText("A") }
                    Box(Modifier.offset(200.dp, 0.dp)) {
                        MenuContextTrigger(Modifier.testTag("area").size(80.dp, 30.dp), payload = "no") { BasicText("Area") }
                    }
                    MenuContent {
                        payload = it.payload
                        MenuItem("x") { BasicText("x") }
                    }
                }
            }
        }
        onNodeWithTag("a").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf<Pair<Any?, PopupReason>>("a" to PopupReason.TriggerPress), seen)
        assertEquals("a", payload)
        press(Key.Escape)
        onNodeWithTag("area").performMouseInput { rightClick() }
        waitForIdle()
        assertEquals("no" to PopupReason.TriggerPress, seen.last())
        assertEquals("a", payload)
        assertEquals(listOf(ChangeSource.Mouse, ChangeSource.Mouse), sources)
    }

    @Test
    fun sheetMenuSwipesAwayAndContextMenusStayPopovers() = runComposeUiTest {
        var sheet: Boolean? = null
        var contextSheet: Boolean? = null
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Column {
                    Menu(presentation = Presentation.Sheet) {
                        MenuTrigger(Modifier.testTag("trigger").size(80.dp, 30.dp)) { BasicText("File") }
                        MenuContent(Modifier.testTag("menu")) {
                            sheet = it.sheet
                            Column { MenuItems(data, itemModifier = Modifier.size(200.dp, 30.dp)) }
                        }
                    }
                    Menu(presentation = Presentation.Sheet) {
                        MenuContextTrigger(Modifier.testTag("area").size(80.dp, 30.dp)) { BasicText("Area") }
                        MenuContent {
                            contextSheet = it.sheet
                            MenuItem("x") { BasicText("x") }
                        }
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals(true, sheet)
        // A submenu opens as a sheet over the menu.
        onNodeWithText("Share").performMouseInput { click() }
        waitForIdle()
        onNodeWithText("Mail").assertExists()
        press(Key.Escape)
        onNodeWithTag("menu").performTouchInput { swipeDown(startY = top + 2f, endY = bottom + 300f) }
        waitForIdle()
        assertTrue(!hasTag("menu"))
        onNodeWithTag("area").performMouseInput { rightClick() }
        waitForIdle()
        assertEquals(false, contextSheet)
    }

    @Test
    fun consumedOutsidePressOnlyClosesAndKeptContentSurvives() = runComposeUiTest {
        var behind = 0
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.offset(300.dp, 0.dp).size(60.dp).clickable { behind++ })
                Box(Modifier.size(10.dp).focusable())
                Menu(modal = OverlayModal.False, consumeOutsidePress = true) {
                    MenuTrigger(Modifier.testTag("trigger").size(80.dp, 30.dp)) { BasicText("File") }
                    MenuContent(keepMounted = true) {
                        val count = remember { mutableIntStateOf(0) }
                        MenuItem("x", Modifier.testTag("x").size(80.dp, 30.dp), closeOnSelect = false, onSelect = { count.intValue++ }) {
                            BasicText("count ${count.intValue}")
                        }
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("x").performMouseInput { click() }
        waitForIdle()
        mainRoot().performMouseInput { click(Offset(330f, 30f)) }
        waitForIdle()
        assertEquals(0, behind)
        assertTrue(!hasTag("x"))
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithText("count 1").assertExists()
    }
}
