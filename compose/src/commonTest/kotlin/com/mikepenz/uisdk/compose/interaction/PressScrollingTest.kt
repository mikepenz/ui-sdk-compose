package com.mikepenz.uisdk.compose.interaction

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Presses of elements that something around them can scroll or drag away, as foundation's `clickable` shows them. */
@OptIn(ExperimentalTestApi::class)
class PressScrollingTest {
    private lateinit var row: InteractionHandle
    private var presses = 0

    /** Every `pressed` a composition has drawn, without repeats. */
    private val drawn = mutableListOf(false)

    private fun ComposeUiTest.list() = setContent {
        LazyColumn(Modifier.fillMaxWidth().height(300.dp).testTag("list")) {
            items(40) { i ->
                if (i == 1) Row() else Box(Modifier.fillMaxWidth().height(60.dp))
            }
        }
    }

    @Composable
    private fun Row(extra: Modifier = Modifier) {
        val state = rememberInteractionState()
        row = state
        val pressed = state.pressed
        SideEffect { if (drawn.last() != pressed) drawn += pressed }
        Box(Modifier.testTag("row").fillMaxWidth().height(60.dp).interactionTracking(state, focusable = false).then(extra).press { presses++ })
    }

    private fun ComposeUiTest.advance(millis: Long) {
        mainClock.advanceTimeBy(millis)
        waitForIdle()
    }

    private fun ComposeUiTest.paused(set: ComposeUiTest.() -> Unit) {
        set()
        waitForIdle()
        mainClock.autoAdvance = false
    }

    @Test
    fun aHeldTouchInAListShowsAfterTheTapTimeoutAndEndsWhenTheListScrolls() = runComposeUiTest {
        paused { list() }
        val node = onNodeWithTag("row")
        node.performTouchInput { down(center) }
        advance(32)
        assertFalse(row.pressed, "not yet: this may be a scroll")
        advance(TIMEOUT)
        assertTrue(row.pressed)
        assertNotNull(row.pressOffset)
        node.performTouchInput {
            moveBy(Offset(0f, -60f))
            moveBy(Offset(0f, -20f))
        }
        advance(32)
        assertFalse(row.pressed, "the list took the pointer")
        node.performTouchInput { up() }
        advance(TIMEOUT)
        assertFalse(row.pressed)
        assertEquals(0, presses)
    }

    @Test
    fun aScrollThatStartsOnARowShowsNoPress() = runComposeUiTest {
        paused { list() }
        val node = onNodeWithTag("row")
        node.performTouchInput { down(center) }
        advance(32)
        node.performTouchInput {
            moveBy(Offset(0f, -60f))
            moveBy(Offset(0f, -20f))
        }
        advance(TIMEOUT)
        node.performTouchInput { up() }
        advance(TIMEOUT)
        assertEquals(listOf(false), drawn)
    }

    @Test
    fun aQuickTapInAListStillShowsAsPressed() = runComposeUiTest {
        paused { list() }
        val node = onNodeWithTag("row")
        node.performTouchInput {
            down(center)
            up()
        }
        advance(32)
        assertTrue(row.pressed)
        advance(TIMEOUT)
        assertEquals(listOf(false, true, false), drawn)
        assertEquals(1, presses)
    }

    @Test
    fun aSecondTapDoesNotWaitForTheFirstOnesPressedTime() = runComposeUiTest {
        paused { list() }
        val node = onNodeWithTag("row")
        node.performTouchInput {
            down(center)
            up()
        }
        advance(32)
        node.performTouchInput { down(center) }
        advance(32)
        assertFalse(row.pressed, "the first tap's time is over and the second is still waiting")
        advance(TIMEOUT)
        assertTrue(row.pressed)
        node.performTouchInput { up() }
        advance(32)
        assertFalse(row.pressed)
    }

    @Test
    fun aMousePressShowsAtOnce() = runComposeUiTest {
        paused { list() }
        onNodeWithTag("row").performMouseInput {
            moveTo(center)
            press()
        }
        advance(16)
        assertTrue(row.pressed)
        onNodeWithTag("row").performMouseInput { release() }
        advance(16)
        assertFalse(row.pressed)
    }

    @Test
    fun aVerticalScrollColumnCountsAsScrollable() = runComposeUiTest {
        paused {
            setContent {
                Column(Modifier.fillMaxWidth().height(300.dp).verticalScroll(rememberScrollState())) {
                    Row()
                    Box(Modifier.fillMaxWidth().height(900.dp))
                }
            }
        }
        val node = onNodeWithTag("row")
        node.performTouchInput { down(center) }
        advance(32)
        assertFalse(row.pressed)
        advance(TIMEOUT)
        assertTrue(row.pressed)
        node.performTouchInput {
            moveBy(Offset(0f, -80f))
            moveBy(Offset(0f, -20f))
        }
        advance(32)
        assertFalse(row.pressed)
    }

    @Test
    fun outsideAScrollableATouchShowsAtOnceAndADragAroundItTakesThePress() = runComposeUiTest {
        paused {
            setContent {
                val drag = rememberDraggableState {}
                Box(Modifier.fillMaxSize().draggable(drag, Orientation.Horizontal)) { Row() }
            }
        }
        val node = onNodeWithTag("row")
        node.performTouchInput { down(center) }
        advance(16)
        assertTrue(row.pressed)
        node.performTouchInput {
            moveBy(Offset(60f, 0f))
            moveBy(Offset(20f, 0f))
        }
        advance(32)
        assertFalse(row.pressed)
    }

    @Test
    fun movementTheElementItselfConsumesLeavesItPressed() = runComposeUiTest {
        var moved = 0f
        paused {
            setContent {
                val drag = rememberDraggableState { moved += it }
                Box(Modifier.fillMaxSize()) { Row(Modifier.draggable(drag, Orientation.Horizontal)) }
            }
        }
        val node = onNodeWithTag("row")
        node.performTouchInput { down(Offset(10f, 10f)) }
        advance(16)
        node.performTouchInput {
            moveBy(Offset(60f, 0f))
            moveBy(Offset(20f, 0f))
        }
        advance(32)
        assertTrue(moved > 0f)
        assertTrue(row.pressed)
    }

    @Test
    fun aTouchThatStopsAFlingShowsNoPress() = runComposeUiTest {
        val states = mutableListOf<InteractionHandle>()
        paused {
            setContent {
                LazyColumn(Modifier.fillMaxWidth().height(300.dp).testTag("list")) {
                    items(400) {
                        val state = rememberInteractionState()
                        states += state
                        Box(Modifier.fillMaxWidth().height(60.dp).interactionTracking(state, focusable = false))
                    }
                }
            }
        }
        val list = onNodeWithTag("list")
        list.performTouchInput { swipeUp(durationMillis = 60) }
        advance(48)
        list.performTouchInput { down(center) }
        advance(TIMEOUT)
        assertTrue(states.none { it.pressed })
    }

    @Test
    fun aRowRemovedUnderTheFingerLeavesNoPressBehind() = runComposeUiTest {
        val state = mutableListOf<InteractionHandle>()
        var shown by mutableStateOf(true)
        setContent {
            val hoisted = rememberInteractionState()
            state += hoisted
            Box(Modifier.fillMaxSize()) {
                if (shown) Box(Modifier.testTag("row").size(60.dp).interactionTracking(hoisted, focusable = false))
            }
        }
        onNodeWithTag("row").performTouchInput { down(center) }
        waitForIdle()
        assertTrue(state.last().pressed)
        shown = false
        waitForIdle()
        assertFalse(state.last().pressed)
    }

    private companion object {
        /** Longer than the tap timeout of every platform. */
        const val TIMEOUT = 300L
    }
}
