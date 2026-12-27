package com.mikepenz.uisdk.components.datepicker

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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.calendar.date
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.listpopup.hasTag
import com.mikepenz.uisdk.components.listpopup.ownElement
import com.mikepenz.uisdk.components.listpopup.ownField
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.components.timeinput.TimeInput
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.date.DatePickerOpenReason
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import com.mikepenz.uisdk.core.date.IsoDate
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class OwnDatePartsTest {
    @Test
    fun ownSegmentsOfDateAndTimeInputsTakeKeys() = runComposeUiTest {
        var day: IsoDate? = null
        var time: String? = null
        setContent {
            Column {
                DateInput(defaultValue = IsoDate.parse("2026-01-02")!!, onValueChange = { v, _ -> day = v }, render = ownElement("date")) { info ->
                    Row {
                        info.segments.indices.forEach { i ->
                            DateInputSegment(i, render = ownElement("d$i")) { BasicText("${it.segment.text} ${api.value}") }
                        }
                    }
                }
                TimeInput(defaultValue = "10:30", onValueChange = { v, _ -> time = v }, render = ownElement("time")) { info ->
                    Row {
                        info.segments.indices.forEach { i -> TimeInputSegment(i, render = ownElement("t$i")) { BasicText(it.segment.text) } }
                    }
                }
            }
        }
        assertEquals("date-input", onNodeWithTag("date").prop(UiSlotKey))
        assertEquals("date-input-segment", onNodeWithTag("d0").prop(UiSlotKey))
        onNodeWithTag("d0").performMouseInput { click() }
        press(Key.DirectionUp)
        assertEquals(IsoDate.parse("2026-02-02")!!, day)
        assertEquals("time-input-segment", onNodeWithTag("t0").prop(UiSlotKey))
        onNodeWithTag("t0").performMouseInput { click() }
        press(Key.DirectionUp)
        assertEquals("11:30", time)
    }

    @Test
    fun ownPartsOfADatePickerTypeOpenPickAndClear() = runComposeUiTest {
        val values = mutableListOf<Pair<DateSelection, DateValueReason>>()
        val opens = mutableListOf<DatePickerOpenReason>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(
                    today = date(2026, 11, 7),
                    onValueChange = { v, d -> values += v.sel() to d.reason },
                    onOpenChange = { _, d -> opens += d.reason },
                ) {
                    Column {
                        DatePickerTextInput(modifier = Modifier.size(120.dp, 24.dp), render = ownField("typed"))
                        DatePickerInput(render = ownElement("segmented")) { info ->
                            Row { info.segments.indices.forEach { i -> DateInputSegment(i) { BasicText(it.segment.text) } } }
                        }
                        DatePickerTrigger(render = ownElement("trigger")) { BasicText("open ${api.value != DateSelection.Empty}") }
                        DatePickerHint(render = ownElement("hint")) { BasicText(it.placeholder) }
                        DatePickerClear(render = ownElement("clear")) { BasicText("x") }
                    }
                    DatePickerContent(render = ownElement("surface")) {
                        this@DatePicker.DatePickerPreset(DateSelection.Single(date(2026, 11, 20)), render = ownElement("preset")) { BasicText("20th") }
                    }
                }
            }
        }
        assertEquals("date-picker-input", onNodeWithTag("segmented").prop(UiSlotKey))
        assertEquals("date-picker-hint", onNodeWithTag("hint").prop(UiSlotKey))
        onNodeWithTag("typed").performMouseInput { click() }
        onNodeWithTag("typed").performTextInput("11/10/2026")
        press(Key.Enter)
        assertEquals(DateSelection.Single(date(2026, 11, 10)) to DateValueReason.InputCommit, values.last())
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals(DatePickerOpenReason.TriggerPress, opens.last())
        assertEquals(true, hasTag("surface"))
        onNodeWithTag("preset").performMouseInput { click() }
        waitForIdle()
        assertEquals(DateSelection.Single(date(2026, 11, 20)) to DateValueReason.PresetPress, values.last())
        onNodeWithTag("clear").performMouseInput { click() }
        waitForIdle()
        assertEquals(DateSelection.Empty to DateValueReason.ClearPress, values.last())
    }
}
