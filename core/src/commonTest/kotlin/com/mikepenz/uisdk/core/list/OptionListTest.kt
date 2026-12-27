package com.mikepenz.uisdk.core.list

import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.ch
import com.mikepenz.uisdk.core.focus.key
import com.mikepenz.uisdk.core.selection.SelectionReason
import com.mikepenz.uisdk.core.selection.createSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class OptionListTest {
    private val fruit = listOf(
        ListOption("apple", "Apple"),
        ListOption("apricot", "Apricot", disabled = true),
        ListOption("banana", "Banana", keywords = listOf("yellow")),
        ListOption("cherry", "Cherry"),
        ListOption("crème", "Crème brûlée"),
    )

    private fun box(
        query: () -> String = { "" },
        loop: Boolean = true,
        focus: ListFocus = ListFocus.Real,
        entries: List<ListEntry<String>> = fruit,
        onHighlight: ((String?, ListHighlightDetails) -> Unit)? = null,
        onEnd: (() -> Unit)? = null,
        typeahead: ((com.mikepenz.uisdk.core.focus.NavEvent, List<ListOption<String>>, String?) -> String?)? = null,
        ctrlNavigation: Boolean = false,
    ) = createOptionList({ entries }, query = query, loop = { loop }, focus = focus, onHighlight = onHighlight, onEnd = onEnd, typeahead = typeahead, ctrlNavigation = ctrlNavigation)

    @Test fun downUpMoveAndSkipDisabled() {
        val l = box()
        assertEquals("apple", l.keydown(key(NavKey.ArrowDown)))
        assertEquals("banana", l.keydown(key(NavKey.ArrowDown)))
        assertEquals("apple", l.keydown(key(NavKey.ArrowUp)))
        assertEquals("banana", l.keydown(key(NavKey.ArrowDown)))
    }

    @Test fun upFromNothingGoesToLast() {
        assertEquals("crème", box().keydown(key(NavKey.ArrowUp)))
    }

    @Test fun wrapsWithLoopAndStopsWithout() {
        val loop = box()
        loop.moveToLast()
        assertEquals("apple", loop.keydown(key(NavKey.ArrowDown)))
        assertEquals("crème", loop.keydown(key(NavKey.ArrowUp)))
        val noLoop = box(loop = false)
        noLoop.moveToLast()
        assertEquals("crème", noLoop.keydown(key(NavKey.ArrowDown)))
        noLoop.moveToFirst()
        assertEquals("apple", noLoop.keydown(key(NavKey.ArrowUp)))
    }

    @Test fun pageKeysMoveTenAndStopAtEnds() {
        val many = (1..30).map { ListOption("i$it") }
        val l = box(entries = many)
        assertEquals("i10", l.keydown(key(NavKey.PageDown)))
        assertEquals("i20", l.keydown(key(NavKey.PageDown)))
        assertEquals("i30", l.keydown(key(NavKey.PageDown)))
        assertEquals("i30", l.keydown(key(NavKey.PageDown)))
        assertEquals("i20", l.keydown(key(NavKey.PageUp)))
        l.highlight("i3")
        assertEquals("i1", l.keydown(key(NavKey.PageUp)))
    }

    @Test fun cmdArrowsJumpToEnds() {
        val l = box()
        assertEquals("crème", l.keydown(key(NavKey.ArrowDown, meta = true)))
        assertEquals("apple", l.keydown(key(NavKey.ArrowUp, meta = true)))
    }

    @Test fun ctrlNPOnlyWhenEnabled() {
        val l = box(ctrlNavigation = true)
        assertEquals("apple", l.keydown(ch('n', ctrl = true)))
        assertEquals("banana", l.keydown(ch('n', ctrl = true)))
        assertEquals("apple", l.keydown(ch('p', ctrl = true)))
        assertNull(box().keydown(ch('n', ctrl = true)))
    }

    @Test fun homeEndOnlyWithRealFocus() {
        val real = box()
        assertEquals("crème", real.keydown(key(NavKey.End)))
        assertEquals("apple", real.keydown(key(NavKey.Home)))
        val virtual = box(focus = ListFocus.Virtual)
        assertNull(virtual.keydown(key(NavKey.End)))
        assertNull(virtual.keydown(key(NavKey.Home)))
        assertEquals("apple", virtual.keydown(key(NavKey.ArrowDown)))
    }

    @Test fun typeaheadHookIsUsedForRealFocusOnly() {
        val seen = mutableListOf<List<String>>()
        val hook: (com.mikepenz.uisdk.core.focus.NavEvent, List<ListOption<String>>, String?) -> String? = { e, options, _ ->
            seen.add(options.map { it.value })
            options.firstOrNull { it.label.startsWith(e.character, ignoreCase = true) }?.value
        }
        val real = box(typeahead = hook)
        assertEquals("banana", real.keydown(ch('b')))
        assertEquals("banana", real.highlighted)
        assertEquals(listOf("apple", "banana", "cherry", "crème"), seen.single())
        assertNull(real.keydown(ch('z')))
        assertNull(box(typeahead = hook, focus = ListFocus.Virtual).keydown(ch('b')))
        assertNull(real.keydown(ch('b', ctrl = true)))
    }

    @Test fun unhandledKeys() {
        val l = box()
        assertNull(l.keydown(key(NavKey.Enter)))
        assertNull(l.keydown(key(NavKey.Space)))
        assertNull(l.keydown(key(NavKey.Escape)))
        assertNull(l.keydown(key(NavKey.ArrowDown, alt = true)))
        assertNull(l.keydown(key(NavKey.ArrowDown, prevented = true)))
    }

    @Test fun builtInFiltersAreOneInstance() {
        // A default argument calls these each composition; a new instance would count as a changed filter.
        assertSame(containsFilter<String>(), containsFilter<String>())
        assertSame(startsWithFilter<String>(), startsWithFilter<String>())
        assertSame(noFilter<String>(), noFilter<String>())
    }

    @Test fun containsFilterIgnoresCaseAndAccents() {
        var q = "CREME"
        val l = box(query = { q })
        assertEquals(listOf("crème"), l.options().map { it.value })
        q = "brul"
        assertEquals(listOf("crème"), l.options().map { it.value })
        q = "YELLOW" // keywords match
        assertEquals(listOf("banana"), l.options().map { it.value })
        q = "an"
        assertEquals(listOf("banana"), l.options().map { it.value })
        q = ""
        assertEquals(5, l.count())
        q = "zzz"
        assertEquals(0, l.count())
        assertFalse(l.shows("apple"))
    }

    @Test fun startsWithAndNoFilterAndCustomRank() {
        var q = "c"
        val sw = createOptionList({ fruit }, query = { q }, filter = { startsWithFilter() })
        assertEquals(listOf("cherry", "crème"), sw.options().map { it.value })
        q = "an"
        assertEquals(0, sw.count())
        val none = createOptionList({ fruit }, query = { "anything" }, filter = { noFilter() })
        assertEquals(5, none.count())
        val ranked = createOptionList({ fruit }, query = { "e" }, filter = { ListFilter { o, _ -> if (o.value == "apple") 0.0 else o.label.length.toDouble() } })
        assertEquals(listOf("crème", "apricot", "banana", "cherry"), ranked.options().map { it.value })
    }

    @Test fun groupsAndSeparatorsAreCleanedAfterFiltering() {
        val entries = listOf<ListEntry<String>>(
            ListGroup("Fruit", listOf(ListOption("apple"), ListOption("pear"))),
            ListSeparator,
            ListGroup("Veg", listOf(ListOption("leek"), ListOption("kale"))),
            ListSeparator,
            ListOption("rice"),
        )
        var q = ""
        val l = createOptionList({ entries }, query = { q })
        assertEquals(5, l.items().size)
        q = "e" // apple, pear, leek, kale, rice all contain e
        assertEquals(5, l.count())
        q = "ea"
        val only = l.items()
        assertEquals(listOf("pear"), l.options().map { it.value })
        assertEquals(1, only.size) // groups without matches and their separators are gone
        q = "r"
        assertEquals(listOf("pear", "rice"), l.options().map { it.value })
        val items = l.items()
        assertTrue(items[0] is ListGroup<*>)
        assertTrue(items[1] === ListSeparator)
        assertTrue(items[2] is ListOption<*>)
        q = "k"
        val k = l.items()
        assertEquals(1, k.size)
        assertEquals("Veg", (k.single() as ListGroup<String>).label)
    }

    @Test fun moveToFirstAfterQueryAndNullWhenNothingMatches() {
        var q = ""
        val l = box(query = { q })
        l.highlight("cherry")
        q = "ban"
        assertEquals("banana", l.moveToFirst())
        q = "zzz"
        assertNull(l.moveToFirst())
        assertNull(l.highlighted)
        assertNull(l.move(1))
    }

    @Test fun onHighlightReportsIndexAmongMatchesAndEnd() {
        val seen = mutableListOf<Pair<String?, Int>>()
        var ended = 0
        val l = box(onHighlight = { k, d -> seen.add(k to d.index) }, onEnd = { ended++ })
        l.keydown(key(NavKey.ArrowDown))
        l.keydown(key(NavKey.ArrowDown))
        assertEquals(listOf<Pair<String?, Int>>("apple" to 0, "banana" to 2), seen)
        l.moveToLast()
        assertEquals<Pair<String?, Int>>("crème" to 4, seen.last())
        assertEquals(1, ended)
        l.highlight(null)
        assertEquals<Pair<String?, Int>>(null to -1, seen.last())
        assertFalse(l.highlight("nope"))
        assertFalse(l.highlight(null))
        assertTrue(l.isHighlighted("crème").not())
    }

    @Test fun selectionFollowsFocusWhenEnabled() {
        val order = { fruit.map { it.value } }
        val reasons = mutableListOf<SelectionReason>()
        val selection = createSelection(order, multiple = { true }, selectable = { it != "apricot" }, onValueChange = { _, d -> reasons.add(d.reason) })
        val follow = createOptionList({ fruit }, selection = selection, selectionFollowsFocus = true)
        follow.keydown(key(NavKey.ArrowDown))
        assertEquals(listOf("apple"), selection.selected)
        follow.keydown(key(NavKey.ArrowDown))
        assertEquals(listOf("banana"), selection.selected)
        follow.keydown(key(NavKey.ArrowDown, shift = true))
        assertEquals(listOf("banana", "cherry"), selection.selected)
        assertTrue(reasons.all { it == SelectionReason.ListNavigation })
        val other = createSelection(order)
        val plain = createOptionList({ fruit }, selection = other, selectionFollowsFocus = false)
        plain.keydown(key(NavKey.ArrowDown))
        assertEquals(emptyList(), other.selected)
    }

    @Test fun stringOptionsHelper() {
        val l = createOptionList({ listOptionsOf("one", "two") })
        assertEquals("one", l.moveToFirst())
        assertEquals("two", l.moveToLast())
        assertEquals("two", listOptionsOf("one", "two")[1].label)
    }

    @Test fun foldingStripsAccentsAndCase() {
        assertEquals("creme brulee", foldForMatch("Crème Brûlée"))
        assertEquals("strasse", foldForMatch("Straße"))
        assertEquals("lodz", foldForMatch("Łódź"))
    }
}
