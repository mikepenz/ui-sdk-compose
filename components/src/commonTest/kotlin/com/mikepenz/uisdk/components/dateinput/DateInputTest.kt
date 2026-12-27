package com.mikepenz.uisdk.components.dateinput

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.calendar.currentDate
import com.mikepenz.uisdk.components.controlsupport.TEST_TODAY
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.date.DateGranularity
import com.mikepenz.uisdk.core.date.DateInputReason
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DatePattern
import com.mikepenz.uisdk.core.date.DateSegmentType
import com.mikepenz.uisdk.core.date.DateTimeValue
import com.mikepenz.uisdk.core.date.HourCycle
import com.mikepenz.uisdk.core.date.IsoDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DateInputTest {
    private val infos = mutableListOf<DateInputState>()

    @androidx.compose.runtime.Composable
    private fun DateInputScope.Segments(info: DateInputState) {
        infos += info
        Row {
            info.segments.forEachIndexed { i, _ ->
                DateInputSegment(i, Modifier.size(24.dp, 20.dp).testTag("seg-$i")) { Box(Modifier.size(24.dp, 20.dp)) }
            }
        }
    }

    // MonthDayYear: 0 month, 1 "/", 2 day, 3 "/", 4 year
    private fun ComposeUiTest.seg(i: Int): SemanticsNodeInteraction = onNodeWithTag("seg-$i")

    private fun SemanticsNodeInteraction.type(key: Key) {
        performKeyInput { pressKey(key) }
    }

    private val digits = mapOf('0' to Key.Zero, '1' to Key.One, '2' to Key.Two, '3' to Key.Three, '4' to Key.Four, '5' to Key.Five, '6' to Key.Six, '7' to Key.Seven, '8' to Key.Eight, '9' to Key.Nine)

    private fun SemanticsNodeInteraction.typeDigits(text: String) = text.forEach { type(digits.getValue(it)) }

    @Test
    fun typingDigitsFillsAndAdvancesAndReportsTheCompleteValueOnce() = runComposeUiTest {
        val calls = mutableListOf<Pair<IsoDate?, DateInputReason>>()
        setContent { DateInput(today = TEST_TODAY, onValueChange = { v, d -> calls += v to d.reason }) { Segments(it) } }
        seg(0).focus()
        seg(0).typeDigits("10")
        waitForIdle()
        assertTrue(seg(2).hasFocus())
        seg(2).typeDigits("21")
        waitForIdle()
        assertTrue(seg(4).hasFocus())
        seg(4).typeDigits("2026")
        waitForIdle()
        assertEquals(listOf<Pair<IsoDate?, DateInputReason>>(IsoDate.parse("2026-10-21")!! to DateInputReason.InputChange), calls)
        assertEquals(IsoDate.parse("2026-10-21")!!, infos.last().value)
    }

    /** A chord names the key (Option+1 is "1"), but an Alt press types only the character it reports. */
    @Test
    fun anAltDigitTypesNothing() = runComposeUiTest {
        setContent { DateInput(today = TEST_TODAY) { Segments(it) } }
        seg(0).focus()
        seg(0).performKeyInput { keyDown(Key.AltLeft); pressKey(Key.One); keyUp(Key.AltLeft) }
        waitForIdle()
        assertTrue(seg(0).hasFocus())
        assertNull(infos.last().segments[0].value)
    }

    @Test
    fun aSingleDigitThatCannotGrowAdvancesImmediately() = runComposeUiTest {
        setContent { DateInput(today = TEST_TODAY) { Segments(it) } }
        seg(0).focus()
        seg(0).typeDigits("5")
        waitForIdle()
        assertEquals("05", seg(0).stateText())
        assertTrue(seg(2).hasFocus())
    }

    @Test
    fun arrowKeysStepWrapAndStartFromToday() = runComposeUiTest {
        val calls = mutableListOf<Pair<IsoDate?, DateInputReason>>()
        setContent {
            DateInput(today = IsoDate(2026, 6, 15), defaultValue = IsoDate.parse("2026-12-01")!!, onValueChange = { v, d -> calls += v to d.reason }) { Segments(it) }
        }
        seg(0).focus()
        seg(0).type(Key.DirectionUp)
        assertEquals("01", seg(0).stateText())
        assertEquals(IsoDate.parse("2026-01-01")!!, infos.last().value)
        seg(0).type(Key.DirectionDown)
        assertEquals("12", seg(0).stateText())
        assertEquals(DateInputReason.StepKey, calls.last().second)
    }

    @Test
    fun emptySegmentStartsAtTodayWhenStepped() = runComposeUiTest {
        setContent { DateInput(today = IsoDate(2026, 6, 15)) { Segments(it) } }
        seg(2).focus()
        seg(2).type(Key.DirectionUp)
        assertEquals("15", seg(2).stateText())
    }

    @Test
    fun pageHomeEndStepFurtherAndJumpToBounds() = runComposeUiTest {
        setContent { DateInput(today = TEST_TODAY, defaultValue = IsoDate.parse("2026-06-15")!!) { Segments(it) } }
        seg(4).focus()
        seg(4).type(Key.PageUp)
        assertEquals("2036", seg(4).stateText())
        seg(4).type(Key.PageDown)
        assertEquals("2026", seg(4).stateText())
        seg(0).focus()
        seg(0).type(Key.MoveHome)
        assertEquals("01", seg(0).stateText())
        seg(0).type(Key.MoveEnd)
        assertEquals("12", seg(0).stateText())
    }

    @Test
    fun leftRightMoveBetweenSegmentsSkippingLiterals() = runComposeUiTest {
        setContent { DateInput(today = TEST_TODAY, defaultValue = IsoDate.parse("2026-06-15")!!) { Segments(it) } }
        seg(0).focus()
        seg(0).type(Key.DirectionRight)
        waitForIdle()
        assertTrue(seg(2).hasFocus())
        seg(2).type(Key.DirectionRight)
        waitForIdle()
        assertTrue(seg(4).hasFocus())
        seg(4).type(Key.DirectionLeft)
        waitForIdle()
        assertTrue(seg(2).hasFocus())
    }

    @Test
    fun backspaceAndDeleteClearAndReportNull() = runComposeUiTest {
        val calls = mutableListOf<IsoDate?>()
        setContent { DateInput(today = TEST_TODAY, defaultValue = IsoDate.parse("2026-06-15")!!, onValueChange = { v, _ -> calls += v }) { Segments(it) } }
        seg(2).focus()
        seg(2).type(Key.Delete)
        assertEquals("dd", seg(2).stateText())
        assertEquals(listOf<IsoDate?>(null), calls)
        assertNull(infos.last().value)
    }

    @Test
    fun backspaceOnAnEmptySegmentMovesBack() = runComposeUiTest {
        setContent { DateInput(today = TEST_TODAY) { Segments(it) } }
        seg(2).focus()
        seg(2).type(Key.Backspace)
        waitForIdle()
        assertTrue(seg(0).hasFocus())
    }

    @Test
    fun nonexistentDatesAreInvalidAndNotReported() = runComposeUiTest {
        val calls = mutableListOf<IsoDate?>()
        setContent { DateInput(today = TEST_TODAY, onValueChange = { v, _ -> calls += v }) { Segments(it) } }
        seg(0).focus()
        seg(0).typeDigits("02")
        seg(2).typeDigits("29")
        seg(4).typeDigits("2026")
        waitForIdle()
        assertEquals(emptyList(), calls)
        assertTrue(infos.last().invalid)
        assertEquals("Invalid value", seg(4).prop(SemanticsProperties.Error))
    }

    @Test
    fun minMaxAndUnavailableFlagInvalid() = runComposeUiTest {
        setContent {
            DateInput(today = TEST_TODAY, defaultValue = IsoDate.parse("2026-06-15")!!, min = IsoDate.parse("2026-07-01")!!, max = IsoDate.parse("2026-12-31")!!, unavailable = DateMatcher.Dates(setOf(IsoDate(2026, 8, 1)))) { Segments(it) }
        }
        assertTrue(infos.last().invalid)
        seg(0).focus()
        seg(0).type(Key.DirectionUp)
        assertFalse(infos.last().invalid)
        seg(0).type(Key.DirectionUp)
        seg(0).type(Key.DirectionUp)
        assertEquals(IsoDate.parse("2026-09-15")!!, infos.last().value)
    }

    @Test
    fun controlledFollowsTheParentAndCanRefuse() = runComposeUiTest {
        var value by mutableStateOf<IsoDate?>(IsoDate.parse("2026-06-15")!!)
        var accept = false
        setContent { DateInput(today = TEST_TODAY, value = Controlled(value), onValueChange = { v, _ -> if (accept) value = v }) { Segments(it) } }
        seg(0).focus()
        seg(0).type(Key.DirectionUp)
        waitForIdle()
        assertEquals("06", seg(0).stateText())
        accept = true
        seg(0).type(Key.DirectionUp)
        waitForIdle()
        assertEquals(IsoDate.parse("2026-07-15")!!, value)
        value = IsoDate.parse("2030-01-02")!!
        waitForIdle()
        assertEquals("01", seg(0).stateText())
        assertEquals("2030", seg(4).stateText())
    }

    /** An owner that answers many frames later (through a flow) costs no step. */
    @Test
    fun controlledKeepsTheValueOfAnOwnerThatAnswersAfterManyFrames() = runComposeUiTest {
        var value by mutableStateOf<IsoDate?>(IsoDate.parse("2026-06-15")!!)
        val reports = mutableListOf<IsoDate?>()
        setContent { DateInput(value = Controlled(value), onValueChange = { v, _ -> reports += v }) { Segments(it) } }
        seg(0).focus()
        waitForIdle()
        mainClock.autoAdvance = false
        repeat(2) {
            seg(0).performKeyInput {
                keyDown(Key.DirectionUp)
                keyUp(Key.DirectionUp)
            }
            repeat(8) { mainClock.advanceTimeByFrame() }
        }
        assertEquals("08", seg(0).stateText())
        value = reports.last()
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("08", seg(0).stateText())
        assertEquals(listOf<IsoDate?>(IsoDate.parse("2026-07-15")!!, IsoDate.parse("2026-08-15")!!), reports)
    }

    @Test
    fun controlledIgnoresALateEchoOfAnEarlierKey() = runComposeUiTest {
        var value by mutableStateOf<IsoDate?>(IsoDate.parse("2026-06-15")!!)
        val reports = mutableListOf<IsoDate?>()
        setContent { DateInput(value = Controlled(value), onValueChange = { v, _ -> reports += v }) { Segments(it) } }
        seg(0).focus()
        waitForIdle()
        mainClock.autoAdvance = false
        // No time between the keys: `type` holds each one for longer than the owner has to answer.
        seg(0).performKeyInput {
            keyDown(Key.DirectionUp)
            keyUp(Key.DirectionUp)
            keyDown(Key.DirectionUp)
            keyUp(Key.DirectionUp)
        }
        value = reports[0]
        mainClock.advanceTimeByFrame()
        assertEquals("08", seg(0).stateText())
        value = reports[1]
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("08", seg(0).stateText())
        assertEquals(listOf<IsoDate?>(IsoDate.parse("2026-07-15")!!, IsoDate.parse("2026-08-15")!!), reports)
    }

    @Test
    fun cancelKeepsThePreviousValue() = runComposeUiTest {
        setContent { DateInput(today = TEST_TODAY, defaultValue = IsoDate.parse("2026-06-15")!!, onValueChange = { _, d -> d.cancel() }) { Segments(it) } }
        seg(0).focus()
        seg(0).type(Key.DirectionUp)
        assertEquals("06", seg(0).stateText())
    }

    @Test
    fun disabledAndReadOnlyIgnoreKeys() = runComposeUiTest {
        setContent {
            androidx.compose.foundation.layout.Column {
                DateInput(today = TEST_TODAY, defaultValue = IsoDate.parse("2026-06-15")!!, readOnly = true) { info ->
                    Row { info.segments.indices.forEach { DateInputSegment(it, Modifier.size(24.dp, 20.dp).testTag("ro-$it")) { Box(Modifier.size(24.dp, 20.dp)) } } }
                }
                DateInput(today = TEST_TODAY, defaultValue = IsoDate.parse("2026-06-15")!!, disabled = true) { info ->
                    Row { info.segments.indices.forEach { DateInputSegment(it, Modifier.size(24.dp, 20.dp).testTag("off-$it")) { Box(Modifier.size(24.dp, 20.dp)) } } }
                }
            }
        }
        onNodeWithTag("ro-0").focus()
        onNodeWithTag("ro-0").type(Key.DirectionUp)
        assertEquals("06", onNodeWithTag("ro-0").stateText())
        assertTrue(onNodeWithTag("off-0").fetchSemanticsNode().config.contains(SemanticsProperties.Disabled))
    }

    @Test
    fun patternOrderFollowsTheLocale() = runComposeUiTest {
        setContent { DateInput(today = TEST_TODAY, locale = "de", defaultValue = IsoDate.parse("2026-06-15")!!) { Segments(it) } }
        assertEquals("15", seg(0).stateText())
        assertEquals("06", seg(2).stateText())
        assertEquals("2026", seg(4).stateText())
    }

    @Test
    fun dateTimeGranularityWithTwelveHourClock() = runComposeUiTest {
        val calls = mutableListOf<DateTimeValue?>()
        setContent {
            DateTimeInput(today = TEST_TODAY, granularity = DateGranularity.Minute, hourCycle = HourCycle.H12, pattern = DatePattern.Iso, defaultValue = DateTimeValue(IsoDate.parse("2026-06-15")!!, 14, 30), onValueChange = { v, _ -> calls += v }) { Segments(it) }
        }
        val types = infos.last().segments.map { it.type.name }
        assertEquals(listOf("Year", "Literal", "Month", "Literal", "Day", "Literal", "Hour", "Literal", "Minute", "Literal", "DayPeriod"), types)
        val period = types.indexOf("DayPeriod")
        assertEquals("PM", seg(period).stateText())
        seg(period).focus()
        seg(period).type(Key.A)
        assertEquals("AM", seg(period).stateText())
        assertEquals(DateTimeValue(IsoDate.parse("2026-06-15")!!, 2, 30), calls.last())
    }

    @Test
    fun clickingASegmentFocusesIt() = runComposeUiTest {
        setContent { DateInput(today = TEST_TODAY) { Segments(it) } }
        seg(4).performMouseInput { click() }
        waitForIdle()
        assertTrue(seg(4).hasFocus())
    }

    @Test
    fun controllerSetsClearsPastesAndFocuses() = runComposeUiTest {
        val reasons = mutableListOf<DateInputReason>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<DateInputApi>>()
        setContent {
            val c = rememberDateInputController()
            apis += c
            DateInput(today = TEST_TODAY, controller = c, onValueChange = { _, d -> reasons += d.reason }) { Segments(it) }
        }
        waitForIdle()
        assertEquals(true, apis.last().call { it.setValue(IsoDate.parse("2026-02-03")!!) })
        assertEquals(IsoDate.parse("2026-02-03")!!, apis.last().call { it.value })
        assertEquals(true, apis.last().call { it.paste("12/25/2027") })
        assertEquals(IsoDate.parse("2027-12-25")!!, apis.last().call { it.value })
        assertEquals(true, apis.last().call { it.clear() })
        runOnIdle { apis.last().call { it.focus(com.mikepenz.uisdk.core.date.DateSegmentType.Year) } } // focus: UI thread only
        waitForIdle()
        assertTrue(seg(4).hasFocus())
        assertEquals(listOf(DateInputReason.Imperative, DateInputReason.Paste, DateInputReason.Imperative), reasons.distinct().let { listOf(reasons[0], reasons[1], reasons[2]) })
    }

    @Test
    fun fieldLabelFocusesTheFirstSegmentAndNamesTheGroup() = runComposeUiTest {
        setContent {
            Field {
                FieldLabel(text = "Birthday") { Box(Modifier.size(20.dp)) }
                DateInput(today = TEST_TODAY) { Segments(it) }
            }
        }
        assertEquals(listOf("Birthday"), slot("date-input").prop(SemanticsProperties.ContentDescription))
        slot("field-label").performMouseInput { click() }
        waitForIdle()
        assertTrue(seg(0).hasFocus())
    }

    @Test
    fun segmentsExposeSpinbuttonSemantics() = runComposeUiTest {
        setContent { DateInput(today = TEST_TODAY, defaultValue = IsoDate.parse("2026-06-15")!!) { Segments(it) } }
        assertEquals(listOf("month"), seg(0).prop(SemanticsProperties.ContentDescription))
        val range = seg(0).prop(SemanticsProperties.ProgressBarRangeInfo)!!
        assertEquals(6f, range.current)
        assertEquals(1f..12f, range.range)
        assertEquals(5, onAllNodes(hasSlot("date-input-segment")).fetchSemanticsNodes().size)
    }

    @Test
    fun anEmptySegmentStartsAtTheClocksDateByDefault() = runComposeUiTest {
        setContent { DateInput { Segments(it) } }
        val before = currentDate()
        for (i in listOf(0, 2, 4)) {
            seg(i).focus()
            seg(i).type(Key.DirectionUp)
        }
        waitForIdle()
        val after = currentDate()
        assertTrue(infos.last().value in listOf(before, after), "${infos.last().value}")
    }

    @Test
    fun timeZonePicksTheClockForToday() = runComposeUiTest {
        // 25 hours apart: never the same date.
        val zones = listOf("Pacific/Kiritimati", "Pacific/Pago_Pago")
        val values = mutableListOf<IsoDate?>(null, null)
        setContent {
            Column {
                zones.forEachIndexed { z, zone ->
                    DateInput(timeZone = zone, onValueChange = { v, _ -> values[z] = v }) { info ->
                        info.segments.indices.forEach { i -> DateInputSegment(i, Modifier.size(24.dp, 20.dp).testTag("$z-$i")) { } }
                    }
                }
            }
        }
        for (z in zones.indices) {
            for (i in listOf(0, 2, 4)) {
                onNodeWithTag("$z-$i").focus()
                onNodeWithTag("$z-$i").type(Key.DirectionUp)
            }
        }
        waitForIdle()
        assertEquals<List<IsoDate?>>(zones.map { currentDate(it) }, values)
    }

    @Test
    fun hourCycleFollowsTheLocaleUnlessGiven() = runComposeUiTest {
        var locale by mutableStateOf<String?>("en-US")
        var cycle by mutableStateOf<HourCycle?>(null)
        setContent {
            DateTimeInput(granularity = DateGranularity.Minute, locale = locale, hourCycle = cycle, today = TEST_TODAY, defaultValue = DateTimeValue(IsoDate.parse("2026-06-15")!!, 14, 30)) { Segments(it) }
        }
        fun hour() = infos.last().segments.first { it.type == DateSegmentType.Hour }.value
        fun period() = infos.last().segments.any { it.type == DateSegmentType.DayPeriod }
        waitForIdle()
        assertTrue(period())
        assertEquals(2, hour())
        locale = "de-DE"
        waitForIdle()
        assertFalse(period())
        assertEquals(14, hour())
        cycle = HourCycle.H12
        waitForIdle()
        assertTrue(period())
        cycle = null
        locale = null
        waitForIdle()
        assertFalse(period())
    }
}
