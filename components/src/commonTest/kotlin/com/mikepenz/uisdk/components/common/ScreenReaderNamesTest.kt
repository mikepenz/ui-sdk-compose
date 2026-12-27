package com.mikepenz.uisdk.components.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.calendar.TestParts
import com.mikepenz.uisdk.components.calendar.date
import com.mikepenz.uisdk.components.calendar.day
import com.mikepenz.uisdk.components.carousel.Carousel
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.components.controlsupport.TEST_TODAY
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.datepicker.DateRangePicker
import com.mikepenz.uisdk.components.fileinput.FileEntry
import com.mikepenz.uisdk.components.fileinput.FileInput
import com.mikepenz.uisdk.components.imagecropper.HandlePosition
import com.mikepenz.uisdk.components.imagecropper.ImageCropper
import com.mikepenz.uisdk.components.imagecropper.ImageSize
import com.mikepenz.uisdk.components.resizable.Resizable
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import com.mikepenz.uisdk.core.date.DateNames
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.IsoDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** The names and errors the components give a screen reader come from [LocalScreenReaderStrings]. */
@OptIn(ExperimentalTestApi::class)
class ScreenReaderNamesTest {
    private val german = DateNames(
        months = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember"),
        monthsShort = listOf("Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez"),
        weekdays = listOf("Sonntag", "Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag"),
        weekdaysShort = listOf("So", "Mo", "Di", "Mi", "Do", "Fr", "Sa"),
        weekdaysNarrow = listOf("S", "M", "D", "M", "D", "F", "S"),
    )

    private val words = ScreenReaderStrings(
        position = { p, c -> "$p von $c" },
        calendarDay = { d, n -> "${n.weekdays[d.weekday]}, ${d.day}. ${n.months[d.month - 1]} ${d.year}" },
        chooseDate = "Datum wählen",
        chosenDate = { d, n -> "Gewählt: ${d.day}. ${n.months[d.month - 1]}" },
        chosenRange = { r, _ -> "Gewählt: ${r.start} bis ${r.end}" },
        dateInput = "Datum",
        startDateInput = "Von",
        endDateInput = "Bis",
        clearDate = "Datum löschen",
        invalidDate = "Kein Datum",
        dateSegment = { "Feld ${it.name}" },
        invalidValue = "Ungültig",
        resizablePanels = "Teilbare Flächen",
        removeFile = { "$it entfernen" },
        cropArea = { w, h, x, y -> "$w mal $h bei $x, $y" },
        cropHandle = { "Griff ${it.name}" },
        colorChannel = { "Kanal ${it.id}" },
        colorChannelPair = { x, y -> "$x und $y" },
    )

    private fun ComposeUiTest.german(content: @Composable () -> Unit) = setContent {
        CompositionLocalProvider(LocalScreenReaderStrings provides words) { PopupHost { Box(Modifier.size(600.dp, 600.dp)) { content() } } }
    }

    private fun ComposeUiTest.name(tag: String): String? = onNodeWithTag(tag).prop(SemanticsProperties.ContentDescription)?.single()

    @Test
    fun aDayIsNamedInTheOrderTheStringsGiveIt() = runComposeUiTest {
        german { com.mikepenz.uisdk.components.calendar.Calendar(today = TEST_TODAY, defaultMonth = date(2026, 11, 1), names = german) { TestParts() } }
        assertEquals("Dienstag, 10. November 2026", day("2026-11-10").prop(SemanticsProperties.ContentDescription)?.single())
    }

    @Test
    fun aDatePickerNamesItsPartsFromTheStrings() = runComposeUiTest {
        german {
            DatePicker(today = TEST_TODAY, names = german, defaultValue = date(2026, 11, 10)) {
                Row {
                    DatePickerInput(modifier = Modifier.testTag("input")) { info ->
                        Row { info.segments.indices.forEach { DateInputSegment(it, Modifier.size(24.dp).testTag("seg-$it")) { } } }
                    }
                    DatePickerTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(30.dp)) }
                    DatePickerClear(Modifier.testTag("clear")) { Box(Modifier.size(30.dp)) }
                }
                DatePickerContent(Modifier.testTag("content")) { TestParts() }
            }
        }
        assertEquals("Gewählt: 10. November", name("trigger"))
        assertEquals("Datum löschen", name("clear"))
        assertEquals("Feld Month", name("seg-0"))
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals("Datum wählen", slot("date-picker-content").prop(SemanticsProperties.PaneTitle))
        assertEquals("Dienstag, 10. November 2026", day("2026-11-10").prop(SemanticsProperties.ContentDescription)?.single())
        onNodeWithTag("clear").performMouseInput { click() }
        waitForIdle()
        assertEquals("Datum wählen", name("trigger"))
    }

    @Test
    fun aRangePickerAndItsTextInputsAreNamedFromTheStrings() = runComposeUiTest {
        german {
            DateRangePicker(today = TEST_TODAY, defaultValue = DateRange(date(2026, 11, 10), date(2026, 11, 12))) {
                Row {
                    DatePickerTextInput(modifier = Modifier.testTag("from"))
                    DatePickerTextInput(end = true, modifier = Modifier.testTag("to"))
                    DatePickerTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(30.dp)) }
                }
            }
        }
        assertEquals("Von", name("from"))
        assertEquals("Bis", name("to"))
        assertEquals("Gewählt: 2026-11-10 bis 2026-11-12", name("trigger"))
    }

    @Test
    fun aTextInputWithoutADateSaysSoInTheStringsWords() = runComposeUiTest {
        german {
            DatePicker(today = TEST_TODAY) {
                DatePickerTextInput(modifier = Modifier.testTag("input"))
            }
        }
        assertEquals("Datum", name("input"))
        onNodeWithTag("input").performTextInput("nichts")
        onNodeWithTag("input").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("Kein Datum", onNodeWithTag("input").prop(SemanticsProperties.Error))
    }

    @Test
    fun theSegmentsOfADateFieldAreNamedFromTheStrings() = runComposeUiTest {
        german {
            DateInput(today = TEST_TODAY, defaultValue = IsoDate.parse("2026-11-10")!!, max = IsoDate.parse("2026-01-01")!!) { info ->
                Row { info.segments.indices.forEach { DateInputSegment(it, Modifier.size(24.dp).testTag("seg-$it")) { } } }
            }
        }
        assertEquals("Feld Month", name("seg-0"))
        assertEquals("Ungültig", onNodeWithTag("seg-0").prop(SemanticsProperties.Error))
    }

    @Test
    fun aSlideSaysWhereItIsWithThePositionWords() = runComposeUiTest {
        german {
            Carousel(Modifier.size(200.dp)) {
                CarouselViewport(Modifier.size(200.dp)) {
                    CarouselContent { repeat(3) { i -> CarouselItem(Modifier.size(200.dp).testTag("s$i")) { } } }
                }
            }
        }
        waitForIdle()
        assertEquals("1 von 3", name("s0"))
    }

    @Test
    fun resizablePanelsAndAFileAreNamedFromTheStrings() = runComposeUiTest {
        german {
            Row {
                Resizable(Modifier.size(200.dp, 100.dp).testTag("group")) { ResizablePanel(id = "a") { } }
                FileInput(defaultValue = listOf(FileEntry("a.png", 10))) {
                    FileInputList { files ->
                        files.forEachIndexed { i, file ->
                            FileInputItem(file, i) { FileInputItemRemove(Modifier.size(20.dp).testTag("remove")) { } }
                        }
                    }
                }
            }
        }
        assertEquals("Teilbare Flächen", name("group"))
        assertEquals("a.png entfernen", name("remove"))
    }

    @Test
    fun aCropperSaysItsSelectionAndHandlesInTheStringsWords() = runComposeUiTest {
        german {
            ImageCropper(imageSize = ImageSize(400, 200)) {
                ImageCropperViewport(Modifier.size(400.dp, 200.dp)) {
                    ImageCropperImage { }
                    ImageCropperSelection(Modifier.testTag("selection")) { ImageCropperHandle(HandlePosition.NE, Modifier.size(10.dp).testTag("handle")) }
                }
            }
        }
        waitForIdle()
        assertEquals("320 mal 160 bei 40, 20", onNodeWithTag("selection").stateText())
        assertEquals("Griff NE", name("handle"))
    }

    @Test
    fun theThumbsOfAColorPickerAreNamedFromTheStrings() = runComposeUiTest {
        german {
            ColorPicker(defaultValue = "#804020") {
                ColorPickerArea(modifier = Modifier.size(200.dp, 100.dp)) { ColorPickerAreaThumb(Modifier.size(10.dp).testTag("area-thumb")) }
                ColorPickerSlider(modifier = Modifier.size(200.dp, 20.dp)) { ColorPickerSliderThumb(Modifier.size(10.dp).testTag("hue-thumb")) }
                ColorPickerChannelInput(modifier = Modifier.size(60.dp, 24.dp).testTag("channel"))
            }
        }
        assertEquals("Kanal saturation und Kanal brightness", name("area-thumb"))
        assertEquals("Kanal saturation 75, Kanal brightness 50.2", onNodeWithTag("area-thumb").stateText())
        assertEquals("Kanal hue", name("hue-thumb"))
        assertEquals("Kanal hue", name("channel"))
    }
}
