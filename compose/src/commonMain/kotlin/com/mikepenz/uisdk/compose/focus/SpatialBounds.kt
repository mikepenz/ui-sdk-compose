package com.mikepenz.uisdk.compose.focus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.RovingMoveContext
import com.mikepenz.uisdk.core.focus.SpatialRect
import com.mikepenz.uisdk.core.focus.spatialTarget

/**
 * Measured item boxes for spatial arrow navigation (`spatialMove`): items report where they are on screen and
 * [move] picks the nearest item in the arrow's direction. Pass [move] to [rememberRovingFocus] as `move`.
 * Items that are not composed (no box) are not candidates.
 */
public class SpatialBounds<K : Any> internal constructor() {
    internal val rects = HashMap<K, Rect>()

    /** The box of [key] in window coordinates (pixels), or `null` while the item is not laid out. */
    public fun rectOf(key: K): SpatialRect? = rects[key]?.let { SpatialRect(it.left.toDouble(), it.top.toDouble(), it.right.toDouble(), it.bottom.toDouble()) }

    /** A roving `move` function that goes to the nearest measured item on screen in the arrow's direction. */
    public val move: (NavEvent, RovingMoveContext<K>) -> K? = { event, ctx ->
        val known = ctx.items.filter { it in rects }
        spatialTarget(known, ctx.from?.takeIf { it in rects }, event) { rectOf(it)!! }
    }
}

/** Remembers a [SpatialBounds] registry. */
@Composable
public fun <K : Any> rememberSpatialBounds(): SpatialBounds<K> = remember { SpatialBounds() }

/** Reports this item's box to [bounds] under [key]; it is forgotten when the item leaves the composition. */
@Composable
public fun <K : Any> Modifier.spatialItem(bounds: SpatialBounds<K>, key: K): Modifier {
    DisposableEffect(bounds, key) { onDispose { bounds.rects.remove(key) } }
    return onGloballyPositioned { bounds.rects[key] = it.boundsInRoot() }
}
