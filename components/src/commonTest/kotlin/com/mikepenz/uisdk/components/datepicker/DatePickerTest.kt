package com.mikepenz.uisdk.components.datepicker

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.calendar.TestParts
import com.mikepenz.uisdk.components.calendar.date
import com.mikepenz.uisdk.components.calendar.day
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.components.dateinput.DateInputScope
import com.mikepenz.uisdk.components.dateinput.DateInputState
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DatePickerOpenReason
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.DateValueReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DatePickerTest {
    private val nov = date(2026, 11, 1)

    @Composable
    private fun DateInputScope.Segments(info: DateInputState) {
        Row {
            info.segments.forEachIndexed { i, _ ->
                DateInputSegment(i, Modifier.size(24.dp, 20.dp).testTag("seg-$i")) { Box(Modifier.size(24.dp, 20.dp)) }
            }
        }
    }

    @Composable
    private fun DatePickerScope.Parts(range: Boolean = false, presets: Boolean = false) {
        Row {
            DatePickerInput(end = false) { Segments(it) }
            if (range) DatePickerInput(end = true, modifier = Modifier.offset(0.dp)) { info ->
                Row { info.segments.forEachIndexed { i, _ -> DateInputSegment(i, Modifier.size(24.dp, 20.dp).testTag("end-seg-$i")) { Box(Modifier.size(24.dp, 20.dp)) } } }
            }
            DatePickerTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(30.dp)) }
            DatePickerClear(Modifier.testTag("clear")) { Box(Modifier.size(20.dp)) }
            DatePickerHint(Modifier.testTag("hint")) { BasicText("${it.placeholder}|${it.example}") }
        }
        if (presets) {
            DatePickerPreset(DateSelection.Single(date(2026, 11, 20)), Modifier.testTag("preset")) { Box(Modifier.size(30.dp)) }
        }
        DatePickerContent(Modifier.testTag("content")) { TestParts() }
    }

    private val digits = mapOf('0' to Key.Zero, '1' to Key.One, '2' to Key.Two, '3' to Key.Three, '4' to Key.Four, '5' to Key.Five, '6' to Key.Six, '7' to Key.Seven, '8' to Key.Eight, '9' to Key.Nine)

    private fun SemanticsNodeInteraction.typeDigits(text: String) = text.forEach { c -> performKeyInput { pressKey(digits.getValue(c)) } }

    private fun ComposeUiTest.isOpen(): Boolean = onAllNodes(hasSlot("date-picker-content")).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.openIt() {
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
    }

    @Test
    fun triggerOpensAndClosesAndReportsTriggerPress() = runComposeUiTest {
        val opens = mutableListOf<Pair<Boolean, DatePickerOpenReason>>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(defaultMonth = nov, today = date(2026, 11, 7), onOpenChange = { o, d -> opens += o to d.reason }) { Parts() }
            }
        }
        assertFalse(isOpen())
        openIt()
        assertTrue(isOpen())
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertFalse(isOpen())
        assertEquals(listOf(true to DatePickerOpenReason.TriggerPress, false to DatePickerOpenReason.TriggerPress), opens)
    }

    @Test
    fun onOpenFocusGoesToTheSelectedDateThenToday() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(defaultValue = date(2026, 11, 20), today = date(2026, 11, 7)) { Parts() }
            }
        }
        openIt()
        assertTrue(day("2026-11-20").hasFocus())
    }

    @Test
    fun onOpenWithoutAValueFocusTodayInTodaysMonth() = runComposeUiTest {
        setContent { PopupHost(Modifier.fillMaxSize()) { DatePicker(today = date(2026, 11, 7)) { Parts() } } }
        openIt()
        assertTrue(day("2026-11-07").hasFocus())
        onNodeWithTag("heading").assertExists()
    }

    @Test
    fun pressingADaySelectsClosesAndFillsTheInput() = runComposeUiTest {
        val values = mutableListOf<Triple<DateSelection, DateValueReason, ChangeSource>>()
        val opens = mutableListOf<Pair<Boolean, DatePickerOpenReason>>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(
                    today = date(2026, 11, 7),
                    onValueChange = { v, d -> values += Triple(v.sel(), d.reason, d.source) },
                    onOpenChange = { o, d -> opens += o to d.reason },
                ) { Parts() }
            }
        }
        openIt()
        day("2026-11-12").performMouseInput { click() }
        waitForIdle()
        assertFalse(isOpen())
        assertEquals(listOf(Triple<DateSelection, DateValueReason, ChangeSource>(DateSelection.Single(date(2026, 11, 12)), DateValueReason.ItemPress, ChangeSource.Mouse)), values)
        assertEquals(false to DatePickerOpenReason.SelectionComplete, opens.last())
        // Month/day/year segments of the input now show the value.
        assertEquals("11", onNodeWithTag("seg-0").stateText())
        assertEquals("12", onNodeWithTag("seg-2").stateText())
        assertEquals("2026", onNodeWithTag("seg-4").stateText())
        // Focus returns to the trigger.
        onNodeWithTag("trigger").assert(androidx.compose.ui.test.isFocused())
    }

    @Test
    fun closeOnSelectFalseKeepsThePopupOpen() = runComposeUiTest {
        val opens = mutableListOf<Pair<Boolean, DatePickerOpenReason>>()
        setContent { PopupHost(Modifier.fillMaxSize()) { DatePicker(today = date(2026, 11, 7), closeOnSelect = false, onOpenChange = { o, d -> opens += o to d.reason }) { Parts() } } }
        openIt()
        day("2026-11-12").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(true to DatePickerOpenReason.TriggerPress), opens)
        assertTrue(isOpen())
        assertTrue(day("2026-11-12").prop(SemanticsProperties.Selected) == true)
    }

    @Test
    fun enterOnAFocusedDateSelectsAndClosesWithKeyboardSource() = runComposeUiTest {
        val values = mutableListOf<ChangeSource>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(today = date(2026, 11, 7), onValueChange = { _, d -> values += d.source }) { Parts() }
            }
        }
        openIt()
        day("2026-11-07").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        day("2026-11-08").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertFalse(isOpen())
        assertEquals(listOf(ChangeSource.Keyboard), values)
        assertEquals("08", onNodeWithTag("seg-2").stateText())
    }

    @Test
    fun rangeModeClosesOnlyAfterTheSecondDateAndEscapeCancelsTheStartFirst() = runComposeUiTest {
        val values = mutableListOf<DateSelection>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DateRangePicker(today = date(2026, 11, 7), onValueChange = { v, _ -> values += v.sel() }) { Parts(range = true) }
            }
        }
        openIt()
        day("2026-11-10").performMouseInput { click() }
        waitForIdle()
        assertTrue(isOpen())
        // Escape drops the unfinished range first, the popup stays open.
        day("2026-11-10").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertTrue(isOpen())
        // Second Escape closes it.
        day("2026-11-10").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(isOpen())
        openIt()
        day("2026-11-12").performMouseInput { click() }
        day("2026-11-15").performMouseInput { click() }
        waitForIdle()
        assertFalse(isOpen())
        assertEquals(listOf<DateSelection>(DateSelection.Span(DateRange(date(2026, 11, 12), date(2026, 11, 15)))), values)
        assertEquals("11", onNodeWithTag("end-seg-0").stateText())
        assertEquals("15", onNodeWithTag("end-seg-2").stateText())
    }

    @Test
    fun escapeClosesTheOpenPopupWithEscapeKeyReason() = runComposeUiTest {
        val opens = mutableListOf<Pair<Boolean, DatePickerOpenReason>>()
        setContent { PopupHost(Modifier.fillMaxSize()) { DatePicker(today = date(2026, 11, 7), onOpenChange = { o, d -> opens += o to d.reason }) { Parts() } } }
        openIt()
        day("2026-11-07").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(isOpen())
        assertEquals(false to DatePickerOpenReason.EscapeKey, opens.last())
        onNodeWithTag("trigger").assert(androidx.compose.ui.test.isFocused())
    }

    @Test
    fun outsidePressClosesWithOutsidePressReason() = runComposeUiTest {
        val opens = mutableListOf<Pair<Boolean, DatePickerOpenReason>>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(today = date(2026, 11, 7), onOpenChange = { o, d -> opens += o to d.reason }) { Parts() }
                Box(Modifier.offset(500.dp, 400.dp).size(40.dp).testTag("outside"))
            }
        }
        openIt()
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertFalse(isOpen())
        assertEquals(false to DatePickerOpenReason.OutsidePress, opens.last())
    }

    @Test
    fun typingACompleteDateCommitsWithInputCommitAndMovesTheMonth() = runComposeUiTest {
        val values = mutableListOf<Pair<DateSelection, DateValueReason>>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(today = date(2026, 11, 7), onValueChange = { v, d -> values += v.sel() to d.reason }) { Parts() }
            }
        }
        onNodeWithTag("seg-0").focus()
        onNodeWithTag("seg-0").typeDigits("03")
        onNodeWithTag("seg-2").typeDigits("15")
        onNodeWithTag("seg-4").typeDigits("2027")
        waitForIdle()
        assertEquals(listOf<Pair<DateSelection, DateValueReason>>(DateSelection.Single(date(2027, 3, 15)) to DateValueReason.InputCommit), values)
        openIt()
        onNodeWithTag("heading").assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("March 2027")))
        assertTrue(day("2027-03-15").hasFocus())
    }

    @Test
    fun aTypedDateOutsideTheBoundsIsNotCommitted() = runComposeUiTest {
        val values = mutableListOf<DateSelection>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(today = date(2026, 11, 7), max = date(2026, 12, 31), onValueChange = { v, _ -> values += v.sel() }) { Parts() }
            }
        }
        onNodeWithTag("seg-0").focus()
        onNodeWithTag("seg-0").typeDigits("03")
        onNodeWithTag("seg-2").typeDigits("15")
        onNodeWithTag("seg-4").typeDigits("2027")
        waitForIdle()
        assertTrue(values.isEmpty())
    }

    @Test
    fun altArrowDownOpensFromTheInputAndTheTrigger() = runComposeUiTest {
        val opens = mutableListOf<Pair<Boolean, DatePickerOpenReason>>()
        setContent { PopupHost(Modifier.fillMaxSize()) { DatePicker(today = date(2026, 11, 7), onOpenChange = { o, d -> opens += o to d.reason }) { Parts() } } }
        onNodeWithTag("seg-0").focus()
        onNodeWithTag("seg-0").performKeyInput {
            keyDown(Key.AltLeft)
            pressKey(Key.DirectionDown)
            keyUp(Key.AltLeft)
        }
        waitForIdle()
        assertTrue(isOpen())
        assertEquals(true to DatePickerOpenReason.KeyboardShortcut, opens.last())
    }

    @Test
    fun clearEmptiesTheValueWithClearPressAndFocusesTheInput() = runComposeUiTest {
        val values = mutableListOf<Pair<DateSelection, DateValueReason>>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(defaultValue = date(2026, 11, 20), today = date(2026, 11, 7), onValueChange = { v, d -> values += v.sel() to d.reason }) { Parts() }
            }
        }
        onNodeWithTag("clear").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf<Pair<DateSelection, DateValueReason>>(DateSelection.Empty to DateValueReason.ClearPress), values)
        assertTrue(onNodeWithTag("seg-0").hasFocus())
    }

    @Test
    fun presetSelectsAndClosesWithPresetPress() = runComposeUiTest {
        val values = mutableListOf<Pair<DateSelection, DateValueReason>>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(today = date(2026, 11, 7), defaultOpen = true, onValueChange = { v, d -> values += v.sel() to d.reason }) { Parts(presets = true) }
            }
        }
        waitForIdle()
        assertTrue(isOpen())
        onNodeWithTag("preset").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf<Pair<DateSelection, DateValueReason>>(DateSelection.Single(date(2026, 11, 20)) to DateValueReason.PresetPress), values)
        assertFalse(isOpen())
    }

    @Test
    fun hintExposesTheFormatAndAnExample() = runComposeUiTest {
        setContent { PopupHost(Modifier.fillMaxSize()) { DatePicker(today = date(2026, 11, 7)) { Parts() } } }
        onNodeWithTag("hint").assertExists()
        slot("date-picker-hint").assertExists()
        onNodeWithTag("hint").assert(androidx.compose.ui.test.hasAnyChild(androidx.compose.ui.test.hasText("MM/DD/YYYY|12/31/2026")))
    }

    @Test
    fun triggerIsNamedByTheChosenDate() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(today = date(2026, 11, 7), defaultValue = date(2026, 11, 20)) { Parts() }
            }
        }
        assertEquals(listOf("Choose date, November 20, 2026"), onNodeWithTag("trigger").prop(SemanticsProperties.ContentDescription))
    }

    @Test
    fun controlledOpenFollowsTheOwnerAndARefusedOpenStaysClosed() = runComposeUiTest {
        var open by mutableStateOf(false)
        val requests = mutableListOf<Boolean>()
        var accept by mutableStateOf(false)
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(
                    today = date(2026, 11, 7),
                    open = open,
                    onOpenChange = { o, _ ->
                        requests += o
                        if (accept) open = o
                    },
                ) { Parts() }
            }
        }
        openIt()
        assertFalse(isOpen())
        assertEquals(listOf(true), requests)
        accept = true
        openIt()
        assertTrue(isOpen())
        runOnIdle { open = false }
        waitForIdle()
        assertFalse(isOpen())
    }

    @Test
    fun controlledValueIsRevertedWhenTheOwnerDoesNotAccept() = runComposeUiTest {
        val values = mutableListOf<DateSelection>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(
                    today = date(2026, 11, 7),
                    value = Controlled(date(2026, 11, 3)),
                    closeOnSelect = false,
                    onValueChange = { v, _ -> values += v.sel() },
                ) { Parts() }
            }
        }
        openIt()
        day("2026-11-12").performMouseInput { click() }
        waitForIdle()
        assertEquals(1, values.size)
        assertTrue(day("2026-11-03").prop(SemanticsProperties.Selected) == true)
        assertFalse(day("2026-11-12").prop(SemanticsProperties.Selected) == true)
    }

    @Test
    fun disabledAndReadOnlyDoNotOpen() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(today = date(2026, 11, 7), disabled = true) { Parts() }
            }
        }
        openIt()
        assertFalse(isOpen())
        assertTrue(onNodeWithTag("trigger").prop(SemanticsProperties.Disabled) != null)
    }

    @Test
    fun controllerOpensClosesAndSetsTheValue() = runComposeUiTest {
        val values = mutableListOf<Pair<DateSelection, DateValueReason>>()
        lateinit var controller: com.mikepenz.uisdk.core.change.Controller<DatePickerApi>
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                controller = rememberDatePickerController()
                DatePicker(today = date(2026, 11, 7), controller = controller, unavailable = DateMatcher.Dates(setOf(date(2026, 11, 9))), onValueChange = { v, d -> values += v.sel() to d.reason }) { Parts() }
            }
        }
        runOnIdle {
            val api = controller.target!!
            assertFalse(api.isOpen)
            assertTrue(api.open())
            assertTrue(api.isOpen)
            assertFalse(api.setValue(DateSelection.Single(date(2026, 11, 9)))) // unavailable
            assertTrue(api.setValue(DateSelection.Single(date(2026, 11, 10))))
            assertTrue(api.clear())
            assertTrue(api.close())
            assertFalse(api.isOpen)
        }
        assertEquals(
            listOf<Pair<DateSelection, DateValueReason>>(
                DateSelection.Single(date(2026, 11, 10)) to DateValueReason.Imperative,
                DateSelection.Empty to DateValueReason.Imperative,
            ),
            values,
        )
    }

    @Test
    fun monthObserverIsToldWhenTheCalendarTurns() = runComposeUiTest {
        val months = mutableListOf<com.mikepenz.uisdk.core.date.IsoDate>()
        val opens = mutableListOf<Pair<Boolean, DatePickerOpenReason>>()
        setContent { PopupHost(Modifier.fillMaxSize()) { DatePicker(today = date(2026, 11, 7), onMonthChange = { m, _ -> months += m }, onOpenChange = { o, d -> opens += o to d.reason }) { Parts() } } }
        openIt()
        assertTrue(isOpen())
        println("BOUNDS content=" + onNodeWithTag("content").fetchSemanticsNode().boundsInRoot + " next=" + onNodeWithTag("next").fetchSemanticsNode().boundsInRoot)
        onNodeWithTag("next").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(true to DatePickerOpenReason.TriggerPress), opens)
        assertEquals(listOf(date(2026, 12, 1)), months)
    }

    @Test
    fun onMonthChangeCanCancelTheTurn() = runComposeUiTest {
        val months = mutableListOf<com.mikepenz.uisdk.core.date.IsoDate>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(today = date(2026, 11, 7), onMonthChange = { m, details ->
                    months += m
                    details.cancel()
                }) { Parts() }
            }
        }
        openIt()
        onNodeWithTag("next").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("next").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(date(2026, 12, 1), date(2026, 12, 1)), months)
    }

    @Test
    fun slotsAreExposed() = runComposeUiTest {
        setContent { PopupHost(Modifier.fillMaxSize()) { DatePicker(today = date(2026, 11, 7), defaultOpen = true) { Parts() } } }
        waitForIdle()
        listOf("date-picker-input", "date-picker-trigger", "date-picker-clear", "date-picker-hint", "date-picker-content", "calendar-grid").forEach {
            slot(it).assertExists()
        }
    }

    @Test
    fun aReadOnlyPickerOpensButKeepsItsValue() = runComposeUiTest {
        val values = mutableListOf<DateSelection>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                DatePicker(
                    defaultValue = date(2026, 11, 3), defaultMonth = nov, today = date(2026, 11, 7),
                    readOnly = true, onValueChange = { v, _ -> values += v.sel() },
                ) { Parts(presets = true) }
            }
        }
        openIt()
        assertTrue(isOpen())
        onNodeWithTag("preset").performMouseInput { click() }
        waitForIdle()
        assertEquals(emptyList<DateSelection>(), values)
    }

    @Test
    fun theFieldLabelNamesTheTextInput() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                com.mikepenz.uisdk.components.field.Field {
                    FieldLabel(text = "Due") { }
                    DatePicker(today = date(2026, 11, 7)) { DatePickerTextInput(modifier = Modifier.size(100.dp, 20.dp).testTag("text")) }
                }
            }
        }
        waitForIdle()
        assertEquals(listOf("Due"), onNodeWithTag("text").fetchSemanticsNode().config[SemanticsProperties.ContentDescription])
    }
}
