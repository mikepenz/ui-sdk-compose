package com.mikepenz.uisdk.components.timeinput

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.date.DateSegmentType
import com.mikepenz.uisdk.core.date.HourCycle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TimeInputTest {
    private val infos = mutableListOf<TimeInputState>()

    @androidx.compose.runtime.Composable
    private fun TimeInputScope.Segments(info: TimeInputState) {
        infos += info
        Row {
            info.segments.forEachIndexed { i, _ ->
                TimeInputSegment(i, Modifier.size(24.dp, 20.dp).testTag("seg-$i")) { Box(Modifier.size(24.dp, 20.dp)) }
            }
        }
    }

    private fun ComposeUiTest.seg(i: Int): SemanticsNodeInteraction = onNodeWithTag("seg-$i")

    private fun SemanticsNodeInteraction.type(key: Key) {
        performKeyInput { pressKey(key) }
    }

    private fun SemanticsNodeInteraction.type(first: Key, second: Key) {
        type(first)
        type(second)
    }

    @Test
    fun segmentIndexIsTheIndexIntoTheInfoSegments() = runComposeUiTest {
        val rendered = mutableMapOf<Int, Pair<Int, String>>()
        setContent {
            TimeInput(defaultValue = "14:30") { info ->
                info.segments.indices.forEach { i -> TimeInputSegment(i) { rendered[i] = it.index to it.segment.text } }
                TimeInputSegment(info.segments.size) { rendered[99] = it.index to it.segment.text }
                TimeInputSegment(-1) { rendered[-1] = it.index to it.segment.text }
            }
        }
        waitForIdle()
        assertEquals(mapOf(0 to (0 to "14"), 1 to (1 to ":"), 2 to (2 to "30")), rendered)
    }

    @Test
    fun showsOnlyTheTimeSegments() = runComposeUiTest {
        setContent { TimeInput(defaultValue = "14:30") { Segments(it) } }
        assertEquals(listOf(DateSegmentType.Hour, DateSegmentType.Literal, DateSegmentType.Minute), infos.last().segments.map { it.type })
        assertEquals("14", seg(0).stateText())
        assertEquals("30", seg(2).stateText())
        assertEquals("14:30", infos.last().value)
    }

    @Test
    fun typingDigitsCompletesAndReportsTheValue() = runComposeUiTest {
        val calls = mutableListOf<Pair<String?, TimeInputReason>>()
        setContent { TimeInput(onValueChange = { v, d -> calls += v to d.reason }) { Segments(it) } }
        assertEquals(true, infos.last().empty)
        seg(0).focus()
        seg(0).type(Key.Zero, Key.Nine)
        waitForIdle()
        assertTrue(seg(2).hasFocus())
        seg(2).type(Key.Four, Key.Five)
        waitForIdle()
        assertEquals("09:45" to TimeInputReason.InputChange, calls.last())
        assertTrue(calls.all { it.second == TimeInputReason.InputChange })
        assertEquals("09:45", infos.last().value)
    }

    @Test
    fun arrowsStepAndWrap() = runComposeUiTest {
        setContent { TimeInput(defaultValue = "23:59") { Segments(it) } }
        seg(0).focus()
        seg(0).type(Key.DirectionUp)
        assertEquals("00", seg(0).stateText())
        assertEquals("00:59", infos.last().value)
        seg(2).focus()
        seg(2).type(Key.DirectionUp)
        assertEquals("00:00", infos.last().value)
        seg(2).type(Key.PageDown)
        assertEquals("00:45", infos.last().value)
        seg(2).type(Key.MoveEnd)
        assertEquals("00:59", infos.last().value)
    }

    @Test
    fun leftFromTheHourStaysOnTheHour() = runComposeUiTest {
        setContent { TimeInput(defaultValue = "10:10") { Segments(it) } }
        seg(0).focus()
        seg(0).type(Key.DirectionLeft)
        waitForIdle()
        assertTrue(seg(0).hasFocus())
        seg(0).type(Key.DirectionRight)
        waitForIdle()
        assertTrue(seg(2).hasFocus())
    }

    @Test
    fun twelveHourClockAddsADayPeriodAndKeepsTheValueIn24Hours() = runComposeUiTest {
        val calls = mutableListOf<String?>()
        setContent { TimeInput(defaultValue = "14:05", hourCycle = HourCycle.H12, onValueChange = { v, _ -> calls += v }) { Segments(it) } }
        assertEquals("02", seg(0).stateText())
        assertEquals("PM", seg(4).stateText())
        seg(4).focus()
        seg(4).type(Key.A)
        assertEquals("02:05", calls.last())
        seg(4).type(Key.P)
        assertEquals("14:05", calls.last())
    }

    @Test
    fun secondsGranularityAddsASecondsSegment() = runComposeUiTest {
        setContent { TimeInput(defaultValue = "01:02:03", granularity = TimeGranularity.Second) { Segments(it) } }
        assertEquals("01:02:03", infos.last().value)
        assertEquals(5, infos.last().segments.size)
    }

    @Test
    fun erasingASegmentReportsNullAndKeepsFieldUsable() = runComposeUiTest {
        val calls = mutableListOf<String?>()
        setContent { TimeInput(defaultValue = "10:20", onValueChange = { v, _ -> calls += v }) { Segments(it) } }
        seg(2).focus()
        seg(2).type(Key.Delete)
        assertEquals(listOf<String?>(null), calls)
        seg(2).type(Key.One, Key.Five)
        waitForIdle()
        assertEquals("10:15", calls.last())
    }

    @Test
    fun minAndMaxFlagInvalid() = runComposeUiTest {
        setContent { TimeInput(defaultValue = "08:00", min = "09:00", max = "17:00") { Segments(it) } }
        assertTrue(infos.last().invalid)
        seg(0).focus()
        seg(0).type(Key.DirectionUp)
        assertFalse(infos.last().invalid)
    }

    @Test
    fun controlledFollowsTheParentAndNullClearsOnlyTheTime() = runComposeUiTest {
        var value by mutableStateOf<String?>("10:00")
        var accept = false
        setContent { TimeInput(value = Controlled(value), onValueChange = { v, _ -> if (accept) value = v }) { Segments(it) } }
        seg(0).focus()
        seg(0).type(Key.DirectionUp)
        waitForIdle()
        assertEquals("10", seg(0).stateText())
        accept = true
        seg(0).type(Key.DirectionUp)
        waitForIdle()
        assertEquals("11:00", value)
        value = null
        waitForIdle()
        assertEquals("––", seg(0).stateText())
        value = "07:15"
        waitForIdle()
        assertEquals("07", seg(0).stateText())
        assertEquals("07:15", infos.last().value)
    }

    @Test
    fun controllerWritesReportImperative() = runComposeUiTest {
        val reasons = mutableListOf<TimeInputReason>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<TimeInputApi>>()
        setContent {
            val c = rememberTimeInputController()
            apis += c
            TimeInput(controller = c, onValueChange = { _, d -> reasons += d.reason }) { Segments(it) }
        }
        waitForIdle()
        assertEquals(true, apis.last().call { it.setValue("12:34") })
        assertEquals("12:34", apis.last().call { it.value })
        assertEquals(false, apis.last().call { it.setValue("25:00") })
        assertEquals(true, apis.last().call { it.clear() })
        assertEquals(null, apis.last().call { it.value })
        runOnIdle { apis.last().call { it.focus() } } // focus moves on the UI thread only
        waitForIdle()
        assertTrue(seg(0).hasFocus())
        assertTrue(reasons.all { it == TimeInputReason.Imperative })
        assertEquals(2, reasons.size)
    }

    @Test
    fun slotsAreExposed() = runComposeUiTest {
        setContent { TimeInput { Segments(it) } }
        assertEquals(3, onAllNodes(hasSlot("time-input-segment")).fetchSemanticsNodes().size)
        onNodeWithTag("seg-0").assertExists()
    }
}
