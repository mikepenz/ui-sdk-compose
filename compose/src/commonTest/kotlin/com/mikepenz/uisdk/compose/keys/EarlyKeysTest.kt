package com.mikepenz.uisdk.compose.keys

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.nav.press
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class EarlyKeysTest {
    private val text = TextFieldState()
    private lateinit var keys: EarlyKeys
    private val entered = mutableListOf<String>()

    /** Key-downs and key-ups that the capture did not keep. */
    private val passed = mutableListOf<Key>()
    private val released = mutableListOf<Key>()

    private var fieldShown by mutableStateOf(false)
    private var captureShown by mutableStateOf(true)
    private var windowFocused by mutableStateOf(true)

    private fun ComposeUiTest.scene() {
        setContent {
            val window = object : WindowInfo {
                override val isWindowFocused: Boolean get() = windowFocused
            }
            CompositionLocalProvider(LocalWindowInfo provides window) {
                Column {
                    if (captureShown) keys = rememberEarlyKeys(text) { entered += text.text.toString() }
                    Box(
                        Modifier.testTag("trigger").size(20.dp)
                            .onPreviewKeyEvent { keys.offer(it) }
                            .onKeyEvent {
                                if (it.type == KeyEventType.KeyDown) passed += it.key else released += it.key
                                false
                            }
                            .focusable(),
                    )
                    if (fieldShown) BasicTextField(text, Modifier.testTag("field").size(100.dp, 20.dp).earlyKeysTarget(keys))
                }
            }
        }
        focusTrigger()
    }

    private fun ComposeUiTest.focusTrigger() {
        onNodeWithTag("trigger").requestFocus()
        waitForIdle()
    }

    private fun ComposeUiTest.arm() {
        runOnIdle { keys.arm() }
        passed.clear()
        released.clear()
    }

    private fun typed(): String = text.text.toString()

    @Test
    fun whatIsTypedBeforeTheFieldExistsGoesIntoItsText() = runComposeUiTest {
        scene()
        press(Key.A)
        assertEquals("", typed(), "not armed")
        arm()
        press(Key.H)
        press(Key.I, shift = true)
        press(Key.Spacebar)
        press(Key.X)
        press(Key.Backspace)
        assertEquals("hI ", typed())
        // Only Shift itself passes.
        assertEquals(listOf(Key.ShiftLeft), passed)
        assertEquals(listOf(Key.ShiftLeft), released, "the release of a kept key is kept too")
        press(Key.K, ctrl = true)
        press(Key.DirectionDown)
        assertEquals("hI ", typed())
        assertEquals(true, Key.K in passed && Key.DirectionDown in passed)
    }

    @Test
    fun aReleaseThatWentElsewhereDoesNotTakeALaterOne() = runComposeUiTest {
        scene()
        fieldShown = true
        waitForIdle()
        arm()
        onNodeWithTag("trigger").performKeyInput { keyDown(Key.Spacebar) }
        // The field takes the focus, and the release with it.
        onNodeWithTag("field").requestFocus()
        waitForIdle()
        onNodeWithTag("field").performKeyInput { keyUp(Key.Spacebar) }
        focusTrigger()
        released.clear()
        press(Key.Spacebar)
        assertEquals(listOf(Key.Spacebar), released)
    }

    @Test
    fun enterRunsOnEnterAndEndsTheCapture() = runComposeUiTest {
        scene()
        arm()
        press(Key.O)
        press(Key.Enter)
        assertEquals(listOf("o"), entered)
        press(Key.P)
        assertEquals("o", typed())
        assertEquals(listOf(Key.P), passed)
    }

    @Test
    fun escapeAndTabEndTheCaptureAndPassOn() = runComposeUiTest {
        scene()
        for (end in listOf(Key.Escape, Key.Tab)) {
            focusTrigger()
            arm()
            press(end)
            assertEquals(end, passed.first())
            focusTrigger()
            press(Key.Z)
            assertEquals("", typed())
        }
    }

    @Test
    fun theTargetTakingFocusEndsItAndArmingAFocusedTargetDoesNothing() = runComposeUiTest {
        scene()
        arm()
        press(Key.A)
        fieldShown = true
        waitForIdle()
        onNodeWithTag("field").requestFocus()
        waitForIdle()
        focusTrigger()
        passed.clear()
        press(Key.B)
        assertEquals("a", typed())
        assertEquals(listOf(Key.B), passed)

        onNodeWithTag("field").requestFocus()
        waitForIdle()
        runOnIdle { keys.arm() }
        focusTrigger()
        press(Key.C)
        // The field lost focus again, so nothing was armed and nothing is written.
        assertEquals("a", typed())
    }

    @Test
    fun aTargetThatLeavesWithoutFocusEndsIt() = runComposeUiTest {
        scene()
        arm()
        fieldShown = true
        waitForIdle()
        fieldShown = false
        waitForIdle()
        press(Key.A)
        assertEquals("", typed())
    }

    @Test
    fun losingTheWindowOrLeavingTheCompositionEndsIt() = runComposeUiTest {
        scene()
        arm()
        windowFocused = false
        waitForIdle()
        windowFocused = true
        waitForIdle()
        press(Key.A)
        assertEquals("", typed())

        arm()
        val disposed = keys
        captureShown = false
        waitForIdle()
        press(Key.B)
        assertEquals("", typed())
        assertEquals(disposed, keys)
    }
}
