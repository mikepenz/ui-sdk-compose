package com.mikepenz.uisdk.components.slider

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.core.number.SliderReason
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SliderPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<Double, SliderReason>>()
    private var held: RangeSliderApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) {
            assertReplaceable("slider", "slider-value", "slider-control", "slider-track", "slider-indicator", "slider-thumb")
        }
    }

    @Test
    fun ownPartsMoveTheSameSlider() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        slot("slider-control").performMouseInput { click(Offset(width * 0.75f, centerY)) }
        val pressed = heard.last()
        slot("slider-thumb").focus()
        press(Key.DirectionLeft)
        assertEquals(SliderReason.TrackPress, pressed.second)
        assertEquals(pressed.first - 1.0, heard.last().first)
        runOnIdle { val _ = held?.setValue(listOf(10.0)) }
        assertEquals(10.0 to SliderReason.Imperative, heard.last())
    }

    @Test
    fun anElementThatPadsKeepsTrackThumbsAndPointerTogether() = runComposeUiTest {
        val padded: PartRender<SliderState> = { modifier, _, content -> Box(modifier) { Box(Modifier.padding(horizontal = 20.dp)) { content() } } }
        setContent {
            Slider(Modifier.width(240.dp), onValueChange = { v, d -> heard += v to d.reason }) {
                SliderControl(Modifier.fillMaxWidth()) {
                    SliderTrack(Modifier.fillMaxWidth().height(10.dp), render = padded) {
                        SliderIndicator(render = { modifier, _, content -> Box(modifier) { content() } }) { Box(Modifier.fillMaxSize()) }
                        SliderThumb { Box(Modifier.size(10.dp)) }
                    }
                }
            }
        }
        // The track is 200 dp inside the padding: a press three quarters along it, at 20 + 150 dp.
        slot("slider-control").performMouseInput { click(Offset(170.dp.toPx(), centerY)) }
        assertEquals(listOf(75.0), heard.map { it.first })
        slot("slider-indicator").assertHeightIsEqualTo(10.dp)
    }

    @Test
    fun aVerticalOwnTrackFillsTheHeightItWasGiven() = runComposeUiTest {
        parts.own = true
        setContent {
            Slider(defaultValue = 50.0, orientation = androidx.compose.foundation.gestures.Orientation.Vertical) {
                SliderTrack(Modifier.size(20.dp, 100.dp), render = parts.render("slider-track")) {
                    SliderIndicator { Box(Modifier.fillMaxSize()) }
                    SliderThumb { Box(Modifier.size(10.dp)) }
                }
            }
        }
        slot("slider-indicator").assertHeightIsEqualTo(50.dp).assertWidthIsEqualTo(20.dp)
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Slider(
            modifier = parts.modifier("slider").width(200.dp),
            defaultValue = 50.0,
            onValueChange = { value, details -> heard += value to details.reason },
            render = parts.render("slider"),
        ) {
            held = api
            Column {
                SliderValue(parts.modifier("slider-value"), render = parts.render("slider-value")) { BasicText(it.text) }
                SliderControl(parts.modifier("slider-control").fillMaxWidth(), render = parts.render("slider-control")) {
                    SliderTrack(parts.modifier("slider-track").fillMaxWidth().height(20.dp), render = parts.render("slider-track")) {
                        SliderIndicator(parts.modifier("slider-indicator"), render = parts.render("slider-indicator")) {
                            Box(Modifier.fillMaxSize())
                        }
                        SliderThumb(modifier = parts.modifier("slider-thumb"), render = parts.render("slider-thumb")) {
                            Box(Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}
