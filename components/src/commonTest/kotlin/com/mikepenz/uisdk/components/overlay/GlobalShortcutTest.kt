package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.listpopup.hasTag
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.ShortcutHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** An explicit trigger or item `shortcut` runs from anywhere inside a `ShortcutHost`. */
@OptIn(ExperimentalTestApi::class)
class GlobalShortcutTest {
    @Composable
    private fun App(content: @Composable () -> Unit) {
        ShortcutHost {
            PopupHost(Modifier.fillMaxSize()) {
                Column {
                    Box(Modifier.testTag("elsewhere").size(40.dp).focusable())
                    BasicTextField(rememberTextFieldState(), Modifier.testTag("field").size(80.dp, 30.dp))
                    content()
                }
            }
        }
    }

    @Composable
    private fun Pop(shortcut: String, disabled: Boolean = false) {
        Popover {
            PopoverTrigger(Modifier.testTag("trigger").size(80.dp, 30.dp), shortcut = shortcut, disabled = disabled) { }
            PopoverContent { Box(Modifier.testTag("content").size(60.dp)) }
        }
    }

    private fun ComposeUiTest.from(tag: String) {
        onNodeWithTag(tag).requestFocus()
        waitForIdle()
    }

    private fun ComposeUiTest.chord() {
        press(Key.K, ctrl = true)
        waitForIdle()
    }

    @Test
    fun aTriggerShortcutWorksFromElsewhereAndFromAFieldWithAModifier() = runComposeUiTest {
        // A field keeps the chords it edits with (Ctrl+K on a Mac), so one it leaves unused.
        setContent { App { Pop("ctrl+shift+k") } }
        from("field")
        press(Key.K, ctrl = true, shift = true)
        waitForIdle()
        assertTrue(hasTag("content"))
    }

    @Test
    fun aShortcutWithoutAModifierStaysQuietInATextField() = runComposeUiTest {
        setContent { App { Pop("k") } }
        from("field")
        press(Key.K)
        waitForIdle()
        assertFalse(hasTag("content"))
        from("elsewhere")
        press(Key.K)
        waitForIdle()
        assertTrue(hasTag("content"))
    }

    @Test
    fun aShortcutDoesNotActUnderAModalOrOnceDisposedOrDisabled() = runComposeUiTest {
        var shown by mutableStateOf(true)
        var disabled by mutableStateOf(false)
        var modal by mutableStateOf(true)
        setContent {
            App {
                if (shown) Pop("ctrl+k", disabled)
                com.mikepenz.uisdk.components.dialog.Dialog(open = modal) {
                    DialogContent { Box(Modifier.testTag("in-dialog").size(40.dp).focusable()) }
                }
            }
        }
        from("in-dialog")
        chord()
        assertFalse(hasTag("content"), "under a modal")
        modal = false
        disabled = true
        waitForIdle()
        from("elsewhere")
        chord()
        assertFalse(hasTag("content"), "disabled")
        disabled = false
        shown = false
        waitForIdle()
        chord()
        assertFalse(hasTag("content"), "disposed")
    }

    @Test
    fun aShortcutInKeptMountedClosedContentDoesNotAct() = runComposeUiTest {
        setContent {
            App {
                Popover {
                    PopoverContent(keepMounted = true) {
                        Popover { PopoverTrigger(shortcut = "ctrl+k") { }; PopoverContent { Box(Modifier.testTag("content").size(60.dp)) } }
                    }
                }
            }
        }
        from("elsewhere")
        chord()
        assertFalse(hasTag("content"))
    }

    @Test
    fun aMenuTriggerShortcutOpensTheMenuFromElsewhere() = runComposeUiTest {
        setContent {
            App {
                Menu {
                    MenuTrigger(shortcut = "ctrl+k") { }
                    MenuContent { MenuItem("a", Modifier.testTag("content").size(60.dp, 20.dp)) { } }
                }
            }
        }
        from("elsewhere")
        chord()
        assertTrue(hasTag("content"))
    }

    @Test
    fun aCommandItemShortcutRunsFromElsewhere() = runComposeUiTest {
        val ran = mutableListOf<String>()
        setContent {
            App {
                Command(
                    items = listOf(CommandAction("new", "New", shortcut = "ctrl+k"), CommandAction("x", "X", shortcut = "j")),
                    onAction = { v, _ -> ran += v },
                ) { CommandInput(Modifier.testTag("input").size(80.dp, 30.dp)) }
            }
        }
        from("elsewhere")
        chord()
        assertEquals(listOf("new"), ran)
        from("input")
        press(Key.J)
        waitForIdle()
        assertEquals(listOf("new"), ran, "typing in the search box runs nothing")
    }
}
