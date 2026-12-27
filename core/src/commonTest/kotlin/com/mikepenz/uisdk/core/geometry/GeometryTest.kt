package com.mikepenz.uisdk.core.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GeometryTest {
    private val r = Rect(10.0, 20.0, 110.0, 70.0)

    @Test
    fun rectBasics() {
        assertEquals(100.0, r.width)
        assertEquals(50.0, r.height)
        assertEquals(Point(60.0, 45.0), r.center)
        assertEquals(Size(100.0, 50.0), r.size)
        assertFalse(r.isEmpty)
        assertTrue(Rect.Zero.isEmpty)
    }

    @Test
    fun containsIncludesTopLeftExcludesBottomRight() {
        assertTrue(r.contains(10.0, 20.0))
        assertFalse(r.contains(110.0, 20.0))
        assertFalse(r.contains(Point(50.0, 70.0)))
        assertTrue(r.contains(Point(50.0, 69.9)))
    }

    @Test
    fun intersectionAndTranslation() {
        val other = Rect(100.0, 60.0, 200.0, 200.0)
        assertTrue(r.intersects(other))
        assertEquals(Rect(100.0, 60.0, 110.0, 70.0), r.intersect(other))
        assertFalse(r.intersects(Rect(110.0, 20.0, 200.0, 70.0)))
        assertTrue(r.intersect(Rect(500.0, 500.0, 600.0, 600.0)).isEmpty)
        assertEquals(Rect(15.0, 25.0, 115.0, 75.0), r.translate(5.0, 5.0))
    }

    @Test
    fun insetsDeflateAndInflate() {
        assertEquals(Rect(12.0, 22.0, 108.0, 68.0), r.deflate(Insets.all(2.0)))
        assertEquals(Rect(8.0, 18.0, 112.0, 72.0), r.inflate(Insets.all(2.0)))
        assertEquals(6.0, Insets(1.0, 2.0, 5.0, 4.0).horizontal)
        assertEquals(6.0, Insets(1.0, 2.0, 5.0, 4.0).vertical)
    }

    @Test
    fun distanceToPoint() {
        assertEquals(0.0, r.distanceTo(Point(50.0, 40.0)))
        assertEquals(10.0, r.distanceTo(Point(0.0, 40.0)))
        assertEquals(5.0, r.distanceTo(Point(113.0, 74.0)))
    }

    @Test
    fun pointArithmetic() {
        assertEquals(Point(4.0, 6.0), Point(1.0, 2.0) + Point(3.0, 4.0))
        assertEquals(Point(2.0, 2.0), Point(3.0, 4.0) - Point(1.0, 2.0))
        assertEquals(5.0, Point(0.0, 0.0).distanceTo(Point(3.0, 4.0)))
        assertEquals(Rect(5.0, 5.0, 5.0, 5.0), Rect.ofPoint(Point(5.0, 5.0)))
        assertEquals(Rect(1.0, 2.0, 4.0, 6.0), Rect.fromLTWH(1.0, 2.0, 3.0, 4.0))
    }

    @Test
    fun clampAndFormat() {
        assertEquals(5.0, clampTo(9.0, 0.0, 5.0))
        assertEquals(0.0, clampTo(-1.0, 0.0, 5.0))
        assertEquals(3.0, clampTo(1.0, 3.0, 2.0))
        assertEquals("12", formatNumber(12.0))
        assertEquals("12.35", formatNumber(12.346))
        assertEquals("-4", formatNumber(-4.0))
    }
}
