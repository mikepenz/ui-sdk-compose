package com.mikepenz.uisdk.core.gesture

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GesturesTest {
    @Test
    fun velocityOfSteadyMovement() {
        val t = createVelocityTracker()
        for (i in 0..5) t.add(i * 10.0, i * 5.0) // 0.5 px/ms
        assertEquals(0.5, t.velocity(50.0), 1e-9)
    }

    @Test
    fun velocityIsZeroWhenPointerStoppedBeforeRelease() {
        val t = createVelocityTracker()
        for (i in 0..5) t.add(i * 10.0, i * 5.0)
        assertEquals(0.0, t.velocity(50.0 + 41.0))
        assertTrue(t.velocity(50.0 + 40.0) != 0.0)
    }

    @Test
    fun velocityNeedsTwoSamplesAndResetForgets() {
        val t = VelocityTracker()
        assertEquals(0.0, t.velocity(0.0))
        t.add(0.0, 0.0)
        assertEquals(0.0, t.velocity(1.0))
        t.add(10.0, 10.0)
        assertEquals(1.0, t.velocity(10.0), 1e-9)
        t.reset()
        assertEquals(0.0, t.velocity(10.0))
    }

    @Test
    fun velocityIgnoresOldAndDuplicateTimesAndCapsSpeed() {
        val t = VelocityTracker(maxSpeed = 2.0)
        t.add(10.0, 0.0)
        t.add(10.0, 999.0)
        t.add(5.0, 999.0)
        t.add(20.0, 100.0)
        assertEquals(2.0, t.velocity(20.0))
    }

    @Test
    fun velocityOnlyUsesTheHorizon() {
        val t = VelocityTracker(horizon = 70.0)
        t.add(0.0, 0.0)
        t.add(10.0, 1000.0) // wild old sample, outside the 70ms horizon of the newest
        t.add(100.0, 1000.0)
        t.add(110.0, 1010.0)
        t.add(120.0, 1020.0)
        assertEquals(1.0, t.velocity(120.0), 1e-9)
    }

    @Test
    fun velocityIsNegativeWhenMovingBackward() {
        val t = VelocityTracker()
        t.add(0.0, 100.0)
        t.add(10.0, 90.0)
        assertEquals(-1.0, t.velocity(10.0), 1e-9)
    }

    @Test
    fun projectDistanceMatchesTheDocumentedRates() {
        assertEquals(499.0, projectDistance(1.0, 0.998), 1e-6)
        assertEquals(99.0, projectDistance(1.0, 0.99), 1e-6)
        assertEquals(-499.0, projectDistance(-1.0, 0.998), 1e-6)
        assertEquals(0.0, projectDistance(1.0, 0.0))
        assertEquals(Double.POSITIVE_INFINITY, projectDistance(1.0, 1.0))
    }

    @Test
    fun springStartsAtDisplacementAndSettlesAtTarget() {
        val s = solveSpring(0.4, 0.8, 100.0, 0.0)
        assertEquals(100.0, s.position(0.0), 1e-9)
        assertTrue(abs(s.position(3000.0)) < 0.01)
        assertTrue(abs(s.velocity(3000.0)) < 0.001)
    }

    @Test
    fun underdampedSpringOvershootsAndCriticalDoesNot() {
        val bouncy = solveSpring(0.4, 0.3, 100.0, 0.0)
        assertTrue((0..2000 step 5).any { bouncy.position(it.toDouble()) < -1.0 })
        val critical = solveSpring(0.4, 1.0, 100.0, 0.0)
        assertTrue((0..2000 step 5).all { critical.position(it.toDouble()) >= -1e-9 })
        val over = solveSpring(0.4, 2.0, 100.0, 0.0)
        assertTrue((0..2000 step 5).all { over.position(it.toDouble()) >= -1e-9 })
    }

    @Test
    fun springVelocityIsTheDerivativeOfPosition() {
        for (zeta in listOf(0.5, 1.0, 1.7)) {
            val s = solveSpring(0.5, zeta, 40.0, -0.1)
            for (t in listOf(10.0, 100.0, 333.0)) {
                val numeric = (s.position(t + 0.01) - s.position(t - 0.01)) / 0.02
                assertEquals(numeric, s.velocity(t), 1e-4, "zeta=$zeta t=$t")
            }
            assertEquals(-0.1, s.velocity(0.0), 1e-9)
        }
    }

    @Test
    fun releaseVelocityCarriesIntoTheSpring() {
        val s = solveSpring(0.4, 1.0, 0.0, 0.5)
        assertTrue(s.position(50.0) > 0.0)
    }

    @Test
    fun rubberBandResistsAndApproachesTheDimension() {
        assertEquals(0.0, rubberBand(0.0, 100.0))
        assertEquals(0.0, rubberBand(-5.0, 100.0))
        val a = rubberBand(50.0, 100.0)
        val b = rubberBand(500.0, 100.0)
        assertTrue(a in 0.0..50.0)
        assertTrue(b > a && b < 100.0)
        assertTrue(rubberBand(50.0, 40.0) < rubberBand(50.0, 400.0))
        assertTrue(rubberBand(50.0, 100.0, 0.2) < rubberBand(50.0, 100.0, 0.9))
    }

    @Test
    fun sectorsCountClockwiseFromTop() {
        assertEquals(0, sectorOf(0.0, -50.0, 4))
        assertEquals(1, sectorOf(50.0, 0.0, 4))
        assertEquals(2, sectorOf(0.0, 50.0, 4))
        assertEquals(3, sectorOf(-50.0, 0.0, 4))
        assertEquals(0, sectorOf(-5.0, -50.0, 4))
        assertEquals(1, sectorOf(40.0, -30.0, 4))
    }

    @Test
    fun deadZoneAndStartRotation() {
        assertEquals(-1, sectorOf(5.0, 5.0, 4))
        assertEquals(0, sectorOf(0.0, -18.0, 4))
        assertEquals(-1, sectorOf(0.0, -24.0, 4, deadZone = 30.0))
        // six wedges, rotated by half a wedge: wedge 0 is centered at 30 degrees clockwise from top
        assertEquals(0, sectorOf(0.0, -50.0, 6, deadZone = 24.0, start = 1.0 / 12))
        assertEquals(5, sectorOf(-20.0, -50.0, 6, deadZone = 24.0, start = 1.0 / 12))
        assertEquals(0, sectorOf(0.0, -50.0, 6))
        assertEquals(3, sectorOf(0.0, 50.0, 6))
    }
}
