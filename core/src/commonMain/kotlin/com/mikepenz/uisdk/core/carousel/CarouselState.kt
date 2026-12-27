package com.mikepenz.uisdk.core.carousel

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.layer.ChangeReason
import com.mikepenz.uisdk.core.number.StepLayout
import com.mikepenz.uisdk.core.position.Align
import kotlin.math.floor
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Why the carousel page changed. */
public enum class CarouselPageReason : ChangeReason {
    PreviousPress,
    NextPress,
    ItemPress,
    ListNavigation,
    Swipe,
    Scroll,
    Timeout,
    ContentResize,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** Why rotation (autoplay) started or stopped. */
public enum class CarouselPlayReason : ChangeReason {
    PreviousPress,
    NextPress,
    ItemPress,
    ListNavigation,
    Swipe,
    Scroll,
    TogglePress,
    FocusIn,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** Keys of the viewport and the indicator tablist. */
public enum class CarouselKey { ArrowLeft, ArrowRight, ArrowUp, ArrowDown, Home, End }

/** Render state of one slide. */
public data class CarouselItemState(
    val index: Int,
    /** The slide belongs to the current page. */
    val active: Boolean,
    /** At least half of the slide is in the viewport. */
    val inView: Boolean,
)

/**
 * Pure model of the Carousel: 1-based pages, snap/loop index math, keyboard rules and autoplay timing.
 *
 * Layout inputs ([slideCount], [visible] = slides in the viewport as measured, [slidesPerPage] or `null` for auto) can
 * change with [setLayout]; the page is kept in range (reason `ContentResize`). [pageCount] is `null` until [visible] is
 * measured. Both [canPrevious] and [canNext] are always true with [loop].
 *
 * Autoplay: rotation always wraps regardless of [loop], advances every [interval] ms (feed [tick]) and pauses (not
 * stops) on hover, hidden tab, scrolled out of view and finger down. Keyboard focus moving inside, pressing Next/Previous
 * or changing pages yourself stops it until [setPlaying]. With [reducedMotion] it does not start by itself.
 */
public class CarouselState internal constructor(
    slideCount: Int,
    public val slidesPerPage: Int? = 1,
    visible: Double? = null,
    initialPage: Int = 1,
    public val align: Align = Align.Start,
    public val loop: Boolean = false,
    public val orientation: CarouselOrientation = CarouselOrientation.Horizontal,
    public val layout: StepLayout = StepLayout.Ltr,
    public val skipSnaps: Boolean = false,
    public val disabled: Boolean = false,
    public val interval: Duration = 5.seconds,
    initialPlaying: Boolean = false,
    public val reducedMotion: Boolean = false,
    private val onPageChange: (Int, ChangeDetails<CarouselPageReason>) -> Unit = { _, _ -> },
    private val onPageChangeComplete: (Int) -> Unit = {},
    private val onPlayingChange: (Boolean, ChangeDetails<CarouselPlayReason>) -> Unit = { _, _ -> },
) {
    init {
        require(interval > Duration.ZERO) { "interval must be > 0" }
    }

    /** Number of slides. */
    public var slideCount: Int = slideCount.coerceAtLeast(0)
        private set

    /** Slides visible in the viewport as measured, `null` before measurement. */
    public var visible: Double? = visible
        private set

    /** Snap positions; empty until measured. */
    public var pages: List<CarouselPage> = computePages()
        private set

    /** Current 1-based page. */
    public var page: Int = if (pages.isEmpty()) maxOf(1, initialPage) else initialPage.coerceIn(1, pages.size)
        private set

    /** Whether rotation is on (it may be paused, see [paused]). */
    public var playing: Boolean = initialPlaying && !reducedMotion
        private set

    /** Time already spent on the current page, in ms. */
    public var elapsed: Long = 0L
        private set

    /** Pointer hovering the carousel (pauses rotation). */
    public var hovered: Boolean = false

    /** The tab is hidden (pauses rotation). */
    public var tabHidden: Boolean = false

    /** The carousel is scrolled out of view (pauses rotation). */
    public var outOfView: Boolean = false

    /** A finger is down on the carousel (pauses rotation). */
    public var touching: Boolean = false

    private fun effectivePerPage(): Int = slidesPerPage ?: maxOf(1, floor(visible ?: 1.0).toInt())

    private fun computePages(): List<CarouselPage> {
        val v = visible ?: return emptyList()
        return carouselPages(slideCount, effectivePerPage(), v, align, loop && canLoop(slideCount, effectivePerPage(), v))
    }

    /** `null` until measured. */
    public val pageCount: Int? get() = if (visible == null) null else pages.size

    /** Loop is requested and there are enough slides for it. */
    public val loopActive: Boolean get() = visible?.let { loop && canLoop(slideCount, effectivePerPage(), it) } ?: false

    /** A previous page exists (always true with [loop]). */
    public val canPrevious: Boolean get() = loop || page > 1

    /** A next page exists (always true with [loop]). */
    public val canNext: Boolean get() = loop || (pageCount?.let { page < it } ?: false)

    /** Rotation is on but currently paused by hover, hidden tab, out of view or touch. */
    public val paused: Boolean get() = playing && (hovered || tabHidden || outOfView || touching)

    /** Progress 0..1 through the current interval (`--carousel-progress`). */
    public val progress: Double get() = (elapsed.toDouble() / interval.inWholeMilliseconds).coerceIn(0.0, 1.0)

    private val interactive: Boolean get() = !disabled

    // ---- pages ----------------------------------------------------------------------------------------------------

    private fun stopRotation(reason: CarouselPlayReason, source: ChangeSource) {
        if (playing) writePlaying(false, reason, source)
    }

    private fun writePlaying(next: Boolean, reason: CarouselPlayReason, source: ChangeSource): Boolean {
        if (next == playing) return false
        val details = ChangeDetails(reason, source)
        onPlayingChange(next, details)
        if (details.canceled) return false
        playing = next
        elapsed = 0L
        return true
    }

    private fun move(target: Int, reason: CarouselPageReason, source: ChangeSource, stopReason: CarouselPlayReason?): Boolean {
        val count = pages.size
        if (!interactive || count == 0) return false
        val wrapped = when {
            target in 1..count -> target
            loop || reason == CarouselPageReason.Timeout -> ((target - 1).mod(count)) + 1
            else -> return false
        }
        if (wrapped == page) return false
        val details = ChangeDetails(reason, source)
        onPageChange(wrapped, details)
        if (details.canceled) return false
        page = wrapped
        elapsed = 0L
        if (stopReason != null) stopRotation(stopReason, source)
        return true
    }

    /** Previous button: one page back (wraps with loop). */
    public fun previous(source: ChangeSource = ChangeSource.Mouse): Boolean =
        move(page - 1, CarouselPageReason.PreviousPress, source, CarouselPlayReason.PreviousPress)

    /** Next button: one page forward (wraps with loop). */
    public fun next(source: ChangeSource = ChangeSource.Mouse): Boolean =
        move(page + 1, CarouselPageReason.NextPress, source, CarouselPlayReason.NextPress)

    /** Indicator (or peeking slide) pressed: shows [target] (1-based). */
    public fun goTo(target: Int, source: ChangeSource = ChangeSource.Mouse): Boolean =
        move(target.coerceIn(1, maxOf(1, pages.size)), CarouselPageReason.ItemPress, source, CarouselPlayReason.ItemPress)

    /** Controller call; does not stop rotation. */
    public fun scrollTo(target: Int): Boolean = scrollTo(target, CarouselPageReason.Imperative)

    /** Like [scrollTo] reporting [reason]. */
    public fun scrollTo(target: Int, reason: CarouselPageReason): Boolean =
        move(target.coerceIn(1, maxOf(1, pages.size)), reason, ChangeSource.Programmatic, null)

    /** Moves [delta] pages (wrapping with loop) on behalf of a controller, reporting [reason]; does not stop rotation. */
    public fun moveBy(delta: Int, reason: CarouselPageReason): Boolean = move(page + delta, reason, ChangeSource.Programmatic, null)

    /** The page [target] (1-based) after a swipe/drag outcome; the page-change callback runs and rotation stops. */
    public fun swipeTo(target: Int, source: ChangeSource = ChangeSource.Touch): Boolean =
        move(target.coerceIn(1, maxOf(1, pages.size)), CarouselPageReason.Swipe, source, CarouselPlayReason.Swipe)

    /** Convenience: settles a drag. See [pageAfterSwipe] for the rules; returns whether the page changed. */
    public fun swipe(dragPages: Double, velocity: Double, source: ChangeSource = ChangeSource.Touch): Boolean {
        val to = pageAfterSwipe(page - 1, pages.size, dragPages, velocity, skipSnaps, loopActive)
        return swipeTo(to + 1, source)
    }

    /** Native scroll / free drag settled at [scroll] (slide units): the nearest page becomes current (reason `Scroll`). */
    public fun settleScroll(scroll: Double, source: ChangeSource = ChangeSource.Touch): Boolean =
        move(nearestPage(pages, scroll) + 1, CarouselPageReason.Scroll, source, CarouselPlayReason.Scroll)

    /** The scroll animation finished: fires `onPageChangeComplete`. */
    public fun settled() {
        onPageChangeComplete(page)
    }

    /** Layout changed: updates counts; the page moves to the nearest valid one (reason `ContentResize`). */
    public fun setLayout(slideCount: Int = this.slideCount, visible: Double? = this.visible): Boolean {
        this.slideCount = slideCount.coerceAtLeast(0)
        this.visible = visible
        pages = computePages()
        val count = pages.size
        if (count == 0 || page <= count) return false
        val details = ChangeDetails(CarouselPageReason.ContentResize, ChangeSource.Programmatic)
        onPageChange(count, details)
        if (details.canceled) return false
        page = count
        return true
    }

    /** Scroll offset (slide units) of the current page. */
    public val scroll: Double get() = pages.getOrNull(page - 1)?.scroll ?: 0.0

    /** Render state of slide [index]. */
    public fun item(index: Int): CarouselItemState {
        val current = pages.getOrNull(page - 1)
        val per = effectivePerPage()
        val active = current != null && index >= current.startSlide && index < current.startSlide + per
        val v = visible
        val inView = v != null && !isSlideInert(index, scroll, v)
        return CarouselItemState(index, active, inView)
    }

    /** Whether the indicator for slide [index] shows (indicators past the page count hide themselves). */
    public fun indicatorVisible(index: Int): Boolean = index < pages.size

    /** Whether the indicator at [index] is the selected one. */
    public fun indicatorSelected(index: Int): Boolean = index + 1 == page

    // ---- keyboard ---------------------------------------------------------------------------------------------------

    private fun step(key: CarouselKey): Int? {
        val horizontal = orientation == CarouselOrientation.Horizontal
        val rtl = layout == StepLayout.Rtl
        return when (key) {
            CarouselKey.ArrowRight -> if (horizontal) (if (rtl) -1 else 1) else null
            CarouselKey.ArrowLeft -> if (horizontal) (if (rtl) 1 else -1) else null
            CarouselKey.ArrowDown -> if (!horizontal) 1 else null
            CarouselKey.ArrowUp -> if (!horizontal) -1 else null
            else -> null
        }
    }

    /**
     * Keys in the viewport: arrows along [orientation] (flipped in RTL) go to the next/previous page, Home/End to the
     * first/last page (reason `ListNavigation`). Returns whether the key was handled.
     */
    public fun onViewportKey(key: CarouselKey): Boolean {
        if (key == CarouselKey.Home) return move(1, CarouselPageReason.ListNavigation, ChangeSource.Keyboard, CarouselPlayReason.ListNavigation) || true
        if (key == CarouselKey.End) return move(pages.size, CarouselPageReason.ListNavigation, ChangeSource.Keyboard, CarouselPlayReason.ListNavigation) || true
        val delta = step(key) ?: return false
        move(page + delta, CarouselPageReason.ListNavigation, ChangeSource.Keyboard, CarouselPlayReason.ListNavigation)
        return true
    }

    /**
     * Keys in the indicator tablist: arrows move to the neighbouring indicator and show its page (wrapping), Home/End
     * to the first/last. Returns the indicator index (0-based) that should take focus, or `null` if the key is not handled.
     */
    public fun onIndicatorKey(key: CarouselKey, current: Int): Int? {
        val count = pages.size
        if (count == 0) return null
        val target = when (key) {
            CarouselKey.Home -> 0
            CarouselKey.End -> count - 1
            else -> {
                val delta = step(key) ?: return null
                (current + delta).mod(count)
            }
        }
        move(target + 1, CarouselPageReason.ListNavigation, ChangeSource.Keyboard, CarouselPlayReason.ListNavigation)
        return target
    }

    // ---- autoplay ---------------------------------------------------------------------------------------------------

    /** Play toggle / controller `setPlaying`. With reduced motion only an explicit call starts rotation. */
    public fun setPlaying(value: Boolean, reason: CarouselPlayReason = CarouselPlayReason.Imperative): Boolean =
        writePlaying(value, reason, if (reason == CarouselPlayReason.TogglePress) ChangeSource.Mouse else ChangeSource.Programmatic)

    /** Play toggle pressed. */
    public fun togglePlaying(): Boolean = setPlaying(!playing, CarouselPlayReason.TogglePress)

    /** Keyboard focus moved into the carousel: stops rotation until asked again. */
    public fun onFocusIn(): Boolean {
        val was = playing
        stopRotation(CarouselPlayReason.FocusIn, ChangeSource.Keyboard)
        return was && !playing
    }

    /**
     * Advances the autoplay clock by [deltaMs] (ignored while not playing, paused or disabled). When the interval
     * elapses the carousel rotates to the next page (wrapping, reason `Timeout`) and the clock restarts. Returns
     * whether the page changed.
     */
    public fun tick(deltaMs: Long): Boolean {
        if (!playing || paused || !interactive || pages.size < 2 || deltaMs <= 0) return false
        elapsed += deltaMs
        if (elapsed < interval.inWholeMilliseconds) return false
        elapsed = 0L
        return move(page + 1, CarouselPageReason.Timeout, ChangeSource.Programmatic, null)
    }
}

/** A new [CarouselState]; the parameters are those it documents. */
public fun createCarousel(
    slideCount: Int,
    slidesPerPage: Int? = 1,
    visible: Double? = null,
    initialPage: Int = 1,
    align: Align = Align.Start,
    loop: Boolean = false,
    orientation: CarouselOrientation = CarouselOrientation.Horizontal,
    layout: StepLayout = StepLayout.Ltr,
    skipSnaps: Boolean = false,
    disabled: Boolean = false,
    interval: Duration = 5.seconds,
    initialPlaying: Boolean = false,
    reducedMotion: Boolean = false,
    onPageChange: (Int, ChangeDetails<CarouselPageReason>) -> Unit = { _, _ -> },
    onPageChangeComplete: (Int) -> Unit = {},
    onPlayingChange: (Boolean, ChangeDetails<CarouselPlayReason>) -> Unit = { _, _ -> },
): CarouselState = CarouselState(slideCount, slidesPerPage, visible, initialPage, align, loop, orientation, layout, skipSnaps, disabled, interval, initialPlaying, reducedMotion, onPageChange, onPageChangeComplete, onPlayingChange)
