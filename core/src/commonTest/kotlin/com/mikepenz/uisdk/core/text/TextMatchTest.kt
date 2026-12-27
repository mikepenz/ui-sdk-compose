package com.mikepenz.uisdk.core.text

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TextMatchTest {
    @Test
    fun emptyQueryScoresOne() {
        assertEquals(1.0, fuzzyScore("Anything", ""))
        assertEquals(1.0, fuzzyScore("Anything", "   "))
    }

    @Test
    fun tiersAreOrdered() {
        val exact = fuzzyScore("push", "push")
        val prefix = fuzzyScore("push now", "push")
        val word = fuzzyScore("Git push", "push")
        val inner = fuzzyScore("Repushed", "push")
        val subsequence = fuzzyScore("Git push", "gp")
        assertEquals(1.0, exact)
        assertTrue(exact > prefix)
        assertTrue(prefix > word)
        assertTrue(word > inner)
        assertTrue(inner > subsequence)
        assertTrue(subsequence > 0.0)
    }

    @Test
    fun noMatchIsZero() {
        assertEquals(0.0, fuzzyScore("Git push", "xyz"))
        assertEquals(0.0, fuzzyScore("abc", "cba"))
    }

    @Test
    fun caseAndAccentsIgnored() {
        assertEquals(1.0, fuzzyScore("Résumé", "resume"))
        assertEquals(1.0, fuzzyScore("resume", "RÉSUMÉ"))
        assertTrue(fuzzyScore("Crème brûlée", "brul") > 0.7)
    }

    @Test
    fun combiningMarksAreIgnored() {
        assertEquals(1.0, fuzzyScore("Re\u0301sume\u0301", "resume"))
    }

    @Test
    fun tighterSubsequenceScoresHigher() {
        assertTrue(fuzzyScore("abcdef", "ace") > fuzzyScore("a---c---e", "ace"))
        assertTrue(fuzzyScore("x a-b", "ab") > 0.0)
    }

    @Test
    fun longerQueryScoresHigherWithinTier() {
        assertTrue(fuzzyScore("settings page", "settings") > fuzzyScore("settings page", "set"))
    }

    @Test
    fun scoresStayInRange() {
        for (q in listOf("a", "ab", "git", "p", "gp", "zzz")) {
            val s = fuzzyScore("Git push", q)
            assertTrue(s in 0.0..1.0, "$q -> $s")
        }
    }

    @Test
    fun containsRange() {
        assertEquals(listOf(MatchRange(0, 3)), matchRanges("Settings", "set"))
        assertEquals(listOf(MatchRange(3, 6)), matchRanges("Settings", "tin"))
        assertEquals(emptyList(), matchRanges("Settings", "xyz"))
        assertEquals(emptyList(), matchRanges("Settings", ""))
    }

    @Test
    fun startsWithIgnoresLeadingWhitespace() {
        assertEquals(listOf(MatchRange(0, 3)), matchRanges("Settings", "set", MatchMode.StartsWith))
        assertEquals(listOf(MatchRange(2, 5)), matchRanges("  Settings", "set", MatchMode.StartsWith))
        assertEquals(emptyList(), matchRanges("Settings", "tin", MatchMode.StartsWith))
        assertEquals(emptyList(), matchRanges("   ", "a", MatchMode.StartsWith))
    }

    @Test
    fun fuzzyPrefersWordStartOccurrence() {
        assertEquals(listOf(MatchRange(7, 11)), matchRanges("repush push", "push", MatchMode.Fuzzy))
        assertEquals(listOf(MatchRange(2, 6)), matchRanges("repush", "push", MatchMode.Fuzzy))
    }

    @Test
    fun fuzzyLettersInOrderMergesRuns() {
        assertEquals(listOf(MatchRange(0, 1), MatchRange(4, 5)), matchRanges("Git push", "gp", MatchMode.Fuzzy))
        assertEquals(listOf(MatchRange(0, 2), MatchRange(4, 5)), matchRanges("Git push", "gip", MatchMode.Fuzzy))
        assertEquals(emptyList(), matchRanges("Git push", "zz", MatchMode.Fuzzy))
    }

    @Test
    fun rangesIndexOriginalTextAcrossFolding() {
        val text = "Re\u0301sume\u0301 Maker"
        val ranges = matchRanges(text, "sume", MatchMode.Contains)
        assertEquals(listOf(MatchRange(3, 8)), ranges) // includes the trailing combining accent
        assertEquals("sume\u0301", text.substring(ranges[0].start, ranges[0].end))
        val r2 = matchRanges("Résumé", "resume")
        assertEquals(listOf(MatchRange(0, 6)), r2)
    }

    @Test
    fun segmentsSplitAndPreserveText() {
        val segs = matchSegments("Settings", matchRanges("Settings", "set", MatchMode.StartsWith))
        assertEquals(listOf(MatchSegment("Set", true), MatchSegment("tings", false)), segs)
        assertEquals("Settings", segs.joinToString("") { it.text })
    }

    @Test
    fun segmentsHandleEdgeCases() {
        assertEquals(listOf(MatchSegment("abc", false)), matchSegments("abc", emptyList()))
        assertEquals(emptyList(), matchSegments("", listOf(MatchRange(0, 3))))
        val merged = matchSegments("abcdef", listOf(MatchRange(3, 5), MatchRange(1, 4), MatchRange(-2, 1), MatchRange(5, 99), MatchRange(2, 2)))
        assertEquals(listOf(MatchSegment("abcdef", true)), merged)
        val mid = matchSegments("abcdef", listOf(MatchRange(2, 4)))
        assertEquals(listOf(MatchSegment("ab", false), MatchSegment("cd", true), MatchSegment("ef", false)), mid)
    }
}
