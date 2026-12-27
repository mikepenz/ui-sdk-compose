package com.mikepenz.uisdk.core.change

import com.mikepenz.uisdk.core.interaction.LastInput
import com.mikepenz.uisdk.core.interaction.PointerKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChangeTest {
    private enum class Reason { Press, Key }

    @Test
    fun uncontrolledWritesAfterCallback() {
        val seen = mutableListOf<Triple<Int, Reason, Int>>()
        lateinit var c: Controllable<Int, Reason>
        c = Controllable(0, onChange = { v, d -> seen += Triple(v, d.reason, c.value) })
        assertTrue(c.change(5, Reason.Press))
        assertEquals(5, c.value)
        assertEquals(listOf(Triple(5, Reason.Press, 0)), seen) // callback ran before the write
    }

    @Test
    fun sameValueIsNotAChange() {
        var calls = 0
        val c = Controllable<Int, Reason>(1, onChange = { _, _ -> calls++ })
        assertFalse(c.change(1, Reason.Press))
        assertEquals(0, calls)
    }

    @Test
    fun cancelRefusesUncontrolledChange() {
        val c = Controllable<Int, Reason>(1, onChange = { _, d -> d.cancel() })
        assertFalse(c.change(2, Reason.Press))
        assertEquals(1, c.value)
    }

    @Test
    fun controlledDoesNotWriteAndReportsACancel() {
        var received: Int? = null
        var accepted = 0
        val c = Controllable<Int, Reason>(1, onChange = { v, d -> received = v; d.cancel() }, controlled = true)
        c.onAccepted = { _, _, _ -> accepted++ }
        assertFalse(c.change(2, Reason.Key))
        assertEquals(0, accepted)
        assertEquals(2, received)
        assertEquals(1, c.value)
        c.sync(2)
        assertEquals(2, c.value)
        assertTrue(c.isControlled)
    }

    @Test
    fun requestTellsNoChangeRefusedAndRequestedApart() {
        var refuse = false
        var calls = 0
        for (controlled in listOf(false, true)) {
            val c = Controllable<Int, Reason>(1, onChange = { _, d -> calls++; if (refuse) d.cancel() }, controlled = controlled)
            refuse = false
            calls = 0
            assertEquals(ChangeResult.Unchanged, c.request(1, Reason.Press))
            assertEquals(0, calls)
            refuse = true
            assertEquals(ChangeResult.Refused, c.request(2, Reason.Press))
            assertFalse(c.change(2, Reason.Press))
            assertEquals(1, c.value)
            refuse = false
            assertEquals(ChangeResult.Requested, c.request(2, Reason.Press))
            assertEquals(if (controlled) 1 else 2, c.value)
        }
    }

    @Test
    fun syncMarksControlledAndReleaseHandsBack() {
        val c = Controllable<String, Reason>("a")
        assertFalse(c.isControlled)
        c.sync("b")
        assertTrue(c.isControlled)
        c.release()
        assertTrue(c.change("c", Reason.Press))
        assertEquals("c", c.value)
    }

    @Test
    fun setIsSilent() {
        var calls = 0
        val c = Controllable<Int, Reason>(0, onChange = { _, _ -> calls++ })
        c.set(9)
        assertEquals(9, c.value)
        assertEquals(0, calls)
    }

    @Test
    fun changeUsesResolvedAndExplicitSource() {
        val sources = mutableListOf<ChangeSource>()
        val c = Controllable<Int, Reason>(0, onChange = { _, d -> sources += d.source })
        val change = createChange(c) { ChangeSource.Keyboard }
        change(1, Reason.Key)
        change(2, Reason.Key, ChangeSource.Mouse)
        assertEquals(listOf(ChangeSource.Keyboard, ChangeSource.Mouse), sources)
    }

    @Test
    fun changeFallsBackToControllableResolver() {
        var src: ChangeSource? = null
        val c = Controllable<Int, Reason>(0, onChange = { _, d -> src = d.source }, sourceResolver = { ChangeSource.Touch })
        createChange(c)(1, Reason.Press)
        assertEquals(ChangeSource.Touch, src)
    }

    @Test
    fun commitCallsCallbackWithDetails() {
        var got: Pair<Int, CommitDetails<Reason>>? = null
        val commit = createCommit<Int, Reason>({ v, d -> got = v to d }, { ChangeSource.Pen })
        commit(7, Reason.Press)
        val (value, details) = got!!
        assertEquals(7, value)
        assertEquals(Reason.Press, details.reason)
        assertEquals(ChangeSource.Pen, details.source)
        commit.onCommit = null
        commit(8, Reason.Press) // no callback, no crash
    }

    @Test
    fun dispatchReportsCancel() {
        assertFalse(dispatch<Reason>(null, Reason.Press))
        assertTrue(dispatch<Reason>({ it.cancel() }, Reason.Press))
        var arg = ""
        val canceled = dispatch<String, Reason>({ a, d -> arg = a + d.source }, "x", Reason.Key, ChangeSource.Keyboard)
        assertFalse(canceled)
        assertEquals("xKeyboard", arg)
        assertTrue(dispatch<String, Reason>({ _, d -> d.cancel() }, "x", Reason.Key))
    }

    @Test
    fun controllerIsInertUntilAttached() {
        val controller = createController<StringBuilder>()
        assertNull(controller.call { it.append("x") })
        assertFalse(controller.isAttached)
        val sb = StringBuilder()
        val detach = controller.attach(sb)
        assertTrue(controller.isAttached)
        assertEquals(1, controller.call { it.append("x"); it.length })
        detach()
        assertNull(controller.call { it.length })
    }

    @Test
    fun staleDetachDoesNotDetachNewTarget() {
        val controller = createController<StringBuilder>()
        val firstDetach = controller.attach(StringBuilder("a"))
        val second = StringBuilder("b")
        controller.attach(second)
        firstDetach()
        assertTrue(controller.target === second)
        controller.detach()
        assertNull(controller.target)
    }

    @Test
    fun sourceOfMapsInput() {
        assertEquals(ChangeSource.Programmatic, sourceOf(null))
        assertEquals(ChangeSource.Keyboard, sourceOf(LastInput.Keyboard))
        assertEquals(ChangeSource.Mouse, sourceOf(LastInput.Pointer(PointerKind.Mouse)))
        assertEquals(ChangeSource.Touch, sourceOf(PointerKind.Touch))
        assertEquals(ChangeSource.Pen, sourceOf(PointerKind.Pen))
        assertEquals(ChangeSource.Virtual, sourceOf(LastInput.Keyboard, isVirtual = true))
    }

    @Test
    fun changeDetailsCancelFlag() {
        val d = ChangeDetails(Reason.Press)
        assertFalse(d.canceled)
        assertEquals(ChangeSource.Programmatic, d.source)
        d.cancel()
        assertTrue(d.canceled)
        assertTrue(d.toString().contains("canceled=true"))
        assertTrue(CommitDetails(Reason.Key).toString().contains("Key"))
    }
}
