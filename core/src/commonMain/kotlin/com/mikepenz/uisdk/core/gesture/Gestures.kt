package com.mikepenz.uisdk.core.gesture

import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/** The [ChangeSource] a pointer of this kind reports. */
public fun PointerKind.toChangeSource(): ChangeSource = when (this) {
    PointerKind.Mouse -> ChangeSource.Mouse
    PointerKind.Touch -> ChangeSource.Touch
    PointerKind.Pen -> ChangeSource.Pen
}

/**
 * Reads how fast a pointer moved along one axis just before it let go (ui-sdk `createVelocityTracker`).
 * Make one tracker per axis, call [reset] at the start of each gesture and [add] a sample on every move.
 *
 * @param horizon how far back samples count, in ms before the newest. Defaults to 70.
 * @param staleAfter how old the newest sample can be, in ms, before the pointer counts as stopped and reads 0. Defaults to 40.
 * @param maxSpeed the fastest it reads, in units per ms either way. Defaults to 8.
 * @param capacity how many samples it keeps. Defaults to 20.
 */
public class VelocityTracker(
    private val horizon: Double = 70.0,
    private val staleAfter: Double = 40.0,
    private val maxSpeed: Double = 8.0,
    private val capacity: Int = 20,
) {
    private val times = ArrayList<Double>()
    private val positions = ArrayList<Double>()

    /** Adds a sample: the [position] along the axis at [time] (ms). A sample at or before the previous time is ignored. */
    public fun add(time: Double, position: Double) {
        if (times.isNotEmpty() && time <= times.last()) return
        times += time
        positions += position
        while (times.size > capacity) {
            times.removeAt(0)
            positions.removeAt(0)
        }
    }

    /** Forgets every sample so the next gesture starts fresh. */
    public fun reset() {
        times.clear()
        positions.clear()
    }

    /**
     * The speed at [time] in units per millisecond, positive when the position was growing, fitted through the samples
     * of the last [horizon] ms. Reads 0 when the newest sample is older than [staleAfter] or fewer than two samples count.
     */
    public fun velocity(time: Double): Double {
        if (times.size < 2) return 0.0
        val newest = times.last()
        if (time - newest > staleAfter) return 0.0
        val first = times.indexOfFirst { it >= newest - horizon }
        if (first < 0 || times.size - first < 2) return 0.0
        val n = (times.size - first).toDouble()
        var sumT = 0.0
        var sumP = 0.0
        for (i in first until times.size) {
            sumT += times[i] - newest
            sumP += positions[i]
        }
        val meanT = sumT / n
        val meanP = sumP / n
        var num = 0.0
        var den = 0.0
        for (i in first until times.size) {
            val dt = times[i] - newest - meanT
            num += dt * (positions[i] - meanP)
            den += dt * dt
        }
        if (den == 0.0) return 0.0
        return (num / den).coerceIn(-maxSpeed, maxSpeed)
    }
}

/** Creates a [VelocityTracker] (ui-sdk `createVelocityTracker`). */
public fun createVelocityTracker(
    horizon: Double = 70.0,
    staleAfter: Double = 40.0,
    maxSpeed: Double = 8.0,
    capacity: Int = 20,
): VelocityTracker = VelocityTracker(horizon, staleAfter, maxSpeed, capacity)

/**
 * How far something thrown at [velocity] (units per ms) travels before it stops, keeping [rate] of its speed after each
 * millisecond. A rate of 0.998 carries a release at 1 unit/ms 499 units; 0.99 carries it 99.
 */
public fun projectDistance(velocity: Double, rate: Double): Double {
    if (rate <= 0.0) return 0.0
    if (rate >= 1.0) return if (velocity == 0.0) 0.0 else sign(velocity) * Double.POSITIVE_INFINITY
    return velocity * rate / (1.0 - rate)
}

/** A damped spring measured from its target, with `t` in milliseconds since it was released. */
public class Spring internal constructor(
    private val omega: Double,
    private val zeta: Double,
    private val x0: Double,
    private val v0PerSecond: Double,
) {
    /** The distance from the target at [t] ms. */
    public fun position(t: Double): Double {
        val s = t / 1000.0
        return when {
            zeta < 1.0 -> {
                val wd = omega * sqrt(1 - zeta * zeta)
                val k = (v0PerSecond + zeta * omega * x0) / wd
                exp(-zeta * omega * s) * (x0 * cos(wd * s) + k * sin(wd * s))
            }
            zeta == 1.0 -> exp(-omega * s) * (x0 + (v0PerSecond + omega * x0) * s)
            else -> {
                val root = sqrt(zeta * zeta - 1)
                val r1 = -omega * (zeta - root)
                val r2 = -omega * (zeta + root)
                val c2 = (v0PerSecond - r1 * x0) / (r2 - r1)
                val c1 = x0 - c2
                c1 * exp(r1 * s) + c2 * exp(r2 * s)
            }
        }
    }

    /** The speed at [t] ms, in distance units per millisecond. */
    public fun velocity(t: Double): Double {
        val s = t / 1000.0
        val perSecond = when {
            zeta < 1.0 -> {
                val wd = omega * sqrt(1 - zeta * zeta)
                val k = (v0PerSecond + zeta * omega * x0) / wd
                val decay = exp(-zeta * omega * s)
                val inner = x0 * cos(wd * s) + k * sin(wd * s)
                val dInner = -x0 * wd * sin(wd * s) + k * wd * cos(wd * s)
                decay * (dInner - zeta * omega * inner)
            }
            zeta == 1.0 -> {
                val decay = exp(-omega * s)
                val a = v0PerSecond + omega * x0
                decay * (a - omega * (x0 + a * s))
            }
            else -> {
                val root = sqrt(zeta * zeta - 1)
                val r1 = -omega * (zeta - root)
                val r2 = -omega * (zeta + root)
                val c2 = (v0PerSecond - r1 * x0) / (r2 - r1)
                val c1 = x0 - c2
                c1 * r1 * exp(r1 * s) + c2 * r2 * exp(r2 * s)
            }
        }
        return perSecond / 1000.0
    }
}

/**
 * A spring that settles on its target (ui-sdk `solveSpring`).
 *
 * @param response seconds one swing would take without damping.
 * @param dampingRatio 1 settles without overshooting, lower values bounce.
 * @param displacement where it starts, as a distance from the target.
 * @param velocity how fast it is already going, in distance units per millisecond.
 */
public fun solveSpring(response: Double, dampingRatio: Double, displacement: Double, velocity: Double): Spring {
    require(response > 0.0) { "response must be positive" }
    require(dampingRatio > 0.0) { "dampingRatio must be positive" }
    return Spring(2 * PI / response, dampingRatio, displacement, velocity * 1000.0)
}

/**
 * How far a pull of [overshoot] past an edge shows. Approaches [dimension] and never reaches it; 0 or less gives 0.
 * [coefficient] sets how quickly it stiffens (0.55 by default).
 */
public fun rubberBand(overshoot: Double, dimension: Double, coefficient: Double = 0.55): Double {
    if (overshoot <= 0.0 || dimension <= 0.0) return 0.0
    return (1.0 - 1.0 / (overshoot * coefficient / dimension + 1.0)) * dimension
}

/**
 * The wedge from 0 to `count - 1` a stroke of ([dx], [dy]) points into, counting clockwise from the top with each wedge
 * centered on its direction, or -1 inside [deadZone] (default 18). [start] rotates the wedges, measured in turns.
 */
public fun sectorOf(dx: Double, dy: Double, count: Int, deadZone: Double = 18.0, start: Double = 0.0): Int {
    require(count > 0) { "count must be positive" }
    if (hypot(dx, dy) < deadZone) return -1
    val turns = atan2(dx, -dy) / (2 * PI)
    val shifted = turns - start + 0.5 / count
    val wrapped = shifted - floor(shifted)
    return (wrapped * count).toInt().coerceIn(0, count - 1)
}
