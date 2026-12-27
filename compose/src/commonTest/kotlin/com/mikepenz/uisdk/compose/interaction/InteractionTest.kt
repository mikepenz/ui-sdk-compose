package com.mikepenz.uisdk.compose.interaction

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.center
import androidx.compose.ui.test.down
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.up
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.interaction.InteractionEvent
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.interaction.LastInput
import com.mikepenz.uisdk.core.interaction.PointerKind
import com.mikepenz.uisdk.core.interaction.PressPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class InteractionTest {
    private fun androidx.compose.ui.test.ComposeUiTest.single(
        enabled: () -> Boolean = { true },
        selected: () -> Boolean = { false },
        isTextInput: Boolean = false,
        capture: (InteractionHandle) -> Unit,
    ) {
        setContent {
            val state = rememberInteractionState(disabled = !enabled(), selected = selected(), isTextInput = isTextInput)
            capture(state)
            Box(
                Modifier.testTag("el").size(40.dp)
                    .interactionTracking(state, isTextInput = isTextInput),
            )
        }
    }

    @Test
    fun hoverFollowsTheMouse() = runComposeUiTest {
        lateinit var st: InteractionHandle
        single { st = it }
        assertEquals(InteractionState(), st.value)
        onNodeWithTag("el").performMouseInput { moveTo(center) }
        assertTrue(st.hovered)
        onNodeWithTag("el").performMouseInput { moveTo(Offset(-10f, -10f)) }
        assertFalse(st.hovered)
    }

    @Test
    fun mousePressAndRelease() = runComposeUiTest {
        lateinit var st: InteractionHandle
        single { st = it }
        onNodeWithTag("el").performMouseInput { moveTo(center); press() }
        assertTrue(st.pressed)
        assertTrue(st.hovered)
        assertEquals(LastInput.Pointer(PointerKind.Mouse), st.lastInput)
        onNodeWithTag("el").performMouseInput { release() }
        assertFalse(st.pressed)
        assertTrue(st.hovered)
    }

    @Test
    fun mousePressPublishesNodeLocalPressOffset() = runComposeUiTest {
        lateinit var st: InteractionHandle
        single { st = it }
        assertEquals(null, st.pressOffset)
        onNodeWithTag("el").performMouseInput { moveTo(Offset(10f, 7f)); press() }
        assertEquals(PressPoint(10f, 7f), st.pressOffset)
        assertEquals(PressPoint(10f, 7f), st.value.pressOffset)
        onNodeWithTag("el").performMouseInput { release() }
        assertEquals(null, st.pressOffset)
    }

    @Test
    fun touchPressOffsetIsRelativeToTheNodeAndClearedOnRelease() = runComposeUiTest {
        lateinit var st: InteractionHandle
        setContent {
            st = rememberInteractionState()
            Box(Modifier.size(100.dp)) {
                Box(Modifier.testTag("el").size(40.dp).interactionTracking(st))
            }
        }
        onNodeWithTag("el").performTouchInput { down(Offset(5f, 12f)) }
        assertTrue(st.pressed)
        assertEquals(PressPoint(5f, 12f), st.pressOffset)
        onNodeWithTag("el").performTouchInput { up() }
        assertEquals(null, st.pressOffset)
    }

    @Test
    fun keyboardPressHasNoPressOffset() = runComposeUiTest {
        lateinit var st: InteractionHandle
        val fr = FocusRequester()
        setContent {
            st = rememberInteractionState()
            Box(Modifier.testTag("el").size(40.dp).focusRequester(fr).interactionTracking(st))
        }
        runOnIdle { fr.requestFocus() }
        onNodeWithTag("el").performKeyInput { keyDown(Key.Enter) }
        assertTrue(st.pressed)
        assertEquals(null, st.pressOffset)
    }

    @Test
    fun interactionSourcePressCarriesItsPosition() = runComposeUiTest {
        lateinit var st: InteractionHandle
        val source = MutableInteractionSource()
        setContent { st = rememberInteractionState(interactionSource = source) }
        waitForIdle()
        val press = PressInteraction.Press(Offset(8f, 9f))
        runOnIdle { source.tryEmit(press) }
        waitForIdle()
        assertTrue(st.pressed)
        assertEquals(PressPoint(8f, 9f), st.pressOffset)
        runOnIdle { source.tryEmit(PressInteraction.Release(press)) }
        waitForIdle()
        assertEquals(null, st.pressOffset)
    }

    @Test
    fun touchPressesButNeverHovers() = runComposeUiTest {
        lateinit var st: InteractionHandle
        single { st = it }
        onNodeWithTag("el").performTouchInput { down(center) }
        assertTrue(st.pressed)
        assertFalse(st.hovered)
        assertEquals(LastInput.Pointer(PointerKind.Touch), st.lastInput)
        onNodeWithTag("el").performTouchInput { up() }
        assertFalse(st.pressed)
        assertFalse(st.hovered)
    }

    @Test
    fun enterAndSpaceSetPressedWhileHeld() = runComposeUiTest {
        lateinit var st: InteractionHandle
        val fr = FocusRequester()
        setContent {
            st = rememberInteractionState()
            Box(Modifier.testTag("el").size(40.dp).focusRequester(fr).interactionTracking(st))
        }
        runOnIdle { fr.requestFocus() }
        onNodeWithTag("el").performKeyInput { keyDown(Key.Enter) }
        assertTrue(st.pressed)
        onNodeWithTag("el").performKeyInput { keyUp(Key.Enter) }
        assertFalse(st.pressed)
        onNodeWithTag("el").performKeyInput { keyDown(Key.A) }
        assertFalse(st.pressed, "only activation keys press")
    }

    @Test
    fun disabledElementsIgnoreInput() = runComposeUiTest {
        lateinit var st: InteractionHandle
        var enabled by mutableStateOf(false)
        single(enabled = { enabled }) { st = it }
        onNodeWithTag("el").performMouseInput { moveTo(center); press() }
        assertEquals(true, st.value.disabled)
        assertFalse(st.hovered)
        assertFalse(st.pressed)
        onNodeWithTag("el").performMouseInput { release() }
        runOnIdle { enabled = true }
        onNodeWithTag("el").performMouseInput { moveTo(Offset(-5f, -5f)); moveTo(center) }
        assertTrue(st.hovered)
        assertFalse(st.value.disabled)
    }

    @Test
    fun disablingClearsActiveFlags() = runComposeUiTest {
        lateinit var st: InteractionHandle
        var enabled by mutableStateOf(true)
        single(enabled = { enabled }) { st = it }
        onNodeWithTag("el").performMouseInput { moveTo(center); press() }
        assertTrue(st.hovered && st.pressed)
        runOnIdle { enabled = false }
        waitForIdle()
        assertFalse(st.hovered)
        assertFalse(st.pressed)
        assertTrue(st.value.disabled)
    }

    @Test
    fun selectedIsMirroredIntoTheState() = runComposeUiTest {
        lateinit var st: InteractionHandle
        var selected by mutableStateOf(false)
        single(selected = { selected }) { st = it }
        assertFalse(st.value.selected)
        runOnIdle { selected = true }
        waitForIdle()
        assertTrue(st.value.selected)
    }

    @Test
    fun programmaticFocusIsNotFocusVisible() = runComposeUiTest {
        lateinit var st: InteractionHandle
        val fr = FocusRequester()
        setContent {
            InputModalityProvider {
                st = rememberInteractionState()
                Box(Modifier.testTag("el").size(40.dp).focusRequester(fr).interactionTracking(st))
            }
        }
        runOnIdle { fr.requestFocus() }
        assertTrue(st.focused)
        assertFalse(st.focusVisible)
    }

    @Test
    fun tabbingIntoAnElementShowsTheFocusRingButClickingDoesNot() = runComposeUiTest {
        lateinit var a: InteractionHandle
        lateinit var b: InteractionHandle
        val frA = FocusRequester()
        setContent {
            InputModalityProvider {
                a = rememberInteractionState()
                b = rememberInteractionState()
                Row {
                    Box(Modifier.testTag("a").size(40.dp).focusRequester(frA).interactionTracking(a))
                    Box(Modifier.testTag("b").size(40.dp).interactionTracking(b))
                }
            }
        }
        runOnIdle { frA.requestFocus() }
        assertTrue(a.focused)
        assertFalse(a.focusVisible)

        onNodeWithTag("a").performKeyInput { pressKey(Key.Tab) }
        assertFalse(a.focused)
        assertFalse(a.focusVisible)
        assertTrue(b.focused)
        assertTrue(b.focusVisible, "focus that arrived through the keyboard is focus-visible")

        // a pointer press anywhere switches the modality: re-focusing A programmatically right after is not visible
        onNodeWithTag("b").performMouseInput { moveTo(center); press(); release() }
        runOnIdle { frA.requestFocus() }
        assertTrue(a.focused)
        assertFalse(a.focusVisible)
    }

    @Test
    fun modifierKeysAloneDoNotSwitchToKeyboard() = runComposeUiTest {
        lateinit var st: InteractionHandle
        val fr = FocusRequester()
        setContent {
            InputModalityProvider {
                st = rememberInteractionState()
                Box(Modifier.testTag("el").size(40.dp).focusRequester(fr).interactionTracking(st))
            }
        }
        onNodeWithTag("el").performMouseInput { moveTo(center); press(); release() }
        runOnIdle { fr.requestFocus() }
        onNodeWithTag("el").performKeyInput { pressKey(Key.ShiftLeft) }
        assertTrue(st.focused)
        assertFalse(st.focusVisible)
        onNodeWithTag("el").performKeyInput { pressKey(Key.DirectionDown) }
        assertTrue(st.focusVisible, "a real key press while focused turns the ring on")
    }

    @Test
    fun textInputsAlwaysShowFocus() = runComposeUiTest {
        lateinit var st: InteractionHandle
        val fr = FocusRequester()
        setContent {
            st = rememberInteractionState(isTextInput = true)
            Box(Modifier.testTag("el").size(40.dp).focusRequester(fr).focusVisibleAware(st, isTextInput = true))
        }
        runOnIdle { fr.requestFocus() }
        assertTrue(st.focused)
        assertTrue(st.focusVisible)
    }

    @Test
    fun interactionSourceDrivesTheState() = runComposeUiTest {
        lateinit var st: InteractionHandle
        val source = MutableInteractionSource()
        setContent { st = rememberInteractionState(source) }
        waitForIdle()
        val press = PressInteraction.Press(Offset.Zero)
        val hover = HoverInteraction.Enter()
        val focus = FocusInteraction.Focus()
        val drag = DragInteraction.Start()
        runOnIdle { source.tryEmit(hover) }
        waitForIdle()
        assertTrue(st.hovered)
        runOnIdle { source.tryEmit(press) }
        waitForIdle()
        assertTrue(st.pressed)
        runOnIdle { source.tryEmit(PressInteraction.Release(press)) }
        waitForIdle()
        assertFalse(st.pressed)
        runOnIdle { source.tryEmit(focus) }
        waitForIdle()
        assertTrue(st.focused)
        runOnIdle { source.tryEmit(drag) }
        waitForIdle()
        assertTrue(st.value.dragging)
        runOnIdle { source.tryEmit(DragInteraction.Stop(drag)) }
        runOnIdle { source.tryEmit(FocusInteraction.Unfocus(focus)) }
        runOnIdle { source.tryEmit(HoverInteraction.Exit(hover)) }
        waitForIdle()
        assertEquals(InteractionState(), st.value)
    }

    @Test
    fun canceledPressEndsPressed() = runComposeUiTest {
        lateinit var st: InteractionHandle
        val source = MutableInteractionSource()
        setContent { st = rememberInteractionState(source) }
        val press = PressInteraction.Press(Offset.Zero)
        runOnIdle { source.tryEmit(press) }
        waitForIdle()
        assertTrue(st.pressed)
        runOnIdle { source.tryEmit(PressInteraction.Cancel(press)) }
        waitForIdle()
        assertFalse(st.pressed)
    }

    @Test
    fun worksNextToClickableWithoutConsumingIt() = runComposeUiTest {
        lateinit var st: InteractionHandle
        var clicks = 0
        setContent {
            st = rememberInteractionState()
            Box(
                Modifier.testTag("el").size(40.dp)
                    .interactionTracking(st, focusable = false)
                    .clickable { clicks++ },
            )
        }
        onNodeWithTag("el").performMouseInput { moveTo(center); press(); release() }
        assertEquals(1, clicks)
        assertTrue(st.hovered)
        assertFalse(st.pressed)
    }

    @Test
    fun sendAcceptsRawCoreEvents() = runComposeUiTest {
        lateinit var st: InteractionHandle
        setContent { st = rememberInteractionState() }
        runOnIdle { st.send(InteractionEvent.DragStart) }
        assertTrue(st.value.dragging)
    }
}
