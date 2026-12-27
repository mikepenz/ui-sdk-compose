package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Popups opened from inside a modal (or focus trapping) dialog must be able to take focus. */
@OptIn(ExperimentalTestApi::class)
class NestedPopupFocusTest {
    private var selected by mutableStateOf<List<String>>(emptyList())
    private val actions = mutableListOf<String>()

    @Composable
    private fun InDialog(modal: OverlayModal = OverlayModal.True, child: @Composable () -> Unit) {
        OverlayPage {
            Dialog(modal = modal) {
                DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                DialogContent(Modifier.testTag("content")) {
                    Column {
                        Box(Modifier.testTag("input").size(30.dp).focusable())
                        child()
                        Box(Modifier.testTag("last").size(30.dp).focusable())
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.click(tag: String) {
        onNodeWithTag(tag, useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
    }

    private fun ComposeUiTest.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    @Composable
    private fun DialogSelect() {
        Select(
            items = listOf(ListOption("apple", "Apple"), ListOption("banana", "Banana")),
            onValueChange = { v, _ -> selected = listOfNotNull(v) },
        ) {
            SelectTrigger(Modifier.testTag("select").size(100.dp, 30.dp)) { SelectValue(placeholder = "Pick") }
            SelectContent(Modifier.testTag("list")) {
                SelectList { o -> SelectItem(o.value, Modifier.testTag(o.value).size(100.dp, 24.dp)) { SelectItemText() } }
            }
        }
    }

    private fun selectInDialog(modal: OverlayModal) = runComposeUiTest {
        setContent { InDialog(modal) { DialogSelect() } }
        click("trigger")
        click("select")
        onNodeWithTag("list").assertIsFocused()
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals(listOf("banana"), selected)
        assertTrue(exists("content"), "the dialog stays open")
        onNodeWithTag("select").assertIsFocused()
    }

    @Test
    fun selectInsideModalDialogTakesFocus() = selectInDialog(OverlayModal.True)

    @Test
    fun selectInsideFocusTrappingDialogTakesFocus() = selectInDialog(OverlayModal.TrapFocus)

    @Test
    fun menuInsideModalDialogTakesFocus() = runComposeUiTest {
        setContent {
            InDialog {
                Menu(onAction = { v, _ -> actions += v }) {
                    MenuTrigger(Modifier.testTag("menu").size(80.dp, 30.dp)) {}
                    MenuContent(Modifier.testTag("items")) {
                        Column {
                            MenuItem("new", Modifier.testTag("new").size(80.dp, 24.dp)) {}
                            MenuItem("open", Modifier.testTag("open").size(80.dp, 24.dp)) {}
                        }
                    }
                }
            }
        }
        click("trigger")
        onNodeWithTag("menu", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals(1, actions.size, "the menu takes keys")
        assertTrue(exists("content"))
    }

    @Test
    fun dialogInsideModalDialogTakesFocusAndHoldsTab() = runComposeUiTest {
        setContent {
            InDialog {
                Dialog {
                    DialogTrigger(Modifier.testTag("inner-trigger")) { Box(Modifier.size(30.dp)) }
                    DialogContent(Modifier.testTag("inner")) {
                        Column {
                            Box(Modifier.testTag("a").size(30.dp).focusable())
                            Box(Modifier.testTag("b").size(30.dp).focusable())
                        }
                    }
                }
            }
        }
        click("trigger")
        click("inner-trigger")
        onNodeWithTag("a").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("b").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("a").assertIsFocused()
        press(Key.Escape)
        assertFalse(exists("inner"))
        onNodeWithTag("inner-trigger").assertIsFocused()
        // The outer trap holds again.
        press(Key.Tab)
        onNodeWithTag("last").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("input").assertIsFocused()
    }

    @Test
    fun popoverInsideModalDialogTakesFocus() = runComposeUiTest {
        setContent {
            InDialog {
                Popover {
                    PopoverTrigger(Modifier.testTag("pop-trigger")) { Box(Modifier.size(30.dp)) }
                    PopoverContent(Modifier.testTag("pop")) { Box(Modifier.testTag("field").size(30.dp).focusable()) }
                }
            }
        }
        click("trigger")
        click("pop-trigger")
        onNodeWithTag("field").assertIsFocused()
        press(Key.Escape)
        assertFalse(exists("pop"))
        assertTrue(exists("content"))
        onNodeWithTag("pop-trigger").assertIsFocused()
    }
}
