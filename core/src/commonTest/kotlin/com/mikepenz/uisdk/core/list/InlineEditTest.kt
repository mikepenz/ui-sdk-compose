package com.mikepenz.uisdk.core.list

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.ch
import com.mikepenz.uisdk.core.focus.key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InlineEditTest {
    private class Env(
        var refuse: Boolean = false,
        disabled: Set<String> = emptySet(),
        multiline: Boolean = false,
    ) {
        val values = mutableMapOf("a" to "Alpha", "b" to "Beta")
        val commits = mutableListOf<Triple<String, String, InlineEditReason>>()
        val editingChanges = mutableListOf<String?>()
        val edit = createInlineEdit<String>(
            value = { values.getValue(it) },
            commit = { id, text, d: ChangeDetails<InlineEditReason> ->
                commits.add(Triple(id, text, d.reason))
                if (refuse) {
                    false
                } else {
                    values[id] = text
                    true
                }
            },
            disabled = { it in disabled },
            multiline = multiline,
            onEditingChange = { editingChanges.add(it) },
        )
    }

    @Test fun startsIdleAndOpensWithTheValueSelected() {
        val e = Env()
        assertNull(e.edit.editing)
        assertTrue(e.edit.start("a"))
        assertEquals("a", e.edit.editing)
        assertEquals("Alpha", e.edit.text)
        assertEquals(InlineEditSelection.SelectAll, e.edit.selection)
        assertTrue(e.edit.isEditing("a"))
        assertFalse(e.edit.start("a")) // already editing this id
        assertEquals(listOf<String?>("a"), e.editingChanges)
    }

    @Test fun enterF2AndDoubleClickStartEditing() {
        for (k in listOf(NavKey.Enter, NavKey.F2)) {
            val e = Env()
            assertTrue(e.edit.keydown(key(k), "a"))
            assertEquals("Alpha", e.edit.text)
        }
        val d = Env()
        assertTrue(d.edit.dblclick("b"))
        assertEquals("b", d.edit.editing)
    }

    @Test fun typedCharacterReplacesTextWithCaretAfterIt() {
        val e = Env()
        assertTrue(e.edit.keydown(ch('x'), "a"))
        assertEquals("x", e.edit.text)
        assertEquals(InlineEditSelection.CaretAtEnd, e.edit.selection)
    }

    @Test fun spaceModifiersAndHandledEventsDoNotStart() {
        val e = Env()
        assertFalse(e.edit.keydown(key(NavKey.Space), "a"))
        assertFalse(e.edit.keydown(ch('x', ctrl = true), "a"))
        assertFalse(e.edit.keydown(ch('x', meta = true), "a"))
        assertFalse(e.edit.keydown(ch('x', alt = true), "a"))
        assertFalse(e.edit.keydown(key(NavKey.Enter, prevented = true), "a"))
        assertFalse(e.edit.keydown(key(NavKey.ArrowDown), "a"))
        assertFalse(e.edit.keydown(NavEvent(NavKey.Enter, composing = true), "a"))
        assertNull(e.edit.editing)
    }

    @Test fun disabledIdsCannotBeEdited() {
        val e = Env(disabled = setOf("b"))
        assertFalse(e.edit.start("b"))
        assertFalse(e.edit.keydown(key(NavKey.Enter), "b"))
        assertFalse(e.edit.dblclick("b"))
        assertNull(e.edit.editing)
    }

    @Test fun startWithReplacementText() {
        val e = Env()
        assertTrue(e.edit.start("a", "Zed"))
        assertEquals("Zed", e.edit.text)
        assertEquals(InlineEditSelection.CaretAtEnd, e.edit.selection)
    }

    @Test fun enterSavesWithReason() {
        val e = Env()
        e.edit.start("a")
        e.edit.setText("Alpha 2")
        assertTrue(e.edit.inputKeydown(key(NavKey.Enter)))
        assertEquals(listOf(Triple("a", "Alpha 2", InlineEditReason.EnterKey)), e.commits)
        assertNull(e.edit.editing)
        assertEquals("Alpha 2", e.values["a"])
        assertEquals(listOf("a", null), e.editingChanges)
    }

    @Test fun tabSavesWithReason() {
        val e = Env()
        e.edit.start("a")
        e.edit.setText("T")
        assertTrue(e.edit.inputKeydown(key(NavKey.Tab)))
        assertEquals(InlineEditReason.TabKey, e.commits.single().third)
    }

    @Test fun escapeRestoresAndEndsWithoutCommit() {
        val e = Env()
        e.edit.start("a")
        e.edit.setText("changed")
        assertTrue(e.edit.inputKeydown(key(NavKey.Escape)))
        assertNull(e.edit.editing)
        assertTrue(e.commits.isEmpty())
        assertEquals("Alpha", e.values["a"])
    }

    @Test fun unchangedTextEndsWithoutCommit() {
        val e = Env()
        e.edit.start("a")
        assertTrue(e.edit.end(InlineEditReason.FocusOut))
        assertTrue(e.commits.isEmpty())
        assertNull(e.edit.editing)
    }

    @Test fun refusedCommitKeepsTheEditorOpen() {
        val e = Env(refuse = true)
        e.edit.start("a")
        e.edit.setText("bad")
        assertFalse(e.edit.inputKeydown(key(NavKey.Enter)))
        assertEquals("a", e.edit.editing)
        assertEquals("bad", e.edit.text)
        // focus-out revert pattern
        if (!e.edit.end(InlineEditReason.FocusOut)) e.edit.cancel()
        assertNull(e.edit.editing)
    }

    @Test fun cancelingTheDetailsKeepsTheEditorOpen() {
        val edit = createInlineEdit<String>({ "v" }, { _, _, d ->
            d.cancel()
            true
        })
        edit.start("x")
        edit.setText("w")
        assertFalse(edit.end())
        assertEquals("x", edit.editing)
    }

    @Test fun imperativeEndUsesImperativeReason() {
        val e = Env()
        e.edit.start("a")
        e.edit.setText("I")
        assertTrue(e.edit.end())
        assertEquals(InlineEditReason.Imperative, e.commits.single().third)
        assertFalse(e.edit.end()) // idle
    }

    @Test fun imeCompositionAndShiftEnterInMultiline() {
        val e = Env(multiline = true)
        e.edit.start("a")
        e.edit.setText("x")
        assertFalse(e.edit.inputKeydown(NavEvent(NavKey.Enter, composing = true)))
        assertFalse(e.edit.inputKeydown(key(NavKey.Enter, shift = true)))
        assertEquals("a", e.edit.editing)
        assertTrue(e.edit.inputKeydown(key(NavKey.Enter)))
        // single line: shift+enter still saves
        val s = Env()
        s.edit.start("a")
        s.edit.setText("y")
        assertTrue(s.edit.inputKeydown(key(NavKey.Enter, shift = true)))
    }

    @Test fun inputKeydownIgnoredWhenIdleOrHandled() {
        val e = Env()
        assertFalse(e.edit.inputKeydown(key(NavKey.Enter)))
        e.edit.start("a")
        assertFalse(e.edit.inputKeydown(key(NavKey.ArrowLeft)))
        assertFalse(e.edit.inputKeydown(key(NavKey.Enter, prevented = true)))
        e.edit.setText("q")
        e.edit.cancel()
        e.edit.setText("ignored")
        assertEquals("", e.edit.text)
    }

    @Test fun startingAnotherIdSavesTheCurrentEdit() {
        val e = Env()
        e.edit.start("a")
        e.edit.setText("A!")
        assertTrue(e.edit.start("b"))
        assertEquals("A!", e.values["a"])
        assertEquals(InlineEditReason.FocusOut, e.commits.single().third)
        assertEquals("b", e.edit.editing)
        val r = Env(refuse = true)
        r.edit.start("a")
        r.edit.setText("no")
        assertFalse(r.edit.start("b"))
        assertEquals("a", r.edit.editing)
    }
}
