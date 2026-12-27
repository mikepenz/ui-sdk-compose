package com.mikepenz.uisdk.core.list

import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.key
import com.mikepenz.uisdk.core.selection.createSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `onHighlightedChange`, `sync` and `release` of a listbox highlight. */
class OptionListControlledTest {
    private val items = listOptionsOf("a", "b", "c")
    private val asked = mutableListOf<String>()
    private val moved = mutableListOf<String>()
    private var ends = 0

    private fun box(refuse: Boolean = false) = createOptionList(
        { items },
        onHighlight = { key, details -> moved += "$key:${details.source}" },
        onEnd = { ends++ },
        onHighlightedChange = { key, details ->
            asked += "$key:${details.reasonId}"
            if (refuse) details.cancel()
        },
    )

    @Test
    fun theCallbackRunsFirstWithAReason() {
        val l = box()
        l.keydown(key(NavKey.ArrowDown))
        assertTrue(l.highlight("b", ChangeSource.Mouse))
        assertTrue(l.highlight("c"))
        assertEquals(listOf("a:list-navigation", "b:item-hover", "c:imperative"), asked)
        assertEquals("c", l.highlighted)
        assertFalse(l.highlight("c"))
        assertEquals(3, asked.size)
    }

    @Test
    fun cancelRefusesAnUncontrolledChange() {
        val l = box(refuse = true)
        assertFalse(l.highlight("b"))
        assertNull(l.highlighted)
        assertEquals(emptyList(), moved)
        assertEquals(listOf("b:imperative"), asked)
    }

    @Test
    fun aControlledHighlightWaitsForTheOwner() {
        val l = box()
        l.sync("a")
        moved.clear()
        assertTrue(l.highlight("c", ChangeSource.Keyboard))
        assertEquals("a", l.highlighted)
        assertEquals(emptyList(), moved)
        assertEquals(0, ends)
        // The owner passes the old key once more, then the new one.
        l.sync("a")
        l.sync("c")
        assertEquals("c", l.highlighted)
        assertEquals(listOf("c:Keyboard"), moved)
        assertEquals(1, ends)
        l.sync("b")
        assertEquals("c:Keyboard,b:Programmatic", moved.joinToString(","))
        assertEquals(1, asked.size)
    }

    @Test
    fun anOwnerMayAnswerInsideTheCallback() {
        lateinit var l: OptionListState<String>
        l = createOptionList({ items }, onHighlightedChange = { key, _ -> l.sync(key) })
        l.sync("a")
        assertEquals("b", l.keydown(key(NavKey.ArrowDown)))
        assertEquals("b", l.highlighted)
    }

    @Test
    fun releaseAppliesAClearThatWasAskedForAndOtherwiseKeepsTheKey() {
        val l = box()
        l.sync("b")
        l.release()
        assertFalse(l.isControlled)
        assertEquals("b", l.highlighted)
        l.sync("b")
        l.highlight(null)
        assertEquals("b", l.highlighted)
        l.release()
        assertNull(l.highlighted)
        assertEquals("null:Programmatic", moved.last())
    }

    @Test
    fun aSelectionThatFollowsFocusFollowsOnlyAMadeChange() {
        val selection = createSelection({ items.map { it.value } })
        var refuse = true
        val l = createOptionList(
            { items },
            selection = selection,
            selectionFollowsFocus = true,
            onHighlightedChange = { _, details -> if (refuse) details.cancel() },
        )
        l.keydown(key(NavKey.ArrowDown))
        assertEquals(emptyList(), selection.selected.toList())
        refuse = false
        l.keydown(key(NavKey.ArrowDown))
        assertEquals(listOf("a"), selection.selected.toList())
        l.sync("a")
        l.keydown(key(NavKey.ArrowDown))
        assertEquals(listOf("a"), selection.selected.toList(), "not before the owner makes the change")
        l.sync("b")
        assertEquals(listOf("b"), selection.selected.toList())
    }
}
