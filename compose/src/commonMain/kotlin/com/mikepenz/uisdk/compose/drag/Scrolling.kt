package com.mikepenz.uisdk.compose.drag

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.mikepenz.uisdk.core.drag.AutoScroll
import com.mikepenz.uisdk.core.drag.AutoScrollOptions
import com.mikepenz.uisdk.core.drag.Scroller
import com.mikepenz.uisdk.core.drag.createAutoScroll
import com.mikepenz.uisdk.core.geometry.Point

/**
 * A scrolling container the drag behaviors can auto-scroll near its edges: its [bounds] (root coordinates) and the
 * [ScrollableState] (a `LazyListState`, `LazyGridState`, `ScrollState`...) that scrolls along [vertical].
 */
internal class ScrollContainer(val state: ScrollableState, val vertical: Boolean) {
    var bounds: Rect by mutableStateOf(Rect.Zero)

    val scroller: Scroller = object : Scroller {
        override val id: Any get() = state
        override val bounds: com.mikepenz.uisdk.core.geometry.Rect get() = this@ScrollContainer.bounds.toCore()

        override fun canScroll(vertical: Boolean, forward: Boolean): Boolean = when {
            vertical != this@ScrollContainer.vertical -> false
            forward -> state.canScrollForward
            else -> state.canScrollBackward
        }

        override fun scrollBy(dx: Double, dy: Double): Point {
            val consumed = state.dispatchRawDelta((if (this@ScrollContainer.vertical) dy else dx).toFloat()).toDouble()
            return if (this@ScrollContainer.vertical) Point(0.0, consumed) else Point(consumed, 0.0)
        }
    }
}

/** Holds the registered scroll container and builds the core [AutoScroll] over it. */
internal class AutoScrollHolder(options: AutoScrollOptions, onScroll: (dx: Double, dy: Double) -> Unit) {
    var container: ScrollContainer? = null
    private var seenX = 0.0
    private var seenY = 0.0
    val autoScroll: AutoScroll = createAutoScroll(
        AutoScrollOptions(options.edge, options.speed, options.inset) { details ->
            val total = details.scrolled.firstOrNull { it.scroller === container?.state }
            if (total != null) {
                val dx = total.x - seenX
                val dy = total.y - seenY
                seenX = total.x
                seenY = total.y
                onScroll(dx, dy)
            }
        },
    ) { _, _ -> listOfNotNull(container?.scroller) }

    /** A drag ended: the next one counts its scrolled distance from zero. */
    fun reset() {
        seenX = 0.0
        seenY = 0.0
    }
}

internal fun Modifier.trackScrollContainer(container: ScrollContainer): Modifier =
    onGloballyPositioned { container.bounds = it.boundsInRoot() }

/** Registers [state] (and this element's bounds) as the auto-scroll container of whatever [holder] belongs to. */
internal fun Modifier.scrollContainer(holder: () -> AutoScrollHolder?, state: ScrollableState, vertical: Boolean): Modifier = composed {
    val container = remember(state, vertical) { ScrollContainer(state, vertical) }
    DisposableEffect(container) {
        holder()?.container = container
        onDispose { if (holder()?.container === container) holder()?.container = null }
    }
    Modifier.trackScrollContainer(container)
}
