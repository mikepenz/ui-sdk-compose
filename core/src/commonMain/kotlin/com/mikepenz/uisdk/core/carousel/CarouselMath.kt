package com.mikepenz.uisdk.core.carousel

import com.mikepenz.uisdk.core.number.roundTo
import com.mikepenz.uisdk.core.number.wrapIndex
import com.mikepenz.uisdk.core.position.Align
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Scroll axis. */
public enum class CarouselOrientation { Horizontal, Vertical }

/**
 * One snap position. [startSlide] is the first slide of the page (0-based) and [scroll] the viewport offset in slide
 * units when the page is shown (clamped so the content ends never leave empty space).
 */
public data class CarouselPage(val index: Int, val startSlide: Int, val scroll: Double)

/**
 * Snap positions for [slideCount] slides with [slidesPerPage] slides per page in a viewport showing [visible] slides.
 *
 * Without loop, pages that cannot reach their start (the last few slides) merge into the last page: three slides in
 * view and five slides give three pages at one slide per page, two pages at three per page. With [align] `Center`
 * or `End` the page is lined up inside the viewport, but the first and last pages stay at the content ends. With
 * [loop] every slide group is a page (`ceil(slideCount / slidesPerPage)`).
 */
public fun carouselPages(
    slideCount: Int,
    slidesPerPage: Int,
    visible: Double,
    align: Align = Align.Start,
    loop: Boolean = false,
): List<CarouselPage> {
    if (slideCount <= 0) return emptyList()
    val n = max(1, slidesPerPage)
    val alignOffset = when (align) {
        Align.Start -> 0.0
        Align.Center -> (visible - n) / 2.0
        Align.End -> visible - n
    }
    val maxScroll = max(0.0, slideCount - visible)
    val pages = ArrayList<CarouselPage>()
    var s = 0
    while (s < slideCount) {
        val scroll = if (loop) s.toDouble() else roundTo((s - alignOffset).coerceIn(0.0, maxScroll), 6)
        if (!loop && pages.isNotEmpty() && pages.last().scroll == scroll) {
            s += n
            continue
        }
        pages += CarouselPage(pages.size, s, scroll)
        s += n
    }
    return pages
}

/**
 * Looping needs enough slides to fill a page on either side of the current one: at least `visible + slidesPerPage`.
 * With fewer slides Next on the last page scrolls back to the first instead.
 */
public fun canLoop(slideCount: Int, slidesPerPage: Int, visible: Double): Boolean = slideCount >= ceil(visible) + max(1, slidesPerPage)

/** The page whose scroll position is nearest [scroll] (free drag / wheel / scrollbar settle). */
public fun nearestPage(pages: List<CarouselPage>, scroll: Double): Int {
    if (pages.isEmpty()) return 0
    var best = 0
    var bestDistance = Double.POSITIVE_INFINITY
    for (p in pages) {
        val d = abs(p.scroll - scroll)
        if (d < bestDistance) {
            best = p.index
            bestDistance = d
        }
    }
    return best
}

/**
 * Page reached by a swipe from page [from] (0-based). [dragPages] is the signed distance dragged in page widths
 * (positive = towards later pages), [velocity] in pages per second. By default one swipe moves at most one page and
 * only when it was dragged more than a quarter page or flung faster than 0.5 pages/s; with [skipSnaps] a fast swipe can
 * pass over pages (about one extra page per 1.5 pages/s of velocity).
 */
public fun pageAfterSwipe(from: Int, pageCount: Int, dragPages: Double, velocity: Double, skipSnaps: Boolean = false, loop: Boolean = false): Int {
    if (pageCount <= 0) return 0
    val direction = if (dragPages != 0.0) (if (dragPages > 0) 1 else -1) else if (velocity > 0) 1 else if (velocity < 0) -1 else 0
    val intent = abs(dragPages) > 0.25 || abs(velocity) > 0.5
    if (direction == 0 || !intent) return from
    val moved = if (skipSnaps) max(1, floor(abs(dragPages) + abs(velocity) / 1.5 + 0.5).toInt()) else 1
    val target = from + direction * moved
    return if (loop) wrapIndex(target, pageCount) else target.coerceIn(0, pageCount - 1)
}

/** Fraction (0..1) of slide [index] inside the viewport that spans `[scroll, scroll + visible)` in slide units. */
public fun slideVisibility(index: Int, scroll: Double, visible: Double): Double {
    val overlap = min(index + 1.0, scroll + visible) - max(index.toDouble(), scroll)
    return overlap.coerceIn(0.0, 1.0)
}

/** Slides less than half in view are `inert` and hidden from assistive technology. */
public fun isSlideInert(index: Int, scroll: Double, visible: Double): Boolean = slideVisibility(index, scroll, visible) < 0.5

/** Shortest signed distance from slide [from] to [to] around a loop of [count] slides (positive = forward). */
public fun loopDelta(from: Int, to: Int, count: Int): Int {
    if (count <= 0) return 0
    val forward = wrapIndex(to - from, count)
    return if (forward <= count - forward) forward else forward - count
}

/**
 * Visual order of slides in a loop at rest (CSS `order`): the slide [startSlide] sits after [leading] slides that wrap
 * around from the end; document order is unchanged for assistive technology. Returns slide indices in visual order.
 */
public fun loopSlideOrder(count: Int, startSlide: Int, leading: Int): List<Int> =
    List(count) { wrapIndex(startSlide - leading + it, count) }
