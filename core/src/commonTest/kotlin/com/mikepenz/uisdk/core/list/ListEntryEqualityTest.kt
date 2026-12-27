package com.mikepenz.uisdk.core.list

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Entries compare by their fields so callers can pass freshly built, equal lists on every recomposition. */
class ListEntryEqualityTest {
    @Test
    fun optionsWithEqualFieldsAreEqual() {
        val a = ListOption("a", "Apple", keywords = listOf("fruit"), disabled = true)
        val b = ListOption("a", "Apple", keywords = listOf("fruit"), disabled = true)
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertEquals(setOf(a), setOf(b))
    }

    @Test
    fun theLabelDefaultsToTheValueSoEqualOptionsStayEqual() {
        assertEquals(ListOption("a"), ListOption("a", "a"))
        assertEquals(ListOption(1), ListOption(1, "1"))
    }

    @Test
    fun anyDifferingFieldMakesOptionsDiffer() {
        val base = ListOption("a", "A", keywords = listOf("x"))
        assertNotEquals(base, ListOption("b", "A", keywords = listOf("x")))
        assertNotEquals(base, ListOption("a", "B", keywords = listOf("x")))
        assertNotEquals(base, ListOption("a", "A", keywords = listOf("y")))
        assertNotEquals(base, ListOption("a", "A", keywords = listOf("x"), disabled = true))
    }

    @Test
    fun groupsCompareByLabelAndItems() {
        val a = ListGroup("g", listOf(ListOption("a"), ListOption("b", disabled = true)))
        val b = ListGroup("g", listOf(ListOption("a"), ListOption("b", disabled = true)))
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertNotEquals(a, ListGroup("h", a.items))
        assertNotEquals(a, ListGroup("g", listOf(ListOption("a"))))
        assertNotEquals(a, ListGroup("g", listOf(ListOption("a"), ListOption("b"))))
    }

    @Test
    fun wholeEntryListsCompareStructurally() {
        fun build(): List<ListEntry<String>> = listOf(
            ListGroup("g", listOf(ListOption("a"))),
            ListSeparator,
            ListOption("c", keywords = listOf("see")),
        )
        assertEquals(build(), build())
        assertEquals(build().hashCode(), build().hashCode())
        assertNotEquals(build(), build() + ListOption("d"))
    }

    @Test
    fun anOptionNeverEqualsAGroupOrTheSeparator() {
        val option: ListEntry<String> = ListOption("a")
        assertNotEquals(option, ListGroup("a", listOf(ListOption("a"))))
        assertNotEquals(option, ListSeparator)
    }

    @Test
    fun copyChangesOneFieldAndKeepsTheRest() {
        val a = ListOption("a", "A", keywords = listOf("x"))
        assertEquals(ListOption("a", "A", keywords = listOf("x"), disabled = true), a.copy(disabled = true))
    }
}
