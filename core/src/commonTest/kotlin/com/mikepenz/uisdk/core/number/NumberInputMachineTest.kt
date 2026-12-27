package com.mikepenz.uisdk.core.number

import com.mikepenz.uisdk.core.change.ChangeDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NumberInputStateTest {
    private class Log {
        val changes = mutableListOf<Pair<Double?, NumberInputReason>>()
        val commits = mutableListOf<Double?>()
        var cancel = false
    }

    private fun state(
        log: Log = Log(),
        range: NumberRange = NumberInputMachine.withDefaultSmallStep(NumberRange(0.0, 10.0, 1.0)),
        initial: Double? = 5.0,
        disabled: Boolean = false,
        readOnly: Boolean = false,
        format: NumberFormatOptions = NumberFormatOptions(),
    ) = NumberInputMachine(
        range, initial, format = format, disabled = disabled, readOnly = readOnly,
        onValueChange = { v, d: ChangeDetails<NumberInputReason> ->
            log.changes += v to d.reason
            if (log.cancel) d.cancel()
        },
        onValueCommit = { v, _ -> log.commits += v },
    )

    @Test fun initialValueIsFormatted() {
        val s = state(initial = 1234.5, range = NumberRange(0.0, 1e6, 0.5))
        assertEquals("1,234.5", s.text)
        assertEquals(1234.5, s.value)
    }

    @Test fun incrementAndDecrementPressReasons() {
        val log = Log()
        val s = state(log)
        assertTrue(s.increment())
        assertTrue(s.decrement())
        assertTrue(s.decrement())
        assertEquals(
            listOf<Pair<Double?, NumberInputReason>>(6.0 to NumberInputReason.IncrementPress, 5.0 to NumberInputReason.DecrementPress, 4.0 to NumberInputReason.DecrementPress),
            log.changes,
        )
        assertEquals("4", s.text)
    }

    @Test fun atBoundFlags() {
        val s = state(initial = 10.0)
        assertTrue(s.atMax)
        assertFalse(s.atMin)
        assertFalse(s.increment())
        s.setValue(0.0)
        assertTrue(s.atMin)
        assertFalse(s.decrement())
        assertFalse(state(initial = null).atMin)
    }

    @Test fun keyboardRules() {
        val s = state(range = NumberInputMachine.withDefaultSmallStep(NumberRange(0.0, 100.0, 1.0)), initial = 50.0)
        assertTrue(s.onKey(StepKeyEvent(StepKey.ArrowUp)))
        assertEquals(51.0, s.value)
        assertTrue(s.onKey(StepKeyEvent(StepKey.ArrowUp, shift = true)))
        assertEquals(61.0, s.value)
        assertTrue(s.onKey(StepKeyEvent(StepKey.PageDown)))
        assertEquals(51.0, s.value)
        assertTrue(s.onKey(StepKeyEvent(StepKey.ArrowDown, alt = true)))
        assertEquals(50.9, s.value)
        assertTrue(s.onKey(StepKeyEvent(StepKey.Home)))
        assertEquals(0.0, s.value)
        assertTrue(s.onKey(StepKeyEvent(StepKey.End)))
        assertEquals(100.0, s.value)
    }

    @Test fun horizontalArrowsStayWithCaret() {
        val s = state()
        assertFalse(s.onKey(StepKeyEvent(StepKey.ArrowLeft)))
        assertFalse(s.onKey(StepKeyEvent(StepKey.ArrowRight)))
        assertFalse(s.onKey(StepKeyEvent(StepKey.ArrowUp, composing = true)))
        assertEquals(5.0, s.value)
    }

    @Test fun homeEndIgnoredWhenUnbounded() {
        val s = state(range = NumberRange.unbounded(1.0))
        assertFalse(s.onKey(StepKeyEvent(StepKey.Home)))
        assertFalse(s.onKey(StepKeyEvent(StepKey.End)))
    }

    @Test fun steppingFromEmptyStartsAtZeroClamped() {
        val s = state(initial = null)
        s.increment()
        assertEquals(1.0, s.value)
        val s2 = state(initial = null, range = NumberRange(5.0, 10.0, 1.0))
        s2.decrement()
        assertEquals(5.0, s2.value)
    }

    @Test fun typingAcceptsPartialAndValidOnly() {
        val log = Log()
        val s = state(log, initial = null)
        assertTrue(s.typeText("-"))
        assertEquals("-", s.text)
        assertNull(s.value)
        assertTrue(s.typeText("-1"))
        assertEquals(-1.0, s.value, "typing does not clamp")
        assertFalse(s.typeText("-1x"))
        assertEquals("-1", s.text)
        assertTrue(s.typeText("1."))
        assertEquals(1.0, s.value)
        assertEquals(listOf<Pair<Double?, NumberInputReason>>(-1.0 to NumberInputReason.InputChange, 1.0 to NumberInputReason.InputChange), log.changes)
    }

    @Test fun commitClampsAndFormats() {
        val log = Log()
        val s = state(log)
        s.typeText("99")
        assertTrue(s.commit())
        assertEquals(10.0, s.value)
        assertEquals("10", s.text)
        assertEquals(listOf<Double?>(10.0), log.commits)
        assertEquals(NumberInputReason.InputCommit, log.changes.last().second)
    }

    @Test fun commitEmptyClears() {
        val s = state()
        s.typeText("")
        assertNull(s.value)
        assertFalse(s.commit(), "nothing left to change after typing already cleared it")
        assertEquals("", s.text)
    }

    @Test fun commitRevertsGarbageAndPartial() {
        val s = state(initial = null)
        s.typeText("-")
        s.commit()
        assertEquals("", s.text, "a lone minus reverts to the last value (empty)")
        val t = state()
        t.typeText("")
        t.typeText("-")
        t.commit()
        assertNull(t.value)
        assertEquals("", t.text)
    }

    @Test fun commitReformatsTypedText() {
        val s = state(range = NumberRange(0.0, 10.0, 0.1))
        s.typeText("2.50")
        s.commit()
        assertEquals("2.5", s.text)
    }

    @Test fun cancelRefusesChange() {
        val log = Log().also { it.cancel = true }
        val s = state(log)
        assertFalse(s.increment())
        assertEquals(5.0, s.value)
        assertEquals("5", s.text)
        assertFalse(s.typeText("7"))
        assertEquals("5", s.text)
    }

    @Test fun disabledAndReadOnlyDoNothing() {
        for (s in listOf(state(disabled = true), state(readOnly = true))) {
            assertFalse(s.increment())
            assertFalse(s.typeText("3"))
            assertFalse(s.commit())
            assertFalse(s.wheel(-1.0))
            assertTrue(s.onKey(StepKeyEvent(StepKey.ArrowUp)), "key still consumed")
            assertEquals(5.0, s.value)
        }
    }

    @Test fun wheelDirection() {
        val s = state()
        assertTrue(s.wheel(-10.0))
        assertEquals(6.0, s.value)
        assertTrue(s.wheel(10.0))
        assertEquals(5.0, s.value)
        assertFalse(s.wheel(0.0))
    }

    @Test fun scrubStepsByPixels() {
        val log = Log()
        val s = state(log)
        s.startScrub()
        assertTrue(s.scrubbing)
        assertTrue(s.scrub(24.0, 8.0))
        assertEquals(8.0, s.value)
        assertTrue(s.scrub(-100.0, 8.0))
        assertEquals(0.0, s.value)
        assertTrue(s.scrub(-9.0, 8.0))
        assertEquals(4.0, s.value)
        s.endScrub()
        assertFalse(s.scrubbing)
        assertEquals(listOf<Double?>(4.0), log.commits)
        assertFalse(s.scrub(8.0), "not scrubbing")
    }

    @Test fun resetRestoreImperativeReasons() {
        val log = Log()
        val s = state(log)
        s.setValue(20.0)
        s.reset(2.0)
        s.restore(3.0)
        assertEquals(
            listOf<Pair<Double?, NumberInputReason>>(10.0 to NumberInputReason.Imperative, 2.0 to NumberInputReason.Reset, 3.0 to NumberInputReason.Restore),
            log.changes,
        )
    }

    @Test fun syncValueWritesWithoutCallback() {
        val log = Log()
        val s = state(log)
        s.syncValue(7.0)
        assertEquals("7", s.text)
        assertTrue(log.changes.isEmpty())
    }

    @Test fun percentFormatKeepsNumbersAsFractions() {
        val s = state(range = NumberRange(0.0, 1.0, 0.01), initial = 0.25, format = NumberFormatOptions(style = NumberStyle.Percent))
        assertEquals("25%", s.text)
        s.typeText("30%")
        s.commit()
        assertEquals(0.3, s.value)
        s.increment()
        assertEquals(0.31, s.value)
        assertEquals("31%", s.text)
    }

    @Test fun defaultSmallStep() {
        assertEquals(0.1, NumberInputMachine.withDefaultSmallStep(NumberRange(0.0, 1.0, 1.0)).smallStep)
        assertEquals(0.5, NumberInputMachine.withDefaultSmallStep(NumberRange(0.0, 1.0, 1.0, smallStep = 0.5)).smallStep)
        assertEquals(0.01, NumberInputMachine.withDefaultSmallStep(NumberRange(0.0, 1.0, 0.1)).smallStep)
    }
}
