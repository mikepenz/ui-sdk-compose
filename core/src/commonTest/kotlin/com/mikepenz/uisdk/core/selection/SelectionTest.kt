package com.mikepenz.uisdk.core.selection

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.ch
import com.mikepenz.uisdk.core.focus.key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SelectionTest {
    private val keys = listOf("a", "b", "c", "d", "e", "f")

    private fun multi(
        selectable: (String) -> Boolean = { true },
        default: List<String> = emptyList(),
        onChange: ((List<String>, ChangeDetails<SelectionReason>) -> Unit)? = null,
    ) = createSelection({ keys }, multiple = { true }, selectable = selectable, defaultValue = default, onValueChange = onChange)

    @Test fun singleChooseReplaces() {
        val s = createSelection({ keys })
        assertTrue(s.choose("b"))
        assertEquals(listOf("b"), s.selected)
        assertTrue(s.choose("c"))
        assertEquals(listOf("c"), s.selected)
        assertFalse(s.choose("c"))
        assertTrue(s.isSelected("c"))
        assertFalse(s.isSelected("b"))
        assertEquals("c", s.anchor())
    }

    @Test fun singleToggleSelectsAndClears() {
        val s = createSelection({ keys })
        s.toggle("a")
        assertEquals(listOf("a"), s.selected)
        s.toggle("b")
        assertEquals(listOf("b"), s.selected)
        s.toggle("b")
        assertEquals(emptyList(), s.selected)
    }

    @Test fun singleExtendChooses() {
        val s = createSelection({ keys })
        s.extend("d")
        assertEquals(listOf("d"), s.selected)
    }

    @Test fun singleToggleAllDoesNothing() {
        val s = createSelection({ keys })
        assertFalse(s.toggleAll())
        assertEquals(emptyList(), s.selected)
    }

    @Test fun multiToggleAddsAndRemovesInPickOrder() {
        val s = multi()
        s.toggle("c")
        s.toggle("a")
        assertEquals(listOf("c", "a"), s.selected)
        s.toggle("c")
        assertEquals(listOf("a"), s.selected)
    }

    @Test fun shiftRangeFromAnchor() {
        val s = multi()
        s.choose("b")
        s.extend("e")
        assertEquals(listOf("b", "c", "d", "e"), s.selected)
        s.extend("d")
        assertEquals(listOf("b", "c", "d"), s.selected)
        s.extend("a")
        assertEquals(listOf("b", "a"), s.selected)
        assertEquals("b", s.anchor())
    }

    @Test fun rangeKeepsSelectionFromWhenAnchorWasSet() {
        val s = multi()
        s.choose("a")
        s.toggle("c") // anchor c, selection a,c
        s.extend("e")
        assertEquals(listOf("a", "c", "d", "e"), s.selected)
        s.extend("c")
        assertEquals(listOf("a", "c"), s.selected)
    }

    @Test fun nonAdditiveRangeReplaces() {
        val s = multi()
        s.choose("a")
        s.toggle("c")
        s.extend("e", additive = false)
        assertEquals(listOf("c", "d", "e"), s.selected)
    }

    @Test fun extendWithoutAnchorUsesFromThenKey() {
        val s = multi()
        s.extend("d", from = "b")
        assertEquals(listOf("b", "c", "d"), s.selected)
        val t = multi()
        t.extend("d")
        assertEquals(listOf("d"), t.selected)
    }

    @Test fun setAnchorMovesAnchorKeepingSelection() {
        val s = multi(default = listOf("a"))
        s.setAnchor("c")
        assertEquals(listOf("a"), s.selected)
        s.extend("e")
        assertEquals(listOf("a", "c", "d", "e"), s.selected)
        s.setAnchor(null)
        assertNull(s.anchor())
    }

    @Test fun externalChangeStartsFreshRange() {
        var external: List<String> = emptyList()
        val s = createSelection({ keys }, multiple = { true }, value = { external }, onValueChange = { v, _ -> external = v })
        s.choose("b")
        s.extend("c")
        assertEquals(listOf("b", "c"), s.selected)
        external = listOf("f") // written from outside: the next range keeps it as its base
        s.extend("d")
        assertEquals(listOf("f", "b", "c", "d"), s.selected)
        s.extend("c")
        assertEquals(listOf("f", "b", "c"), s.selected)
    }

    @Test fun selectAllToggles() {
        val s = multi()
        assertTrue(s.toggleAll())
        assertEquals(keys, s.selected)
        assertTrue(s.toggleAll())
        assertEquals(emptyList(), s.selected)
        s.toggle("b")
        s.toggleAll()
        assertEquals(listOf("b", "a", "c", "d", "e", "f"), s.selected)
    }

    @Test fun unselectableItemsAreSkipped() {
        val s = multi(selectable = { it != "c" }, default = listOf("c"))
        assertFalse(s.choose("c"))
        assertFalse(s.toggle("c"))
        assertEquals(listOf("c"), s.selected)
        s.toggleAll()
        assertEquals(listOf("c", "a", "b", "d", "e", "f"), s.selected)
        s.toggleAll()
        assertEquals(listOf("c"), s.selected)
        s.choose("a")
        s.extend("e")
        assertEquals(listOf("a", "b", "d", "e"), s.selected)
    }

    @Test fun rangeTargetOnUnselectableStillExtends() {
        val s = multi(selectable = { it != "c" })
        s.choose("a")
        s.extend("c")
        assertEquals(listOf("a", "b"), s.selected)
    }

    @Test fun clearResetsAnchor() {
        val s = multi()
        s.choose("b")
        assertTrue(s.clear())
        assertEquals(emptyList(), s.selected)
        assertNull(s.anchor())
        assertFalse(s.clear())
    }

    @Test fun selectReplacesAndDedupes() {
        val s = multi()
        s.select(listOf("a", "a", "b"))
        assertEquals(listOf("a", "b"), s.selected)
        val single = createSelection({ keys })
        single.select(listOf("a", "b"))
        assertEquals(listOf("a"), single.selected)
    }

    @Test fun callbackFirstAndCancelRefuses() {
        val calls = mutableListOf<Pair<List<String>, SelectionReason>>()
        val s = multi(onChange = { v, d ->
            calls.add(v to d.reason)
            if (v.size > 2) d.cancel()
        })
        assertTrue(s.toggle("a"))
        assertTrue(s.toggle("b"))
        assertFalse(s.toggle("c"))
        assertEquals(listOf("a", "b"), s.selected)
        assertEquals(3, calls.size)
        assertEquals(SelectionReason.ItemPress, calls.last().second)
        // refused choose/toggle leaves the anchor unchanged
        assertEquals("b", s.anchor())
    }

    @Test fun reasonsAndSourcesAreReported() {
        val seen = mutableListOf<ChangeDetails<SelectionReason>>()
        val s = multi(onChange = { _, d -> seen.add(d) })
        s.choose("a", SelectionReason.ItemPress, ChangeSource.Mouse)
        s.toggleAll()
        s.clear()
        s.select(listOf("b"))
        assertEquals(listOf(SelectionReason.ItemPress, SelectionReason.SelectAll, SelectionReason.EscapeKey, SelectionReason.Imperative), seen.map { it.reason })
        assertEquals(ChangeSource.Mouse, seen.first().source)
    }

    @Test fun controlledValueIsOnlyWrittenByTheParent() {
        var value = listOf("a")
        var requested: List<String>? = null
        val s = createSelection({ keys }, multiple = { true }, value = { value }, onValueChange = { v, _ -> requested = v })
        assertTrue(s.toggle("b"))
        assertEquals(listOf("a", "b"), requested)
        assertEquals(listOf("a"), s.selected)
        value = requested!!
        assertEquals(listOf("a", "b"), s.selected)
    }

    @Test fun pointerRulesFollowFileManagerConvention() {
        val s = multi()
        s.press("b")
        assertEquals(listOf("b"), s.selected)
        s.press("d", shift = true)
        assertEquals(listOf("b", "c", "d"), s.selected)
        s.press("f", primary = true)
        assertEquals(listOf("b", "c", "d", "f"), s.selected)
        s.press("c", primary = true)
        assertEquals(listOf("b", "d", "f"), s.selected)
        s.press("a", touch = true)
        assertEquals(listOf("b", "d", "f", "a"), s.selected)
        s.press("e")
        assertEquals(listOf("e"), s.selected)
    }

    @Test fun keyboardNavigationExtendsWithShiftElseMovesAnchor() {
        val s = multi()
        s.choose("b")
        s.navigate("c", from = "b", shift = true)
        s.navigate("d", from = "c", shift = true)
        assertEquals(listOf("b", "c", "d"), s.selected)
        s.navigate("f")
        assertEquals("f", s.anchor())
        assertEquals(listOf("b", "c", "d"), s.selected)
        s.navigate("e", from = "f", shift = true)
        assertEquals(listOf("b", "c", "d", "f", "e").sorted(), s.selected.sorted())
    }

    @Test fun keydownSpaceSelectAllAndEscape() {
        val s = multi()
        assertTrue(s.keydown(key(NavKey.Space), "b"))
        assertEquals(listOf("b"), s.selected)
        assertTrue(s.keydown(ch('a', ctrl = true), "b"))
        assertEquals(keys, s.selected.sorted())
        assertTrue(s.keydown(ch('A', meta = true), "b"))
        assertEquals(emptyList(), s.selected)
        s.toggle("a")
        assertTrue(s.keydown(key(NavKey.Escape), null))
        assertEquals(emptyList(), s.selected)
        assertFalse(s.keydown(key(NavKey.Escape), null))
        assertFalse(s.keydown(key(NavKey.Space, prevented = true), "a"))
        assertFalse(s.keydown(key(NavKey.Enter), "a"))
        assertFalse(createSelection({ keys }).keydown(ch('a', ctrl = true), "a"))
    }

    @Test fun keyFunctionVariantDerivesOrder() {
        class Row(val id: Int)
        val rows = listOf(Row(1), Row(2), Row(3))
        val s = createSelectionBy({ rows }, { it.id }, multiple = { true })
        s.choose(1)
        s.extend(3)
        assertEquals(listOf(1, 2, 3), s.selected)
    }
}
