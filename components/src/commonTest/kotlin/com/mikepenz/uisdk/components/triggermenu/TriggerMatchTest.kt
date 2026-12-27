package com.mikepenz.uisdk.components.triggermenu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TriggerMatchTest {
    private val at = TriggerDefinition("@")
    private val slash = TriggerDefinition("/", boundary = TriggerBoundary.Start)
    private val wiki = TriggerDefinition("[[", boundary = TriggerBoundary.Any, spaces = 3)
    private val tag = TriggerDefinition("#", pattern = { it.isLetterOrDigit() }, maxLength = 5)

    @Test
    fun matchesTheTriggerAndItsQueryUpToTheCaret() {
        val m = findTriggerMatch("hello @al", listOf(at))
        assertNotNull(m)
        assertEquals(6, m.start)
        assertEquals("al", m.query)
        assertEquals(9, m.end)
    }

    @Test
    fun emptyQueryRightAfterTheTriggerMatches() {
        assertEquals("", findTriggerMatch("@", listOf(at))?.query)
    }

    @Test
    fun wordBoundaryRejectsATriggerInsideAWord() {
        assertNull(findTriggerMatch("mail@bob", listOf(at)))
        assertNotNull(findTriggerMatch("mail @bob", listOf(at)))
    }

    @Test
    fun anyBoundaryAllowsInsideAWord() {
        assertEquals("b", findTriggerMatch("a[[b", listOf(wiki))?.query)
    }

    @Test
    fun startBoundaryOnlyAtTheStartOfTextOrLine() {
        assertNotNull(findTriggerMatch("/he", listOf(slash)))
        assertNull(findTriggerMatch(" /he", listOf(slash)), "a leading space escapes the command")
        assertNull(findTriggerMatch("see /he", listOf(slash)))
        assertNotNull(findTriggerMatch("line\n/he", listOf(slash)))
    }

    @Test
    fun spacesInTheQueryAreOnlyAllowedUpToTheLimit() {
        assertNull(findTriggerMatch("@bob smith", listOf(at)))
        assertEquals("bob smith", findTriggerMatch("[[bob smith", listOf(wiki))?.query)
        assertNull(findTriggerMatch("[[a b c d e", listOf(wiki)))
    }

    @Test
    fun patternAndMaxLengthEndTheMatch() {
        assertEquals("abc", findTriggerMatch("#abc", listOf(tag))?.query)
        assertNull(findTriggerMatch("#ab-c", listOf(tag)))
        assertNull(findTriggerMatch("#abcdef", listOf(tag)))
    }

    @Test
    fun theTriggerClosestToTheCaretWins() {
        val m = findTriggerMatch("@bob #ta", listOf(at, tag))
        assertEquals("#", m?.trigger?.char)
        assertEquals("ta", m?.query)
    }

    @Test
    fun anEarlierTriggerWithSpacesDoesNotLeakIntoALaterOne() {
        assertNull(findTriggerMatch("@bob said hi", listOf(at)))
    }

    @Test
    fun offsetShiftsTheReportedRange() {
        val m = findTriggerMatch("x @a", listOf(at), offset = 100)
        assertEquals(102, m?.start)
        assertEquals(104, m?.end)
    }

    @Test
    fun multiCharacterTriggers() {
        val m = findTriggerMatch("see [[pa", listOf(wiki))
        assertEquals(4, m?.start)
        assertEquals("pa", m?.query)
    }

    @Test
    fun noTriggerNoMatch() {
        assertNull(findTriggerMatch("plain text", listOf(at, slash)))
        assertNull(findTriggerMatch("", listOf(at)))
    }
}
