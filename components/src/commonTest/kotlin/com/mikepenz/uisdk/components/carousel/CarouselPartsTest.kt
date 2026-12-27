package com.mikepenz.uisdk.components.carousel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.core.carousel.CarouselPageReason
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CarouselPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<Int, CarouselPageReason>>()
    private var held: CarouselApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) {
            assertReplaceable(
                "carousel", "carousel-viewport", "carousel-content", "carousel-item", "carousel-previous", "carousel-next",
                "carousel-indicator-group", "carousel-indicator", "carousel-play-toggle",
            )
        }
    }

    @Test
    fun ownPartsDriveTheSameCarousel() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        slot("carousel-next").performMouseInput { click() }
        slot("carousel-viewport").focus()
        press(Key.DirectionRight)
        onAllNodes(hasSlot("carousel-indicator")).onFirst().performMouseInput { click() }
        assertEquals(listOf(2, 3, 1), heard.map { it.first })
        runOnIdle { val _ = held?.setPage(2) }
        assertEquals(2 to CarouselPageReason.Imperative, heard.last())
    }

    @Test
    fun slidesAreSizedByWhatAnOwnViewportGivesItsContent() = runComposeUiTest {
        setContent {
            Carousel(Modifier.width(200.dp)) {
                CarouselViewport(
                    Modifier.fillMaxWidth(),
                    render = { modifier, _, content -> Box(modifier) { Box(Modifier.padding(20.dp)) { content() } } },
                ) {
                    CarouselContent {
                        repeat(3) { CarouselItem(Modifier.fillMaxWidth()) { Box(Modifier.height(20.dp)) } }
                    }
                }
            }
        }
        waitForIdle()
        onAllNodes(hasSlot("carousel-item")).onFirst().assertWidthIsEqualTo(160.dp)
    }

    @Test
    fun ownButtonsOutsideTheCarouselDriveIt() = runComposeUiTest {
        parts.own = true
        setContent {
            val controller = rememberCarouselController()
            Column {
            CarouselNext(controller, render = parts.render("carousel-next")) { BasicText(">") }
            Carousel(Modifier.width(100.dp), controller = controller, onPageChange = { p, d -> heard += p to d.reason }) {
                CarouselViewport {
                    CarouselContent { repeat(3) { CarouselItem(Modifier.fillMaxWidth()) { Box(Modifier.height(20.dp)) } } }
                }
            }
            }
        }
        slot("carousel-next").performMouseInput { click() }
        assertEquals(listOf(2), heard.map { it.first })
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Carousel(
            modifier = parts.modifier("carousel").width(200.dp),
            onPageChange = { page, details -> heard += page to details.reason },
            render = parts.render("carousel"),
        ) {
            held = api
            Column {
            CarouselViewport(parts.modifier("carousel-viewport").fillMaxWidth(), render = parts.render("carousel-viewport")) {
                CarouselContent(parts.modifier("carousel-content"), render = parts.render("carousel-content")) {
                    repeat(3) {
                        CarouselItem(parts.modifier("carousel-item").fillMaxWidth(), render = parts.render("carousel-item")) {
                            Box(Modifier.height(20.dp)) { BasicText("slide") }
                        }
                    }
                }
            }
            CarouselPrevious(parts.modifier("carousel-previous").size(20.dp), render = parts.render("carousel-previous")) { BasicText("<") }
            CarouselNext(parts.modifier("carousel-next").size(20.dp), render = parts.render("carousel-next")) { BasicText(">") }
            CarouselPlayToggle(parts.modifier("carousel-play-toggle"), render = parts.render("carousel-play-toggle")) { BasicText("p") }
            CarouselIndicatorGroup(parts.modifier("carousel-indicator-group"), render = parts.render("carousel-indicator-group", { modifier, _, content -> Row(modifier) { content() } })) {
                repeat(3) {
                    CarouselIndicator(parts.modifier("carousel-indicator").size(20.dp), render = parts.render("carousel-indicator")) {
                        BasicText("o")
                    }
                }
            }
            }
        }
    }
}
