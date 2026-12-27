package com.mikepenz.uisdk.core.otp

import com.mikepenz.uisdk.core.change.ChangeDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OtpInputStateTest {
    private class Log {
        val changes = mutableListOf<Pair<String, OtpInputReason>>()
        val commits = mutableListOf<String>()
        var cancel = false
    }

    private fun otp(
        log: Log = Log(),
        max: Int = 6,
        pattern: OtpPattern = OtpPattern.Digits,
        initial: String = "",
        disabled: Boolean = false,
        readOnly: Boolean = false,
    ) = OtpInputMachine(
        max, pattern, initial, disabled, readOnly,
        onValueChange = { v, d: ChangeDetails<OtpInputReason> ->
            log.changes += v to d.reason
            if (log.cancel) d.cancel()
        },
        onValueCommit = { v, _ -> log.commits += v },
    )

    @Test fun typingBuildsCodeAndCommitsWhenFull() {
        val log = Log()
        val o = otp(log)
        "12345".forEach { assertTrue(o.type(it.toString())) }
        assertFalse(o.complete)
        assertTrue(log.commits.isEmpty())
        o.type("6")
        assertTrue(o.complete)
        assertEquals("123456", o.value)
        assertEquals(listOf("123456"), log.commits)
        assertEquals(OtpInputReason.InputChange, log.changes.last().second)
    }

    @Test fun nonMatchingCharactersAreIgnored() {
        val o = otp()
        assertFalse(o.type("a"))
        assertFalse(o.type("-"))
        o.type("1a2")
        assertEquals("12", o.value)
    }

    @Test fun patterns() {
        assertEquals("ab", otp(pattern = OtpPattern.Letters).also { it.paste("a1b2") }.value)
        assertEquals("a1b2", otp(pattern = OtpPattern.Alphanumeric).also { it.paste("a1-b2!") }.value)
        assertEquals("AF09", otp(pattern = OtpPattern.Custom { it in 'A'..'F' || it in '0'..'9' }).also { it.paste("AFxz09") }.value)
        assertEquals("12", otp().also { it.paste("1a2") }.value)
    }

    @Test fun pasteStripsSeparatorsAndFills() {
        val log = Log()
        val o = otp(log)
        assertTrue(o.paste("123-456"))
        assertEquals("123456", o.value)
        assertEquals(OtpInputReason.Paste, log.changes.single().second)
        assertEquals(listOf("123456"), log.commits)
        assertEquals(6, o.selectionStart)
    }

    @Test fun pasteLongerThanCodeReplacesEverything() {
        val o = otp(initial = "123")
        o.paste("98 76 54 32")
        assertEquals("987654", o.value)
    }

    @Test fun shortPasteInsertsAtCaretAndTruncates() {
        val o = otp(initial = "12")
        o.select(1)
        o.paste("98")
        assertEquals("1982", o.value)
        assertEquals(3, o.selectionStart)
        val full = otp(initial = "1234")
        full.paste("9999")
        assertEquals("123499", full.value, "inserted at the end and truncated")
    }

    @Test fun pasteReplacesSelection() {
        val o = otp(initial = "123456")
        o.select(1, 3)
        o.paste("98")
        assertEquals("198456", o.value)
    }

    @Test fun typingIntoFullCodeIgnoredUnlessSelected() {
        val o = otp(initial = "123456")
        assertFalse(o.type("9"))
        o.selectSlot(2)
        assertEquals(2, o.selectionStart)
        assertEquals(3, o.selectionEnd)
        assertTrue(o.type("9"))
        assertEquals("129456", o.value)
        assertEquals(3, o.selectionStart)
    }

    @Test fun changingFullCodeFiresCommitAgain() {
        val log = Log()
        val o = otp(log, initial = "123456")
        o.selectSlot(0)
        o.type("9")
        assertEquals(listOf("923456"), log.commits)
        o.select(2, 3)
        o.type("9")
        assertEquals(2, log.commits.size)
    }

    @Test fun deletingDoesNotCommitOrFillFurther() {
        val log = Log()
        val o = otp(log, initial = "123456")
        o.onKey(OtpKey.Backspace)
        assertEquals("12345", o.value)
        assertTrue(log.commits.isEmpty())
    }

    @Test fun backspaceAndDeleteAtCaret() {
        val o = otp(initial = "1234")
        o.select(2)
        o.onKey(OtpKey.Backspace)
        assertEquals("134", o.value)
        assertEquals(1, o.selectionStart)
        o.onKey(OtpKey.Delete)
        assertEquals("14", o.value)
        o.select(0)
        o.onKey(OtpKey.Backspace)
        assertEquals("14", o.value, "nothing before the caret")
        o.select(0, 2)
        o.onKey(OtpKey.Backspace)
        assertEquals("", o.value)
    }

    @Test fun arrowsHomeEndMoveSelection() {
        val o = otp(initial = "1234")
        o.onKey(OtpKey.ArrowLeft)
        assertEquals(3, o.selectionStart)
        o.onKey(OtpKey.Home)
        assertEquals(0, o.selectionStart)
        o.onKey(OtpKey.ArrowRight)
        o.onKey(OtpKey.ArrowRight)
        assertEquals(2, o.selectionStart)
        o.onKey(OtpKey.End)
        o.onKey(OtpKey.ArrowRight)
        assertEquals(4, o.selectionStart, "stays at end")
        o.onKey(OtpKey.ArrowLeft, shift = true)
        assertEquals(3 to 4, o.selectionStart to o.selectionEnd)
        o.onKey(OtpKey.Home, shift = true)
        assertEquals(0 to 4, o.selectionStart to o.selectionEnd)
        o.onKey(OtpKey.ArrowLeft)
        assertEquals(0, o.selectionStart)
        assertEquals(0, o.selectionEnd)
    }

    @Test fun slotsExposeState() {
        val o = otp(initial = "12")
        assertTrue(o.slots.none { it.active }, "not focused")
        o.setFocused(true)
        val s = o.slots
        assertEquals(6, s.size)
        assertEquals('1', s[0].char)
        assertNull(s[2].char)
        assertTrue(s[2].active)
        assertTrue(s[2].hasFakeCaret)
        assertFalse(s[1].active)
        o.select(0, 2)
        assertTrue(o.slots[0].active && o.slots[1].active)
        assertFalse(o.slots[0].hasFakeCaret)
        val full = otp(initial = "123456").also { it.setFocused(true) }
        assertTrue(full.slots[5].active, "caret at end of a full code marks the last slot")
        assertFalse(full.slots[5].hasFakeCaret)
    }

    @Test fun autofillInput() {
        val log = Log()
        val o = otp(log)
        assertTrue(o.input("12 34 56 78"))
        assertEquals("123456", o.value)
        assertEquals(listOf("123456"), log.commits)
        assertFalse(o.input("123456"), "unchanged")
    }

    @Test fun undoRedo() {
        val log = Log()
        val o = otp(log)
        o.type("1")
        o.type("2")
        o.type("3")
        assertTrue(o.undo())
        assertEquals("12", o.value)
        assertTrue(o.undo())
        assertEquals("1", o.value)
        assertTrue(o.redo())
        assertEquals("12", o.value)
        assertEquals(listOf(OtpInputReason.Undo, OtpInputReason.Undo, OtpInputReason.Redo), log.changes.takeLast(3).map { it.second })
        o.type("9")
        assertFalse(o.redo(), "new edit clears redo")
        assertEquals("129", o.value)
        assertTrue(log.commits.isEmpty())
        val fresh = otp()
        assertFalse(fresh.undo())
    }

    @Test fun undoDoesNotCommit() {
        val log = Log()
        val o = otp(log)
        o.paste("123456")
        o.undo()
        o.redo()
        assertEquals(1, log.commits.size)
    }

    @Test fun controllerSetValueAndClear() {
        val log = Log()
        val o = otp(log)
        assertTrue(o.setValue("12a3456789"))
        assertEquals("123456", o.value)
        assertEquals(OtpInputReason.Imperative, log.changes.last().second)
        assertEquals(1, log.commits.size)
        assertFalse(o.setValue("123456"), "unchanged")
        assertTrue(o.clear())
        assertEquals("", o.value)
        assertEquals(1, log.commits.size)
    }

    @Test fun resetAndRestoreDoNotCommit() {
        val log = Log()
        val o = otp(log)
        o.reset("123456")
        o.restore("654321")
        assertEquals(listOf(OtpInputReason.Reset, OtpInputReason.Restore), log.changes.map { it.second })
        assertTrue(log.commits.isEmpty())
    }

    @Test fun cancelRejects() {
        val log = Log().also { it.cancel = true }
        val o = otp(log)
        assertFalse(o.type("1"))
        assertEquals("", o.value)
        assertFalse(o.setValue("123"))
    }

    @Test fun disabledAndReadOnlyLockTheCode() {
        for (o in listOf(otp(initial = "12", disabled = true), otp(initial = "12", readOnly = true))) {
            assertFalse(o.type("3"))
            assertFalse(o.paste("345"))
            assertFalse(o.input("999"))
            assertFalse(o.setValue("9"))
            assertTrue(o.onKey(OtpKey.Backspace))
            assertEquals("12", o.value)
            assertFalse(o.undo())
        }
        val ro = otp(initial = "12", readOnly = true)
        ro.onKey(OtpKey.Home)
        assertEquals(0, ro.selectionStart, "navigation still works")
    }

    @Test fun initialValueIsFiltered() {
        assertEquals("1234", otp(initial = "1-2-3-4-x").value)
        assertEquals("123456", otp(initial = "12345678").value)
    }

    @Test fun syncValue() {
        val log = Log()
        val o = otp(log)
        o.syncValue("12")
        assertEquals("12", o.value)
        assertTrue(log.changes.isEmpty())
    }

    @Test fun maxLengthMustBePositive() {
        assertFailsWith<IllegalArgumentException> { OtpInputMachine(maxLength = 0) }
    }

    @Test fun customLength() {
        val o = otp(max = 4)
        o.paste("12345")
        assertEquals("1234", o.value)
        assertEquals(4, o.slots.size)
    }
}
