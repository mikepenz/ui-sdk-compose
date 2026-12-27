package com.mikepenz.uisdk.core.drag

import com.mikepenz.uisdk.core.geometry.Insets
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect

/** Something that can scroll: a list, a board, or the page. Implemented by the host that owns the scrolling. */
public interface Scroller {
    /** Identifies the scroller in [AutoScrollDetails]. */
    public val id: Any

    /** The visible area of the scroller in viewport coordinates. */
    public val bounds: Rect

    /** Whether there is more content in the given direction (vertically or horizontally, forward = down or right). */
    public fun canScroll(vertical: Boolean, forward: Boolean): Boolean

    /** Scrolls by ([dx], [dy]) and returns how far it actually moved. */
    public fun scrollBy(dx: Double, dy: Double): Point
}

/** How far each scroller moved since the drag began. */
public class ScrolledEntry(
    /** The scroller's id. */
    public val scroller: Any,
    /** The total horizontal distance. */
    public val x: Double,
    /** The total vertical distance. */
    public val y: Double,
)

/** What `onScroll` receives after a frame that scrolled. */
public class AutoScrollDetails(
    /** How far every scroller moved so far, in pixels. */
    public val scrolled: List<ScrolledEntry>,
)

/**
 * The options of [AutoScroll].
 *
 * @param edge how far in from an edge scrolling starts. Never wider than a third of the scroller.
 * @param speed the fastest it scrolls, in pixels per frame, with the pointer at the edge.
 * @param inset how much of a scroller other content covers (like a sticky header); its edge starts past it.
 * @param onScroll runs after each frame that scrolled, so a drag can find its target again under a still pointer.
 */
public class AutoScrollOptions(
    public val edge: Double = 48.0,
    public val speed: Double = 18.0,
    public val inset: (Scroller) -> Insets = { Insets.Zero },
    public val onScroll: (AutoScrollDetails) -> Unit = {},
)

/**
 * Scrolls a list, a board or the page when a drag gets close to its edge (ui-sdk `createAutoScroll`). Create one per
 * drag, call [update] on each pointer move, [tick] on every frame and [stop] when the drag ends.
 *
 * [scrollersAt] returns the scrollers under a viewport point, innermost first and the page last. The page should
 * report it can't scroll sideways.
 */
public class AutoScroll(
    private val options: AutoScrollOptions = AutoScrollOptions(),
    private val scrollersAt: (Double, Double) -> List<Scroller>,
) {
    private var pointer: Point? = null
    private var stickyVertical: Scroller? = null
    private var stickyHorizontal: Scroller? = null
    private val scrolled = LinkedHashMap<Any, Point>()

    /** Whether the pointer is being tracked (between [update] and [stop]). */
    public val isRunning: Boolean get() = pointer != null

    /** Reports the pointer's place in the viewport. Starts scrolling on the next [tick] if it's near an edge. */
    public fun update(x: Double, y: Double) {
        pointer = Point(x, y)
    }

    /** Stops scrolling and forgets the drag's totals. Call it when the drag ends or is canceled. */
    public fun stop() {
        pointer = null
        stickyVertical = null
        stickyHorizontal = null
        scrolled.clear()
    }

    /** The speed in pixels per frame the pointer at ([x], [y]) would scroll [scroller] along an axis; negative is up or left. */
    public fun speedFor(scroller: Scroller, x: Double, y: Double, vertical: Boolean): Double {
        val inset = options.inset(scroller)
        val b = scroller.bounds
        val overCross = if (vertical) x >= b.left && x <= b.right else y >= b.top && y <= b.bottom
        if (!overCross) return 0.0
        val start = if (vertical) b.top + inset.top else b.left + inset.left
        val end = if (vertical) b.bottom - inset.bottom else b.right - inset.right
        val pos = if (vertical) y else x
        val size = end - start
        val band = minOf(options.edge, size / 3.0)
        if (band <= 0.0) return 0.0
        val outerStart = if (vertical) b.top else b.left
        val outerEnd = if (vertical) b.bottom else b.right
        if (pos < outerStart || pos > outerEnd) return 0.0
        if (pos - start < band) return -options.speed * ((band - (pos - start)) / band).coerceIn(0.0, 1.0)
        if (end - pos < band) return options.speed * ((band - (end - pos)) / band).coerceIn(0.0, 1.0)
        return 0.0
    }

    private fun stickySpeed(scroller: Scroller, x: Double, y: Double, vertical: Boolean): Double {
        val b = scroller.bounds
        val inLine = if (vertical) x >= b.left && x <= b.right else y >= b.top && y <= b.bottom
        if (!inLine) return 0.0
        val pos = if (vertical) y else x
        val low = if (vertical) b.top else b.left
        val high = if (vertical) b.bottom else b.right
        return when {
            pos < low -> -options.speed
            pos > high -> options.speed
            else -> 0.0
        }
    }

    private fun covers(outer: Rect, inner: Rect): Boolean =
        outer.left <= inner.left && outer.top <= inner.top && outer.right >= inner.right && outer.bottom >= inner.bottom

    private fun pick(vertical: Boolean, chain: List<Scroller>, x: Double, y: Double): Pair<Scroller, Double>? {
        var sticky = if (vertical) stickyVertical else stickyHorizontal
        for (s in chain) {
            val speed = speedFor(s, x, y, vertical)
            if (speed != 0.0 && s.canScroll(vertical, speed > 0)) {
                if (vertical) stickyVertical = s else stickyHorizontal = s
                return s to speed
            }
        }
        val over = chain.firstOrNull { it.bounds.contains(x, y) && (it.canScroll(vertical, true) || it.canScroll(vertical, false)) }
        if (over != null && over !== sticky && (sticky == null || !covers(over.bounds, sticky.bounds))) {
            sticky = over
        }
        if (vertical) stickyVertical = sticky else stickyHorizontal = sticky
        if (sticky != null) {
            val speed = stickySpeed(sticky, x, y, vertical)
            if (speed != 0.0 && sticky.canScroll(vertical, speed > 0)) return sticky to speed
        }
        return null
    }

    /** One frame: scrolls what the pointer is near and runs `onScroll` when something moved. Returns whether anything scrolled. */
    public fun tick(): Boolean {
        val p = pointer ?: return false
        val chain = scrollersAt(p.x, p.y)
        var moved = false
        for (vertical in listOf(true, false)) {
            val (scroller, speed) = pick(vertical, chain, p.x, p.y) ?: continue
            val delta = if (vertical) scroller.scrollBy(0.0, speed) else scroller.scrollBy(speed, 0.0)
            if (delta.x != 0.0 || delta.y != 0.0) {
                moved = true
                val total = scrolled[scroller.id] ?: Point.Zero
                scrolled[scroller.id] = Point(total.x + delta.x, total.y + delta.y)
            }
        }
        if (moved) options.onScroll(AutoScrollDetails(scrolled.map { (id, total) -> ScrolledEntry(id, total.x, total.y) }))
        return moved
    }
}

/** Creates an [AutoScroll] (ui-sdk `createAutoScroll`). */
public fun createAutoScroll(
    options: AutoScrollOptions = AutoScrollOptions(),
    scrollersAt: (Double, Double) -> List<Scroller>,
): AutoScroll = AutoScroll(options, scrollersAt)
