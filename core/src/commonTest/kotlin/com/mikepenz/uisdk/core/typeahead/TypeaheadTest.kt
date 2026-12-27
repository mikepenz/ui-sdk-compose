package com.mikepenz.uisdk.core.typeahead

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class TypeaheadTest {
    private var now = 0L
    private fun ta(delay: Long = 500) = createTypeahead(delay.milliseconds) { now }
    private val fruits = listOf("Apple", "Pear", "Plum", "Peach", "Banana")

    @Test
    fun specExample() {
        val t = ta()
        assertEquals(1, t.type('p'.code, listOf("Apple", "Pear", "Plum"), 0))
        now += 100
        assertEquals(2, t.type('l'.code, listOf("Apple", "Pear", "Plum"), 1))
    }

    @Test
    fun bufferExpiresAfterDelay() {
        val t = ta()
        assertEquals(1, t.type('p'.code, fruits, 0))
        now += 100
        assertEquals(2, t.type('l'.code, fruits, 1))
        assertTrue(t.active())
        assertEquals("pl", t.query)
        now += 500
        assertFalse(t.active())
        assertEquals("", t.query)
        assertEquals(3, t.type('p'.code, fruits, 2)) // new query "p", cycles after Plum -> Peach
        assertEquals("p", t.query)
    }

    @Test
    fun repeatedLetterCycles() {
        val t = ta()
        var idx = 0
        idx = t.type('p'.code, fruits, idx)
        assertEquals(1, idx)
        now += 50
        idx = t.type('p'.code, fruits, idx) // "pp" repeated -> cycle
        assertEquals(2, idx)
        now += 50
        idx = t.type('p'.code, fruits, idx)
        assertEquals(3, idx)
        now += 50
        idx = t.type('p'.code, fruits, idx)
        assertEquals(1, idx) // wraps around
    }

    @Test
    fun singleMatchStaysOnCurrent() {
        val t = ta()
        assertEquals(4, t.type('b'.code, fruits, 4))
    }

    @Test
    fun noMatchReturnsMinusOneAndKeepsBuffer() {
        val t = ta()
        assertEquals(-1, t.type('z'.code, fruits, 0))
        assertTrue(t.active())
    }

    @Test
    fun skipsDisabledItems() {
        val t = ta()
        assertEquals(2, t.type('p'.code, fruits, 0, isDisabled = { it == 1 }))
        now += 1000
        assertEquals(-1, t.type('b'.code, fruits, 0, isDisabled = { it == 4 }))
    }

    @Test
    fun multiCharQueryIncludesCurrentItem() {
        val t = ta()
        assertEquals(3, t.type('p'.code, fruits, 2))
        now += 10
        assertEquals(3, t.type('e'.code, fruits, 3)) // "pe" starts at current -> stays
    }

    @Test
    fun ignoresCaseAndAccents() {
        val t = ta()
        assertEquals(1, t.type('E'.code, listOf("Apple", "Éclair"), 0))
    }

    @Test
    fun startsFromNoSelection() {
        val t = ta()
        assertEquals(0, t.type('a'.code, fruits, -1))
    }

    @Test
    fun emptyLabelsAndComposition() {
        val t = ta()
        assertEquals(-1, t.type('a'.code, emptyList(), 0))
        t.reset()
        assertEquals(-1, t.type('a'.code, fruits, -1, isComposing = true))
        assertFalse(t.active())
    }

    @Test
    fun resetClearsQuery() {
        val t = ta()
        t.type('p'.code, fruits, 0)
        t.reset()
        assertFalse(t.active())
    }

    @Test
    fun customDelayAndInvokeAlias() {
        val t = ta(1500)
        assertEquals(1, t(('p').code, fruits, 0))
        now += 1000
        assertTrue(t.active())
        now += 500
        assertFalse(t.active())
    }

    @Test
    fun supplementaryCodePoints() {
        val t = ta()
        val labels = listOf("a", "\uD83D\uDE00 smile", "b")
        assertEquals(1, t.type(0x1F600, labels, 0))
    }

    @Test
    fun isTypeaheadKeyRules() {
        assertTrue(isTypeaheadKey('a'.code))
        assertTrue(isTypeaheadKey('é'.code))
        assertTrue(isTypeaheadKey(0x1F600))
        assertTrue(isTypeaheadKey(' '.code))
        assertFalse(isTypeaheadKey('c'.code, ctrl = true))
        assertFalse(isTypeaheadKey('c'.code, meta = true))
        assertFalse(isTypeaheadKey('c'.code, alt = true))
        assertFalse(isTypeaheadKey('a'.code, isComposing = true))
        assertFalse(isTypeaheadKey(0x0A))
        assertFalse(isTypeaheadKey(0x7F))
        assertFalse(isTypeaheadKey(0xD800))
        assertFalse(isTypeaheadKey(0x110000))
    }

    @Test
    fun spaceOnlyContinuesActiveQuery() {
        val t = ta()
        assertFalse(t.accepts(' '.code))
        t.type('p'.code, fruits, 0)
        assertTrue(t.accepts(' '.code))
        assertTrue(t.accepts('a'.code))
        assertFalse(t.accepts('a'.code, ctrl = true))
        now += 600
        assertFalse(t.accepts(' '.code))
    }

    @Test
    fun spaceContinuesQuery() {
        val t = ta()
        val labels = listOf("New file", "New folder", "Open")
        assertEquals(0, t.type('n'.code, labels, -1))
        now += 10
        assertEquals(0, t.type('e'.code, labels, 0))
        now += 10
        assertEquals(0, t.type('w'.code, labels, 0))
        now += 10
        assertEquals(0, t.type(' '.code, labels, 0))
        now += 10
        assertEquals(0, t.type('f'.code, labels, 0))
        now += 10
        assertEquals(1, t.type('o'.code, labels, 0))
    }

    @Test
    fun labelOfSkipsHiddenAndFallsBack() {
        assertEquals("Copy", labelOf(listOf(LabelPart("Copy "), LabelPart("⌘C", hidden = true))))
        assertEquals("Save as", labelOf(listOf(LabelPart(" Save\n"), LabelPart("  as "))))
        assertEquals("Close", labelOf(listOf(LabelPart("×", hidden = true)), ariaLabel = " Close "))
        assertEquals("", labelOf(emptyList()))
    }
}
