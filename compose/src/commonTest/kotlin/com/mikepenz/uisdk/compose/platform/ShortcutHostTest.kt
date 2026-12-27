package com.mikepenz.uisdk.compose.platform

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.platform.ShortcutInput
import com.mikepenz.uisdk.core.platform.ShortcutRegistry
import com.mikepenz.uisdk.core.popup.dialogPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ShortcutHostTest {
    private val ran = mutableListOf<String>()

    @Test
    fun shortcutsRunWithNothingFocusedAndStayQuietWhileTyping() = runComposeUiTest {
        lateinit var registry: ShortcutRegistry
        val field = TextFieldState()
        setContent {
            registry = rememberShortcutRegistry()
            ShortcutHost(registry = registry) {
                rememberShortcut("k", description = "Plain") { ran += "k" }
                rememberShortcut("mod+j", description = "Search") { ran += "mod+j" }
                rememberShortcut("Escape", allowInInput = ShortcutInput.Always) { ran += "escape" }
                rememberShortcut("?", allowInInput = ShortcutInput.Always) { ran += "?" }
                Column {
                    Box(Modifier.testTag("button").size(40.dp).focusable())
                    BasicTextField(field, Modifier.testTag("field").size(100.dp, 30.dp))
                }
            }
        }
        mainClock.advanceTimeBy(200)
        waitForIdle()
        onNode(isRoot()).performKeyInput { pressKey(Key.K) }
        runOnIdle { assertEquals(listOf("k"), ran) }
        onNodeWithTag("field").requestFocus()
        waitForIdle()
        onNodeWithTag("field").performKeyInput {
            pressKey(Key.K)
            withKeyDown(Key.CtrlLeft) { pressKey(Key.J) }
            pressKey(Key.Escape)
        }
        runOnIdle {
            assertEquals(listOf("k", "mod+j", "escape"), ran)
            assertEquals(listOf("Plain", "Search", null, null), registry.list().map { it.description })
        }
        onNodeWithTag("button").requestFocus()
        onNodeWithTag("button").performKeyInput { pressKey(Key.K) }
        runOnIdle { assertEquals("k", ran.last()) }
    }

    @Test
    fun aModalLayerPausesThePageAndAHeldKeyRunsOnce() = runComposeUiTest {
        var open by mutableStateOf(false)
        setContent {
            ShortcutHost {
                rememberShortcut("j") { ran += "page" }
                rememberShortcut("t", persistent = true) { ran += "toasts" }
                Box(Modifier.testTag("item").size(40.dp).focusable())
                if (open) {
                    ShortcutLayer {
                        rememberShortcut("j") { ran += "dialog" }
                        rememberShortcut("r", repeat = true) { ran += "repeat" }
                    }
                }
            }
        }
        onNodeWithTag("item").requestFocus()
        onNodeWithTag("item").performKeyInput {
            keyDown(Key.J)
            advanceEventTime(800)
            keyUp(Key.J)
        }
        runOnIdle {
            assertEquals(listOf("page"), ran)
            open = true
        }
        waitForIdle()
        onNodeWithTag("item").performKeyInput {
            pressKey(Key.J)
            pressKey(Key.T)
            keyDown(Key.R)
            advanceEventTime(800)
            keyUp(Key.R)
        }
        runOnIdle {
            assertEquals(listOf("page", "dialog", "toasts"), ran.take(3))
            assertTrue(ran.drop(3).size > 1 && ran.drop(3).all { it == "repeat" }, ran.toString())
            open = false
        }
        waitForIdle()
        onNodeWithTag("item").performKeyInput { pressKey(Key.J) }
        runOnIdle { assertEquals("page", ran.last()) }
    }

    @Test
    fun scopesRunOnlyWhileFocusIsInsideThem() = runComposeUiTest {
        setContent {
            ShortcutHost {
                rememberShortcut("e", scope = "list") { ran += "edit" }
                Column {
                    Box(Modifier.shortcutScope("list")) { Box(Modifier.testTag("row").size(40.dp).focusable()) }
                    Box(Modifier.testTag("other").size(40.dp).focusable())
                }
            }
        }
        onNodeWithTag("row").requestFocus()
        onNodeWithTag("row").performKeyInput { pressKey(Key.E) }
        onNodeWithTag("other").requestFocus()
        onNodeWithTag("other").performKeyInput { pressKey(Key.E) }
        runOnIdle { assertEquals(listOf("edit"), ran) }
    }

    @Test
    fun aModalDialogPausesPageShortcutsButNotItsOwn() = runComposeUiTest {
        lateinit var dialog: PopupHandle
        setContent {
            ShortcutHost {
                PopupHost {
                    rememberShortcut("j") { ran += "page" }
                    dialog = rememberPopup(dialogPreset)
                    PopupContent(dialog) {
                        rememberShortcut("m") { ran += "inside" }
                        Box(Modifier.testTag("inside").size(40.dp).focusable())
                    }
                }
            }
        }
        runOnIdle { dialog.open() }
        waitForIdle()
        onNodeWithTag("inside").requestFocus()
        onNodeWithTag("inside").performKeyInput {
            pressKey(Key.J)
            pressKey(Key.M)
        }
        runOnIdle { assertEquals(listOf("inside"), ran) }
    }
}
