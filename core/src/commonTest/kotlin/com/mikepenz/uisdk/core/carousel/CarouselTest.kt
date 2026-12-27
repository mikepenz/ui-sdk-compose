package com.mikepenz.uisdk.core.carousel

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.number.StepLayout
import com.mikepenz.uisdk.core.position.Align
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class CarouselMathTest {
    @Test fun pagesMergeTheLastSlides() {
        assertEquals(listOf(0.0, 1.0, 2.0), carouselPages(5, 1, 3.0).map { it.scroll })
        assertEquals(listOf(0, 1, 2), carouselPages(5, 1, 3.0).map { it.startSlide })
        assertEquals(listOf(0.0, 2.0), carouselPages(5, 3, 3.0).map { it.scroll })
        assertEquals(listOf(0, 3), carouselPages(5, 3, 3.0).map { it.startSlide })
        assertEquals(5, carouselPages(5, 1, 1.0).size)
        assertEquals(1, carouselPages(3, 1, 5.0).size, "everything fits")
        assertTrue(carouselPages(0, 1, 1.0).isEmpty())
    }

    @Test fun pagesNeverScrollPastTheEnds() {
        val pages = carouselPages(10, 1, 3.0, Align.Center)
        assertEquals(0.0, pages.first().scroll)
        assertEquals(7.0, pages.last().scroll)
        assertEquals(listOf(0.0, 1.0, 2.0), pages.take(3).map { it.scroll }, "slides 0 and 1 share the first view")
        assertEquals(listOf(0, 2, 3), pages.take(3).map { it.startSlide })
        assertEquals(8, pages.size)
        val end = carouselPages(10, 1, 3.0, Align.End)
        assertEquals(0.0, end.first().scroll)
        assertEquals(7.0, end.last().scroll)
        assertTrue(end.zipWithNext().all { (a, b) -> b.scroll > a.scroll })
    }

    @Test fun centerShowsPeekingNeighbours() {
        val pages = carouselPages(6, 1, 1.5, Align.Center)
        assertEquals(0.0, pages[0].scroll)
        assertEquals(1.75, pages[2].scroll, 1e-9)
        assertEquals(4.5, pages.last().scroll, 1e-9)
    }

    @Test fun loopPagesAreAllGroups() {
        assertEquals(5, carouselPages(5, 1, 3.0, loop = true).size)
        assertEquals(2, carouselPages(5, 3, 3.0, loop = true).size)
        assertEquals(listOf(0.0, 3.0), carouselPages(5, 3, 3.0, loop = true).map { it.scroll })
    }

    @Test fun canLoopNeedsEnoughSlides() {
        assertTrue(canLoop(5, 1, 3.0))
        assertFalse(canLoop(3, 1, 3.0))
        assertTrue(canLoop(4, 1, 3.0))
        assertFalse(canLoop(5, 3, 3.0))
        assertTrue(canLoop(7, 2, 3.5))
    }

    @Test fun nearestPageSnaps() {
        val pages = carouselPages(5, 1, 3.0)
        assertEquals(0, nearestPage(pages, -4.0))
        assertEquals(1, nearestPage(pages, 1.2))
        assertEquals(2, nearestPage(pages, 9.0))
        assertEquals(0, nearestPage(emptyList(), 3.0))
    }

    @Test fun swipeRules() {
        assertEquals(2, pageAfterSwipe(1, 5, 0.4, 0.0))
        assertEquals(0, pageAfterSwipe(1, 5, -0.4, 0.0))
        assertEquals(1, pageAfterSwipe(1, 5, 0.1, 0.1), "too small, snap back")
        assertEquals(2, pageAfterSwipe(1, 5, 0.1, 2.0), "fling")
        assertEquals(2, pageAfterSwipe(1, 5, 3.0, 9.0), "one page at most")
        assertEquals(4, pageAfterSwipe(1, 5, 1.0, 3.0, skipSnaps = true))
        assertEquals(4, pageAfterSwipe(3, 5, 0.5, 0.0))
        assertEquals(4, pageAfterSwipe(4, 5, 0.5, 0.0), "clamped at the end")
        assertEquals(0, pageAfterSwipe(4, 5, 0.5, 0.0, loop = true), "wraps with loop")
        assertEquals(4, pageAfterSwipe(0, 5, -0.5, 0.0, loop = true))
        assertEquals(0, pageAfterSwipe(0, 0, 1.0, 1.0))
    }

    @Test fun visibilityAndInert() {
        assertEquals(1.0, slideVisibility(0, 0.0, 3.0))
        assertEquals(0.0, slideVisibility(3, 0.0, 3.0))
        assertEquals(0.5, slideVisibility(2, 0.0, 2.5))
        assertEquals(0.5, slideVisibility(0, 0.5, 3.0))
        assertFalse(isSlideInert(2, 0.0, 2.5), "exactly half is not inert")
        assertTrue(isSlideInert(2, 0.0, 2.4))
        assertTrue(isSlideInert(5, 0.0, 3.0))
    }

    @Test fun loopIndexMath() {
        assertEquals(1, loopDelta(4, 0, 5))
        assertEquals(-1, loopDelta(0, 4, 5))
        assertEquals(2, loopDelta(0, 2, 5))
        assertEquals(-2, loopDelta(0, 3, 5))
        assertEquals(0, loopDelta(0, 0, 0))
        assertEquals(listOf(4, 0, 1, 2, 3), loopSlideOrder(5, 0, 1))
        assertEquals(listOf(2, 3, 4, 0, 1), loopSlideOrder(5, 2, 0))
        assertEquals(listOf(1, 2, 3, 4, 0), loopSlideOrder(5, 0, -1).map { it })
    }
}

class CarouselStateTest {
    private class Log {
        val pages = mutableListOf<Pair<Int, CarouselPageReason>>()
        val plays = mutableListOf<Pair<Boolean, CarouselPlayReason>>()
        val completes = mutableListOf<Int>()
        var cancelPage = false
    }

    private fun carousel(
        log: Log = Log(),
        count: Int = 5,
        perPage: Int? = 1,
        visible: Double? = 1.0,
        page: Int = 1,
        loop: Boolean = false,
        orientation: CarouselOrientation = CarouselOrientation.Horizontal,
        layout: StepLayout = StepLayout.Ltr,
        playing: Boolean = false,
        reduced: Boolean = false,
        disabled: Boolean = false,
        skip: Boolean = false,
        interval: Long = 5000,
        align: Align = Align.Start,
    ) = CarouselState(
        count, perPage, visible, page, align, loop, orientation, layout, skip, disabled, interval.milliseconds, playing, reduced,
        onPageChange = { p, d: ChangeDetails<CarouselPageReason> ->
            log.pages += p to d.reason
            if (log.cancelPage) d.cancel()
        },
        onPageChangeComplete = { log.completes += it },
        onPlayingChange = { v, d -> log.plays += v to d.reason },
    )

    @Test fun pageCountIsNullUntilMeasured() {
        val c = carousel(visible = null)
        assertNull(c.pageCount)
        assertFalse(c.canNext)
        assertTrue(c.setLayout(visible = 1.0).not(), "measuring needs no page change")
        assertEquals(5, c.pageCount)
        assertTrue(c.canNext)
    }

    @Test fun nextPreviousWithReasonsAndBounds() {
        val log = Log()
        val c = carousel(log)
        assertFalse(c.canPrevious)
        assertFalse(c.previous())
        assertTrue(c.next())
        assertEquals(2, c.page)
        assertTrue(c.previous())
        assertEquals(listOf(2 to CarouselPageReason.NextPress, 1 to CarouselPageReason.PreviousPress), log.pages)
        repeat(4) { c.next() }
        assertEquals(5, c.page)
        assertFalse(c.canNext)
        assertFalse(c.next())
    }

    @Test fun loopWrapsBothWays() {
        val c = carousel(visible = 3.0, loop = true)
        assertTrue(c.canPrevious)
        assertTrue(c.previous())
        assertEquals(5, c.page)
        assertTrue(c.canNext)
        assertTrue(c.next())
        assertEquals(1, c.page)
        assertTrue(c.loopActive)
    }

    @Test fun loopWithTooFewSlidesStillWrapsOnNext() {
        val c = carousel(count = 5, perPage = 3, visible = 3.0, loop = true)
        assertFalse(c.loopActive, "5 slides cannot fill a page on both sides")
        assertEquals(2, c.pageCount)
        assertTrue(c.next())
        assertEquals(2, c.page)
        assertTrue(c.next())
        assertEquals(1, c.page, "Next on the last page scrolls back to the first")
        assertTrue(carousel(count = 4, visible = 3.0, loop = true).loopActive)
    }

    @Test fun goToItemPress() {
        val log = Log()
        val c = carousel(log)
        assertTrue(c.goTo(4))
        assertEquals(4 to CarouselPageReason.ItemPress, log.pages.last())
        assertFalse(c.goTo(4))
        assertTrue(c.goTo(99))
        assertEquals(5, c.page)
        assertTrue(c.goTo(-3))
        assertEquals(1, c.page)
    }

    @Test fun cancelKeepsPage() {
        val log = Log().also { it.cancelPage = true }
        val c = carousel(log)
        assertFalse(c.next())
        assertEquals(1, c.page)
        assertFalse(c.swipeTo(3))
    }

    @Test fun disabledBlocksEverything() {
        val c = carousel(disabled = true)
        assertFalse(c.next())
        assertFalse(c.goTo(3))
        assertFalse(c.tick(10_000))
    }

    @Test fun slidesPerPageGroupsAndMergesLastPage() {
        val c = carousel(count = 5, perPage = 3, visible = 3.0)
        assertEquals(2, c.pageCount)
        c.next()
        assertEquals(2.0, c.scroll)
        assertEquals(listOf(false, false, false, true, true), (0..4).map { c.item(it).active })
        assertFalse(c.next())
    }

    @Test fun autoSlidesPerPageUsesVisible() {
        val c = carousel(count = 9, perPage = null, visible = 3.0)
        assertEquals(3, c.pageCount)
        assertEquals(listOf(0, 3, 6), c.pages.map { it.startSlide })
    }

    @Test fun itemStates() {
        val c = carousel(count = 6, perPage = 2, visible = 2.5)
        assertEquals(CarouselItemState(0, active = true, inView = true), c.item(0))
        assertEquals(CarouselItemState(1, active = true, inView = true), c.item(1))
        assertEquals(CarouselItemState(2, active = false, inView = true), c.item(2))
        assertEquals(CarouselItemState(3, active = false, inView = false), c.item(3))
        assertTrue(c.indicatorSelected(0))
        assertFalse(c.indicatorSelected(1))
        assertTrue(c.indicatorVisible(2))
        assertFalse(c.indicatorVisible(3))
    }

    @Test fun layoutChangeClampsPage() {
        val log = Log()
        val c = carousel(log, page = 5)
        assertTrue(c.setLayout(slideCount = 3))
        assertEquals(3, c.page)
        assertEquals(3 to CarouselPageReason.ContentResize, log.pages.last())
        assertFalse(c.setLayout(slideCount = 10))
        assertEquals(3, c.page)
        assertTrue(c.setLayout(slideCount = 0).not(), "no pages: nothing to move to")
    }

    @Test fun initialPageKeptUntilMeasured() {
        val c = carousel(visible = null, page = 3)
        assertEquals(3, c.page)
        c.setLayout(visible = 1.0)
        assertEquals(3, c.page)
    }

    @Test fun viewportKeysFollowOrientation() {
        val log = Log()
        val c = carousel(log, page = 3)
        assertTrue(c.onViewportKey(CarouselKey.ArrowRight))
        assertEquals(4, c.page)
        assertTrue(c.onViewportKey(CarouselKey.ArrowLeft))
        assertEquals(3, c.page)
        assertFalse(c.onViewportKey(CarouselKey.ArrowDown), "vertical keys are not ours when horizontal")
        assertTrue(c.onViewportKey(CarouselKey.End))
        assertEquals(5, c.page)
        assertTrue(c.onViewportKey(CarouselKey.Home))
        assertEquals(1, c.page)
        assertEquals(CarouselPageReason.ListNavigation, log.pages.last().second)
        assertTrue(c.onViewportKey(CarouselKey.ArrowLeft), "handled even at the start")
        assertEquals(1, c.page)
    }

    @Test fun verticalAndRtlKeys() {
        val v = carousel(page = 2, orientation = CarouselOrientation.Vertical)
        assertTrue(v.onViewportKey(CarouselKey.ArrowDown))
        assertEquals(3, v.page)
        assertTrue(v.onViewportKey(CarouselKey.ArrowUp))
        assertEquals(2, v.page)
        assertFalse(v.onViewportKey(CarouselKey.ArrowRight))
        val rtl = carousel(page = 2, layout = StepLayout.Rtl)
        rtl.onViewportKey(CarouselKey.ArrowRight)
        assertEquals(1, rtl.page)
        rtl.onViewportKey(CarouselKey.ArrowLeft)
        assertEquals(2, rtl.page)
    }

    @Test fun indicatorKeysMoveAndShowPages() {
        val c = carousel()
        assertEquals(1, c.onIndicatorKey(CarouselKey.ArrowRight, 0))
        assertEquals(2, c.page)
        assertEquals(4, c.onIndicatorKey(CarouselKey.ArrowLeft, 0), "wraps")
        assertEquals(5, c.page)
        assertEquals(0, c.onIndicatorKey(CarouselKey.Home, 4))
        assertEquals(1, c.page)
        assertEquals(4, c.onIndicatorKey(CarouselKey.End, 0))
        assertNull(c.onIndicatorKey(CarouselKey.ArrowDown, 0))
    }

    @Test fun swipeAndScrollSettling() {
        val log = Log()
        val c = carousel(log, page = 2)
        assertTrue(c.swipe(0.5, 0.0))
        assertEquals(3, c.page)
        assertEquals(CarouselPageReason.Swipe, log.pages.last().second)
        assertFalse(c.swipe(0.05, 0.0))
        assertTrue(c.settleScroll(0.2))
        assertEquals(1, c.page)
        assertEquals(CarouselPageReason.Scroll, log.pages.last().second)
        val skipping = carousel(page = 1, skip = true)
        skipping.swipe(1.0, 3.0)
        assertEquals(4, skipping.page)
    }

    @Test fun settledReportsComplete() {
        val log = Log()
        val c = carousel(log)
        c.next()
        c.settled()
        assertEquals(listOf(2), log.completes)
    }

    @Test fun autoplayRotatesAndWrapsWithoutLoop() {
        val log = Log()
        val c = carousel(log, count = 3, playing = true, interval = 1000)
        assertTrue(c.playing)
        assertFalse(c.tick(400))
        assertEquals(0.4, c.progress, 1e-9)
        assertTrue(c.tick(600))
        assertEquals(2, c.page)
        assertEquals(CarouselPageReason.Timeout, log.pages.last().second)
        assertEquals(0.0, c.progress)
        c.tick(1000)
        assertEquals(3, c.page)
        c.tick(1000)
        assertEquals(1, c.page, "rotation wraps even without loop")
        assertTrue(c.playing, "timeouts do not stop rotation")
    }

    @Test fun autoplayPausesAndResumes() {
        val c = carousel(playing = true, interval = 1000)
        c.hovered = true
        assertTrue(c.paused)
        assertFalse(c.tick(5000))
        c.hovered = false
        c.tabHidden = true
        assertFalse(c.tick(5000))
        c.tabHidden = false
        c.outOfView = true
        assertFalse(c.tick(5000))
        c.outOfView = false
        c.touching = true
        assertFalse(c.tick(5000))
        c.touching = false
        assertFalse(c.paused)
        assertTrue(c.tick(1000))
    }

    @Test fun userNavigationStopsRotation() {
        val log = Log()
        val c = carousel(log, playing = true)
        assertTrue(c.next())
        assertFalse(c.playing)
        assertEquals(false to CarouselPlayReason.NextPress, log.plays.last())
        c.setPlaying(true)
        c.goTo(4)
        assertEquals(CarouselPlayReason.ItemPress, log.plays.last().second)
        c.setPlaying(true)
        c.onViewportKey(CarouselKey.ArrowLeft)
        assertEquals(CarouselPlayReason.ListNavigation, log.plays.last().second)
        c.setPlaying(true)
        c.swipe(0.5, 0.0)
        assertEquals(CarouselPlayReason.Swipe, log.plays.last().second)
        c.setPlaying(true)
        c.scrollTo(1)
        c.settleScroll(3.0)
        assertEquals(CarouselPlayReason.Scroll, log.plays.last().second)
    }

    @Test fun scrollToDoesNotStopRotation() {
        val c = carousel(playing = true)
        c.scrollTo(3)
        assertTrue(c.playing)
        assertEquals(3, c.page)
    }

    @Test fun focusInStopsRotationUntilAsked() {
        val log = Log()
        val c = carousel(log, playing = true)
        assertTrue(c.onFocusIn())
        assertFalse(c.playing)
        assertEquals(false to CarouselPlayReason.FocusIn, log.plays.last())
        assertFalse(c.tick(10_000))
        assertFalse(c.onFocusIn())
        assertTrue(c.togglePlaying())
        assertEquals(true to CarouselPlayReason.TogglePress, log.plays.last())
    }

    @Test fun reducedMotionDoesNotAutostartButToggleDoes() {
        val c = carousel(playing = true, reduced = true)
        assertFalse(c.playing)
        assertTrue(c.togglePlaying())
        assertTrue(c.playing)
    }

    @Test fun fewerThanTwoPagesNeverRotate() {
        val c = carousel(count = 1, playing = true, interval = 10)
        assertFalse(c.tick(100))
    }

    @Test fun intervalMustBePositive() {
        assertFailsWith<IllegalArgumentException> { carousel(interval = 0) }
    }

    @Test fun centerAlignedPagesExposeFractionalScroll() {
        val c = carousel(count = 6, perPage = 1, visible = 1.5, align = Align.Center)
        c.goTo(3)
        assertEquals(1.75, c.scroll, 1e-9)
        assertTrue(c.item(2).inView)
        assertTrue(c.item(2).active)
        assertFalse(c.item(1).inView, "only a quarter of slide 1 peeks in")
        assertFalse(c.item(3).inView)
    }
}
