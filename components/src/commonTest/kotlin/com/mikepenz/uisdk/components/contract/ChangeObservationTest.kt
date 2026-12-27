package com.mikepenz.uisdk.components.contract

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.carousel.Carousel
import com.mikepenz.uisdk.components.collapsible.Collapsible
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.components.controlsupport.TEST_TODAY
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.runSynchronously
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.datepicker.sel
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.otpinput.OtpInput
import com.mikepenz.uisdk.components.passwordinput.PasswordInput
import com.mikepenz.uisdk.components.rating.Rating
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.toggle.Toggle
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.compose.change.ObserveChanges
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.ChangeObserver
import com.mikepenz.uisdk.core.change.ObservedChange
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.history.HistoryRecorder
import com.mikepenz.uisdk.core.history.REDACTED_VALUE
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Components with their own core state report to `ObserveChanges`, and can be put back by a `HistoryRecorder`. */
@OptIn(ExperimentalTestApi::class)
class ChangeObservationTest {
    private class Log : ChangeObserver {
        val changes = mutableListOf<ObservedChange>()
        val recorder = HistoryRecorder()

        override fun onChange(change: ObservedChange) {
            changes += change
            recorder.onChange(change)
        }

        override fun onRemoved(ref: String) = recorder.onRemoved(ref)

        fun last(): ObservedChange = changes.last()
    }

    private val digits = listOf(Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)

    private fun ComposeUiTest.observed(log: Log, content: @Composable () -> Unit) {
        setContent { ObserveChanges(log) { PopupHost(Modifier.fillMaxSize()) { Column { content() } } } }
    }

    private fun ComposeUiTest.undo(log: Log) {
        runOnIdle { val _ = runSynchronously { log.recorder.undo() } }
        waitForIdle()
    }

    private fun ComposeUiTest.press(key: Key) {
        onAllNodes(isFocused())[0].performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.click(tag: String) {
        onNodeWithTag(tag).performMouseInput { click() }
        waitForIdle()
    }

    @Test
    fun sliderReportsAndUndoes() = runComposeUiTest {
        val log = Log()
        var now = 50.0
        observed(log) {
            Slider(defaultValue = 50.0, onValueChange = { v, _ -> now = v }) { info ->
                SliderControl(Modifier.size(200.dp, 20.dp)) { SliderThumb(Modifier.size(20.dp).testTag("thumb"), 0) {} }
            }
        }
        onNodeWithTag("thumb").focus()
        waitForIdle()
        press(Key.DirectionRight)
        assertEquals("value", log.last().key)
        assertEquals(51.0, log.last().value)
        assertEquals(50.0, log.last().previous)
        assertEquals("step-key", log.last().reasonId)
        undo(log)
        assertEquals(50.0, now)
    }

    @Test
    fun numberRatingAndTextReportAndUndo() = runComposeUiTest {
        val log = Log()
        var text = ""
        var number: Double? = null
        var score: Double? = null
        observed(log) {
            Input(Modifier.size(100.dp, 20.dp).testTag("text"), onValueChange = { v, _ -> text = v })
            NumberInput(onValueChange = { v, _ -> number = v }) { NumberInputControl(Modifier.size(100.dp, 20.dp).testTag("number")) }
            Rating(onValueChange = { v, _ -> score = v }) {
                Row { repeat(5) { RatingItem(it, Modifier.size(20.dp).testTag("star-$it")) { Box(Modifier.size(20.dp)) } } }
            }
        }
        onNodeWithTag("text").performTextInput("hi")
        waitForIdle()
        assertEquals("hi" to "", log.last().value to log.last().previous)
        undo(log)
        assertEquals("", text)

        onNodeWithTag("number").performTextInput("12")
        waitForIdle()
        assertEquals(12.0, log.last().value)
        assertNull(log.last().previous)
        undo(log)
        assertNull(number)

        click("star-2")
        assertEquals(3.0, log.last().value)
        undo(log)
        assertNull(score)
    }

    @Test
    fun secretsAreRedacted() = runComposeUiTest {
        val log = Log()
        observed(log) {
            PasswordInput { PasswordInputControl(Modifier.size(100.dp, 20.dp).testTag("password")) }
            Input(Modifier.size(100.dp, 20.dp).testTag("pin"), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
            OtpInput { OtpInputGroup { Row { repeat(6) { OtpInputSlot(it, Modifier.size(20.dp)) {} } } } }
        }
        onNodeWithTag("password").performTextInput("hunter2")
        waitForIdle()
        onNodeWithTag("pin").performTextInput("1234")
        waitForIdle()
        slot("otp-input").performTextInput("99")
        waitForIdle()
        assertEquals(3, log.changes.size)
        log.changes.forEach { change ->
            assertTrue(change.redacted, change.toString())
            assertEquals(REDACTED_VALUE, change.value)
            assertEquals(REDACTED_VALUE, change.previous)
            assertNull(change.restore)
        }
        assertTrue(log.recorder.history.entries().all { it.value == REDACTED_VALUE })
    }

    @Test
    fun dateAndTokenInputsReportAndUndo() = runComposeUiTest {
        val log = Log()
        var date: IsoDate? = null
        var tokens = ""
        observed(log) {
            DateInput(today = TEST_TODAY, onValueChange = { v, _ -> date = v }) { info ->
                Row {
                    info.segments.forEachIndexed { i, _ ->
                        DateInputSegment(i, Modifier.size(24.dp, 20.dp).testTag("seg-$i")) { Box(Modifier.size(24.dp, 20.dp)) }
                    }
                }
            }
            TokenInput(ime = false, onValueChange = { v, _ -> tokens = v.toString() }) {
                TokenInputEditor(Modifier.size(200.dp, 40.dp).testTag("editor"), renderText = { Box(Modifier.size(20.dp)) }, renderToken = { Box(Modifier.size(20.dp)) })
            }
        }
        click("seg-0")
        "03072026".forEach { press(digits[it.digitToInt()]) }
        assertEquals("value", log.last().key)
        assertEquals("2026-03-07", log.last().value)
        undo(log)
        assertNull(date)

        slot("token-input-editor").focus()
        waitForIdle()
        val before = log.changes.size
        press(Key.A)
        assertEquals(before + 1, log.changes.size)
        undo(log)
        assertEquals("[]", tokens)
    }

    @Test
    fun datePickerReportsOneValueChangeAndItsOpenStateApart() = runComposeUiTest {
        val log = Log()
        var value: DateSelection = DateSelection.Empty
        observed(log) {
            DatePicker(today = IsoDate(2026, 11, 1), onValueChange = { v, _ -> value = v.sel() }) {
                Row {
                    DatePickerInput { info ->
                        Row {
                            info.segments.forEachIndexed { i, _ ->
                                DateInputSegment(i, Modifier.size(24.dp, 20.dp).testTag("seg-$i")) { Box(Modifier.size(24.dp, 20.dp)) }
                            }
                        }
                    }
                    DatePickerTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(30.dp)) }
                }
                DatePickerContent { Box(Modifier.size(50.dp)) }
            }
        }
        click("seg-0")
        "11052026".forEach { press(digits[it.digitToInt()]) }
        assertEquals(listOf("value"), log.changes.map { it.key })
        assertEquals(DateSelection.Single(IsoDate(2026, 11, 5)), log.last().value)

        click("trigger")
        assertEquals("open" to true, log.last().key to log.last().value)
        assertEquals(2, log.changes.size)
        assertEquals(1, log.recorder.history.entries().size, "history leaves `open` alone")

        undo(log)
        assertEquals(DateSelection.Empty, value)
    }

    @Test
    fun colorAndCarouselReport() = runComposeUiTest {
        val log = Log()
        var color = "#ff0000"
        var page = 1
        observed(log) {
            ColorPicker(defaultValue = "#ff0000", onValueChange = { v, _ -> color = v }) {
                ColorPickerSlider(modifier = Modifier.size(200.dp, 20.dp)) {
                    ColorPickerSliderThumb(Modifier.size(10.dp).testTag("hue"))
                }
            }
            Carousel(onPageChange = { p, _ -> page = p }) {
                Column {
                    CarouselNext(Modifier.testTag("next").size(20.dp)) {}
                    CarouselViewport(Modifier.size(100.dp)) {
                        CarouselContent { repeat(3) { CarouselItem { Box(Modifier.fillMaxSize()) } } }
                    }
                }
            }
        }
        onNodeWithTag("hue").focus()
        waitForIdle()
        press(Key.DirectionRight)
        assertEquals("value", log.last().key)
        assertEquals("#ff0000", log.last().previous)
        assertEquals(color, log.last().value)
        undo(log)
        assertEquals("#ff0000", color)

        click("next")
        assertEquals("page", log.last().key)
        assertEquals(2 to 1, log.last().value to log.last().previous)
        runOnIdle { assertTrue(log.last().restore!!.invoke(1)) }
        waitForIdle()
        assertEquals(1, page)
    }

    @Test
    fun checkedPressedAndOpenAreNotCalledValue() = runComposeUiTest {
        val log = Log()
        observed(log) {
            Switch(Modifier.size(20.dp).testTag("switch")) {}
            Toggle(Modifier.testTag("toggle")) { Box(Modifier.size(20.dp)) }
            Collapsible { CollapsibleTrigger(Modifier.testTag("fold")) { Box(Modifier.size(20.dp)) } }
            Select(listOf(ListOption("a", "Apple"))) {
                SelectTrigger(Modifier.testTag("select").size(100.dp, 20.dp)) { SelectValue() }
            }
        }
        click("switch")
        assertEquals("checked", log.last().key)
        click("toggle")
        assertEquals("pressed", log.last().key)
        click("fold")
        assertEquals("open", log.last().key)
        click("select")
        assertEquals("open" to "trigger-press", log.last().key to log.last().reasonId)
        assertEquals(listOf("checked", "pressed"), log.recorder.history.entries().map { it.key })
    }

    @Test
    fun aSearchBoxReportsItsTextAsAQuery() = runComposeUiTest {
        val log = Log()
        observed(log) {
            com.mikepenz.uisdk.components.combobox.Combobox(listOf(ListOption("a", "Apple"))) {
                ComboboxInput(Modifier.size(100.dp, 20.dp).testTag("search"))
            }
        }
        onNodeWithTag("search").performTextInput("ap")
        waitForIdle()
        assertTrue(log.changes.any { it.key == "query" && it.value == "ap" }, log.changes.toString())
        assertTrue(log.changes.none { it.key == "value" })
        assertTrue(onAllNodes(hasSlot("combobox-input")).fetchSemanticsNodes().isNotEmpty())
    }
}
