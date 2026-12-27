package com.mikepenz.uisdk.core.list

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class VirtualizerTest {
    private fun fixed(
        count: Int = 100,
        size: Double = 10.0,
        overscan: Int = 2,
        gap: Double = 0.0,
        paddingStart: Double = 0.0,
        paddingEnd: Double = 0.0,
        margin: Double = 0.0,
        keep: () -> List<Int> = { emptyList() },
        onEnd: (() -> Unit)? = null,
        endThreshold: Int = 10,
        key: ((Int) -> String)? = null,
    ) = createVirtualizer({ count }, { size }, key = key, overscan = overscan, gap = gap, paddingStart = paddingStart, paddingEnd = paddingEnd, scrollMargin = margin, keep = keep, onEnd = onEnd, endThreshold = endThreshold)

    @Test fun totalSizeFixed() {
        assertEquals(1000.0, fixed().totalSize())
        assertEquals(0.0, fixed(count = 0).totalSize())
    }

    @Test fun totalSizeWithGapAndPadding() {
        // 10 rows of 10 with 5 gaps between (9 gaps) + 7 start + 3 end
        assertEquals(100.0 + 45.0 + 10.0, fixed(count = 10, gap = 5.0, paddingStart = 7.0, paddingEnd = 3.0).totalSize())
        assertEquals(7.0 + 3.0, fixed(count = 0, paddingStart = 7.0, paddingEnd = 3.0).totalSize())
        assertEquals(5.0, fixed(count = 1, paddingStart = 2.0, paddingEnd = 3.0, size = 0.0).totalSize())
    }

    @Test fun visibleWindowWithOverscan() {
        val v = fixed()
        v.updateViewport(100.0, 50.0) // rows 10..14
        assertEquals(10..14, v.visibleRange())
        assertEquals((8..16).toList(), v.items().map { it.index })
        assertEquals(80.0, v.items().first().start)
        assertEquals(10.0, v.items().first().size)
        assertEquals("8", v.items().first().key)
    }

    @Test fun overscanClampsAtTheEnds() {
        val v = fixed(count = 20)
        v.updateViewport(0.0, 30.0)
        assertEquals(listOf(0, 1, 2, 3, 4), v.items().map { it.index })
        v.updateViewport(170.0, 30.0)
        assertEquals((15..19).toList(), v.items().map { it.index })
    }

    @Test fun partiallyVisibleRowsCount() {
        val v = fixed(overscan = 0)
        v.updateViewport(5.0, 10.0) // touches rows 0 and 1
        assertEquals(listOf(0, 1), v.items().map { it.index })
    }

    @Test fun gapAndPaddingPositionRows() {
        val v = fixed(count = 10, gap = 5.0, paddingStart = 20.0, overscan = 0)
        assertEquals(20.0, v.startOf(0))
        assertEquals(35.0, v.startOf(1))
        v.updateViewport(0.0, 30.0) // padding 20 then row 0 (20..30)
        assertEquals(listOf(0), v.items().map { it.index })
        v.updateViewport(0.0, 40.0)
        assertEquals(listOf(0, 1), v.items().map { it.index })
    }

    @Test fun scrollMarginShiftsTheWindow() {
        val v = fixed(margin = 100.0, overscan = 0)
        v.updateViewport(100.0, 30.0)
        assertEquals(listOf(0, 1, 2), v.items().map { it.index })
        v.updateViewport(50.0, 40.0) // viewport ends before the first row
        assertEquals(0, v.items().first().index)
    }

    @Test fun keepIndexesAreAlwaysRendered() {
        val v = fixed(overscan = 1, keep = { listOf(50, 999, -1) })
        v.updateViewport(0.0, 20.0)
        assertEquals(listOf(0, 1, 2, 50), v.items().map { it.index })
    }

    @Test fun itemsIdentityIsStableUntilContentChanges() {
        val v = fixed()
        v.updateViewport(0.0, 50.0)
        val a = v.items()
        assertSame(a, v.items())
        v.updateViewport(0.0, 49.0) // same rows, same sizes
        assertSame(a, v.items())
        v.updateViewport(100.0, 50.0)
        assertTrue(a !== v.items())
    }

    @Test fun measuredSizesReplaceEstimatesAndShiftFollowingRows() {
        val v = fixed(count = 10, overscan = 0)
        v.updateViewport(0.0, 100.0)
        v.measure(0, 30.0)
        assertEquals(30.0, v.sizeOf(0))
        assertEquals(30.0, v.startOf(1))
        assertEquals(120.0, v.totalSize())
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 7), v.items().map { it.index })
        assertEquals(0.0, v.measure(0, 30.0))
    }

    @Test fun measuringRowsAboveTheViewportKeepsTheListInPlace() {
        val v = fixed()
        v.updateViewport(500.0, 100.0)
        val adjustment = v.measure(3, 25.0) // grew by 15 above the viewport
        assertEquals(15.0, adjustment)
        assertEquals(515.0, v.scrollOffset)
        assertEquals(0.0, v.measure(70, 50.0)) // below the viewport: no adjustment
        assertEquals(515.0, v.scrollOffset)
    }

    @Test fun measuredSizesFollowTheirKey() {
        var order = listOf("a", "b", "c")
        val v = createVirtualizer({ order.size }, { 10.0 }, key = { order[it] })
        v.measure(0, 40.0) // "a"
        order = listOf("c", "b", "a")
        v.refresh()
        assertEquals(40.0, v.sizeOf(2))
        assertEquals(10.0, v.sizeOf(0))
        v.reset()
        assertEquals(10.0, v.sizeOf(2))
        assertEquals("c", v.keyOf(0))
    }

    @Test fun refreshPicksUpCountChanges() {
        var n = 5
        val v = createVirtualizer({ n }, { 10.0 }, overscan = 0)
        v.updateViewport(0.0, 1000.0)
        assertEquals(5, v.items().size)
        n = 8
        v.refresh()
        assertEquals(8, v.items().size)
        assertEquals(80.0, v.totalSize())
    }

    @Test fun scrollToIndexAlignments() {
        val v = fixed(overscan = 0)
        v.updateViewport(0.0, 100.0)
        assertEquals(500.0, v.scrollOffsetFor(50, ScrollAlign.Start))
        assertEquals(410.0, v.scrollOffsetFor(50, ScrollAlign.End)) // 510 - 100
        assertEquals(455.0, v.scrollOffsetFor(50, ScrollAlign.Center)) // 505 - 50
    }

    @Test fun autoAlignScrollsOnlyAsFarAsNeeded() {
        val v = fixed(overscan = 0)
        v.updateViewport(100.0, 100.0)
        assertEquals(100.0, v.scrollOffsetFor(12)) // fully visible -> unchanged
        assertEquals(50.0, v.scrollOffsetFor(5)) // above -> start
        assertEquals(110.0, v.scrollOffsetFor(20)) // below -> end aligned: 210 - 100
    }

    @Test fun scrollOffsetIsClampedToTheScrollableRange() {
        val v = fixed(count = 20)
        v.updateViewport(0.0, 100.0)
        assertEquals(100.0, v.scrollOffsetFor(19, ScrollAlign.Start)) // total 200 - viewport 100
        assertEquals(0.0, v.scrollOffsetFor(0, ScrollAlign.Center))
        assertEquals(100.0, v.scrollOffsetFor(1000, ScrollAlign.End))
        assertEquals(0.0, fixed(count = 0).scrollOffsetFor(3))
    }

    @Test fun scrollMarginIsPartOfScrollOffsets() {
        val v = fixed(margin = 40.0)
        v.updateViewport(0.0, 100.0)
        assertEquals(540.0, v.scrollOffsetFor(50, ScrollAlign.Start))
    }

    @Test fun scrollToIndexUpdatesTheViewport() {
        val v = fixed(overscan = 0)
        v.updateViewport(0.0, 100.0)
        assertEquals(300.0, v.scrollToIndex(30, ScrollAlign.Start))
        assertEquals(300.0, v.scrollOffset)
        assertEquals(30, v.items().first().index)
    }

    @Test fun horizontalUsesTheSameMath() {
        val v = createVirtualizer({ 10 }, { 100.0 }, horizontal = true, overscan = 0)
        v.updateViewport(250.0, 200.0)
        assertTrue(v.horizontal)
        assertEquals(listOf(2, 3, 4), v.items().map { it.index })
        assertEquals(1000.0, v.totalSize())
    }

    @Test fun onEndFiresOncePerCount() {
        var count = 50
        var fired = 0
        val v = createVirtualizer({ count }, { 10.0 }, overscan = 0, endThreshold = 5, onEnd = { fired++ })
        v.updateViewport(0.0, 100.0)
        assertEquals(0, fired)
        v.updateViewport(350.0, 100.0) // last visible row 44 -> within 5 of the last row (49)
        assertEquals(1, fired)
        v.updateViewport(400.0, 100.0)
        assertEquals(1, fired)
        count = 100
        v.refresh()
        assertEquals(1, fired)
        v.updateViewport(850.0, 100.0)
        assertEquals(2, fired)
    }

    @Test fun subscribersAreNotifiedAndCanUnsubscribe() {
        val v = fixed()
        var calls = 0
        val off = v.subscribe { calls++ }
        v.updateViewport(0.0, 10.0)
        v.measure(0, 12.0)
        v.refresh()
        v.reset()
        assertEquals(4, calls)
        off()
        v.refresh()
        assertEquals(4, calls)
    }

    @Test fun emptyListHasNoRange() {
        val v = fixed(count = 0)
        v.updateViewport(0.0, 100.0)
        assertNull(v.visibleRange())
        assertEquals(emptyList(), v.items())
    }
}
