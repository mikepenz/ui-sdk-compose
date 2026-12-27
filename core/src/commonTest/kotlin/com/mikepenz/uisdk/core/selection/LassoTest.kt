package com.mikepenz.uisdk.core.selection

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.focus.SpatialCandidate
import com.mikepenz.uisdk.core.focus.SpatialRect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LassoTest {
    private fun box(x: Double, y: Double) = SpatialRect(x, y, x + 20, y + 20)
    private val items = listOf(
        SpatialCandidate("a", box(0.0, 0.0)),
        SpatialCandidate("b", box(40.0, 0.0)),
        SpatialCandidate("c", box(0.0, 40.0)),
        SpatialCandidate("d", box(40.0, 40.0)),
    )

    private class Recorder {
        var selected: List<String> = emptyList()
        val calls = mutableListOf<Pair<List<String>, SelectionReason>>()
        var refuse = false
        fun set(keys: List<String>, d: ChangeDetails<SelectionReason>): Boolean {
            calls.add(keys to d.reason)
            if (refuse) return false
            selected = keys
            return true
        }
    }

    @Test fun rectIsNormalized() {
        assertEquals(SpatialRect(1.0, 2.0, 5.0, 9.0), lassoRect(5.0, 9.0, 1.0, 2.0))
    }

    @Test fun belowThresholdStaysAClick() {
        val r = Recorder()
        val l = createLasso({ r.selected }, r::set)
        l.begin(0.0, 0.0, items)
        assertNull(l.move(2.0, 2.0))
        assertNull(l.draft)
        assertFalse(l.end())
        assertTrue(r.calls.isEmpty())
        assertFalse(l.consumeClick())
    }

    @Test fun dragSelectsOverlappingItemsAndCommitsOnce() {
        val r = Recorder()
        val l = createLasso({ r.selected }, r::set)
        l.begin(10.0, 10.0, items)
        val d = l.move(50.0, 50.0)!!
        assertEquals(listOf("a", "b", "c", "d"), d.keys.sorted())
        assertTrue(l.touches("a"))
        l.move(10.0, 10.0)
        assertEquals(listOf("a"), l.draft!!.keys)
        assertFalse(l.touches("b"))
        assertTrue(r.calls.isEmpty())
        assertTrue(l.end())
        assertEquals(listOf(listOf("a") to SelectionReason.Lasso), r.calls)
        assertEquals("1 item selected", l.announcement)
        assertTrue(l.consumeClick())
        assertFalse(l.consumeClick())
        assertFalse(l.isPressed)
        assertNull(l.draft)
    }

    @Test fun replacesByDefaultAndEmptyRectangleClears() {
        val r = Recorder()
        r.selected = listOf("d")
        val l = createLasso({ r.selected }, r::set)
        l.begin(100.0, 100.0, items)
        l.move(80.0, 80.0)
        assertTrue(l.end())
        assertEquals(emptyList(), r.selected)
    }

    @Test fun additiveKeepsExistingSelection() {
        val r = Recorder()
        r.selected = listOf("d")
        val l = createLasso({ r.selected }, r::set)
        l.begin(0.0, 0.0, items, additive = true)
        l.move(25.0, 25.0)
        assertEquals(listOf("d", "a"), l.result())
        l.end()
        assertEquals(listOf("d", "a"), r.selected)
        assertEquals("2 items selected", l.announcement)
    }

    @Test fun selectableFiltersItems() {
        val r = Recorder()
        val l = createLasso({ r.selected }, r::set, selectable = { it != "b" })
        l.begin(0.0, 0.0, items)
        l.move(100.0, 30.0)
        assertEquals(listOf("a"), l.draft!!.keys)
    }

    @Test fun escapeCancelsAndKeepsSelection() {
        val r = Recorder()
        r.selected = listOf("c")
        val l = createLasso({ r.selected }, r::set)
        l.begin(0.0, 0.0, items)
        l.move(60.0, 60.0)
        l.cancel()
        assertNull(l.draft)
        assertFalse(l.isPressed)
        assertEquals(listOf("c"), r.selected)
        assertTrue(r.calls.isEmpty())
        assertNull(l.move(70.0, 70.0))
    }

    @Test fun refusedSetDoesNotAnnounce() {
        val r = Recorder()
        r.refuse = true
        val l = createLasso({ r.selected }, r::set)
        l.begin(0.0, 0.0, items)
        l.move(30.0, 30.0)
        assertFalse(l.end())
        assertNull(l.announcement)
        assertEquals(1, r.calls.size)
    }

    @Test fun canceledDetailsRefuse() {
        val l = createLasso({ emptyList<String>() }, { _, d ->
            d.cancel()
            true
        })
        l.begin(0.0, 0.0, items)
        l.move(30.0, 30.0)
        assertFalse(l.end())
    }

    @Test fun customMessageAndSelectionStateBridge() {
        val sel = createSelection({ listOf("a", "b", "c", "d") }, multiple = { true })
        val l = createLasso({ sel.selected }, { k, d -> sel.select(k, d.reason, d.source) }, message = { "n=$it" })
        l.begin(0.0, 0.0, items)
        l.move(30.0, 30.0)
        l.end()
        assertEquals(listOf("a"), sel.selected)
        assertEquals("n=1", l.announcement)
        assertEquals("1 item selected", lassoMessage(1))
        assertEquals("3 items selected", lassoMessage(3))
    }
}
