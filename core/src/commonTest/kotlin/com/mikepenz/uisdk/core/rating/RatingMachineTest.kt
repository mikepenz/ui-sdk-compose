package com.mikepenz.uisdk.core.rating

import com.mikepenz.uisdk.core.change.ChangeDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RatingStateTest {
    private class Log {
        val changes = mutableListOf<Pair<Double?, RatingReason>>()
        var cancel = false
    }

    private fun rating(
        log: Log = Log(),
        max: Int = 5,
        step: Double = 1.0,
        initial: Double? = null,
        deselectable: Boolean = false,
        disabled: Boolean = false,
        readOnly: Boolean = false,
        loop: Boolean = false,
        preview: Boolean = true,
    ) = RatingMachine(
        max, step, initial, deselectable, disabled, readOnly, loop, preview,
        onValueChange = { v, d: ChangeDetails<RatingReason> ->
            log.changes += v to d.reason
            if (log.cancel) d.cancel()
        },
    )

    @Test fun scoresFollowStep() {
        assertEquals(listOf(1.0, 2.0, 3.0), rating(max = 3).scores)
        assertEquals(listOf(0.5, 1.0, 1.5, 2.0, 2.5, 3.0), rating(max = 3, step = 0.5).scores)
        assertEquals(10, rating(max = 5, step = 0.5).scores.size)
        assertEquals(0.7, rating(step = 0.1).scores[6])
        assertFailsWith<IllegalArgumentException> { RatingMachine(max = 0) }
        assertFailsWith<IllegalArgumentException> { RatingMachine(step = 0.0) }
        assertFailsWith<IllegalArgumentException> { RatingMachine(step = 1.5) }
    }

    @Test fun fillMathWholeAndPartial() {
        val r = rating(initial = 2.5, step = 0.5)
        val items = r.items
        assertEquals(listOf(1.0, 1.0, 0.5, 0.0, 0.0), items.map { it.fill })
        assertTrue(items[0].filled)
        assertTrue(items[2].partial)
        assertFalse(items[2].filled)
        assertFalse(items[3].partial)
        assertEquals(listOf(false, false, true, false, false), items.map { it.checked })
    }

    @Test fun readOnlyShowsFractionalAverage() {
        val r = rating(initial = 4.2, readOnly = true)
        assertEquals(0.2, r.items[4].fill, 1e-9)
        assertEquals(1.0, r.items[3].fill)
        assertEquals("Rated 4.2 out of 5", r.valueLabel { v, m -> "Rated $v out of $m" })
        assertTrue(r.items[4].checked)
        assertFalse(r.select(3.0))
        assertTrue(r.onKey(RatingKey.ArrowRight))
        assertEquals(4.2, r.value)
    }

    @Test fun defaultLabels() {
        assertEquals("1 star", defaultRatingLabel(1.0, 5))
        assertEquals("3 stars", defaultRatingLabel(3.0, 5))
        assertEquals("2.5 stars", defaultRatingLabel(2.5, 5))
        assertEquals("3 stars", rating(initial = 3.0).valueLabel())
        assertNull(rating().valueLabel())
    }

    @Test fun scoreAtPointerPosition() {
        val whole = rating()
        assertEquals(1.0, whole.scoreAt(0, 0.1))
        assertEquals(1.0, whole.scoreAt(0, 0.9))
        assertEquals(3.0, whole.scoreAt(2, 0.5))
        val half = rating(step = 0.5)
        assertEquals(0.5, half.scoreAt(0, 0.3))
        assertEquals(0.5, half.scoreAt(0, 0.5), "the boundary belongs to the first half")
        assertEquals(1.0, half.scoreAt(0, 0.51))
        assertEquals(2.5, half.scoreAt(2, 0.4))
        assertEquals(3.0, half.scoreAt(2, 0.51))
        assertEquals(5.0, half.scoreAt(4, 1.0))
        assertEquals(0.5, half.scoreAt(0, 0.0), "never below the first score")
    }

    @Test fun pressSelectsAndReportsReason() {
        val log = Log()
        val r = rating(log)
        assertTrue(r.select(3.0))
        assertEquals(3.0, r.value)
        assertEquals(listOf<Pair<Double?, RatingReason>>(3.0 to RatingReason.ItemPress), log.changes)
        assertFalse(r.select(3.0), "same score, not deselectable")
        assertFalse(r.select(2.5), "no such score")
        assertFalse(r.select(9.0))
    }

    @Test fun deselectableClearsCheckedStarOnly() {
        val r = rating(initial = 3.0, deselectable = true)
        assertTrue(r.select(2.0))
        assertEquals(2.0, r.value)
        assertTrue(r.select(2.0))
        assertNull(r.value)
        assertTrue(r.items.none { it.checked })
    }

    @Test fun hoverPreviewHighlightsUntilLeave() {
        val r = rating(initial = 2.0, step = 0.5)
        r.hover(3, 0.4)
        assertEquals(3.5, r.highlighted)
        assertEquals(3.5, r.displayValue)
        assertEquals(listOf(true, true, true, true, false), r.items.map { it.highlighted })
        assertEquals(0.5, r.items[3].fill)
        assertEquals(2.0, r.value)
        r.leave()
        assertNull(r.highlighted)
        assertEquals(2.0, r.displayValue)
        assertTrue(r.items.none { it.highlighted })
    }

    @Test fun previewCanBeDisabledAndTouchHasNone() {
        val off = rating(initial = 2.0, preview = false)
        off.hover(4, 0.5)
        assertEquals(2.0, off.displayValue)
        val touch = rating(initial = 2.0)
        touch.hover(4, 0.5, touch = true)
        assertNull(touch.highlighted)
        val dis = rating(disabled = true)
        dis.hover(1, 0.5)
        assertNull(dis.highlighted)
    }

    @Test fun arrowKeysMoveAndCheck() {
        val log = Log()
        val r = rating(log, initial = 3.0)
        assertTrue(r.onKey(RatingKey.ArrowRight))
        assertEquals(4.0, r.value)
        assertTrue(r.onKey(RatingKey.ArrowUp))
        assertEquals(5.0, r.value)
        r.onKey(RatingKey.ArrowRight)
        assertEquals(5.0, r.value, "stops at the end")
        r.onKey(RatingKey.ArrowLeft)
        r.onKey(RatingKey.ArrowDown)
        assertEquals(3.0, r.value)
        assertEquals(RatingReason.ListNavigation, log.changes.last().second)
        assertEquals(4, log.changes.size)
    }

    @Test fun arrowKeysWithHalfSteps() {
        val r = rating(initial = 2.0, step = 0.5)
        r.onKey(RatingKey.ArrowRight)
        assertEquals(2.5, r.value)
        r.onKey(RatingKey.ArrowLeft)
        r.onKey(RatingKey.ArrowLeft)
        assertEquals(1.5, r.value)
    }

    @Test fun loopWraps() {
        val r = rating(initial = 5.0, loop = true)
        r.onKey(RatingKey.ArrowRight)
        assertEquals(1.0, r.value)
        r.onKey(RatingKey.ArrowLeft)
        assertEquals(5.0, r.value)
    }

    @Test fun arrowFromEmptyStartsFromFirstFocusedStar() {
        val r = rating()
        assertEquals(1.0, r.focusedScore)
        r.onKey(RatingKey.ArrowRight)
        assertEquals(2.0, r.value, "radio semantics: focus was on the first star")
        val atStart = rating()
        atStart.onKey(RatingKey.ArrowLeft)
        assertNull(atStart.value, "stops at the start")
    }

    @Test fun homeEnd() {
        val r = rating(initial = 3.0)
        r.onKey(RatingKey.Home)
        assertEquals(1.0, r.value)
        r.onKey(RatingKey.End)
        assertEquals(5.0, r.value)
    }

    @Test fun spaceChecksFocusedAndClearsWhenDeselectable() {
        val r = rating(deselectable = true)
        r.focus(4.0)
        assertTrue(r.onKey(RatingKey.Space))
        assertEquals(4.0, r.value)
        assertTrue(r.onKey(RatingKey.Space))
        assertNull(r.value)
        val plain = rating(initial = 4.0)
        plain.onKey(RatingKey.Space)
        assertEquals(4.0, plain.value)
    }

    @Test fun tabLandingFocusFollowsCheckedStar() {
        assertEquals(3.0, rating(initial = 3.0).focusedScore)
        assertEquals(2.5, rating(initial = 2.4, step = 0.5, readOnly = true).focusedScore)
    }

    @Test fun controllerSetValueRejectsUnshowableScores() {
        val log = Log()
        val r = rating(log, step = 0.5)
        assertTrue(r.setValue(2.5))
        assertFalse(r.setValue(2.3))
        assertFalse(r.setValue(6.0))
        assertFalse(r.setValue(2.5), "unchanged")
        assertTrue(r.setValue(null))
        assertEquals(RatingReason.Imperative, log.changes.last().second)
    }

    @Test fun disabledAndReadOnlyIgnoreChanges() {
        for (r in listOf(rating(disabled = true, initial = 2.0), rating(readOnly = true, initial = 2.0))) {
            assertFalse(r.select(4.0))
            assertTrue(r.onKey(RatingKey.ArrowRight), "key consumed")
            assertFalse(r.setValue(4.0))
            assertFalse(r.reset(1.0))
            assertEquals(2.0, r.value)
        }
    }

    @Test fun cancelKeepsScore() {
        val log = Log().also { it.cancel = true }
        val r = rating(log, initial = 2.0)
        assertFalse(r.select(4.0))
        r.onKey(RatingKey.ArrowRight)
        assertEquals(2.0, r.value)
    }

    @Test fun resetRestoreAndSync() {
        val log = Log()
        val r = rating(log)
        r.reset(3.0)
        r.restore(4.0)
        assertEquals(listOf(RatingReason.Reset, RatingReason.Restore), log.changes.map { it.second })
        r.syncValue(1.0)
        assertEquals(1.0, r.value)
        assertEquals(2, log.changes.size)
        r.syncValue(99.0)
        assertEquals(5.0, r.value)
        r.syncValue(null)
        assertNull(r.value)
    }
}
