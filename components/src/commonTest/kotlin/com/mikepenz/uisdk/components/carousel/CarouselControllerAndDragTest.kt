package com.mikepenz.uisdk.components.carousel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.carousel.CarouselPageReason
import com.mikepenz.uisdk.core.change.Controller
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CarouselControllerAndDragTest {
    @Test
    fun partsOutsideTheCarouselDriveItThroughTheController() = runComposeUiTest {
        lateinit var controller: Controller<CarouselApi>
        var outside: CarouselRootState? = null
        var previousDisabled = false
        var notified = 0
        val reasons = mutableListOf<CarouselPageReason>()
        setContent {
            controller = rememberCarouselController()
            outside = controller.state
            Column {
                CarouselPrevious(controller, Modifier.testTag("prev").size(10.dp)) { previousDisabled = it.disabled }
                CarouselNext(controller, Modifier.testTag("next").size(10.dp)) {}
                CarouselIndicatorGroup(controller) {
                    Row { repeat(3) { i -> CarouselIndicator(Modifier.testTag("i$i").size(10.dp)) {} } }
                }
                Carousel(controller = controller, onPageChange = { _, d -> reasons += d.reason }) {
                    CarouselViewport(Modifier.size(100.dp)) {
                        CarouselContent { repeat(3) { CarouselItem { Box(Modifier.fillMaxSize()) } } }
                    }
                }
            }
        }
        waitForIdle()
        val unsubscribe = controller.subscribe { notified++ }
        assertTrue(previousDisabled)
        assertEquals(3, outside?.pageCount)
        onNodeWithTag("next").performMouseInput { click() }
        waitForIdle()
        assertEquals(2, outside?.page)
        assertTrue(notified > 0)
        onNodeWithTag("i2").performMouseInput { click() }
        waitForIdle()
        assertEquals(3, outside?.page)
        assertEquals(1.0, controller.target!!.progress, 0.001)
        controller.target!!.setPage(1, CarouselPageReason.ItemPress)
        waitForIdle()
        assertEquals(listOf(CarouselPageReason.NextPress, CarouselPageReason.ItemPress, CarouselPageReason.ItemPress), reasons)
        unsubscribe()
    }

    @Test
    fun aControllerWithoutACarouselHasNoStateAndItsPartsAreDisabled() = runComposeUiTest {
        var state: CarouselRootState? = null
        var disabled = false
        setContent {
            val controller = rememberCarouselController()
            state = controller.state
            CarouselNext(controller) { disabled = it.disabled }
        }
        waitForIdle()
        assertNull(state)
        assertTrue(disabled)
    }

    @Test
    fun aFreeDragRestsBetweenPagesAndTakesTheNearestOne() = runComposeUiTest {
        lateinit var controller: Controller<CarouselApi>
        var scope: CarouselScope? = null
        var page = 0
        setContent {
            controller = rememberCarouselController()
            // A strip of thumbnails: natural slide size, several in view.
            Carousel(controller = controller, slidesPerPage = null, dragFree = true, skipSnaps = true) { state ->
                SideEffect { page = state.page }
                scope = this
                CarouselViewport(Modifier.testTag("viewport").size(100.dp, 20.dp)) {
                    CarouselContent { repeat(8) { i -> CarouselItem(Modifier.testTag("s$i")) { Box(Modifier.size(25.dp, 20.dp)) } } }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("viewport").performTouchInput {
            down(Offset(width * 0.9f, centerY))
            repeat(10) { moveBy(Offset(-width * 0.07f, 0f), delayMillis = 100) }
            // Held still before letting go: no fling.
            repeat(5) { moveBy(Offset.Zero, delayMillis = 100) }
            up()
        }
        waitForIdle()
        val progress = controller.target!!.progress
        assertTrue(progress > 0.05 && progress < 0.95, "rested at $progress")
        assertEquals(2, page)
        assertEquals("1 of 8", onNodeWithTag("s0").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].first())
        // At rest off a snap position the item progress is relative to the slide's own page.
        assertTrue(requireNotNull(scope).itemProgress(0) < 0f)
    }
}
