package com.mikepenz.uisdk.compose.move

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.center
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.change.ObserveChanges
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.runSynchronously
import com.mikepenz.uisdk.core.history.HistoryRecorder
import com.mikepenz.uisdk.core.move.AreaValue
import com.mikepenz.uisdk.core.move.ResizeBox
import com.mikepenz.uisdk.core.move.SimpleSpan
import com.mikepenz.uisdk.core.move.SimpleSpanAdapter
import com.mikepenz.uisdk.core.move.SpansAxis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DragUndoAndScrollTest {
    @Test
    fun draggingTheSurfaceDrawsABoxReportsItsDraftAndCanBeUndone() = runComposeUiTest {
        val recorder = HistoryRecorder()
        val drafts = mutableListOf<String?>()
        lateinit var binding: ResizeHandle
        var asked = 0
        setContent {
            ObserveChanges(recorder) {
                binding = rememberResize(
                    defaultValue = mapOf("old" to ResizeBox(0.0, 0.0, 50.0, 50.0)),
                    onDraftChange = { drafts += it?.key },
                )
                Box(Modifier.testTag("surface").size(300.dp).resizeSurface(binding) { "new${++asked}" })
            }
        }
        onNodeWithTag("surface").performMouseInput {
            moveTo(Offset(10f, 10f))
            press()
            moveBy(Offset(80f, 80f))
            release()
        }
        runOnIdle {
            assertEquals(0, asked, "a press on a box draws nothing")
            assertEquals(setOf("old"), binding.boxes.keys)
        }
        onNodeWithTag("surface").performMouseInput {
            moveTo(Offset(100f, 120f))
            press()
            moveBy(Offset(30f, 20f))
            moveBy(Offset(30f, 20f))
            release()
        }
        runOnIdle {
            assertEquals(ResizeBox(100.0, 120.0, 60.0, 40.0), binding.box("new1"))
            assertEquals("new1", drafts.first())
            assertNull(drafts.last())
            runSynchronously { recorder.undo() }
            assertEquals(setOf("old"), binding.boxes.keys)
        }
    }

    @Test
    fun aSpanDraggedToTheEdgeScrollsItsTrack() = runComposeUiTest {
        lateinit var binding: SpansHandle<SimpleSpan>
        var scrolled = 0
        setContent {
            val scroll = rememberScrollState()
            scrolled = scroll.value
            val spans = rememberSpans(
                adapter = SimpleSpanAdapter,
                defaultValue = listOf(SimpleSpan("s1", "t1", 10.0, 30.0)),
                min = 0.0,
                max = 200.0,
                axis = SpansAxis.X,
            )
            binding = spans
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("scroller").size(200.dp, 40.dp).spansContainer(spans, scroll, orientation = Orientation.Horizontal).horizontalScroll(scroll)) {
                    Box(Modifier.size(800.dp, 40.dp).spanTrack(spans, "t1")) {
                        for (s in spans.spansOn("t1")) {
                            Box(Modifier.offset((s.start * 4).dp).testTag(s.id).size(((s.end - s.start) * 4).dp, 40.dp).spanItem(spans, s.id))
                        }
                    }
                }
            }
        }
        onNodeWithTag("s1").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(50f, 0f))
            moveBy(Offset(62f, 0f))
        }
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        onNodeWithTag("s1").performMouseInput { release() }
        waitForIdle()
        val span = assertNotNull(binding.value.singleOrNull())
        assertTrue(scrolled > 100, "scrolled $scrolled")
        // The pointer stayed near x=192 while the track moved under it, so the span went well past the visible end.
        assertTrue(span.start > 60.0, "start ${span.start}")
    }

    @Test
    fun anAreaDragIsReportedOnceAndUndone() = runComposeUiTest {
        val recorder = HistoryRecorder()
        lateinit var binding: AreaHandle
        setContent {
            ObserveChanges(recorder) {
                binding = rememberArea(defaultValue = AreaValue(0.0, 0.0))
                PopupHost(Modifier.fillMaxSize()) {
                    Box(Modifier.testTag("surface").size(200.dp).areaSurface(binding)) { Box(Modifier.size(10.dp).areaThumb(binding)) }
                }
            }
        }
        onNodeWithTag("surface").performMouseInput {
            moveTo(Offset(100f, 100f))
            press()
            moveBy(Offset(50f, -20f))
            release()
        }
        runOnIdle {
            val entry = recorder.history.entries().single()
            assertEquals(AreaValue(0.0, 0.0), entry.previous)
            assertEquals(binding.value, entry.value)
            runSynchronously { recorder.undo() }
            assertEquals(AreaValue(0.0, 0.0), binding.value)
        }
    }
}
