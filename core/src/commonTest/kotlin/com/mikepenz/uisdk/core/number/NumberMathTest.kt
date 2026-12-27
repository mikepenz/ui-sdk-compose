package com.mikepenz.uisdk.core.number

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class NumberMathTest {
    private val range = NumberRange(0.0, 10.0, 0.5)

    @Test fun clampLimitsBothEnds() {
        assertEquals(0.0, clamp(-3.0, 0.0, 10.0))
        assertEquals(10.0, clamp(30.0, 0.0, 10.0))
        assertEquals(4.0, clamp(4.0, 0.0, 10.0))
        assertEquals(5.0, clamp(1.0, 5.0, 2.0), "inverted bounds: min wins")
    }

    @Test fun roundToIsFloatSafe() {
        assertEquals(0.3, roundTo(0.1 + 0.2, 1))
        assertEquals(1.01, roundTo(1.005, 2))
        assertEquals(-1.01, roundTo(-1.005, 2))
        assertEquals(120.0, roundTo(123.0, -1))
        assertEquals(3.0, roundTo(2.5, 0))
        assertEquals(1e-7, roundTo(1.04e-7, 7))
        assertEquals(0.0, roundTo(0.0004, 2))
    }

    @Test fun decimalsOf() {
        assertEquals(0, decimalsOf(3.0))
        assertEquals(2, decimalsOf(0.25))
        assertEquals(7, decimalsOf(1e-7))
        assertEquals(0, decimalsOf(1e21))
        assertEquals(3, decimalsOf(-1.125))
        assertEquals(0, decimalsOf(Double.NaN))
    }

    @Test fun scrubToSnapsToGridAndBounds() {
        assertEquals(2.5, scrubTo(2.6, range).value)
        assertEquals(3.0, scrubTo(2.75, range).value)
        assertEquals(0.0, scrubTo(-4.0, range).value)
        assertEquals(10.0, scrubTo(99.0, range).value)
        assertEquals(0.3, scrubTo(0.1 + 0.2, NumberRange(0.0, 1.0, 0.1)).value)
    }

    @Test fun gridStartsAtMin() {
        val r = NumberRange(1.0, 10.0, 2.0)
        assertEquals(3.0, scrubTo(3.4, r).value)
        assertEquals(5.0, scrubTo(4.5, r).value)
        assertEquals(9.0, scrubTo(10.0, r).value, "max itself is off grid: highest grid value wins")
        assertEquals(9.0, maxOnGrid(r))
    }

    @Test fun stepZeroMeansNoGrid() {
        val r = NumberRange(0.0, 1.0, 0.0)
        assertEquals(0.123456, scrubTo(0.123456, r).value)
        assertEquals(1.0, scrubTo(2.0, r).value)
        assertEquals(1.0, maxOnGrid(r))
        assertEquals(0.5, stepValue(0.5, 3, NumberRange(0.0, 1.0, 0.0)), "no grid: nothing to step")
    }

    @Test fun snapPoints() {
        val r = NumberRange(0.0, 100.0, 1.0, snap = SnapPoints(listOf(25.0, 50.0), 3.0))
        assertEquals(ScrubResult(50.0, 50.0), scrubTo(48.0, r))
        assertEquals(ScrubResult(53.0, null), scrubTo(53.4, r))
        assertEquals(ScrubResult(48.0, null), scrubTo(48.0, r, snap = false), "snap=false still snaps to grid")
        assertEquals(ScrubResult(46.0, null), scrubTo(46.0, r))
    }

    @Test fun snapPointOffGridIsHonoured() {
        val r = NumberRange(0.0, 100.0, 10.0, snap = SnapPoints(listOf(33.0), 2.0))
        assertEquals(33.0, scrubTo(34.0, r).value)
        assertEquals(30.0, scrubTo(30.4, r).value)
    }

    @Test fun easeMovesTowardPoint() {
        val r = NumberRange(0.0, 100.0, 1.0, snap = SnapPoints(listOf(50.0), 10.0))
        assertEquals(ScrubResult(60.0, 50.0), scrubTo(60.0, r, ease = LinearEase), "no pull at the threshold")
        assertEquals(ScrubResult(50.0, 50.0), scrubTo(50.0, r, ease = LinearEase))
        val mid = scrubTo(55.0, r, ease = LinearEase)
        assertEquals(52.5, mid.value)
        assertEquals(50.0, mid.point)
        val quad = scrubTo(55.0, r, ease = { it * it })
        assertEquals(53.75, quad.value)
    }

    @Test fun stepValueSnapsThenMoves() {
        assertEquals(3.0, stepValue(2.6, 1, range))
        assertEquals(2.0, stepValue(2.6, -1, range))
        assertEquals(10.0, stepValue(9.5, 5, range))
        assertEquals(0.0, stepValue(0.5, -4, range))
        assertEquals(0.3, stepValue(0.2, 1, NumberRange(0.0, 1.0, 0.1)))
    }

    @Test fun wrapLoops() {
        assertEquals(0.0, wrap(360.0, 0.0, 360.0))
        assertEquals(350.0, wrap(-10.0, 0.0, 360.0))
        assertEquals(10.0, wrap(370.0, 0.0, 360.0))
        assertEquals(0.3, wrap(1.3, 0.0, 1.0))
        assertEquals(2.0, wrap(5.0, 2.0, 3.0))
        assertEquals(1, wrapIndex(4, 3))
        assertEquals(2, wrapIndex(-1, 3))
        assertEquals(0, wrapIndex(5, 0))
    }

    @Test fun fractionAndValueLinear() {
        val r = NumberRange(10.0, 20.0)
        assertEquals(0.0, fractionOf(10.0, r))
        assertEquals(0.5, fractionOf(15.0, r))
        assertEquals(1.0, fractionOf(99.0, r))
        assertEquals(0.0, fractionOf(-99.0, r))
        assertEquals(17.5, valueAt(0.75, r))
        assertEquals(20.0, valueAt(2.0, r))
        assertEquals(0.0, fractionOf(5.0, NumberRange(3.0, 3.0)))
    }

    @Test fun fractionLog() {
        val r = NumberRange(1.0, 1000.0)
        assertEquals(1.0 / 3.0, fractionOf(10.0, r, NumberScale.Log), 1e-12)
        assertEquals(100.0, valueAt(2.0 / 3.0, r, NumberScale.Log), 1e-9)
        assertFailsWith<IllegalArgumentException> { fractionOf(1.0, NumberRange(0.0, 10.0), NumberScale.Log) }
    }

    @Test fun fractionCustomScale() {
        val sqrt = NumberScale.Custom(to = { kotlin.math.sqrt(it) }, from = { it * it })
        val r = NumberRange(0.0, 100.0)
        assertEquals(0.5, fractionOf(25.0, r, sqrt), 1e-12)
        assertEquals(25.0, valueAt(0.5, r, sqrt), 1e-9)
    }

    @Test fun scaledSteppingViaPosition() {
        val r = NumberRange(1.0, 1000.0)
        val positions = NumberRange(0.0, 1.0, 0.01)
        val f = fractionOf(10.0, r, NumberScale.Log)
        val next = stepBy(f, StepMove.Step(StepDirection.Up, StepSize.Normal), positions)
        assertTrue(valueAt(next, r, NumberScale.Log) > 10.0)
    }

    @Test fun maxOnGridHandlesFloats() {
        assertEquals(1.0, maxOnGrid(NumberRange(0.0, 1.0, 0.1)))
        assertEquals(0.9, maxOnGrid(NumberRange(0.0, 0.95, 0.1)))
    }
}
