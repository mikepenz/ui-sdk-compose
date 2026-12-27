package com.mikepenz.uisdk.core.text

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InputHistoryTest {
    private val up = HistoryKeyEvent(HistoryDirection.Up)
    private val down = HistoryKeyEvent(HistoryDirection.Down)

    private class Field(var text: String = "", var caret: TextSelection? = null)

    private fun history(
        field: Field,
        entries: () -> List<String>,
        multiline: Boolean = false,
        refuse: Boolean = false,
        readOnly: Boolean = false,
        popup: Boolean = false,
        atEdge: ((HistoryDirection) -> Boolean)? = null,
    ) = createInputHistory(
        entries = entries,
        read = { field.text },
        write = { if (refuse) {
            false
        } else { field.text = it; true } },
        multiline = multiline,
        selection = { field.caret ?: TextSelection(field.text.length, field.text.length) },
        atEdge = atEdge,
        readOnly = { readOnly },
        popupOpen = { popup },
    )

    @Test
    fun upWalksBackAndDownRestoresDraft() {
        val f = Field("draft")
        val h = history(f, { listOf("one", "two", "three") })
        assertTrue(h.keydown(up))
        assertEquals("three", f.text)
        assertTrue(h.keydown(up))
        assertEquals("two", f.text)
        assertTrue(h.keydown(up))
        assertEquals("one", f.text)
        assertFalse(h.keydown(up)) // at oldest: not handled
        assertEquals("one", f.text)
        assertTrue(h.keydown(down))
        assertEquals("two", f.text)
        assertTrue(h.keydown(down))
        assertTrue(h.keydown(down))
        assertEquals("draft", f.text)
        assertEquals(-1, h.position)
        assertFalse(h.keydown(down))
    }

    @Test
    fun emptyEntriesNotHandled() {
        val f = Field("x")
        assertFalse(history(f, { emptyList() }).keydown(up))
        assertEquals("x", f.text)
    }

    @Test
    fun editsToRecalledEntriesPersist() {
        val f = Field("")
        val h = history(f, { listOf("a", "b") })
        h.keydown(up)
        f.text = "b!"
        h.keydown(up)
        assertEquals("a", f.text)
        h.keydown(down)
        assertEquals("b!", f.text)
        h.keydown(down)
        assertEquals("", f.text)
        h.keydown(up)
        assertEquals("b!", f.text)
    }

    @Test
    fun revertingAnEditDropsIt() {
        val f = Field("")
        val h = history(f, { listOf("a", "b") })
        h.keydown(up)
        f.text = "x"
        h.keydown(up)
        h.keydown(down)
        assertEquals("x", f.text)
        f.text = "b"
        h.keydown(up)
        h.keydown(down)
        assertEquals("b", f.text)
    }

    @Test
    fun entriesChangingRestartsFromNewest() {
        val f = Field("")
        var list = listOf("a", "b")
        val h = history(f, { list })
        h.keydown(up)
        h.keydown(up)
        assertEquals("a", f.text)
        list = listOf("a", "b", "c")
        assertTrue(h.keydown(up))
        assertEquals("c", f.text)
    }

    @Test
    fun entryKeyKeepsPositionWhenListRebuilt() {
        val f = Field("")
        var list = listOf("a", "b", "c")
        val h = InputHistory(
            entries = { list },
            toText = { it },
            read = { f.text },
            write = { f.text = it; true },
            getEntryKey = { it },
        )
        h.keydown(up)
        h.keydown(up)
        assertEquals("b", f.text)
        list = listOf("z", "a", "b", "c")
        assertTrue(h.keydown(up))
        assertEquals("a", f.text)
        assertEquals(1, h.position)
    }

    @Test
    fun objectEntries() {
        data class Cmd(val id: Int, val text: String)
        val f = Field("")
        val h = InputHistory(
            entries = { listOf(Cmd(1, "ls"), Cmd(2, "pwd")) },
            toText = { it.text },
            read = { f.text },
            write = { f.text = it; true },
            getEntryKey = { it.id },
        )
        h.keydown(up)
        assertEquals("pwd", f.text)
    }

    @Test
    fun ignoredWhileModifiersCompositionReadOnlyOrPopup() {
        val f = Field("")
        assertFalse(history(f, { listOf("a") }).keydown(HistoryKeyEvent(HistoryDirection.Up, hasModifier = true)))
        assertFalse(history(f, { listOf("a") }).keydown(HistoryKeyEvent(HistoryDirection.Up, isComposing = true)))
        assertFalse(history(f, { listOf("a") }, readOnly = true).keydown(up))
        assertFalse(history(f, { listOf("a") }, popup = true).keydown(up))
        assertEquals("", f.text)
    }

    @Test
    fun refusedWriteKeepsStateAndLeavesKeyToHost() {
        val f = Field("draft")
        val h = history(f, { listOf("a") }, refuse = true)
        assertFalse(h.keydown(up))
        assertEquals("draft", f.text)
        assertEquals(-1, h.position)
    }

    @Test
    fun refusedWriteWhileNavigatingKeepsEdits() {
        val f = Field("")
        var refuse = false
        val h = createInputHistory({ listOf("a", "b") }, { f.text }, { if (refuse) {
            false
        } else { f.text = it; true } })
        h.keydown(up)
        f.text = "b!"
        refuse = true
        assertFalse(h.keydown(up))
        assertEquals(1, h.position)
        refuse = false
        h.keydown(up)
        h.keydown(down)
        assertEquals("b!", f.text)
    }

    @Test
    fun multilineOnlyAtFirstAndLastLine() {
        val f = Field("line1\nline2")
        val h = history(f, { listOf("old") }, multiline = true)
        f.caret = TextSelection(8, 8) // second line
        assertFalse(h.keydown(up))
        f.caret = TextSelection(2, 2) // first line
        assertTrue(h.keydown(up))
        assertEquals("old", f.text)
    }

    @Test
    fun multilineDownNeedsLastLine() {
        val f = Field("")
        val h = history(f, { listOf("a\nb", "c") }, multiline = true)
        h.keydown(up)
        h.keydown(up)
        assertEquals("a\nb", f.text)
        f.caret = TextSelection(0, 0)
        assertFalse(h.keydown(down)) // first line of multi-line entry, not last
        f.caret = TextSelection(f.text.length, f.text.length)
        assertTrue(h.keydown(down))
        assertEquals("c", f.text)
    }

    @Test
    fun multilineIgnoresSelection() {
        val f = Field("abc", TextSelection(0, 2))
        val h = history(f, { listOf("old") }, multiline = true)
        assertFalse(h.keydown(up))
    }

    @Test
    fun atEdgeOverrideWinsForWrappedText() {
        val f = Field("a long wrapped line")
        var edge = false
        val h = history(f, { listOf("old") }, multiline = true, atEdge = { edge })
        assertFalse(h.keydown(up))
        edge = true
        assertTrue(h.keydown(up))
    }

    @Test
    fun resetStartsOver() {
        val f = Field("")
        val h = history(f, { listOf("a", "b") })
        h.keydown(up)
        h.keydown(up)
        h.reset()
        assertEquals(-1, h.position)
        assertTrue(h.keydown(up))
        assertEquals("b", f.text)
    }
}
