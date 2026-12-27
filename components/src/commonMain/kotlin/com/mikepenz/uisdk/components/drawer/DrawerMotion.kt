package com.mikepenz.uisdk.components.drawer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import com.mikepenz.uisdk.core.gesture.SheetPhysics
import com.mikepenz.uisdk.core.gesture.solveSpring
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs

/**
 * Moves the sheet of [drawer]: in and out with its open state, and to the snap point it should rest at. [onOpened] runs
 * at each opening, before the sheet is placed.
 */
@Composable
internal fun DrawerMotion(drawer: DrawerContext, onOpened: () -> Unit) {
    val handle = drawer.ctx.handle
    val opened by rememberUpdatedState(onOpened)
    LaunchedEffect(drawer) {
        snapshotFlow { handle.open }.collectLatest { open ->
            val velocity = if (open) 0.0 else drawer.closeVelocity
            drawer.closeVelocity = 0.0
            spring(drawer.entrance, { if (open) 1.0 else 0.0 }, velocity, drawer.physics, velocity != 0.0, ENTRANCE_REST) {
                drawer.entrance = it
            }
            if (!drawer.animated) handle.completeTransition()
        }
    }
    LaunchedEffect(drawer) {
        var wasOpen = false
        snapshotFlow { Triple(handle.open, drawer.snap.value, drawer.gestures) }.collectLatest { (open, _, _) ->
            if (open && !wasOpen) {
                drawer.dragClose = 0.0
                drawer.dragging = false
                drawer.moving = null
                drawer.settled = null
                drawer.releaseVelocity = 0.0
                drawer.closeVelocity = 0.0
                opened()
            }
            wasOpen = open
            // A gesture holds the sheet, or it is leaving as it is.
            if (drawer.dragging || !open) return@collectLatest
            if (drawer.awaitingClose) {
                // A controlled owner answers a frame or two later; go back when it kept the sheet open.
                repeat(2) { withFrameNanos { } }
                drawer.awaitingClose = false
                drawer.closeVelocity = 0.0
                if (!handle.open) return@collectLatest
            }
            val point = drawer.snap.value
            val from = drawer.moving ?: drawer.sizeOf(drawer.settled ?: point)
            val velocity = drawer.releaseVelocity
            drawer.releaseVelocity = 0.0
            drawer.moving = from
            drawer.settled = point
            val momentum = abs(velocity / drawer.density) >= drawer.physics.minFlingVelocity
            spring(from, { drawer.sizeOf(point) }, velocity, drawer.physics, momentum, PIXEL_REST) { drawer.moving = it }
            drawer.moving = null
        }
    }
}

/** How close to its target a spring counts as there: half a pixel, and the same of a sheet a few hundred pixels long. */
private const val PIXEL_REST = 0.5
private const val ENTRANCE_REST = 0.002

/** A spring is cut off here, whatever the physics say. */
private const val LONGEST_MS = 3_000.0

/**
 * Runs a spring of [physics] from [from] to [target] (read every frame, so a resize on the way still lands), handing each
 * position to [onValue]. [velocity] is per ms. Jumps when the system switched animations off.
 */
private suspend fun spring(
    from: Double,
    target: () -> Double,
    velocity: Double,
    physics: SheetPhysics,
    momentum: Boolean,
    rest: Double,
    onValue: (Double) -> Unit,
) {
    val scale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
    val start = from - target()
    if (scale > 0f && (abs(start) >= rest || abs(velocity) >= rest / 16)) {
        val damping = if (momentum) physics.momentumDampingRatio else physics.dampingRatio
        val spring = solveSpring(physics.response, damping, start, velocity)
        val began = withFrameNanos { it }
        while (true) {
            val time = (withFrameNanos { it } - began) / 1_000_000.0 / scale
            val away = spring.position(time)
            if (time >= LONGEST_MS || (abs(away) < rest && abs(spring.velocity(time)) < rest / 16)) break
            onValue(target() + away)
        }
    }
    onValue(target())
}
