package com.mikepenz.uisdk.components.slider

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.core.color.ColorPickerReason
import com.mikepenz.uisdk.core.number.SliderReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A finger may be scrolling, so a slider takes it only once it goes along its axis, or as it lifts from a tap. */
@OptIn(ExperimentalTestApi::class)
class SliderTouchTest {
    private val changes = mutableListOf<Pair<Double, SliderReason>>()
    private val commits = mutableListOf<Double>()

    @Composable
    private fun Volume(orientation: Orientation = Orientation.Horizontal) {
        val vertical = orientation == Orientation.Vertical
        val size = if (vertical) Modifier.size(20.dp, 200.dp) else Modifier.size(200.dp, 20.dp)
        Slider(
            defaultValue = 0.0,
            orientation = orientation,
            onValueChange = { v, d -> changes += v to d.reason },
            onValueCommit = { v, _ -> commits += v },
        ) {
            SliderControl(size.testTag("control")) {
                SliderTrack(if (vertical) Modifier.fillMaxHeight().width(20.dp) else Modifier.fillMaxWidth().height(20.dp)) {
                    SliderThumb(Modifier.size(20.dp), 0)
                }
            }
        }
    }

    private fun ComposeUiTest.scrolling(): ScrollState {
        val list = ScrollState(0)
        setContent {
            Column(Modifier.size(300.dp, 200.dp).verticalScroll(list)) {
                Volume()
                Box(Modifier.size(10.dp, 600.dp))
            }
        }
        return list
    }

    private fun ComposeUiTest.value(): Float = slot("slider-thumb").prop(SemanticsProperties.ProgressBarRangeInfo)!!.current

    private fun ComposeUiTest.touch(tag: String = "control", block: TouchInjectionScope.() -> Unit) {
        onNodeWithTag(tag).performTouchInput(block)
        waitForIdle()
    }

    @Test
    fun aScrollThatStartsOnASliderChangesNothing() = runComposeUiTest {
        val list = scrolling()
        touch {
            down(center)
            moveBy(Offset(0f, -60f))
            moveBy(Offset(0f, -20f))
            up()
        }
        assertTrue(list.value > 0, "the column scrolled")
        assertEquals(emptyList(), changes)
        assertEquals(emptyList(), commits)
        assertFalse(slot("slider-thumb").hasFocus(), "a scroll focuses nothing")
    }

    @Test
    fun aTapSetsTheValueAsTheFingerLifts() = runComposeUiTest {
        scrolling()
        touch {
            down(Offset(150f, 10f))
            advanceEventTime(1_000)
        }
        assertEquals(emptyList(), changes, "nothing while the finger is down")
        touch { up() }
        assertEquals(listOf(75.0 to SliderReason.TrackPress), changes)
        assertEquals(listOf(75.0), commits)
        assertTrue(slot("slider-thumb").hasFocus())
    }

    @Test
    fun aWiggleWithinTheSlopIsStillATap() = runComposeUiTest {
        scrolling()
        touch {
            down(Offset(150f, 10f))
            moveBy(Offset(4f, 3f))
            up()
        }
        // The value is the one pressed, as for a mouse click.
        assertEquals(listOf(75.0 to SliderReason.TrackPress), changes)
    }

    @Test
    fun aFingerMovingAlongTheSliderTakesItFromTheScroll() = runComposeUiTest {
        val list = scrolling()
        touch {
            down(Offset(100f, 10f))
            // Inside the slop of every platform; Android's, at one pixel per dp, is 8.
            moveBy(Offset(6f, 0f))
        }
        assertEquals(emptyList(), changes, "still within the slop")
        touch {
            moveBy(Offset(24f, 0f))
            moveBy(Offset(10f, -80f))
            up()
        }
        assertEquals(0, list.value, "the slider has the finger")
        assertEquals(listOf(50.0 to SliderReason.TrackPress, 65.0 to SliderReason.Drag, 70.0 to SliderReason.Drag), changes)
        assertEquals(listOf(70.0), commits)
    }

    @Test
    fun aTapOnTheThumbChangesNothingAndADragFromItDoesNotJump() = runComposeUiTest {
        scrolling()
        touch { click(Offset(4f, 10f)) }
        assertEquals(emptyList(), changes)
        assertEquals(emptyList(), commits)
        assertTrue(slot("slider-thumb").hasFocus())
        touch {
            down(Offset(4f, 10f))
            moveBy(Offset(100f, 0f))
            up()
        }
        assertEquals(listOf(50.0 to SliderReason.Drag), changes)
        assertEquals(listOf(50.0), commits)
    }

    @Test
    fun aFingerThatStraysAndLiftsSetsNothing() = runComposeUiTest {
        setContent { Volume() }
        touch {
            down(Offset(150f, 10f))
            moveBy(Offset(0f, 40f))
            up()
        }
        assertEquals(emptyList(), changes)
    }

    @Test
    fun aCanceledTouchSetsNothing() = runComposeUiTest {
        scrolling()
        touch {
            down(Offset(150f, 10f))
            cancel()
        }
        assertEquals(emptyList(), changes)
        assertEquals(emptyList(), commits)
    }

    @Test
    fun aVerticalSliderLeavesASidewaysScrollAlone() = runComposeUiTest {
        val row = ScrollState(0)
        setContent {
            Row(Modifier.size(200.dp, 300.dp).horizontalScroll(row)) {
                Volume(Orientation.Vertical)
                Box(Modifier.size(600.dp, 10.dp))
            }
        }
        touch {
            down(center)
            moveBy(Offset(-60f, 0f))
            moveBy(Offset(-20f, 0f))
            up()
        }
        assertTrue(row.value > 0, "the row scrolled")
        assertEquals(emptyList(), changes)
        row.dispatchRawDelta(-row.value.toFloat())
        waitForIdle()
        changes.clear()
        commits.clear()
        touch {
            down(Offset(10f, 100f))
            moveBy(Offset(0f, -50f))
            up()
        }
        assertEquals(75.0, changes.last().first)
        assertEquals(listOf(75.0), commits)
    }

    @Test
    fun aFingerThatStopsAFlingSetsNothing() = runComposeUiTest {
        val list = LazyListState()
        mainClock.autoAdvance = false
        setContent {
            LazyColumn(Modifier.size(200.dp, 200.dp).testTag("list"), state = list) {
                items(500) { Volume() }
            }
        }
        fun scrolled() = list.firstVisibleItemIndex * 20 + list.firstVisibleItemScrollOffset
        onNodeWithTag("list").performTouchInput { swipeWithVelocity(Offset(100f, 180f), Offset(100f, 40f), 2000f) }
        mainClock.advanceTimeBy(100)
        val before = scrolled()
        mainClock.advanceTimeBy(50)
        assertTrue(scrolled() > before, "still flinging")
        onNodeWithTag("list").performTouchInput { down(Offset(150f, 100f)) }
        mainClock.advanceTimeBy(32)
        onNodeWithTag("list").performTouchInput { up() }
        mainClock.advanceTimeBy(1_000)
        assertEquals(emptyList(), changes)
        // With the list at rest the same tap works.
        onNodeWithTag("list").performTouchInput { click(Offset(150f, 100f)) }
        mainClock.advanceTimeBy(100)
        assertEquals(listOf(SliderReason.TrackPress), changes.map { it.second })
    }

    @Test
    fun aScrollThatStartsOnAColorSliderChangesNothingAndATapSetsItOnLift() = runComposeUiTest {
        val reasons = mutableListOf<ColorPickerReason>()
        var commits = 0
        val list = ScrollState(0)
        setContent {
            ColorPicker(defaultValue = "#ff0000", onValueChange = { _, d -> reasons += d.reason }, onValueCommit = { _, _ -> commits++ }) {
                Column(Modifier.size(300.dp, 200.dp).verticalScroll(list)) {
                    ColorPickerSlider(modifier = Modifier.size(200.dp, 20.dp).testTag("hue")) {
                        ColorPickerSliderThumb(Modifier.size(20.dp)) {}
                    }
                    Box(Modifier.size(10.dp, 600.dp))
                }
            }
        }
        touch("hue") {
            down(center)
            moveBy(Offset(0f, -60f))
            moveBy(Offset(0f, -20f))
            up()
        }
        assertTrue(list.value > 0, "the column scrolled")
        assertEquals(emptyList(), reasons)
        assertEquals(0, commits)
        list.dispatchRawDelta(-list.value.toFloat())
        waitForIdle()
        touch("hue") { down(center) }
        assertEquals(emptyList(), reasons, "nothing while the finger is down")
        touch("hue") { up() }
        assertEquals(listOf(ColorPickerReason.TrackPress), reasons)
        assertEquals(1, commits)
        touch("hue") {
            down(center)
            moveBy(Offset(30f, 0f))
            moveBy(Offset(10f, -80f))
            up()
        }
        assertEquals(0, list.value, "the slider has the finger")
        assertEquals(ColorPickerReason.Drag, reasons.last())
        assertEquals(2, commits)
    }

    @Test
    fun aColorAreaWaitsForTheSlopInEitherDirection() = runComposeUiTest {
        val reasons = mutableListOf<ColorPickerReason>()
        var commits = 0
        val list = ScrollState(0)
        setContent {
            ColorPicker(defaultValue = "#ff0000", onValueChange = { _, d -> reasons += d.reason }, onValueCommit = { _, _ -> commits++ }) {
                Column(Modifier.size(300.dp, 200.dp).verticalScroll(list)) {
                    ColorPickerArea(modifier = Modifier.size(200.dp, 100.dp).testTag("area")) { _ ->
                        ColorPickerAreaCanvas(Modifier.size(200.dp, 100.dp)) { }
                        ColorPickerAreaThumb(Modifier.size(20.dp)) {}
                    }
                    Box(Modifier.size(10.dp, 600.dp))
                }
            }
        }
        touch("area") { down(center) }
        assertEquals(emptyList(), reasons, "nothing while the finger is down")
        touch("area") { up() }
        assertEquals(listOf(ColorPickerReason.TrackPress), reasons)
        assertEquals(1, commits)
        reasons.clear()
        // Up and down sets a channel here, so the area has the finger and not the column.
        touch("area") {
            down(Offset(50f, 80f))
            moveBy(Offset(0f, -40f))
            up()
        }
        assertEquals(0, list.value)
        assertEquals(listOf(ColorPickerReason.TrackPress, ColorPickerReason.Drag), reasons)
        assertEquals(2, commits)
    }
}
