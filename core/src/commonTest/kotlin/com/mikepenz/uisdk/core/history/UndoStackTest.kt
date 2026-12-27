package com.mikepenz.uisdk.core.history

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class UndoStackTest {
    private var now = 0L
    private fun stack(limit: Int = 100, delay: Long = 800) = createUndoStack("", limit, delay.milliseconds) { now }

    @Test
    fun undoRedoWalkTheTimeline() {
        val s = stack()
        assertFalse(s.canUndo())
        assertFalse(s.canRedo())
        s.record("a")
        s.record("b")
        assertEquals("b", s.current)
        assertEquals(2, s.undoDepth)
        assertEquals("a", s.undo())
        assertEquals("", s.undo())
        assertNull(s.undo())
        assertTrue(s.canRedo())
        assertEquals("a", s.redo())
        assertEquals("b", s.redo())
        assertNull(s.redo())
        assertEquals(0, s.redoDepth)
    }

    @Test
    fun recordingAfterUndoDropsRedoBranch() {
        val s = stack()
        s.record("a")
        s.record("b")
        s.undo()
        s.record("c")
        assertFalse(s.canRedo())
        assertEquals("a", s.undo())
    }

    @Test
    fun groupMergesWhileGapsAreShort() {
        val s = stack()
        s.record("h", group = "insert", time = 0)
        s.record("he", group = "insert", time = 300)
        s.record("hel", group = "insert", time = 1000) // gap 700 < 800
        assertEquals(1, s.undoDepth)
        assertEquals("", s.undo())
    }

    @Test
    fun largeGapStartsNewEntry() {
        val s = stack()
        s.record("h", group = "insert", time = 0)
        s.record("he", group = "insert", time = 900)
        assertEquals(2, s.undoDepth)
        assertEquals("h", s.undo())
    }

    @Test
    fun differentGroupOrNoGroupDoesNotMerge() {
        val s = stack()
        s.record("a", group = "insert", time = 0)
        s.record("ab", group = "delete", time = 10)
        s.record("abc", time = 20)
        s.record("abcd", time = 30)
        assertEquals(4, s.undoDepth)
    }

    @Test
    fun sealEndsGroup() {
        val s = stack()
        s.record("a", group = "insert", time = 0)
        s.seal()
        s.record("ab", group = "insert", time = 10)
        assertEquals(2, s.undoDepth)
    }

    @Test
    fun undoRedoEndGroup() {
        val s = stack()
        s.record("a", group = "insert", time = 0)
        s.undo()
        s.redo()
        s.record("ab", group = "insert", time = 10)
        assertEquals(2, s.undoDepth)
    }

    @Test
    fun clockIsInjected() {
        val s = stack()
        now = 0
        s.record("a", group = "g")
        now = 100
        s.record("ab", group = "g")
        assertEquals(1, s.undoDepth)
        now = 5000
        s.record("abc", group = "g")
        assertEquals(2, s.undoDepth)
    }

    @Test
    fun limitCapsUndoSteps() {
        val s = stack(limit = 3)
        for (c in listOf("a", "b", "c", "d", "e")) s.record(c)
        assertEquals(3, s.undoDepth)
        assertEquals("d", s.undo())
        assertEquals("c", s.undo())
        assertEquals("b", s.undo())
        assertNull(s.undo())
    }

    @Test
    fun zeroLimitKeepsNothingUndoable() {
        val s = stack(limit = 0)
        s.record("a")
        assertFalse(s.canUndo())
        assertEquals("a", s.current)
        assertFailsWith<IllegalArgumentException> { createUndoStack("", limit = -1) }
    }

    @Test
    fun equalStateIsNotRecorded() {
        val s = stack()
        s.record("a")
        s.record("a")
        assertEquals(1, s.undoDepth)
    }

    @Test
    fun mapRewritesEveryEntry() {
        val s = stack()
        s.record("a")
        s.record("b")
        s.map { it.uppercase() + "!" }
        assertEquals("B!", s.current)
        assertEquals("A!", s.undo())
        assertEquals("!", s.undo())
    }

    @Test
    fun resetRestarts() {
        val s = stack()
        s.record("a")
        s.record("b")
        s.undo()
        s.reset("z")
        assertEquals("z", s.current)
        assertFalse(s.canUndo())
        assertFalse(s.canRedo())
    }
}
