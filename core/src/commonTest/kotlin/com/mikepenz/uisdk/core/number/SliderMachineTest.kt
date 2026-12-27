package com.mikepenz.uisdk.core.number

import com.mikepenz.uisdk.core.change.ChangeDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SliderStateTest {
    private class Log {
        val changes = mutableListOf<Triple<List<Double>, Int, SliderReason>>()
        val commits = mutableListOf<List<Double>>()
        var cancel = false
    }

    private fun slider(
        values: List<Double>,
        log: Log = Log(),
        range: NumberRange = NumberRange(0.0, 100.0, 1.0),
        gap: Int = 0,
        reverse: Boolean = false,
        scale: NumberScale = NumberScale.Linear,
        layout: StepLayout = StepLayout.Ltr,
        disabled: Boolean = false,
    ) = SliderMachine(
        range, values, gap, reverse, scale, layout, disabled,
        onValueChange = { v, t, d: ChangeDetails<SliderReason> ->
            log.changes += Triple(v, t, d.reason)
            if (log.cancel) d.cancel()
        },
        onValueCommit = { v, _ -> log.commits += v },
    )

    @Test fun initialValuesAreSnappedSortedAndGapped() {
        assertEquals(listOf(10.0, 20.0), slider(listOf(20.0, 10.0)).values)
        assertEquals(listOf(10.0, 15.0), slider(listOf(10.0, 11.0), gap = 5).values)
        assertEquals(listOf(100.0), slider(listOf(250.0)).values)
        assertEquals(listOf(0.0, 100.0), slider(listOf(-5.0, 500.0)).values)
        assertFailsWith<IllegalArgumentException> { slider(emptyList()) }
    }

    @Test fun fractionMappingLinearAndReverse() {
        val s = slider(listOf(25.0))
        assertEquals(0.25, s.fraction(0))
        assertEquals(25.0, s.percent(0))
        assertEquals(40.0, s.valueForFraction(0.4))
        val r = slider(listOf(25.0), reverse = true)
        assertEquals(0.75, r.fraction(0))
        assertEquals(60.0, r.valueForFraction(0.4))
    }

    @Test fun logScaleFractions() {
        val s = slider(listOf(10.0), range = NumberRange(1.0, 1000.0, 1.0), scale = NumberScale.Log)
        assertEquals(1.0 / 3.0, s.fraction(0), 1e-12)
        assertEquals(100.0, s.valueForFraction(2.0 / 3.0), 1e-9)
    }

    @Test fun indicatorGeometry() {
        val single = slider(listOf(30.0))
        assertEquals(0.0, single.indicatorStart)
        assertEquals(0.3, single.indicatorEnd)
        val rev = slider(listOf(30.0), reverse = true)
        assertEquals(0.7, rev.indicatorStart)
        assertEquals(1.0, rev.indicatorEnd)
        val range = slider(listOf(20.0, 80.0))
        assertEquals(0.2, range.indicatorStart)
        assertEquals(0.8, range.indicatorEnd)
        val rr = slider(listOf(20.0, 80.0), reverse = true)
        assertEquals(0.2, rr.indicatorStart)
        assertEquals(0.8, rr.indicatorEnd)
    }

    @Test fun trackPressMovesNearestThumb() {
        val log = Log()
        val s = slider(listOf(20.0, 80.0), log)
        assertEquals(0, s.pressAt(0.3))
        assertEquals(listOf(30.0, 80.0), s.values)
        assertTrue(s.dragging)
        assertEquals(SliderReason.TrackPress, log.changes.single().third)
        assertEquals(1, s.pressAt(0.9))
        assertEquals(listOf(30.0, 90.0), s.values)
    }

    @Test fun stackedThumbsPickSideOfPress() {
        val s = slider(listOf(50.0, 50.0))
        assertEquals(0, s.nearestThumb(0.1))
        assertEquals(1, s.nearestThumb(0.9))
    }

    @Test fun dragEndCommitsAndEscapeRestores() {
        val log = Log()
        val s = slider(listOf(10.0), log)
        s.startDrag(0)
        assertTrue(s.dragTo(0.6))
        assertEquals(listOf(60.0), s.values)
        assertEquals(SliderReason.Drag, log.changes.last().third)
        s.endDrag()
        assertFalse(s.dragging)
        assertEquals(listOf(listOf(60.0)), log.commits)

        s.startDrag(0)
        s.dragTo(0.9)
        assertTrue(s.cancelDrag())
        assertEquals(listOf(60.0), s.values)
        assertFalse(s.dragging)
        assertEquals(1, log.commits.size, "cancel does not commit")
        assertFalse(s.dragTo(0.5), "not dragging")
    }

    @Test fun thumbsStopAtNeighbours() {
        val s = slider(listOf(20.0, 40.0))
        s.startDrag(0)
        s.dragTo(0.9)
        assertEquals(listOf(40.0, 40.0), s.values)
        s.endDrag()
        s.startDrag(1)
        s.dragTo(0.0)
        assertEquals(listOf(40.0, 40.0), s.values)
    }

    @Test fun minStepsBetweenThumbs() {
        val s = slider(listOf(20.0, 40.0), gap = 5)
        assertEquals(35.0, s.upperBound(0))
        assertEquals(25.0, s.lowerBound(1))
        s.setThumb(0, 90.0)
        assertEquals(listOf(35.0, 40.0), s.values)
        s.setThumb(1, 0.0)
        assertEquals(listOf(35.0, 40.0), s.values)
        assertEquals(5.0, s.minGap)
    }

    @Test fun keyboardRules() {
        val log = Log()
        val s = slider(listOf(50.0), log)
        assertTrue(s.onKey(0, StepKeyEvent(StepKey.ArrowRight)))
        assertEquals(51.0, s.values[0])
        assertTrue(s.onKey(0, StepKeyEvent(StepKey.ArrowDown)))
        assertEquals(50.0, s.values[0])
        assertTrue(s.onKey(0, StepKeyEvent(StepKey.PageUp)))
        assertEquals(60.0, s.values[0])
        assertTrue(s.onKey(0, StepKeyEvent(StepKey.ArrowLeft, shift = true)))
        assertEquals(50.0, s.values[0])
        assertTrue(s.onKey(0, StepKeyEvent(StepKey.Home)))
        assertEquals(0.0, s.values[0])
        assertTrue(s.onKey(0, StepKeyEvent(StepKey.End)))
        assertEquals(100.0, s.values[0])
        assertEquals(SliderReason.StepKey, log.changes.last().third)
        assertEquals(6, log.commits.size)
    }

    @Test fun rtlReversesHorizontalKeys() {
        val s = slider(listOf(50.0), layout = StepLayout.Rtl)
        s.onKey(0, StepKeyEvent(StepKey.ArrowRight))
        assertEquals(49.0, s.values[0])
        s.onKey(0, StepKeyEvent(StepKey.ArrowUp))
        assertEquals(50.0, s.values[0])
    }

    @Test fun homeEndRespectNeighbours() {
        val s = slider(listOf(20.0, 40.0, 80.0), gap = 2)
        s.onKey(1, StepKeyEvent(StepKey.Home))
        assertEquals(22.0, s.values[1])
        s.onKey(1, StepKeyEvent(StepKey.End))
        assertEquals(78.0, s.values[1])
        s.onKey(2, StepKeyEvent(StepKey.End))
        assertEquals(100.0, s.values[2])
    }

    @Test fun cancelAndDisabled() {
        val log = Log().also { it.cancel = true }
        val s = slider(listOf(50.0), log)
        assertFalse(s.setThumb(0, 70.0))
        assertEquals(listOf(50.0), s.values)
        val d = slider(listOf(50.0), disabled = true)
        assertTrue(d.onKey(0, StepKeyEvent(StepKey.ArrowUp)))
        assertEquals(listOf(50.0), d.values)
        d.pressAt(0.9)
        assertEquals(listOf(50.0), d.values)
        assertFalse(d.dragging)
    }

    @Test fun setValuesResetRestoreAdjust() {
        val log = Log()
        val s = slider(listOf(10.0, 20.0), log)
        assertTrue(s.setValues(listOf(30.0, 5.0)))
        assertEquals(listOf(5.0, 30.0), s.values)
        assertFalse(s.setValues(listOf(1.0)), "size mismatch")
        assertTrue(s.reset(listOf(0.0, 1.0)))
        assertTrue(s.restore(listOf(2.0, 3.0)))
        assertTrue(s.adjust(1, 2))
        assertEquals(listOf(2.0, 5.0), s.values)
        assertEquals(
            listOf(SliderReason.Imperative, SliderReason.Reset, SliderReason.Restore, SliderReason.AccessibilityAdjust),
            log.changes.map { it.third },
        )
    }

    @Test fun syncValuesDoesNotCallBack() {
        val log = Log()
        val s = slider(listOf(1.0), log)
        s.syncValues(listOf(9.0))
        assertEquals(listOf(9.0), s.values)
        assertTrue(log.changes.isEmpty())
    }

    @Test fun valueTextUsesEnDashForRanges() {
        assertEquals("20 \u2013 80", slider(listOf(20.0, 80.0)).valueText())
        assertEquals("5", slider(listOf(5.0)).valueText())
    }

    @Test fun thumbPositionAlignment() {
        assertEquals(50.0, thumbPosition(0.5, 100.0, 20.0))
        assertEquals(0.0, thumbPosition(0.0, 100.0, 20.0))
        assertEquals(10.0, thumbPosition(0.0, 100.0, 20.0, ThumbAlignment.Edge))
        assertEquals(90.0, thumbPosition(1.0, 100.0, 20.0, ThumbAlignment.Edge))
        assertEquals(0.5, fractionAtPosition(50.0, 100.0, 20.0, ThumbAlignment.Edge))
        assertEquals(0.0, fractionAtPosition(5.0, 100.0, 20.0, ThumbAlignment.Edge))
        assertEquals(1.0, fractionAtPosition(500.0, 100.0, 20.0))
        assertEquals(0.0, fractionAtPosition(5.0, 10.0, 20.0, ThumbAlignment.Edge))
    }

    @Test fun snapPointsApplyToThumbs() {
        val r = NumberRange(0.0, 100.0, 1.0, snap = SnapPoints(listOf(50.0), 2.0))
        val s = slider(listOf(10.0), range = r)
        s.setThumb(0, 51.5)
        assertEquals(50.0, s.values[0])
    }
}
