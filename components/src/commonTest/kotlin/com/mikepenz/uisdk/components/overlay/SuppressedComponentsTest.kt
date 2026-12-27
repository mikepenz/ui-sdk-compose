package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.calendar.TestParts
import com.mikepenz.uisdk.components.calendar.date
import com.mikepenz.uisdk.components.calendar.day
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.menu.MenuSub
import com.mikepenz.uisdk.components.navigationmenu.NavigationMenu
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.toast.ToastOptions
import com.mikepenz.uisdk.components.toast.ToastRegion
import com.mikepenz.uisdk.components.toast.Toaster
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.POLITE_REGION_TAG
import kotlin.test.Test
import kotlin.test.assertEquals

/** Components that close, time out or speak by themselves stay put while the host is suppressed. */
@OptIn(ExperimentalTestApi::class)
class SuppressedComponentsTest {
    private var locked by mutableStateOf(false)
    private val log = mutableListOf<String>()

    private fun ComposeUiTest.show(content: @Composable () -> Unit) {
        setContent {
            PopupHost(Modifier.fillMaxSize(), suppressed = locked) {
                Box(Modifier.fillMaxSize()) { content() }
                if (locked) {
                    val requester = remember { FocusRequester() }
                    LaunchedEffect(Unit) { requester.requestFocus() }
                    Box(Modifier.offset(700.dp, 500.dp).size(20.dp).testTag("lock").focusRequester(requester).focusable())
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.setLocked(value: Boolean) {
        runOnIdle { locked = value }
        waitForIdle()
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
    }

    private fun ComposeUiTest.key(tag: String, key: Key) {
        onNodeWithTag(tag).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    @Test
    fun toastsAreHiddenPausedAndNotAnnounced() = runComposeUiTest {
        var toaster: Toaster? = null
        show {
            val t = remember { Toaster() }
            toaster = t
            ToastRegion(t) { item, _ ->
                Toast(item, Modifier.testTag("toast-${item.title}").size(240.dp, 60.dp)) {
                    BasicText(item.title.orEmpty())
                }
            }
        }
        mainClock.autoAdvance = false
        runOnIdle { toaster!!.show(ToastOptions("Saved", onDismiss = { log += it.reason.id })) }
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeBy(1_000)

        runOnIdle { locked = true }
        mainClock.advanceTimeBy(100)
        runOnIdle { toaster!!.show(ToastOptions("Payment received", onDismiss = { log += it.reason.id })) }
        mainClock.advanceTimeBy(20_000)

        onAllNodes(hasText("Saved")).assertCountEquals(0)
        onAllNodes(hasText("Payment received")).assertCountEquals(0)
        onAllNodes(hasText("Payment received", substring = true), useUnmergedTree = true).fetchSemanticsNodes().forEach {
            assertEquals(false, it.layoutInfo.isPlaced, "a hidden toast is on screen")
        }
        assertEquals(emptyList<String>(), log)

        runOnIdle { locked = false }
        mainClock.advanceTimeBy(200)
        onNodeWithTag("toast-Saved").assertExists()
        onNodeWithTag("toast-Payment received").assertExists()
        // Announced now, and the timers run on.
        onAllNodes(hasText("Payment received", substring = true), useUnmergedTree = true).fetchSemanticsNodes().let {
            assertEquals(true, it.isNotEmpty())
        }
        mainClock.advanceTimeBy(6_000)
        assertEquals(2, log.size)
        mainClock.autoAdvance = true
    }

    @Test
    fun aToastAnnouncementWaitsForTheHostToShow() = runComposeUiTest {
        var toaster: Toaster? = null
        locked = true
        show {
            val t = remember { Toaster() }
            toaster = t
            ToastRegion(t) { item, _ -> Toast(item) {} }
        }
        runOnIdle { toaster!!.show(ToastOptions("Payment received")) }
        waitForIdle()
        mainClock.advanceTimeBy(500)
        onAllNodes(hasText("Payment received", substring = true), useUnmergedTree = true).assertCountEquals(0)

        setLocked(false)
        onNodeWithTag(POLITE_REGION_TAG, useUnmergedTree = true).assertExists()
        onNode(hasText("Payment received", substring = true), useUnmergedTree = true).assertExists()
    }

    @Test
    fun aNavigationMenuPanelStaysOpen() = runComposeUiTest {
        show {
            NavigationMenu(openOnHover = false, onValueChange = { v, d -> log += "$v:${d.reason}" }) {
                NavigationMenuList {
                    Row {
                        NavigationMenuItem("products") {
                            NavigationMenuTrigger(Modifier.testTag("trigger").size(100.dp, 20.dp)) {}
                            NavigationMenuContent(Modifier.size(80.dp, 60.dp)) {
                                NavigationMenuLink({}, Modifier.testTag("link").size(40.dp, 10.dp)) {}
                            }
                        }
                    }
                }
                NavigationMenuViewport()
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("link").requestFocus()
        waitForIdle()
        log.clear()

        setLocked(true)
        onRoot().performMouseInput { click(bottomRight - androidx.compose.ui.geometry.Offset(5f, 5f)) }
        waitForIdle()
        assertEquals(emptyList<String>(), log)

        setLocked(false)
        assertEquals(emptyList<String>(), log)
        onNodeWithTag("link").assertIsFocused()
    }

    @Test
    fun aDatePickerStaysOpenOnTheFocusedDay() = runComposeUiTest {
        show {
            DatePicker(today = date(2026, 11, 7), onOpenChange = { o, d -> log += "$o:${d.reason}" }) {
                DatePickerTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(30.dp)) }
                DatePickerContent { TestParts() }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        day("2026-11-08").assertIsFocused()
        log.clear()

        setLocked(true)
        onNodeWithTag("lock").assertIsFocused()
        key("lock", Key.Escape)
        assertEquals(emptyList<String>(), log)
        onAllNodes(hasSlot("date-picker-content")).assertCountEquals(0)

        setLocked(false)
        assertEquals(emptyList<String>(), log)
        day("2026-11-08").assertIsFocused()
    }

    @Test
    fun typedTextIsNotCommittedByTheLock() = runComposeUiTest {
        show {
            NumberInput(defaultValue = 5.0, max = 10.0, onValueCommit = { v, _ -> log += "commit:$v" }) {
                NumberInputControl(Modifier.size(80.dp, 30.dp))
            }
        }
        val control = onNode(hasSlot("number-input-control"))
        control.requestFocus()
        control.performTextReplacement("42")
        waitForIdle()

        setLocked(true)
        assertEquals(emptyList<String>(), log)
        setLocked(false)

        control.assertIsFocused()
        control.performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf("commit:10.0"), log)
    }

    @Test
    fun aTypedDateIsNotCommittedByTheLock() = runComposeUiTest {
        show {
            DatePicker(today = date(2026, 11, 7), onValueChange = { v, _ -> log += "$v" }) {
                DatePickerTextInput(modifier = Modifier.size(120.dp, 20.dp).testTag("start"))
            }
        }
        onNodeWithTag("start").requestFocus()
        onNodeWithTag("start").performTextReplacement("11/20/2026")
        waitForIdle()

        setLocked(true)
        assertEquals(emptyList<String>(), log)
        setLocked(false)

        key("start", Key.Enter)
        assertEquals(1, log.size)
    }

    @Test
    fun aTypedColorIsNotCommittedByTheLock() = runComposeUiTest {
        show {
            ColorPicker(defaultValue = "#ff0000", onValueChange = { v, _ -> log += v }) {
                ColorPickerInput(Modifier.size(120.dp, 24.dp).testTag("color"), label = "Color")
            }
        }
        onNodeWithTag("color").requestFocus()
        onNodeWithTag("color").performTextReplacement("#00ff00")
        waitForIdle()
        log.clear()

        setLocked(true)
        assertEquals(emptyList<String>(), log)
        setLocked(false)

        key("color", Key.Enter)
        assertEquals(true, log.isNotEmpty())
    }

    @Test
    fun aMenuKeepsItsSubmenuAndHighlight() = runComposeUiTest {
        show {
            Menu(onOpenChange = { o, d -> log += "$o:${d.reason.id}" }) {
                MenuTrigger(Modifier.testTag("trigger").size(80.dp, 30.dp)) {}
                MenuContent(Modifier.width(120.dp)) {
                    Column {
                        MenuItem("new", Modifier.size(100.dp, 24.dp).testTag("new")) {}
                        MenuSub {
                            MenuSubTrigger("share", Modifier.size(100.dp, 24.dp).testTag("share")) {}
                            MenuSubContent(Modifier.width(100.dp)) {
                                Column {
                                    MenuItem("email", Modifier.size(90.dp, 24.dp).testTag("email")) {}
                                    MenuItem("link", Modifier.size(90.dp, 24.dp).testTag("link")) {}
                                }
                            }
                        }
                    }
                }
            }
        }
        onNodeWithTag("trigger").requestFocus()
        key("trigger", Key.Enter)
        onRoot().performKeyInput {
            pressKey(Key.MoveEnd)
            pressKey(Key.DirectionRight)
        }
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        onNodeWithTag("link").assertIsFocused()
        log.clear()

        setLocked(true)
        onAllNodes(hasSlot("menu-content")).assertCountEquals(0)
        setLocked(false)

        assertEquals(emptyList<String>(), log)
        onNodeWithTag("link").assertIsFocused()
        key("link", Key.DirectionLeft)
        onNodeWithTag("share").assertIsFocused()
    }
}
