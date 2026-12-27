package com.mikepenz.uisdk.components.menu

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.PI
import kotlin.math.atan2

/**
 * Hover intent for submenus: whether a pointer that moved from [from] to [to] is heading toward [target] (the open
 * submenu), so that passing over other items of the parent menu on the way there does not switch away from it.
 *
 * The pointer is heading toward the target when it ended inside it, or when the direction of the move lies within the
 * angular span the target covers as seen from [from]. A move that stays in place, or when [from] is inside the
 * target, never counts as "heading toward" unless it ended inside.
 */
public fun isHeadingToward(from: Offset, to: Offset, target: Rect): Boolean {
    if (target.contains(to)) return true
    if (from == to || target.contains(from)) return false
    val corners = listOf(target.topLeft, target.topRight, target.bottomLeft, target.bottomRight)
    val center = Offset((target.left + target.right) / 2f, (target.top + target.bottom) / 2f)
    val reference = atan2((center.y - from.y).toDouble(), (center.x - from.x).toDouble())
    val relative = corners.map { normalize(atan2((it.y - from.y).toDouble(), (it.x - from.x).toDouble()) - reference) }
    val move = normalize(atan2((to.y - from.y).toDouble(), (to.x - from.x).toDouble()) - reference)
    return move >= relative.min() && move <= relative.max()
}

private fun normalize(angle: Double): Double {
    var a = angle
    while (a > PI) a -= 2 * PI
    while (a <= -PI) a += 2 * PI
    return a
}
