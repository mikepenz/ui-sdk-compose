package com.mikepenz.uisdk.components.carousel

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.IgnoreWithoutWheelScroll
import com.mikepenz.uisdk.components.roving.hasSlot
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.core.carousel.CarouselPageReason
import com.mikepenz.uisdk.core.carousel.CarouselPlayReason
import com.mikepenz.uisdk.core.change.ChangeDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalTestApi::class)
class CarouselTest {
    private fun androidx.compose.ui.test.SemanticsNodeInteraction.tap() {
        performMouseInput { click() }
        testContextWait()
    }

    private var waiter: (() -> Unit)? = null

    private fun testContextWait() {
        waiter?.invoke()
    }

    private var root: CarouselRootState? = null

    @Composable
    private fun Demo(
        page: Int? = null,
        onPage: ((Int, ChangeDetails<CarouselPageReason>) -> Unit)? = null,
        onComplete: ((Int) -> Unit)? = null,
        playing: Boolean? = null,
        defaultPlaying: Boolean = false,
        onPlaying: ((Boolean, ChangeDetails<CarouselPlayReason>) -> Unit)? = null,
        orientation: Orientation = Orientation.Horizontal,
        slidesPerPage: Int? = 1,
        loop: Boolean = false,
        drag: Boolean = true,
        reducedMotion: Boolean = false,
        controller: com.mikepenz.uisdk.core.change.Controller<CarouselApi>? = null,
    ) {
        Carousel(
            page = page,
            onPageChange = onPage,
            onPageChangeComplete = onComplete,
            playing = playing,
            defaultPlaying = defaultPlaying,
            onPlayingChange = onPlaying,
            orientation = orientation,
            slidesPerPage = slidesPerPage,
            loop = loop,
            drag = drag,
            reducedMotion = reducedMotion,
            controller = controller,
        ) { state ->
            SideEffect { root = state }
            Column {
                CarouselViewport(Modifier.testTag("viewport").size(100.dp, 100.dp)) {
                    CarouselContent {
                        repeat(5) { i -> CarouselItem(Modifier.testTag("s$i")) { Box(Modifier.fillMaxSize()) } }
                    }
                }
                CarouselPrevious(Modifier.testTag("prev").size(10.dp)) {}
                CarouselNext(Modifier.testTag("next").size(10.dp)) {}
                CarouselIndicatorGroup {
                    androidx.compose.foundation.layout.Row {
                        repeat(5) { i -> CarouselIndicator(Modifier.testTag("i$i").size(10.dp)) {} }
                    }
                }
                CarouselPlayToggle(Modifier.testTag("play").size(10.dp)) {}
            }
        }
    }

    @Test
    fun measuresPagesAndExposesRootState() = runComposeUiTest {
        waiter = { waitForIdle() }
        setContent { Demo() }
        waitForIdle()
        val s = root!!
        assertEquals(1, s.page)
        assertEquals(5, s.pageCount)
        assertFalse(s.canPrevious)
        assertTrue(s.canNext)
        assertFalse(s.playing)
    }

    @Test
    fun slidesPerPageGroupsSlidesAndHidesSurplusIndicators() = runComposeUiTest {
        waiter = { waitForIdle() }
        setContent { Demo(slidesPerPage = 2) }
        waitForIdle()
        assertEquals(3, root!!.pageCount)
        onNodeWithTag("i2").assertExists()
        onNodeWithTag("i3").assertDoesNotExist()
        onNodeWithTag("i4").assertDoesNotExist()
    }

    @Test
    fun offScreenSlidesKeepTheirIndexOnFirstComposition() = runComposeUiTest {
        val states = mutableMapOf<Int, CarouselSlideState>()
        setContent {
            Carousel(slidesPerPage = 2) {
                CarouselViewport(Modifier.size(100.dp, 100.dp)) {
                    CarouselContent {
                        repeat(5) { i ->
                            CarouselItem(Modifier.testTag("s$i").fillMaxWidth(0.5f)) {
                                states[i] = it
                                Box(Modifier.fillMaxSize())
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()
        assertEquals((0..4).toList(), (0..4).map { states.getValue(it).index })
        assertEquals(listOf(true, true, false, false, false), (0..4).map { states.getValue(it).active })
        assertEquals(listOf(true, true, false, false, false), (0..4).map { states.getValue(it).inView })
        (0..4).forEach { i ->
            val config = onNodeWithTag("s$i", useUnmergedTree = true).fetchSemanticsNode().config
            assertEquals(listOf("${i + 1} of 5"), config[SemanticsProperties.ContentDescription])
        }
    }

    @Test
    fun nextAndPreviousButtonsChangePageWithTheirReasonsAndStayFocusableAtTheEnds() = runComposeUiTest {
        waiter = { waitForIdle() }
        val log = mutableListOf<Pair<Int, CarouselPageReason>>()
        setContent { Demo(onPage = { p, d -> log += p to d.reason }) }
        waitForIdle()
        onNodeWithTag("prev").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
        onNodeWithTag("prev").tap()
        assertTrue(log.isEmpty())
        onNodeWithTag("next").tap()
        onNodeWithTag("next").tap()
        onNodeWithTag("prev").tap()
        assertEquals(listOf(2 to CarouselPageReason.NextPress, 3 to CarouselPageReason.NextPress, 2 to CarouselPageReason.PreviousPress), log)
        assertEquals(2, root!!.page)
    }

    @Test
    fun lastPageDisablesNextUnlessLooping() = runComposeUiTest {
        waiter = { waitForIdle() }
        setContent { Demo(page = null) }
        waitForIdle()
        repeat(4) { onNodeWithTag("next").tap() }
        assertEquals(5, root!!.page)
        assertFalse(root!!.canNext)
        onNodeWithTag("next").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
    }

    @Test
    fun loopWrapsBothWays() = runComposeUiTest {
        waiter = { waitForIdle() }
        setContent { Demo(loop = true) }
        waitForIdle()
        onNodeWithTag("prev").tap()
        assertEquals(5, root!!.page)
        onNodeWithTag("next").tap()
        assertEquals(1, root!!.page)
    }

    @Test
    fun viewportArrowsHomeEndNavigateWithListNavigation() = runComposeUiTest {
        waiter = { waitForIdle() }
        val log = mutableListOf<Pair<Int, CarouselPageReason>>()
        setContent { Demo(onPage = { p, d -> log += p to d.reason }) }
        waitForIdle()
        onNodeWithTag("viewport").requestFocus()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        press(Key.DirectionLeft)
        press(Key.DirectionDown) // wrong axis: ignored
        onNodeWithTag("viewport").requestFocus() // on Android the unused arrow moved focus itself
        press(Key.MoveEnd)
        press(Key.MoveHome)
        assertEquals(
            listOf(2, 3, 2, 5, 1),
            log.map { it.first },
        )
        assertTrue(log.all { it.second == CarouselPageReason.ListNavigation })
    }

    @Test
    fun verticalOrientationUsesUpAndDown() = runComposeUiTest {
        waiter = { waitForIdle() }
        setContent { Demo(orientation = Orientation.Vertical) }
        waitForIdle()
        onNodeWithTag("viewport").requestFocus()
        press(Key.DirectionRight)
        assertEquals(1, root!!.page)
        press(Key.DirectionDown)
        assertEquals(2, root!!.page)
        press(Key.DirectionUp)
        assertEquals(1, root!!.page)
    }

    @Test
    fun rtlSwapsLeftAndRight() = runComposeUiTest {
        waiter = { waitForIdle() }
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Demo() } }
        waitForIdle()
        onNodeWithTag("viewport").requestFocus()
        press(Key.DirectionLeft)
        assertEquals(2, root!!.page)
        press(Key.DirectionRight)
        assertEquals(1, root!!.page)
    }

    @Test
    fun indicatorsAreATabListWithOneTabStopOnTheCurrentPage() = runComposeUiTest {
        waiter = { waitForIdle() }
        setContent { Demo() }
        waitForIdle()
        onNodeWithTag("i0").assertIsSelected()
        onNodeWithTag("next").tap()
        waitForIdle()
        onNodeWithTag("i1").assertIsSelected()
        onNodeWithTag("i1").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab))
    }

    @Test
    fun indicatorArrowsMoveFocusAndShowTheirPage() = runComposeUiTest {
        waiter = { waitForIdle() }
        val log = mutableListOf<Pair<Int, CarouselPageReason>>()
        setContent { Demo(onPage = { p, d -> log += p to d.reason }) }
        waitForIdle()
        onNodeWithTag("i0").requestFocus()
        press(Key.DirectionRight)
        onNodeWithTag("i1").assertIsFocused().assertIsSelected()
        press(Key.DirectionDown) // all four arrows work
        onNodeWithTag("i2").assertIsFocused().assertIsSelected()
        press(Key.MoveEnd)
        onNodeWithTag("i4").assertIsFocused().assertIsSelected()
        press(Key.DirectionRight) // wraps
        onNodeWithTag("i0").assertIsFocused().assertIsSelected()
        press(Key.DirectionUp)
        onNodeWithTag("i4").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("i0").assertIsFocused()
        assertTrue(log.all { it.second == CarouselPageReason.ListNavigation })
        assertEquals(listOf(2, 3, 5, 1, 5, 1), log.map { it.first })
    }

    @Test
    fun indicatorPressShowsThePageWithItemPress() = runComposeUiTest {
        waiter = { waitForIdle() }
        var details: ChangeDetails<CarouselPageReason>? = null
        setContent { Demo(onPage = { _, d -> details = d }) }
        waitForIdle()
        onNodeWithTag("i3").tap()
        assertEquals(4, root!!.page)
        assertEquals(CarouselPageReason.ItemPress, details?.reason)
    }

    @Test
    fun controlledPageFollowsTheCaller() = runComposeUiTest {
        waiter = { waitForIdle() }
        var page by mutableStateOf(1)
        val requested = mutableListOf<Int>()
        setContent { Demo(page = page, onPage = { p, _ -> requested += p }) }
        waitForIdle()
        onNodeWithTag("next").tap()
        assertEquals(listOf(2), requested)
        assertEquals(1, root!!.page)
        page = 4
        waitForIdle()
        assertEquals(4, root!!.page)
        assertEquals(listOf(2), requested) // programmatic sync is not reported back
    }

    @Test
    fun cancelKeepsThePage() = runComposeUiTest {
        waiter = { waitForIdle() }
        setContent { Demo(onPage = { _, d -> d.cancel() }) }
        waitForIdle()
        onNodeWithTag("next").tap()
        assertEquals(1, root!!.page)
    }

    @Test
    fun pageChangeCompleteRunsAfterTheScrollSettled() = runComposeUiTest {
        waiter = { waitForIdle() }
        val done = mutableListOf<Int>()
        setContent { Demo(onComplete = { done += it }) }
        waitForIdle()
        assertTrue(done.isEmpty())
        onNodeWithTag("next").tap()
        waitForIdle()
        assertEquals(listOf(2), done)
    }

    @Test
    fun swipingTheViewportChangesThePageWithSwipeReason() = runComposeUiTest {
        waiter = { waitForIdle() }
        var details: ChangeDetails<CarouselPageReason>? = null
        setContent { Demo(onPage = { _, d -> details = d }) }
        waitForIdle()
        onNodeWithTag("viewport").performTouchInput { swipeLeft() }
        waitForIdle()
        assertEquals(2, root!!.page)
        assertEquals(CarouselPageReason.Swipe, details?.reason)
    }

    @Test
    fun dragFalseIgnoresSwipes() = runComposeUiTest {
        waiter = { waitForIdle() }
        setContent { Demo(drag = false) }
        waitForIdle()
        onNodeWithTag("viewport").performTouchInput { swipeLeft() }
        waitForIdle()
        assertEquals(1, root!!.page)
    }

    @Test
    fun autoplayAdvancesEveryIntervalWithTimeoutReason() = runComposeUiTest {
        waiter = { waitForIdle() }
        mainClock.autoAdvance = false
        val log = mutableListOf<Pair<Int, CarouselPageReason>>()
        setContent { Demo(defaultPlaying = true, onPage = { p, d -> log += p to d.reason }) }
        mainClock.advanceTimeBy(100)
        assertEquals(1, root!!.page)
        mainClock.advanceTimeBy(5000)
        assertEquals(listOf(2 to CarouselPageReason.Timeout), log)
        mainClock.advanceTimeBy(5000)
        assertEquals(3, root!!.page)
    }

    @Test
    fun autoplayWrapsEvenWithoutLoop() = runComposeUiTest {
        waiter = { waitForIdle() }
        mainClock.autoAdvance = false
        setContent { Demo(defaultPlaying = true, onPage = { _, _ -> }, page = null) }
        mainClock.advanceTimeBy(100)
        repeat(5) { mainClock.advanceTimeBy(5000) }
        assertEquals(1, root!!.page)
    }

    @Test
    fun hoverPausesAutoplay() = runComposeUiTest {
        waiter = { waitForIdle() }
        mainClock.autoAdvance = false
        setContent { Demo(defaultPlaying = true) }
        mainClock.advanceTimeBy(100)
        onNodeWithTag("viewport").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(100)
        assertTrue(root!!.paused)
        mainClock.advanceTimeBy(10_000)
        assertEquals(1, root!!.page)
        onNodeWithTag("viewport").performMouseInput { moveTo(Offset(-500f, -500f)) }
        mainClock.advanceTimeBy(100)
        assertFalse(root!!.paused)
        mainClock.advanceTimeBy(5000)
        assertEquals(2, root!!.page)
    }

    @Test
    fun focusEnteringStopsAutoplayWithFocusInReason() = runComposeUiTest {
        waiter = { waitForIdle() }
        mainClock.autoAdvance = false
        val log = mutableListOf<Pair<Boolean, CarouselPlayReason>>()
        setContent { Demo(defaultPlaying = true, onPlaying = { v, d -> log += v to d.reason }) }
        mainClock.advanceTimeBy(100)
        onNodeWithTag("viewport").requestFocus()
        mainClock.advanceTimeBy(100)
        assertFalse(root!!.playing)
        assertEquals(listOf(false to CarouselPlayReason.FocusIn), log)
        mainClock.advanceTimeBy(10_000)
        assertEquals(1, root!!.page)
    }

    @Test
    fun manualPagingStopsAutoplayAndTheToggleRestartsIt() = runComposeUiTest {
        waiter = { waitForIdle() }
        mainClock.autoAdvance = false
        val log = mutableListOf<Pair<Boolean, CarouselPlayReason>>()
        setContent { Demo(defaultPlaying = true, onPlaying = { v, d -> log += v to d.reason }) }
        mainClock.advanceTimeBy(100)
        onNodeWithTag("next").tap()
        mainClock.advanceTimeBy(100)
        assertFalse(root!!.playing)
        onNodeWithTag("play").tap()
        mainClock.advanceTimeBy(100)
        assertTrue(root!!.playing)
        assertEquals(listOf(false to CarouselPlayReason.NextPress, true to CarouselPlayReason.TogglePress), log)
    }

    @Test
    fun reducedMotionNeverStartsOnItsOwnButTheToggleCan() = runComposeUiTest {
        waiter = { waitForIdle() }
        mainClock.autoAdvance = false
        setContent { Demo(defaultPlaying = true, reducedMotion = true) }
        mainClock.advanceTimeBy(100)
        assertFalse(root!!.playing)
        onNodeWithTag("play").performMouseInput { click() }
        mainClock.advanceTimeBy(100)
        assertTrue(root!!.playing)
    }

    @Test
    fun controlledPlayingFollowsTheCaller() = runComposeUiTest {
        waiter = { waitForIdle() }
        mainClock.autoAdvance = false
        var playing by mutableStateOf(false)
        val requested = mutableListOf<Boolean>()
        setContent { Demo(playing = playing, onPlaying = { v, _ -> requested += v }) }
        mainClock.advanceTimeBy(100)
        onNodeWithTag("play").tap()
        mainClock.advanceTimeBy(100)
        assertEquals(listOf(true), requested)
        assertFalse(root!!.playing)
        playing = true
        mainClock.advanceTimeBy(100)
        assertTrue(root!!.playing)
    }

    @Test
    fun slidesAreLabelledAndOffscreenOnesHiddenFromAccessibility() = runComposeUiTest {
        waiter = { waitForIdle() }
        setContent { Demo() }
        waitForIdle()
        onNodeWithTag("s0").assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("1 of 5")))
        onNodeWithTag("s3").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
        onNodeWithTag("s0").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.HideFromAccessibility))
        listOf("carousel", "carousel-viewport", "carousel-content", "carousel-item", "carousel-previous", "carousel-next", "carousel-indicator-group", "carousel-indicator", "carousel-play-toggle").forEach {
            assertTrue(onAllNodes(hasSlot(it)).fetchSemanticsNodes().isNotEmpty(), it)
        }
    }

    @Test
    fun controllerApi() = runComposeUiTest {
        waiter = { waitForIdle() }
        lateinit var api: CarouselApi
        setContent {
            val c = rememberCarouselController()
            Demo(controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        waitForIdle()
        assertEquals(1, api.page)
        assertEquals(5, api.pageCount)
        assertFalse(api.canPrevious)
        assertTrue(api.canNext)
        assertTrue(api.next())
        assertTrue(api.setPage(4))
        waitForIdle()
        assertEquals(4, root!!.page)
        assertTrue(api.previous())
        assertTrue(api.play())
        assertTrue(api.isPlaying)
        assertTrue(api.pause())
        assertEquals(0.0, api.autoplayProgress)
        assertNull(null)
    }

    @Composable
    private fun Sized(disabled: Boolean = false, onPage: (Int, ChangeDetails<CarouselPageReason>) -> Unit = { _, _ -> }) {
        Carousel(disabled = disabled, onPageChange = onPage, reducedMotion = true) {
            CarouselViewport(Modifier.testTag("viewport").size(100.dp, 100.dp)) {
                CarouselContent {
                    repeat(5) { i ->
                        CarouselItem(Modifier.testTag("s$i").width(40.dp)) {
                            Box(Modifier.testTag("b$i").size(20.dp).focusable())
                        }
                    }
                }
            }
            CarouselNext(Modifier.testTag("next").size(10.dp)) {}
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.left(tag: String): Float = onNodeWithTag(tag).fetchSemanticsNode().positionInRoot.x

    @Test
    fun slidesKeepTheirOwnSize() = runComposeUiTest {
        setContent { Sized() }
        waitForIdle()
        kotlin.test.assertEquals(40f, left("s1") - left("s0"))
    }

    @Test
    fun aDisabledCarouselShowsEverySlideWithoutControls() = runComposeUiTest {
        setContent { Sized(disabled = true) }
        waitForIdle()
        onNodeWithTag("next").assertDoesNotExist()
        // Two to a row, so the fifth starts the third row.
        kotlin.test.assertEquals(left("s0"), left("s4"))
        onNodeWithTag("s4").assertIsDisplayed()
    }

    @Test
    fun focusFollowsTheSlideTheArrowsBringIn() = runComposeUiTest {
        setContent { Sized() }
        onNodeWithTag("b0").requestFocus()
        onNodeWithTag("b0").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        onNodeWithTag("b1").assertIsFocused()
    }

    @Test
    @IgnoreWithoutWheelScroll
    fun aHorizontalWheelPages() = runComposeUiTest {
        val pages = mutableListOf<Pair<Int, CarouselPageReason>>()
        setContent { Sized(onPage = { p, d -> pages += p to d.reason }) }
        waitForIdle()
        onNodeWithTag("viewport").performMouseInput {
            moveTo(center)
            scroll(1f, androidx.compose.ui.test.ScrollWheel.Horizontal)
        }
        waitForIdle()
        kotlin.test.assertEquals(listOf(2 to CarouselPageReason.Scroll), pages)
    }

    @Test
    fun autoplayPausesWhileScrolledOutOfView() = runComposeUiTest {
        val scroll = androidx.compose.foundation.ScrollState(0)
        val controller = com.mikepenz.uisdk.core.change.Controller<CarouselApi>()
        mainClock.autoAdvance = false
        setContent {
            Column(Modifier.size(200.dp).verticalScroll(scroll)) {
                Carousel(defaultPlaying = true, interval = 100.milliseconds, controller = controller) { state ->
                    SideEffect { root = state }
                    CarouselViewport(Modifier.size(100.dp)) { CarouselContent { repeat(3) { CarouselItem { Box(Modifier.size(100.dp)) } } } }
                }
                Box(Modifier.size(100.dp, 900.dp))
            }
        }
        mainClock.advanceTimeBy(50)
        runOnIdle { scroll.dispatchRawDelta(500f) }
        mainClock.advanceTimeBy(50)
        kotlin.test.assertTrue(root!!.paused)
    }
}
