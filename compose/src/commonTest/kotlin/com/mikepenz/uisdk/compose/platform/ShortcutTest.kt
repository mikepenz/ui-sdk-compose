package com.mikepenz.uisdk.compose.platform

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.IgnoreWithoutCaretKeys
import com.mikepenz.uisdk.compose.keys.optionComposes
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.compose.testKeyDown
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ShortcutTest {
    private val fired = mutableListOf<String>()
    private val bubbled = mutableListOf<Key>()

    @Composable
    private fun Target(modifier: Modifier) {
        val fr = FocusRequester()
        androidx.compose.runtime.LaunchedEffect(Unit) { fr.requestFocus() }
        // Sized: Android cannot focus a window whose content is empty, so no key would arrive.
        Box(
            Modifier.testTag("outer").size(20.dp).then(modifier).focusRequester(fr).focusable()
                .onKeyEvent { if (it.type == KeyEventType.KeyDown) bubbled += it.key; false },
        )
    }

    @Test
    fun modIsCtrlByDefault() = runComposeUiTest {
        setContent { Target(Modifier.shortcut("mod+b") { fired += "bold" }) }
        waitForIdle()
        onNodeWithTag("outer").performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.B) } }
        assertEquals(listOf("bold"), fired)
    }

    @Test
    fun modIsMetaWhenApple() = runComposeUiTest {
        setContent { ProvideIsApple(true) { Target(Modifier.shortcut("mod+b") { fired += "bold" }) } }
        waitForIdle()
        onNodeWithTag("outer").performKeyInput {
            withKeyDown(Key.CtrlLeft) { pressKey(Key.B) }
            assertTrue(fired.isEmpty(), "Ctrl+B is not the primary chord on Apple")
            withKeyDown(Key.MetaLeft) { pressKey(Key.B) }
        }
        assertEquals(listOf("bold"), fired)
    }

    /** Alt+A matches when the keyboard reports the character Option composed (the Mac's `å`). */
    @Test
    fun anAltShortcutMatchesByTheKeyWhenOptionComposes() = runComposeUiTest {
        val before = optionComposes
        optionComposes = true
        try {
            setContent { Target(Modifier.shortcut("alt+a") { fired += "all" }) }
            waitForIdle()
            onNodeWithTag("outer").performKeyPress(testKeyDown(Key.A, codePoint = 'å'.code, shift = false, ctrl = false, alt = true, meta = false))
            waitForIdle()
            assertEquals(listOf("all"), fired)
        } finally {
            optionComposes = before
        }
    }

    @Test
    fun matchedKeysAreConsumedUnmatchedBubble() = runComposeUiTest {
        setContent { Target(Modifier.shortcut("mod+b") { fired += "bold" }) }
        waitForIdle()
        onNodeWithTag("outer").performKeyInput {
            withKeyDown(Key.CtrlLeft) { pressKey(Key.B) }
            withKeyDown(Key.CtrlLeft) { pressKey(Key.I) }
        }
        assertEquals(listOf("bold"), fired)
        assertTrue(Key.B !in bubbled, "the matched chord is consumed in the preview pass")
        assertTrue(Key.I in bubbled)
    }

    @Test
    fun modifiersMustMatchExactly() = runComposeUiTest {
        setContent { Target(Modifier.shortcut("mod+z") { fired += "undo" }) }
        waitForIdle()
        onNodeWithTag("outer").performKeyInput {
            withKeyDown(Key.CtrlLeft) { withKeyDown(Key.ShiftLeft) { pressKey(Key.Z) } }
            pressKey(Key.Z)
        }
        assertTrue(fired.isEmpty())
    }

    @Test
    fun alternativesAndMultipleBindings() = runComposeUiTest {
        setContent {
            Target(
                Modifier.shortcuts(
                    ShortcutBinding("mod+shift+z mod+y") { fired += "redo" },
                    ShortcutBinding("alt+Enter") { fired += "open" },
                    ShortcutBinding("Escape") { fired += "close" },
                ),
            )
        }
        waitForIdle()
        onNodeWithTag("outer").performKeyInput {
            withKeyDown(Key.CtrlLeft) { pressKey(Key.Y) }
            withKeyDown(Key.CtrlLeft) { withKeyDown(Key.ShiftLeft) { pressKey(Key.Z) } }
            withKeyDown(Key.AltLeft) { pressKey(Key.Enter) }
            pressKey(Key.Escape)
        }
        assertEquals(listOf("redo", "redo", "open", "close"), fired)
    }

    @Test
    fun firesOnKeyDownOnceNotOnKeyUp() = runComposeUiTest {
        setContent { Target(Modifier.shortcut("mod+b") { fired += "bold" }) }
        waitForIdle()
        onNodeWithTag("outer").performKeyInput {
            keyDown(Key.CtrlLeft)
            keyDown(Key.B)
            keyUp(Key.B)
            keyUp(Key.CtrlLeft)
        }
        assertEquals(1, fired.size)
    }

    @Test
    fun disabledShortcutIsInert() = runComposeUiTest {
        var enabled by mutableStateOf(false)
        setContent { Target(Modifier.shortcut("mod+b", disabled = !enabled) { fired += "bold" }) }
        waitForIdle()
        onNodeWithTag("outer").performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.B) } }
        assertTrue(fired.isEmpty())
        runOnIdle { enabled = true }
        onNodeWithTag("outer").performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.B) } }
        assertEquals(listOf("bold"), fired)
    }

    @Test
    fun latestActionIsInvoked() = runComposeUiTest {
        var generation by mutableStateOf(0)
        setContent {
            val g = generation
            Target(Modifier.shortcut("mod+b") { fired += "g$g" })
        }
        waitForIdle()
        onNodeWithTag("outer").performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.B) } }
        runOnIdle { generation = 1 }
        onNodeWithTag("outer").performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.B) } }
        assertEquals(listOf("g0", "g1"), fired)
    }

    @Test
    fun applePlatformDetection() {
        assertTrue(isApplePlatform("Mac OS X"))
        assertTrue(isApplePlatform("MacIntel"))
        assertTrue(isApplePlatform("iPhone"))
        assertTrue(!isApplePlatform("Windows 11"))
        assertTrue(!isApplePlatform("Linux"))
    }

    @Test
    fun afterDescendantsTheFocusedContentGetsItsKeysFirst() = runComposeUiTest {
        val text = TextFieldState("ab")
        setContent {
            ShortcutHost(captureKeys = false) {
                Column(
                    Modifier.shortcuts(
                        ShortcutBinding("ArrowLeft") { fired += "left" },
                        ShortcutBinding("a") { fired += "a" },
                        ShortcutBinding("Escape") { fired += "escape" },
                        ShortcutBinding("mod+j") { fired += "mod+j" },
                        afterDescendants = true,
                    ),
                ) {
                    BasicTextField(text, Modifier.testTag("field").size(100.dp, 20.dp))
                    Box(Modifier.testTag("button").size(20.dp).focusable())
                }
            }
        }
        onNodeWithTag("field").requestFocus()
        waitForIdle()
        press(Key.A)
        assertEquals(emptyList(), fired, "the field's typing")
        press(Key.Escape)
        press(Key.J, ctrl = true)
        assertEquals(listOf("escape", "mod+j"), fired, "what the field leaves unused")

        fired.clear()
        onNodeWithTag("button").requestFocus()
        waitForIdle()
        press(Key.DirectionLeft)
        press(Key.A)
        assertEquals(listOf("left", "a"), fired)
    }

    @Test
    @IgnoreWithoutCaretKeys
    fun afterDescendantsAFieldKeepsItsArrows() = runComposeUiTest {
        val text = TextFieldState("ab")
        setContent {
            ShortcutHost(captureKeys = false) {
                Box(Modifier.shortcuts(ShortcutBinding("ArrowLeft") { fired += "left" }, afterDescendants = true)) {
                    BasicTextField(text, Modifier.testTag("field").size(100.dp, 20.dp))
                }
            }
        }
        onNodeWithTag("field").requestFocus()
        waitForIdle()
        press(Key.DirectionLeft)
        assertEquals(emptyList(), fired)
    }
}
