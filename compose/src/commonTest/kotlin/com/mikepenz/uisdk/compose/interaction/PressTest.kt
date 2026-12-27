package com.mikepenz.uisdk.compose.interaction

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PressTest {
    private val presses = mutableListOf<ChangeSource>()

    @Test
    fun pointerKeysAndAccessibilityPressWithTheirSource() = runComposeUiTest {
        setContent { Box(Modifier.fillMaxSize()) { Box(Modifier.testTag("button").size(40.dp).press { presses += it }) } }
        val button = onNodeWithTag("button")
        assertEquals(Role.Button, button.fetchSemanticsNode().config[SemanticsProperties.Role])
        button.performMouseInput { click() }
        button.performTouchInput { click() }
        button.performSemanticsAction(SemanticsActions.RequestFocus)
        button.performKeyInput { pressKey(Key.Enter) }
        button.performKeyInput { keyDown(Key.Spacebar) }
        assertEquals(3, presses.size, "Space waits for its release")
        button.performKeyInput { keyUp(Key.Spacebar) }
        button.performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(
            listOf(ChangeSource.Mouse, ChangeSource.Touch, ChangeSource.Keyboard, ChangeSource.Keyboard, ChangeSource.Virtual),
            presses,
        )
    }

    @Test
    fun spaceOnlyLeavesEnterToWhatIsAround() = runComposeUiTest {
        val passed = mutableListOf<Key>()
        setContent {
            Box(Modifier.fillMaxSize().onKeyEvent { if (it.type == KeyEventType.KeyDown) passed += it.key; false }) {
                Box(
                    Modifier.testTag("box").size(40.dp)
                        .press(role = Role.Checkbox, keys = PressKeys.SpaceOnly) { presses += it },
                )
            }
        }
        val box = onNodeWithTag("box")
        box.performSemanticsAction(SemanticsActions.RequestFocus)
        box.performKeyInput { pressKey(Key.Enter) }
        box.performKeyInput { pressKey(Key.NumPadEnter) }
        assertEquals(emptyList(), presses)
        assertEquals(listOf(Key.Enter, Key.NumPadEnter), passed)
        for (key in listOf(Key.Spacebar, Key.DirectionCenter)) {
            presses.clear()
            box.performKeyInput { keyDown(key) }
            assertEquals(emptyList(), presses, "$key presses on release")
            box.performKeyInput { keyUp(key) }
            assertEquals(listOf(ChangeSource.Keyboard), presses)
        }
        assertEquals(listOf(Key.Enter, Key.NumPadEnter), passed)
    }

    @Test
    fun otherButtonsLeavingAndDisabledPressNothing() = runComposeUiTest {
        var enabled by mutableStateOf(true)
        setContent { Box(Modifier.fillMaxSize()) { Box(Modifier.testTag("button").size(40.dp).press(disabled = !enabled) { presses += it }) } }
        val button = onNodeWithTag("button")
        button.performMouseInput { click(button = MouseButton.Secondary) }
        button.performMouseInput {
            moveTo(center)
            press()
            moveTo(Offset(500f, 500f))
            release()
        }
        enabled = false
        waitForIdle()
        button.performMouseInput { click(center) }
        assertEquals(emptyList(), presses)
        assertEquals(Unit, button.fetchSemanticsNode().config[SemanticsProperties.Disabled])
    }

    @Test
    fun aPressDisabledOrTakenMidwayPressesNothing() = runComposeUiTest {
        var enabled by mutableStateOf(true)
        var takesRelease = false
        setContent {
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { if (takesRelease && it.previousPressed && !it.pressed) it.consume() }
                        }
                    }
                },
            ) { Box(Modifier.testTag("button").size(40.dp).press(disabled = !enabled) { presses += it }) }
        }
        val button = onNodeWithTag("button")
        fun disableThen(lift: () -> Unit) {
            enabled = false
            waitForIdle()
            lift()
            enabled = true
            waitForIdle()
        }
        button.performTouchInput { down(center) }
        disableThen { button.performTouchInput { up() } }
        button.performSemanticsAction(SemanticsActions.RequestFocus)
        button.performKeyInput { keyDown(Key.Spacebar) }
        disableThen { button.performKeyInput { keyUp(Key.Spacebar) } }
        // A release that arrives consumed, which is how Compose tells that a host view took the pointer over.
        takesRelease = true
        button.performTouchInput { click() }
        assertEquals(emptyList(), presses)
        takesRelease = false
        button.performTouchInput { click() }
        assertEquals(listOf(ChangeSource.Touch), presses)
        button.performMouseInput { moveTo(center); press() }
        disableThen { button.performMouseInput { release() } }
        assertEquals(listOf(ChangeSource.Touch), presses)
    }

    @Test
    fun aPressInsideAnotherPressableOnlyPressesTheInnerOne() = runComposeUiTest {
        val log = mutableListOf<String>()
        setContent {
            Box(Modifier.testTag("outer").size(80.dp).press { log += "outer" }) {
                Box(Modifier.testTag("inner").size(40.dp).press { log += "inner" })
            }
        }
        onNodeWithTag("inner", useUnmergedTree = true).performMouseInput { click() }
        assertEquals(listOf("inner"), log)
    }

    @Test
    fun dpadCenterPressesAsItGoesDownLikeEnter() = runComposeUiTest {
        lateinit var state: InteractionHandle
        setContent {
            state = rememberInteractionState()
            Box(Modifier.fillMaxSize()) { Box(Modifier.testTag("button").size(40.dp).interactionTracking(state, focusable = false).press { presses += it }) }
        }
        val button = onNodeWithTag("button")
        button.performSemanticsAction(SemanticsActions.RequestFocus)
        button.performKeyInput { keyDown(Key.DirectionCenter) }
        waitForIdle()
        assertEquals(listOf(ChangeSource.Keyboard), presses)
        assertTrue(state.pressed)
        button.performKeyInput { keyUp(Key.DirectionCenter) }
        waitForIdle()
        assertEquals(1, presses.size)
        assertFalse(state.pressed)
    }
}
