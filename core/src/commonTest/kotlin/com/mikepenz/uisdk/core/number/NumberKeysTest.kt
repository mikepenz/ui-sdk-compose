package com.mikepenz.uisdk.core.number

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NumberKeysTest {
    private fun up(size: StepSize = StepSize.Normal) = StepMove.Step(StepDirection.Up, size)
    private fun down(size: StepSize = StepSize.Normal) = StepMove.Step(StepDirection.Down, size)

    @Test fun arrowsMapToDirections() {
        assertEquals(up(), stepFromKey(StepKeyEvent(StepKey.ArrowUp)))
        assertEquals(up(), stepFromKey(StepKeyEvent(StepKey.ArrowRight)))
        assertEquals(down(), stepFromKey(StepKeyEvent(StepKey.ArrowDown)))
        assertEquals(down(), stepFromKey(StepKeyEvent(StepKey.ArrowLeft)))
    }

    @Test fun modifiersPickSize() {
        assertEquals(up(StepSize.Large), stepFromKey(StepKeyEvent(StepKey.ArrowUp, shift = true)))
        assertEquals(down(StepSize.Small), stepFromKey(StepKeyEvent(StepKey.ArrowDown, alt = true)))
        assertEquals(up(StepSize.Large), stepFromKey(StepKeyEvent(StepKey.PageUp)))
        assertEquals(down(StepSize.Large), stepFromKey(StepKeyEvent(StepKey.PageDown)))
    }

    @Test fun homeEndAreBounds() {
        assertEquals(StepMove.Bound(BoundEnd.Min), stepFromKey(StepKeyEvent(StepKey.Home)))
        assertEquals(StepMove.Bound(BoundEnd.Max), stepFromKey(StepKeyEvent(StepKey.End)))
    }

    @Test fun arrowsOption() {
        assertNull(stepFromKey(StepKeyEvent(StepKey.ArrowLeft), StepArrows.Vertical))
        assertEquals(up(), stepFromKey(StepKeyEvent(StepKey.ArrowUp), StepArrows.Vertical))
        assertNull(stepFromKey(StepKeyEvent(StepKey.ArrowDown), StepArrows.Horizontal))
        assertEquals(up(), stepFromKey(StepKeyEvent(StepKey.ArrowRight), StepArrows.Horizontal))
    }

    @Test fun rtlFlipsHorizontalOnly() {
        assertEquals(down(), stepFromKey(StepKeyEvent(StepKey.ArrowRight), layout = StepLayout.Rtl))
        assertEquals(up(), stepFromKey(StepKeyEvent(StepKey.ArrowLeft), layout = StepLayout.Rtl))
        assertEquals(up(), stepFromKey(StepKeyEvent(StepKey.ArrowUp), layout = StepLayout.Rtl))
    }

    @Test fun composingReturnsNull() {
        assertNull(stepFromKey(StepKeyEvent(StepKey.ArrowUp, composing = true)))
    }

    @Test fun stepByUsesSizes() {
        val r = NumberRange(0.0, 100.0, 1.0)
        assertEquals(51.0, stepBy(50.0, up(), r))
        assertEquals(60.0, stepBy(50.0, up(StepSize.Large), r))
        assertEquals(49.0, stepBy(50.0, down(StepSize.Small), r), "smallStep defaults to one step")
        assertEquals(50.1, stepBy(50.0, up(StepSize.Small), r.copy(smallStep = 0.1)))
        assertEquals(55.0, stepBy(50.0, up(StepSize.Large), r.copy(largeStep = 5.0)))
    }

    @Test fun stepByBounds() {
        val r = NumberRange(0.0, 10.0, 3.0)
        assertEquals(0.0, stepBy(5.0, StepMove.Bound(BoundEnd.Min), r))
        assertEquals(9.0, stepBy(5.0, StepMove.Bound(BoundEnd.Max), r))
        assertEquals(7.0, stepBy(7.0, StepMove.Bound(BoundEnd.Max), NumberRange.unbounded()))
    }

    @Test fun stepByClampsAndSnapsOffGrid() {
        val r = NumberRange(0.0, 10.0, 2.0)
        assertEquals(10.0, stepBy(10.0, up(), r))
        assertEquals(0.0, stepBy(0.0, down(), r))
        assertEquals(6.0, stepBy(4.7, up(), r), "off-grid value snaps to 4 first, then moves")
        assertEquals(0.3, stepBy(0.2, up(), NumberRange(0.0, 1.0, 0.1)))
    }

    @Test fun stepByWithoutGrid() {
        val r = NumberRange(0.0, 1.0, 0.0)
        assertEquals(0.75, stepBy(0.25, up(StepSize.Large), r.copy(largeStep = 0.5)))
        assertEquals(1.0, stepBy(0.9, up(), r))
    }
}
