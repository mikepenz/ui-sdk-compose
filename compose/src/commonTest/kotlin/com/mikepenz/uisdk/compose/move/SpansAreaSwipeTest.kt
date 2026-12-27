package com.mikepenz.uisdk.compose.move

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.center
import androidx.compose.ui.test.click
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.move.AreaAxis
import com.mikepenz.uisdk.core.move.AreaValue
import com.mikepenz.uisdk.core.move.SimpleSpan
import com.mikepenz.uisdk.core.move.SimpleSpanAdapter
import com.mikepenz.uisdk.core.move.SpanAction
import com.mikepenz.uisdk.core.move.SpansAxis
import com.mikepenz.uisdk.core.move.SwipeOpen
import com.mikepenz.uisdk.core.move.SwipeSide
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SpansAreaSwipeTest {
    @Test
    fun draggingASpanMovesItByTheSnappedDistanceAndDrawingCreatesOne() = runComposeUiTest {
        lateinit var binding: SpansHandle<SimpleSpan>
        val log = mutableListOf<String>()
        setContent {
            val b = rememberSpans(
                adapter = SimpleSpanAdapter,
                defaultValue = listOf(SimpleSpan("s1", "t1", 10.0, 30.0)),
                min = 0.0,
                max = 100.0,
                axis = SpansAxis.X,
                create = { track, start, end -> SimpleSpan("new", track, start, end) },
                onValueChange = { spans, c -> log += "${c.details.reason.id}:${c.action}:${c.key}:" + spans.joinToString { "${it.id}[${it.start.toInt()}-${it.end.toInt()}]" } },
            )
            binding = b
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("track").size(400.dp, 40.dp).spanTrack(b, "t1")) {
                    for (s in b.spansOn("t1")) {
                        Box(Modifier.offset((s.start * 4).dp).testTag(s.id).size(((s.end - s.start) * 4).dp, 40.dp).spanItem(b, s.id))
                    }
                }
            }
        }
        onNodeWithTag("s1").performMouseInput { moveTo(center); press(); moveBy(Offset(20f, 0f)); moveBy(Offset(20f, 0f)) }
        waitForIdle()
        assertEquals(SpanAction.Move, binding.action("s1"))
        onNodeWithTag("s1").performMouseInput { release() }
        waitForIdle()
        assertEquals(listOf("drag:Move:s1:s1[20-40]"), log)
        onNodeWithTag("track").performMouseInput { moveTo(Offset(300f, 20f)); press(); moveBy(Offset(40f, 0f)); moveBy(Offset(40f, 0f)); release() }
        waitForIdle()
        val drawn = assertNotNull(binding.value.firstOrNull { it.id == "new" })
        assertTrue(abs(drawn.start - 75.0) <= 1.0 && abs(drawn.end - 95.0) <= 1.0, "drew ${drawn.start}..${drawn.end}")
    }

    @Test
    fun spanKeysMoveAndRemove() = runComposeUiTest {
        lateinit var binding: SpansHandle<SimpleSpan>
        setContent {
            val b = rememberSpans(
                adapter = SimpleSpanAdapter,
                defaultValue = listOf(SimpleSpan("s1", "t1", 10.0, 30.0)),
                min = 0.0,
                max = 100.0,
                axis = SpansAxis.X,
            )
            binding = b
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.size(400.dp, 40.dp).spanTrack(b, "t1")) {
                    for (s in b.spansOn("t1")) Box(Modifier.testTag(s.id).size(40.dp).spanItem(b, s.id))
                }
            }
        }
        onNodeWithTag("s1").requestFocus()
        onNodeWithTag("s1").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(11.0, binding.value.single().start)
        onNodeWithTag("s1").performKeyInput { pressKey(Key.Delete) }
        waitForIdle()
        assertTrue(binding.value.isEmpty())
    }

    @Test
    fun areaSurfaceJumpsToThePointerAndCommitsOnReleaseAndTheThumbSteps() = runComposeUiTest {
        lateinit var binding: AreaHandle
        val changes = mutableListOf<AreaValue>()
        val commits = mutableListOf<AreaValue>()
        setContent {
            val b = rememberArea(
                defaultValue = AreaValue(0.0, 0.0),
                x = AreaAxis(label = "Saturation"),
                y = AreaAxis(label = "Brightness"),
                onValueChange = { v, _ -> changes += v },
                onCommit = { v, _ -> commits += v },
            )
            binding = b
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("surface").size(200.dp).areaSurface(b)) { Box(Modifier.testTag("thumb").size(10.dp).areaThumb(b)) }
            }
        }
        onNodeWithTag("surface").performMouseInput { moveTo(Offset(100f, 100f)); press() }
        waitForIdle()
        assertEquals(AreaValue(0.5, 0.5), binding.value)
        onNodeWithTag("surface").performMouseInput { moveBy(Offset(50f, -100f)); release() }
        waitForIdle()
        assertEquals(AreaValue(0.75, 1.0), binding.value)
        assertEquals(listOf(AreaValue(0.75, 1.0)), commits, "one commit when the pointer lifts")
        assertEquals("Saturation 75%, Brightness 100%", binding.valueText)
        onNodeWithTag("thumb").requestFocus()
        onNodeWithTag("thumb").performKeyInput { pressKey(Key.DirectionLeft) }
        waitForIdle()
        assertEquals(0.74, binding.value.x, 1e-9)
        assertTrue(changes.size >= 3)
    }

    @Test
    fun swipingARowOpensItsActionsAndPressingElsewhereClosesThem() = runComposeUiTest {
        lateinit var binding: SwipeHandle
        val opens = mutableListOf<SwipeOpen?>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val b = rememberSwipeActions(onOpenChange = { opens += it })
                binding = b
                Column {
                    Box(Modifier.testTag("row").size(300.dp, 50.dp).swipeRow(b, "r")) {
                        Box(Modifier.align(Alignment.CenterEnd).testTag("actions").size(80.dp, 50.dp).swipeActions(b, "r", SwipeSide.End)) {
                            Box(Modifier.testTag("delete").size(40.dp).swipeActionButton(b, "r", SwipeSide.End, 0, 1))
                        }
                        Box(Modifier.testTag("content").size(300.dp, 50.dp).swipeContent(b, "r"))
                    }
                    Box(Modifier.testTag("elsewhere").size(100.dp))
                }
            }
        }
        assertTrue(binding.actionsInert("r", SwipeSide.End))
        onNodeWithTag("row").performMouseInput { moveTo(Offset(250f, 25f)); press(); moveBy(Offset(-30f, 0f)); moveBy(Offset(-40f, 0f)) }
        waitForIdle()
        assertEquals(-70.0, binding.draft!!.offset, 1.0)
        onNodeWithTag("row").performMouseInput { release() }
        waitForIdle()
        assertEquals(SwipeOpen("r", SwipeSide.End), binding.openRow)
        assertEquals(-80.0, binding.offset("r"))
        onNodeWithTag("elsewhere").performMouseInput { click() }
        waitForIdle()
        assertEquals(null, binding.openRow)
        assertEquals(listOf(SwipeOpen("r", SwipeSide.End), null), opens)
    }

    @Test
    fun aLongSwipeRunsTheFullSwipeActionAndRowKeysOpenAndCloseTheActions() = runComposeUiTest {
        lateinit var binding: SwipeHandle
        val full = mutableListOf<String>()
        setContent {
            val b = rememberSwipeActions(onFullSwipe = { k, s, _ -> full += "$k:$s"; true })
            binding = b
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.testTag("row").size(300.dp, 50.dp).swipeRow(b, "r")) {
                    Box(Modifier.align(Alignment.CenterEnd).size(80.dp, 50.dp).swipeActions(b, "r", SwipeSide.End)) {
                        Box(Modifier.testTag("delete").size(40.dp).swipeActionButton(b, "r", SwipeSide.End, 0, 1))
                    }
                }
            }
        }
        onNodeWithTag("row").performMouseInput { moveTo(Offset(280f, 25f)); press(); moveBy(Offset(-100f, 0f)); moveBy(Offset(-100f, 0f)); release() }
        waitForIdle()
        assertEquals(listOf("r:End"), full)
        assertEquals(null, binding.openRow)
        onNodeWithTag("row").requestFocus()
        onNodeWithTag("row").performKeyInput { pressKey(Key.DirectionLeft) }
        waitForIdle()
        assertEquals(SwipeOpen("r", SwipeSide.End), binding.openRow)
        onNodeWithTag("delete").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(null, binding.openRow)
    }
}
