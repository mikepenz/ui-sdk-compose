package com.mikepenz.uisdk.components.colorpicker

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.listpopup.ownElement
import com.mikepenz.uisdk.components.listpopup.ownField
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.core.color.ColorPickerReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class OwnColorPartsTest {
    @Test
    fun ownTracksThumbsFieldsAndSwatchesJoinThePicker() = runComposeUiTest {
        val reasons = mutableListOf<ColorPickerReason>()
        var value = ""
        setContent {
            ColorPicker(
                defaultValue = "#ff0000",
                onValueChange = { v, d ->
                    value = v
                    reasons += d.reason
                },
                render = { wiring, _, content -> Column(wiring) { content() } },
            ) {
                ColorPickerArea(modifier = Modifier.size(100.dp), render = ownElement("area")) {
                    ColorPickerAreaCanvas(Modifier.fillMaxSize(), render = ownElement("canvas")) {}
                    ColorPickerAreaThumb(Modifier.size(10.dp), render = ownElement("thumb"))
                }
                ColorPickerSlider(modifier = Modifier.size(100.dp, 10.dp), render = ownElement("slider")) {
                    ColorPickerSliderThumb(Modifier.size(10.dp), render = ownElement("knob"))
                }
                ColorPickerInput(Modifier.size(100.dp, 24.dp), render = ownField("hex"))
                ColorPickerSwatch(render = ownElement("swatch")) { BasicText(api.value) }
                ColorPickerSwatches(render = ownElement("swatches")) {
                    Row { ColorPickerSwatchItem("#00ff00", Modifier.size(10.dp), render = ownElement("green")) {} }
                }
            }
        }
        assertEquals("color-picker-area", onNodeWithTag("area").prop(UiSlotKey))
        assertEquals("color-picker-area-canvas", onNodeWithTag("canvas").prop(UiSlotKey))
        // The thumb is still placed by the track: full saturation and value is the top right corner.
        val area = onNodeWithTag("area").fetchSemanticsNode().boundsInRoot
        val thumb = onNodeWithTag("thumb").fetchSemanticsNode().boundsInRoot
        assertEquals(area.topRight, thumb.center)
        onNodeWithTag("area").performMouseInput { click(center) }
        waitForIdle()
        assertEquals(ColorPickerReason.TrackPress, reasons.last())
        assertTrue(value != "#ff0000")
        press(Key.DirectionRight)
        assertEquals(ColorPickerReason.StepKey, reasons.last())
        onNodeWithTag("knob").performMouseInput { click() }
        press(Key.DirectionRight)
        assertEquals(ColorPickerReason.StepKey, reasons.last())
        onNodeWithTag("green").performMouseInput { click() }
        waitForIdle()
        assertEquals("#00ff00", value)
        assertEquals(ColorPickerReason.ItemPress, reasons.last())
        onNodeWithTag("hex").performMouseInput { click() }
        onNodeWithTag("hex").performTextReplacement("#0000ff")
        press(Key.Enter)
        assertEquals("#0000ff", value)
        assertEquals(ColorPickerReason.InputCommit, reasons.last())
    }
}
