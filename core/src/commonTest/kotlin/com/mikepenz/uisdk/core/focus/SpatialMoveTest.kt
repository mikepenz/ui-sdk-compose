package com.mikepenz.uisdk.core.focus

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SpatialMoveTest {
    private fun box(x: Double, y: Double, w: Double = 10.0, h: Double = 10.0) = SpatialRect(x, y, x + w, y + h)

    private val rects = mapOf(
        "tl" to box(0.0, 0.0), "tr" to box(100.0, 0.0),
        "bl" to box(0.0, 100.0), "br" to box(100.0, 100.0),
        "far" to box(300.0, 5.0),
    )

    @Test fun picksNearestInEachDirection() {
        val from = rects.getValue("tl")
        val others = rects.filterKeys { it != "tl" }.map { SpatialCandidate(it.key, it.value) }
        assertEquals("tr", nearestInDirection(from, others, SpatialDirection.Right))
        assertEquals("bl", nearestInDirection(from, others, SpatialDirection.Down))
        assertNull(nearestInDirection(from, others, SpatialDirection.Left))
        assertNull(nearestInDirection(from, others, SpatialDirection.Up))
    }

    @Test fun coneBeatsCloserSideItem() {
        val from = box(0.0, 0.0)
        val straight = SpatialCandidate("straight", box(200.0, 0.0))
        val side = SpatialCandidate("side", box(20.0, 60.0)) // closer along-axis but far outside the 45 degree cone
        assertEquals("straight", nearestInDirection(from, listOf(side, straight), SpatialDirection.Right))
    }

    @Test fun sidewaysDistanceCountsDouble() {
        val from = box(0.0, 0.0)
        val a = SpatialCandidate("a", box(100.0, 0.0)) // cost 100
        val b = SpatialCandidate("b", box(60.0, 40.0)) // in cone, cost 60 + 80 = 140
        assertEquals("a", nearestInDirection(from, listOf(b, a), SpatialDirection.Right))
    }

    @Test fun outsideConeStillReachableWhenNothingElse() {
        val from = box(0.0, 0.0)
        val c = SpatialCandidate("c", box(10.0, 100.0))
        assertEquals("c", nearestInDirection(from, listOf(c), SpatialDirection.Right))
    }

    @Test fun pointsCompareCenters() {
        val origin = SpatialRect(0.0, 0.0, 0.0, 0.0)
        val c = listOf(SpatialCandidate("a", SpatialRect(5.0, 0.0, 5.0, 0.0)), SpatialCandidate("b", SpatialRect(3.0, 0.0, 3.0, 0.0)))
        assertEquals("b", nearestInDirection(origin, c, SpatialDirection.Right))
    }

    @Test fun tiesGoToTheEarliestCandidate() {
        val from = box(0.0, 0.0)
        val a = SpatialCandidate("a", box(50.0, 0.0))
        val b = SpatialCandidate("b", box(50.0, 0.0))
        assertEquals("a", nearestInDirection(from, listOf(a, b), SpatialDirection.Right))
    }

    @Test fun spatialMoveIsARovingMove() {
        val keys = rects.keys.toList()
        val move = spatialMove<String> { rects.getValue(it) }
        val ctx = RovingMoveContext("tl", keys, rtl = false)
        assertEquals("tr", move(Right, ctx))
        assertEquals("bl", move(Down, ctx))
        assertNull(move(Left, ctx))
        assertEquals(keys.first(), move(Home, ctx))
        assertEquals(keys.last(), move(End, ctx))
        assertNull(move(key(NavKey.ArrowRight, ctrl = true), ctx))
        assertNull(move(key(NavKey.ArrowRight, alt = true), ctx))
        assertNull(move(key(NavKey.Enter), ctx))
    }

    @Test fun leftRightFollowTheScreenEvenInRtl() {
        val move = spatialMove<String> { rects.getValue(it) }
        val ctx = RovingMoveContext("tl", rects.keys.toList(), rtl = true)
        assertEquals("tr", move(Right, ctx))
        assertNull(move(Left, ctx))
    }

    @Test fun worksInsideRovingFocus() {
        val r = createRovingFocus({ rects.keys.toList() }, move = spatialMove { rects.getValue(it) }, initial = "tl")
        assertEquals("br", r.keydown(Down, from = "tr")?.key)
        assertEquals("tr", r.keydown(Right, from = "tl")?.key)
        assertEquals("far", r.keydown(Right, from = "tr")?.key)
        assertNull(r.keydown(Up, from = "tl"))
    }

    @Test fun rectHelpers() {
        val r = SpatialRect(0.0, 0.0, 10.0, 20.0)
        assertEquals(5.0, r.centerX)
        assertEquals(10.0, r.centerY)
        assertEquals(true, r.intersects(SpatialRect(10.0, 20.0, 30.0, 30.0)))
        assertEquals(false, r.intersects(SpatialRect(11.0, 0.0, 30.0, 30.0)))
    }

    @Test fun navEventHelpers() {
        assertEquals("a", ch('a').character)
        assertEquals("", Down.character)
        assertEquals(true, ch('A').isChar('a'))
        assertEquals(true, ch('a', ctrl = true).primary)
        assertEquals(false, ch('a', ctrl = true).isTypedCharacter)
        assertEquals(true, ch('a', shift = true).isTypedCharacter)
        assertEquals(true, Down.isArrow)
        assertEquals("\uD83D\uDE00", NavEvent(NavKey.Character, 0x1F600).character)
    }
}
