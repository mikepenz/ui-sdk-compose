package com.mikepenz.uisdk.core.interaction

import com.mikepenz.uisdk.core.interaction.InteractionEvent.DragEnd
import com.mikepenz.uisdk.core.interaction.InteractionEvent.DragStart
import com.mikepenz.uisdk.core.interaction.InteractionEvent.FocusGained
import com.mikepenz.uisdk.core.interaction.InteractionEvent.FocusLost
import com.mikepenz.uisdk.core.interaction.InteractionEvent.KeyDown
import com.mikepenz.uisdk.core.interaction.InteractionEvent.KeyUp
import com.mikepenz.uisdk.core.interaction.InteractionEvent.PointerCancel
import com.mikepenz.uisdk.core.interaction.InteractionEvent.PointerDown
import com.mikepenz.uisdk.core.interaction.InteractionEvent.PointerEnter
import com.mikepenz.uisdk.core.interaction.InteractionEvent.PointerExit
import com.mikepenz.uisdk.core.interaction.InteractionEvent.PointerUp
import com.mikepenz.uisdk.core.interaction.InteractionEvent.SetDisabled
import com.mikepenz.uisdk.core.interaction.InteractionEvent.SetSelected
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InteractionTest {
    @Test
    fun mouseHoverAndPress() {
        val t = InteractionTracker()
        assertTrue(t.send(PointerEnter()).hovered)
        assertTrue(t.send(PointerDown()).pressed)
        val up = t.send(PointerUp())
        assertFalse(up.pressed)
        assertTrue(up.hovered)
        assertFalse(t.send(PointerExit()).hovered)
        assertEquals(LastInput.Pointer(PointerKind.Mouse), t.lastInput)
    }

    @Test
    fun touchNeverHovers() {
        val t = InteractionTracker()
        assertFalse(t.send(PointerEnter(PointerKind.Touch)).hovered)
        assertTrue(t.send(PointerDown(PointerKind.Touch)).pressed)
        assertFalse(t.send(PointerUp(PointerKind.Touch)).hovered)
        assertEquals(LastInput.Pointer(PointerKind.Touch), t.lastInput)
    }

    @Test
    fun exitAndCancelEndPress() {
        val t = InteractionTracker()
        t.send(PointerDown())
        assertFalse(t.send(PointerExit()).pressed)
        t.send(PointerDown())
        t.send(DragStart)
        val c = t.send(PointerCancel)
        assertFalse(c.pressed)
        assertFalse(c.dragging)
    }

    @Test
    fun dragFlag() {
        val t = InteractionTracker()
        assertTrue(t.send(DragStart).dragging)
        assertFalse(t.send(DragEnd).dragging)
    }

    @Test
    fun keyboardFocusIsVisible() {
        val t = InteractionTracker()
        t.send(KeyDown())
        val s = t.send(FocusGained())
        assertTrue(s.focused)
        assertTrue(s.focusVisible)
        val lost = t.send(FocusLost)
        assertFalse(lost.focused)
        assertFalse(lost.focusVisible)
    }

    @Test
    fun pointerFocusIsNotVisible() {
        val t = InteractionTracker()
        t.send(PointerDown())
        val s = t.send(FocusGained())
        assertTrue(s.focused)
        assertFalse(s.focusVisible)
    }

    @Test
    fun modifierKeysDoNotSwitchModality() {
        val t = InteractionTracker()
        t.send(PointerDown())
        t.send(KeyDown(isModifier = true))
        assertEquals(LastInput.Pointer(PointerKind.Mouse), t.lastInput)
        assertFalse(t.send(FocusGained()).focusVisible)
    }

    @Test
    fun textInputsAlwaysShowFocus() {
        val t = InteractionTracker()
        t.send(PointerDown())
        assertTrue(t.send(FocusGained(isTextInput = true)).focusVisible)
    }

    @Test
    fun keyWhileFocusedTurnsRingOnAndPointerTurnsItOff() {
        val t = InteractionTracker()
        t.send(PointerDown())
        t.send(FocusGained())
        assertTrue(t.send(KeyDown()).focusVisible)
        assertFalse(t.send(PointerDown()).focusVisible)
    }

    @Test
    fun pressKeyPressesUntilKeyUp() {
        val t = InteractionTracker()
        assertTrue(t.send(KeyDown(isPress = true)).pressed)
        assertTrue(t.send(KeyUp(isPress = false)).pressed)
        assertFalse(t.send(KeyUp(isPress = true)).pressed)
    }

    @Test
    fun disablingClearsTransientFlagsAndIgnoresEvents() {
        val t = InteractionTracker()
        t.send(PointerEnter())
        t.send(PointerDown())
        t.send(FocusGained())
        t.send(DragStart)
        t.send(SetSelected(true))
        val d = t.send(SetDisabled(true))
        assertEquals(InteractionState(selected = true, disabled = true), d)
        assertEquals(d, t.send(PointerEnter()))
        assertEquals(d, t.send(FocusGained()))
        assertEquals(d, t.send(KeyDown(isPress = true)))
        assertFalse(t.send(SetDisabled(false)).disabled)
        assertTrue(t.send(PointerEnter()).hovered)
    }

    @Test
    fun selectedAndResetAndIsActive() {
        val t = InteractionTracker()
        assertFalse(t.state.isActive)
        assertTrue(t.send(SetSelected(true)).selected)
        assertFalse(t.state.isActive)
        t.send(PointerEnter())
        assertTrue(t.state.isActive)
        t.reset()
        assertEquals(InteractionModel(), t.model)
    }

    @Test
    fun reduceIsPure() {
        val m = InteractionModel()
        val next = InteractionTracker.reduce(m, PointerEnter())
        assertEquals(InteractionModel(), m)
        assertTrue(next.state.hovered)
    }

    @Test
    fun modalityTracker() {
        val m = InputModalityTracker()
        assertFalse(m.isFocusFromKeyboard())
        m.onKeyDown(isModifier = true)
        assertEquals(null, m.lastInput)
        m.onKeyDown()
        assertTrue(m.isFocusFromKeyboard())
        m.onPointer(PointerKind.Pen)
        assertFalse(m.isFocusFromKeyboard())
        assertEquals(LastInput.Pointer(PointerKind.Pen), m.lastInput)
        m.reset()
        assertEquals(null, m.lastInput)
    }

    @Test
    fun pointerDownRecordsPressOffsetUntilRelease() {
        val t = InteractionTracker()
        assertEquals(null, t.state.pressOffset)
        assertEquals(PressPoint(3f, 4.5f), t.send(PointerDown(PointerKind.Touch, PressPoint(3f, 4.5f))).pressOffset)
        assertEquals(PressPoint(3f, 4.5f), t.send(DragStart).pressOffset, "kept while pressed")
        val up = t.send(PointerUp(PointerKind.Touch))
        assertFalse(up.pressed)
        assertEquals(null, up.pressOffset)
    }

    @Test
    fun pressOffsetIsClearedByExitCancelAndDisable() {
        val t = InteractionTracker()
        val at = PressPoint(1f, 2f)
        t.send(PointerDown(position = at))
        assertEquals(null, t.send(PointerExit()).pressOffset)
        t.send(PointerDown(position = at))
        assertEquals(null, t.send(PointerCancel).pressOffset)
        t.send(PointerDown(position = at))
        val d = t.send(SetDisabled(true))
        assertEquals(null, d.pressOffset)
        assertEquals(null, t.send(PointerDown(position = at)).pressOffset, "disabled ignores input")
    }

    @Test
    fun pointerDownWithoutPositionAndKeyboardPressHaveNoOffset() {
        val t = InteractionTracker()
        assertTrue(t.send(PointerDown()).pressed)
        assertEquals(null, t.state.pressOffset)
        t.send(PointerUp())
        t.send(FocusGained())
        val key = t.send(KeyDown(isPress = true))
        assertTrue(key.pressed)
        assertEquals(null, key.pressOffset)
    }

    @Test
    fun sevenFieldConstructorStaysCompatible() {
        val s = InteractionState(true, true, true, true, true, false, true)
        assertEquals(null, s.pressOffset)
        assertEquals(PressPoint(1f, 1f), s.copy(pressOffset = PressPoint(1f, 1f)).pressOffset)
    }
}
