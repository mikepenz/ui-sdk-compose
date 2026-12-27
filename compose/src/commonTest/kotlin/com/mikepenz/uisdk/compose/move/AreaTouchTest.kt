package com.mikepenz.uisdk.compose.move

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.move.AreaReason
import com.mikepenz.uisdk.core.move.AreaValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A finger may be scrolling, so an area takes it only once it goes past the slop, or as it lifts from a tap. */
@OptIn(ExperimentalTestApi::class)
class AreaTouchTest {
    private val changes = mutableListOf<Pair<AreaReason, ChangeSource>>()
    private val commits = mutableListOf<AreaValue>()
    private lateinit var area: AreaHandle

    @Composable
    private fun Surface() {
        area = rememberArea(
            onValueChange = { _, d -> changes += d.reason to d.source },
            onCommit = { v, _ -> commits += v },
        )
        Box(Modifier.testTag("surface").size(200.dp).areaSurface(area))
    }

    private fun ComposeUiTest.scrolling(): ScrollState {
        val list = ScrollState(0)
        setContent {
            Column(Modifier.size(300.dp).verticalScroll(list)) {
                Surface()
                Box(Modifier.size(10.dp, 600.dp))
            }
        }
        return list
    }

    private fun ComposeUiTest.touch(tag: String = "surface", block: TouchInjectionScope.() -> Unit) {
        onNodeWithTag(tag).performTouchInput(block)
        waitForIdle()
    }

    /** The value in percent of each side of a surface [side] pixels long. */
    private fun at(x: Float, y: Float) = AreaValue(x / 200.0, 1.0 - y / 200.0)

    private fun assertAt(x: Float, y: Float) {
        val expected = at(x, y)
        assertEquals(expected.x, area.value.x, 0.011)
        assertEquals(expected.y, area.value.y, 0.011)
    }

    @Test
    fun aTapSetsTheValueAsTheFingerLifts() = runComposeUiTest {
        scrolling()
        touch {
            down(Offset(50f, 150f))
            advanceEventTime(1_000)
        }
        assertEquals(emptyList(), changes, "nothing while the finger is down")
        touch { up() }
        assertEquals(listOf(AreaReason.TrackPress to ChangeSource.Touch), changes)
        assertEquals(1, commits.size)
        assertAt(50f, 150f)
    }

    @Test
    fun aWiggleWithinTheSlopIsStillATap() = runComposeUiTest {
        scrolling()
        touch {
            down(Offset(50f, 150f))
            moveBy(Offset(4f, 3f))
            up()
        }
        assertEquals(listOf(AreaReason.TrackPress to ChangeSource.Touch), changes)
        assertAt(50f, 150f)
    }

    @Test
    fun aCanceledTouchChangesNothing() = runComposeUiTest {
        scrolling()
        touch {
            down(Offset(150f, 50f))
            cancel()
        }
        assertEquals(emptyList(), changes)
        assertEquals(emptyList(), commits)
        assertEquals(AreaValue(0.0, 0.0), area.value)
    }

    @Test
    fun aGestureSomethingAroundTakesFirstChangesNothing() = runComposeUiTest {
        setContent {
            // A sheet or pager that claims a drag before the finger has gone past the slop.
            Box(
                Modifier.pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial).changes
                                .filter { it.pressed && it.previousPressed }
                                .forEach { it.consume() }
                        }
                    }
                },
            ) { Surface() }
        }
        touch {
            down(Offset(150f, 50f))
            moveBy(Offset(0f, 5f))
            moveBy(Offset(0f, 60f))
            up()
        }
        assertEquals(emptyList(), changes)
        assertEquals(emptyList(), commits)
    }

    @Test
    fun aFingerThatStopsAFlingChangesNothing() = runComposeUiTest {
        val list = LazyListState()
        mainClock.autoAdvance = false
        setContent {
            // Room beside the surfaces, where a swipe is the list's.
            LazyColumn(Modifier.size(300.dp, 200.dp).testTag("list"), state = list) {
                items(100) { Box(Modifier.size(300.dp, 200.dp)) { Surface() } }
            }
        }
        fun scrolled() = list.firstVisibleItemIndex * 200 + list.firstVisibleItemScrollOffset
        onNodeWithTag("list").performTouchInput { swipeWithVelocity(Offset(250f, 180f), Offset(250f, 40f), 2000f) }
        mainClock.advanceTimeBy(100)
        val before = scrolled()
        mainClock.advanceTimeBy(50)
        assertTrue(scrolled() > before, "still flinging")
        onNodeWithTag("list").performTouchInput { down(Offset(150f, 100f)) }
        mainClock.advanceTimeBy(32)
        onNodeWithTag("list").performTouchInput { up() }
        mainClock.advanceTimeBy(1_000)
        assertEquals(emptyList(), changes)
        assertEquals(emptyList(), commits)
        // With the list at rest the same tap works.
        onNodeWithTag("list").performTouchInput { click(Offset(150f, 100f)) }
        mainClock.advanceTimeBy(100)
        assertEquals(listOf(AreaReason.TrackPress to ChangeSource.Touch), changes)
    }

    @Test
    fun aFingerPastTheSlopInEitherDirectionDragsTheAreaAndNotTheColumn() = runComposeUiTest {
        val list = scrolling()
        touch {
            down(Offset(50f, 150f))
            // Inside the slop of every platform; Android's, at one pixel per dp, is 8.
            moveBy(Offset(0f, -6f))
        }
        assertEquals(emptyList(), changes, "still within the slop")
        touch { moveBy(Offset(0f, -44f)) }
        assertEquals(listOf(AreaReason.TrackPress to ChangeSource.Touch, AreaReason.Drag to ChangeSource.Touch), changes)
        assertAt(50f, 100f)
        touch {
            moveBy(Offset(100f, 0f))
            up()
        }
        assertAt(150f, 100f)
        assertEquals(0, list.value, "the area has the finger")
        assertEquals(1, commits.size)
    }
}
