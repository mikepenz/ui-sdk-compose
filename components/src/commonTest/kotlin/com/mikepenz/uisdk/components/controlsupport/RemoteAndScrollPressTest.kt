package com.mikepenz.uisdk.components.controlsupport

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.components.calendar.TestParts
import com.mikepenz.uisdk.components.calendar.date
import com.mikepenz.uisdk.components.calendar.day
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.rating.Rating
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.components.tabs.TabsActivation
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.date.DateSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A remote's D-pad center activates like Enter, and dragged or scrolled elements keep the right pressed state. */
@OptIn(ExperimentalTestApi::class)
class RemoteAndScrollPressTest {
    @Test
    fun dpadCenterTogglesACheckboxOnItsRelease() = runComposeUiTest {
        setContent { Checkbox(Modifier.testTag("c")) { Box(Modifier.size(10.dp)) } }
        val box = onNodeWithTag("c").focus()
        box.performKeyInput { keyDown(Key.DirectionCenter) }
        assertEquals(ToggleableState.Off, box.prop(SemanticsProperties.ToggleableState))
        box.performKeyInput { keyUp(Key.DirectionCenter) }
        assertEquals(ToggleableState.On, box.prop(SemanticsProperties.ToggleableState))
    }

    @Test
    fun dpadCenterActivatesAManualTab() = runComposeUiTest {
        val values = mutableListOf<String?>()
        setContent {
            Tabs(defaultValue = "one", activation = TabsActivation.Manual, onValueChange = { v, _ -> values += v }) {
                TabsList {
                    Row {
                        TabsTab("one", Modifier.testTag("one").size(50.dp, 20.dp)) {}
                        TabsTab("two", Modifier.testTag("two").size(50.dp, 20.dp)) {}
                    }
                }
            }
        }
        onNodeWithTag("one").focus().performKeyInput { pressKey(Key.DirectionRight) }
        assertEquals(emptyList(), values)
        onNodeWithTag("two").performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals(listOf<String?>("two"), values)
    }

    @Test
    fun dpadCenterPicksACalendarDay() = runComposeUiTest {
        val values = mutableListOf<DateSelection?>()
        setContent { Calendar(today = date(2026, 11, 7), defaultMonth = date(2026, 11, 1), onValueChange = { v, _ -> values += v }) { TestParts() } }
        day("2026-11-07").focus().performKeyInput { pressKey(Key.DirectionRight) }
        day("2026-11-08").performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals(listOf<DateSelection?>(DateSelection.Single(date(2026, 11, 8))), values)
    }

    @Test
    fun dpadCenterClearsTheCheckedScoreLikeSpace() = runComposeUiTest {
        val values = mutableListOf<Double?>()
        setContent {
            Rating(defaultValue = 3.0, deselectable = true, onValueChange = { v, _ -> values += v }) {
                Row { repeat(5) { RatingItem(it, Modifier.size(20.dp)) { _ -> Box(Modifier.size(20.dp)) } } }
            }
        }
        slot("rating").focus().performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals(listOf<Double?>(null), values)
    }

    @Test
    fun aThumbDraggedByItsSliderStaysPressedEvenInAScrollingColumn() = runComposeUiTest {
        var pressed = false
        setContent {
            Column(Modifier.size(300.dp, 200.dp).verticalScroll(rememberScrollState())) {
                Slider(defaultValue = 0.0) {
                    SliderControl(Modifier.width(200.dp).height(20.dp)) {
                        SliderTrack(Modifier.fillMaxWidth().height(20.dp)) {
                            SliderThumb(Modifier.size(20.dp), 0) { pressed = it.interaction.pressed }
                        }
                    }
                }
                Box(Modifier.size(10.dp, 600.dp))
            }
        }
        val thumb = slot("slider-thumb")
        mainClock.autoAdvance = false
        thumb.performTouchInput { down(center) }
        mainClock.advanceTimeBy(300)
        thumb.performTouchInput {
            moveBy(Offset(60f, 0f))
            moveBy(Offset(20f, 0f))
        }
        mainClock.advanceTimeBy(100)
        assertTrue(pressed)
        thumb.performTouchInput { up() }
        mainClock.advanceTimeBy(300)
        assertFalse(pressed)
    }

    @Test
    fun colorThumbsDraggedByTheirAreaAndSliderStayPressed() = runComposeUiTest {
        var area = false
        var hue = false
        setContent {
            ColorPicker(defaultValue = "#ff0000") {
                Column {
                    ColorPickerArea(modifier = Modifier.size(200.dp, 100.dp).testTag("area")) { _ ->
                        ColorPickerAreaCanvas(Modifier.size(200.dp, 100.dp)) { }
                        ColorPickerAreaThumb(Modifier.size(20.dp)) { area = it.interaction.pressed }
                    }
                    ColorPickerSlider(modifier = Modifier.size(200.dp, 20.dp).testTag("hue")) {
                        ColorPickerSliderThumb(Modifier.size(20.dp)) { hue = it.interaction.pressed }
                    }
                }
            }
        }
        onNodeWithTag("area").performTouchInput {
            down(center)
            moveBy(Offset(30f, 10f))
        }
        waitForIdle()
        assertEquals(listOf(true, false), listOf(area, hue), "only the thumb being dragged")
        onNodeWithTag("area").performTouchInput { up() }
        onNodeWithTag("hue").performTouchInput {
            down(center)
            moveBy(Offset(30f, 0f))
        }
        waitForIdle()
        assertEquals(listOf(false, true), listOf(area, hue))
        onNodeWithTag("hue").performTouchInput { up() }
        waitForIdle()
        assertFalse(hue)
    }

    @Test
    fun aScrollThatStartsOnAStepperNeverChangesTheValue() = runComposeUiTest {
        val changes = mutableListOf<Double?>()
        val commits = mutableListOf<Double?>()
        val list = ScrollState(0)
        setContent {
            Column(Modifier.size(300.dp, 200.dp).verticalScroll(list)) {
                NumberInput(defaultValue = 0.0, onValueChange = { v, _ -> changes += v }, onValueCommit = { v, _ -> commits += v }) {
                    NumberInputIncrement(Modifier.size(40.dp).testTag("inc")) { Box(Modifier.size(40.dp)) }
                }
                Box(Modifier.size(10.dp, 600.dp))
            }
        }
        val button = onAllNodesWithTag("inc")[0]
        mainClock.autoAdvance = false
        button.performTouchInput {
            down(center)
            moveBy(Offset(0f, -60f))
            moveBy(Offset(0f, -20f))
        }
        mainClock.advanceTimeBy(1500)
        button.performTouchInput { up() }
        mainClock.advanceTimeBy(500)
        assertTrue(list.value > 0, "the column scrolled")
        assertEquals(emptyList(), changes)
        assertEquals(emptyList(), commits)
    }

    @Test
    fun aScrollAfterAHeldStepperStartedRepeatingStopsIt() = runComposeUiTest {
        var value by mutableStateOf<Double?>(0.0)
        val commits = mutableListOf<Double?>()
        setContent {
            Column(Modifier.size(300.dp, 200.dp).verticalScroll(rememberScrollState())) {
                NumberInput(value = Controlled(value), onValueChange = { v, _ -> value = v }, onValueCommit = { v, _ -> commits += v }) {
                    NumberInputIncrement(Modifier.size(40.dp).testTag("inc")) { Box(Modifier.size(40.dp)) }
                }
                Box(Modifier.size(10.dp, 600.dp))
            }
        }
        val button = onAllNodesWithTag("inc")[0]
        mainClock.autoAdvance = false
        button.performTouchInput { down(center) }
        mainClock.advanceTimeBy(500)
        assertTrue(value!! >= 1.0, "a still finger steps once held")
        button.performTouchInput {
            moveBy(Offset(0f, -60f))
            moveBy(Offset(0f, -20f))
        }
        // Read once the column has the finger: the moves take time of their own, in which it still repeats.
        val held = value
        mainClock.advanceTimeBy(1500)
        button.performTouchInput { up() }
        mainClock.advanceTimeBy(500)
        assertEquals(held, value, "no repeats while the column scrolls")
        assertEquals(listOf<Double?>(held), commits)
    }
}
