package com.mikepenz.uisdk.components.progress

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.components.meter.Meter
import com.mikepenz.uisdk.core.number.NumberFormatOptions
import com.mikepenz.uisdk.core.number.NumberStyle
import com.mikepenz.uisdk.core.number.ProgressStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ProgressMeterTest {
    @Test
    fun determinateProgressExposesRangeInfoAndPercentText() = runComposeUiTest {
        val infos = mutableListOf<ProgressRootState>()
        setContent {
            Progress(value = 40.0) { info ->
                infos += info
                ProgressTrack(Modifier.width(200.dp).height(10.dp)) { ProgressIndicator(Modifier.height(10.dp)) }
            }
        }
        val range = slot("progress").prop(SemanticsProperties.ProgressBarRangeInfo)!!
        assertEquals(40f, range.current)
        assertEquals(0f..100f, range.range)
        assertEquals("40%", slot("progress").stateText())
        assertEquals(ProgressStatus.Progressing, infos.last().status)
        assertEquals(80.dp.value, slot("progress-indicator").fetchSemanticsNode().size.width / density.density)
    }

    @Test
    fun nullIsIndeterminateAndMaxIsComplete() = runComposeUiTest {
        var value by mutableStateOf<Double?>(null)
        val statuses = mutableListOf<ProgressStatus>()
        setContent { Progress(value = value) { statuses += it.status } }
        assertEquals(ProgressBarRangeInfo.Indeterminate, slot("progress").prop(SemanticsProperties.ProgressBarRangeInfo))
        value = 100.0
        waitForIdle()
        assertEquals(listOf(ProgressStatus.Unknown, ProgressStatus.Complete), statuses.distinct())
    }

    @Test
    fun valueIsClampedAndFormatted() = runComposeUiTest {
        setContent {
            Progress(value = 250.0, min = 0.0, max = 200.0, format = NumberFormatOptions(style = NumberStyle.Decimal)) {
                ProgressValue { assertEquals("200", it.text) }
            }
        }
        assertEquals(200f, slot("progress").prop(SemanticsProperties.ProgressBarRangeInfo)!!.current)
    }

    @Test
    fun getValueLabelIsReadOutAndTheVisibleTextStaysFormatted() = runComposeUiTest {
        val shown = mutableListOf<String>()
        setContent {
            Column {
                Progress(value = 3.0, max = 4.0, getValueLabel = { v, c -> "step ${v?.toInt()} of ${c.max.toInt()}, ${c.formatted}" }) {
                    shown += "progress ${it.text}"
                }
                Meter(value = 30.0, getValueLabel = { v, _ -> "${v.toInt()} seats" }) { shown += "meter ${it.text}" }
                Progress(value = null, getValueLabel = { _, _ -> "waiting" }) { shown += "indeterminate ${it.text}" }
            }
        }
        assertEquals("step 3 of 4, 75%", onAllNodes(hasSlot("progress"))[0].stateText())
        assertEquals("30 seats", slot("meter").stateText())
        assertEquals("waiting", onAllNodes(hasSlot("progress"))[1].stateText())
        assertEquals(listOf("progress 75%", "meter 30%", "indeterminate "), shown.distinct())
    }

    @Test
    fun meterExposesBoundedValue() = runComposeUiTest {
        setContent {
            Meter(value = 30.0, min = 10.0, max = 50.0) { info ->
                assertEquals(50.0, info.percent)
                MeterTrack(Modifier.width(100.dp).height(4.dp)) { MeterIndicator(Modifier.height(4.dp)) }
            }
        }
        val range = slot("meter").prop(SemanticsProperties.ProgressBarRangeInfo)!!
        assertEquals(30f, range.current)
        assertEquals(10f..50f, range.range)
        assertTrue(slot("meter-indicator").fetchSemanticsNode().size.width > 0)
        assertEquals(50.dp.value, slot("meter-indicator").fetchSemanticsNode().size.width / density.density)
    }

    @Test
    fun partsExposeSlots() = runComposeUiTest {
        setContent {
            Progress(value = 1.0) {
                ProgressLabel { Box(Modifier.height(1.dp)) }
                ProgressValue { Box(Modifier.height(1.dp)) }
            }
        }
        slot("progress-label").assertExists()
        slot("progress-value").assertExists()
    }

    @Test
    fun percentStyleFormatsThePositionInTheRange() = runComposeUiTest {
        val percent = NumberFormatOptions(style = NumberStyle.Percent)
        setContent {
            Column {
                Progress(value = 40.0, format = percent) {}
                Meter(value = 30.0, min = 10.0, max = 50.0, format = percent) {}
            }
        }
        assertEquals("40%", slot("progress").stateText())
        assertEquals("50%", slot("meter").stateText())
    }
}
