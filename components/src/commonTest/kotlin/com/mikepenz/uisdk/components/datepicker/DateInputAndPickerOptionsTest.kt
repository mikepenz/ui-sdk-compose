package com.mikepenz.uisdk.components.datepicker

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.components.calendar.CalendarApi
import com.mikepenz.uisdk.components.calendar.TestParts
import com.mikepenz.uisdk.components.calendar.currentDate
import com.mikepenz.uisdk.components.calendar.date
import com.mikepenz.uisdk.components.calendar.day
import com.mikepenz.uisdk.components.calendar.rememberCalendarController
import com.mikepenz.uisdk.components.controlsupport.TEST_TODAY
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.dateinput.DateInputScope
import com.mikepenz.uisdk.components.dateinput.DateInputSegmentState
import com.mikepenz.uisdk.components.dateinput.DateInputState
import com.mikepenz.uisdk.components.dateinput.DateTimeInput
import com.mikepenz.uisdk.components.timeinput.TimeInput
import com.mikepenz.uisdk.components.timeinput.TimeInputState
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.date.DateGranularity
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSegmentType
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateTimeValue
import com.mikepenz.uisdk.core.date.DateValueReason
import com.mikepenz.uisdk.core.date.HourCycle
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.date.MonthChangeReason
import com.mikepenz.uisdk.core.date.localeHourCycle
import com.mikepenz.uisdk.core.popup.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DateInputAndPickerOptionsTest {
    private val nov = date(2026, 11, 1)
    private var info: DateInputState? = null

    @androidx.compose.runtime.Composable
    private fun DateInputScope.Segments(state: DateInputState) {
        info = state
        Row {
            state.segments.forEachIndexed { i, _ ->
                DateInputSegment(i, Modifier.size(24.dp, 20.dp).testTag("seg-$i")) { Box(Modifier.size(24.dp, 20.dp)) }
            }
        }
    }

    private fun ComposeUiTest.press(tag: String, keys: List<Key>) {
        keys.forEach { key -> onNodeWithTag(tag).performKeyInput { pressKey(key) } }
        waitForIdle()
    }

    /** Sends [keys] to whatever segment holds focus, as a user typing does. */
    private fun ComposeUiTest.type(keys: List<Key>) {
        keys.forEach { key ->
            onAllNodes(androidx.compose.ui.test.isFocused())[0].performKeyInput { pressKey(key) }
            waitForIdle()
        }
    }

    @Test
    fun aSeparatorMovesOnAndIsSwallowedAfterAnAutomaticAdvance() = runComposeUiTest {
        setContent { DateInput(today = TEST_TODAY) { Segments(it) } }
        onNodeWithTag("seg-0").focus()
        type(listOf(Key.One, Key.Slash))
        assertTrue(onNodeWithTag("seg-2").hasFocus())
        type(listOf(Key.One, Key.Six, Key.Slash, Key.Two, Key.Zero, Key.Two, Key.Six))
        assertEquals(IsoDate.parse("2026-01-16")!!, info?.value)
    }

    @Test
    fun typingSeparatorsOverAFilledValueKeepsEverySegment() = runComposeUiTest {
        setContent { DateInput(today = TEST_TODAY, defaultValue = IsoDate.parse("2026-01-02")!!) { Segments(it) } }
        onNodeWithTag("seg-0").focus()
        type(listOf(Key.One, Key.Zero, Key.Slash, Key.One, Key.Six, Key.Slash, Key.Two, Key.Zero, Key.Two, Key.Seven))
        assertEquals(IsoDate.parse("2027-10-16")!!, info?.value)
    }

    @Test
    fun aSeparatorInAnEmptySegmentStays() = runComposeUiTest {
        setContent { DateInput(today = TEST_TODAY) { Segments(it) } }
        onNodeWithTag("seg-0").focus()
        type(listOf(Key.Slash))
        assertTrue(onNodeWithTag("seg-0").hasFocus())
    }

    @Test
    fun arrowsFollowTheScreenOrderInRightToLeft() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { DateInput(today = TEST_TODAY) { Segments(it) } } }
        onNodeWithTag("seg-0").focus()
        press("seg-0", listOf(Key.DirectionLeft))
        assertTrue(onNodeWithTag("seg-2").hasFocus())
        press("seg-2", listOf(Key.DirectionRight))
        assertTrue(onNodeWithTag("seg-0").hasFocus())
    }

    @Test
    fun timeOfDayBoundsMakeADateTimeInvalid() = runComposeUiTest {
        setContent {
            DateTimeInput(today = TEST_TODAY, defaultValue = DateTimeValue(IsoDate.parse("2026-11-02")!!, 8, 0), granularity = DateGranularity.Minute, min = DateTimeValue(IsoDate.parse("2026-11-02")!!, 9, 0)) { Segments(it) }
        }
        waitForIdle()
        assertEquals(true, info?.invalid)
    }

    @Test
    fun timeInputTakesTheLocalesClockAndReportsMissingValues() = runComposeUiTest {
        var state: TimeInputState? = null
        var segment: DateInputSegmentState? = null
        setContent {
            TimeInput(locale = "en-US", required = true, max = "10:00") { s ->
                state = s
                Row { s.segments.indices.forEach { i -> TimeInputSegment(i) { if (i == 0) segment = it } } }
            }
        }
        waitForIdle()
        val last = requireNotNull(state)
        assertTrue(last.segments.any { it.type == DateSegmentType.DayPeriod })
        assertTrue(last.valueMissing)
        assertEquals(true, segment?.required)
        assertEquals(HourCycle.H24, localeHourCycle("de-DE"))
        assertEquals(HourCycle.H12, localeHourCycle("en"))
    }

    @androidx.compose.runtime.Composable
    private fun DatePickerScope.TextParts(range: Boolean = false, presets: @androidx.compose.runtime.Composable () -> Unit = {}) {
        Column {
            DatePickerTextInput(modifier = Modifier.size(120.dp, 20.dp).testTag("start"))
            if (range) DatePickerTextInput(end = true, modifier = Modifier.size(120.dp, 20.dp).testTag("end"))
            DatePickerTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(30.dp)) }
            DatePickerClear(Modifier.testTag("clear")) { Box(Modifier.size(20.dp)) }
        }
        DatePickerContent(Modifier.testTag("content")) {
            presets()
            BasicText(it.presentation.name, Modifier.testTag("presentation"))
            TestParts()
        }
    }

    private fun ComposeUiTest.text(tag: String): String = onNodeWithTag(tag).prop(SemanticsProperties.EditableText)?.text.orEmpty()

    private fun ComposeUiTest.enter(tag: String, value: String) {
        onNodeWithTag(tag).performTextReplacement(value)
        press(tag, listOf(Key.Enter))
    }

    @Test
    fun textInputParsesTypedTextAndKeepsInvalidTextVisible() = runComposeUiTest {
        val values = mutableListOf<Pair<DateSelection, DateValueReason>>()
        var invalid = false
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(today = date(2026, 11, 7), onValueChange = { v, d -> values += v.sel() to d.reason }) { invalid = it.invalid; TextParts() }
            }
        }
        enter("start", "Nov 20")
        assertEquals("11/20/2026", text("start"))
        enter("start", "02/30/2026")
        assertEquals("02/30/2026", text("start"))
        assertTrue(invalid)
        enter("start", "")
        assertEquals(
            listOf<Pair<DateSelection, DateValueReason>>(
                DateSelection.Single(date(2026, 11, 20)) to DateValueReason.InputCommit,
                DateSelection.Empty to DateValueReason.InputCommit,
            ),
            values,
        )
    }

    @Test
    fun textInputsSetARangeOnceBothEndsAreValid() = runComposeUiTest {
        val values = mutableListOf<DateSelection>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DateRangePicker(today = date(2026, 11, 7), onValueChange = { v, _ -> values += v.sel() }) { TextParts(range = true) }
            }
        }
        enter("start", "11/10/2026")
        assertTrue(values.isEmpty())
        enter("end", "11122026")
        assertEquals(listOf<DateSelection>(DateSelection.Span(DateRange(date(2026, 11, 10), date(2026, 11, 12)))), values)
        onNodeWithTag("clear").performMouseInput { click() }
        waitForIdle()
        assertEquals("", text("start"))
        assertEquals("", text("end"))
    }

    @Test
    fun aSheetPickerKeepsOpenAfterAPresetWithoutCloseOnSelect() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(today = date(2026, 11, 7), closeOnSelect = false, presentation = Presentation.Sheet) {
                    TextParts { DatePickerPreset(DateSelection.Single(date(2026, 11, 20)), Modifier.testTag("preset")) { Box(Modifier.size(30.dp)) } }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals("Sheet", onNodeWithTag("presentation").prop(SemanticsProperties.Text)?.first()?.text)
        onNodeWithTag("preset").performMouseInput { click() }
        waitForIdle()
        onNode(hasSlot("date-picker-content")).assertExists()
    }

    @Test
    fun calendarNamesItsButtonsAndReadsTodayFromTheTimeZone() = runComposeUiTest {
        val zone = "Pacific/Kiritimati"
        var shown: com.mikepenz.uisdk.core.date.IsoDate? = null
        setContent {
            Calendar(timeZone = zone) {
                shown = it.month
                TestParts()
            }
        }
        waitForIdle()
        val today = currentDate(zone)
        assertEquals(date(today.year, today.month, 1), shown)
        assertEquals(listOf("Previous month"), onNodeWithTag("prev").prop(SemanticsProperties.ContentDescription))
        assertEquals(listOf("Next month"), onNodeWithTag("next").prop(SemanticsProperties.ContentDescription))
        assertEquals("Today", day(today.toString()).stateText()?.substringBefore(','))
    }

    @Test
    fun controllerWritesReportTheGivenReasonAndMonthOptionsOutsideBoundsAreDisabled() = runComposeUiTest {
        lateinit var controller: Controller<CalendarApi>
        val reasons = mutableListOf<Any>()
        var disabled = emptyList<Int>()
        setContent {
            controller = rememberCalendarController()
            Calendar(
                defaultMonth = nov,
                today = date(2026, 11, 7),
                min = date(2026, 10, 15),
                max = date(2026, 12, 15),
                controller = controller,
                onValueChange = { _, d -> reasons += d.reason },
                onMonthChange = { _, d -> reasons += d.reason },
            ) {
                CalendarMonthSelect { state -> disabled = state.options.filter { o -> !o.disabled }.map { o -> o.value } }
            }
        }
        waitForIdle()
        assertEquals(listOf(10, 11, 12), disabled)
        controller.target!!.setValue(DateSelection.Single(date(2026, 11, 9)), DateValueReason.PresetPress)
        controller.target!!.next(MonthChangeReason.Imperative)
        assertEquals(listOf<Any>(DateValueReason.PresetPress, MonthChangeReason.Imperative), reasons)
    }

    @Test
    fun aPickerWithoutTodayMarksTheClocksDate() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) { DatePicker { TextParts() } }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals("Today", day(currentDate().toString()).stateText()?.substringBefore(','))
    }
}
