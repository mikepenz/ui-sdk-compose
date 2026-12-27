package com.mikepenz.uisdk.compose.move

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.center
import androidx.compose.ui.test.click
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalTestApi::class)
class HoldRepeatTest {
    @Test
    fun withoutFocusTheyStillTakeThePointerButNoTabStop() = runComposeUiTest {
        val steps = mutableListOf<Int>()
        val holds = mutableListOf<Int>()
        setContent {
            val repeat = rememberRepeat(onStep = { steps += it.count; true })
            val hold = rememberHold(delay = 100.milliseconds, onHold = { holds += it.count; true })
            Row {
                Box(Modifier.testTag("repeat").size(60.dp).repeatable(repeat, focusable = false))
                Box(Modifier.testTag("hold").size(60.dp).holdable(hold, focusable = false))
            }
        }
        for (tag in listOf("repeat", "hold")) {
            assertFalse(SemanticsProperties.Focused in onNodeWithTag(tag).fetchSemanticsNode().config, "$tag adds no focus target")
        }
        onNodeWithTag("repeat").performMouseInput { moveTo(center); press(); release() }
        waitForIdle()
        assertEquals(listOf(1), steps)
        mainClock.autoAdvance = false
        onNodeWithTag("hold").performMouseInput { moveTo(center); press() }
        mainClock.advanceTimeBy(300)
        onNodeWithTag("hold").performMouseInput { release() }
        assertEquals(listOf(1), holds)
    }

    @Test
    fun aPressHeldPastTheDelayRunsOnHoldAndRepeatsUntilRelease() = runComposeUiTest {
        lateinit var state: HoldHandle
        val holds = mutableListOf<Int>()
        val ends = mutableListOf<String>()
        mainClock.autoAdvance = false
        setContent {
            val s = rememberHold(delay = 500.milliseconds, repeat = 100.milliseconds, onHold = { holds += it.count; true }, onEnd = { ends += "held=${it.held},canceled=${it.canceled}" })
            state = s
            Box(Modifier.testTag("b").size(60.dp).holdable(s))
        }
        onNodeWithTag("b").performMouseInput { moveTo(center); press() }
        mainClock.advanceTimeBy(300)
        assertTrue(state.isHolding)
        assertFalse(state.isHeld)
        assertTrue(holds.isEmpty())
        mainClock.advanceTimeBy(250)
        assertTrue(state.isHeld)
        assertEquals(listOf(1), holds)
        mainClock.advanceTimeBy(200)
        assertEquals(listOf(1, 2, 3), holds)
        onNodeWithTag("b").performMouseInput { release() }
        mainClock.advanceTimeBy(16)
        assertFalse(state.isHolding)
        assertEquals(listOf("held=true,canceled=false"), ends)
    }

    @Test
    fun movingTooFarBeforeTheDelayCancelsAndEscapeCancelsToo() = runComposeUiTest {
        lateinit var state: HoldHandle
        val holds = mutableListOf<Int>()
        val ends = mutableListOf<String>()
        mainClock.autoAdvance = false
        setContent {
            val s = rememberHold(delay = 500.milliseconds, tolerance = 10.0, onHold = { holds += it.count; true }, onEnd = { ends += "held=${it.held},canceled=${it.canceled}" })
            state = s
            Box(Modifier.testTag("b").size(60.dp).holdable(s))
        }
        onNodeWithTag("b").performMouseInput { moveTo(center); press(); moveBy(Offset(20f, 0f)) }
        mainClock.advanceTimeBy(700)
        assertTrue(holds.isEmpty())
        assertEquals(listOf("held=false,canceled=true"), ends)
        onNodeWithTag("b").performMouseInput { release() }
        onNodeWithTag("b").requestFocus()
        onNodeWithTag("b").performKeyInput { keyDown(Key.Enter) }
        mainClock.advanceTimeBy(100)
        assertTrue(state.isHolding)
        onNodeWithTag("b").performKeyInput { pressKey(Key.Escape) }
        mainClock.advanceTimeBy(700)
        assertTrue(holds.isEmpty())
        assertEquals("held=false,canceled=true", ends.last())
    }

    @Test
    fun keyboardHoldWorksLikeAPress() = runComposeUiTest {
        val holds = mutableListOf<Int>()
        mainClock.autoAdvance = false
        setContent {
            val s = rememberHold(delay = 200.milliseconds, onHold = { holds += it.count; true })
            Box(Modifier.testTag("b").size(60.dp).holdable(s))
        }
        onNodeWithTag("b").requestFocus()
        onNodeWithTag("b").performKeyInput { keyDown(Key.Spacebar) }
        mainClock.advanceTimeBy(250)
        assertEquals(listOf(1), holds)
        onNodeWithTag("b").performKeyInput { keyUp(Key.Spacebar) }
    }

    @Test
    fun repeatStepsOnPressThenAfterTheDelayAtTheRepeatInterval() = runComposeUiTest {
        lateinit var state: RepeatHandle
        val steps = mutableListOf<Int>()
        val ends = mutableListOf<Int>()
        mainClock.autoAdvance = false
        setContent {
            val s = rememberRepeat(delay = 400.milliseconds, repeat = 100.milliseconds, onStep = { steps += it.count; true }, onEnd = { ends += it.count })
            state = s
            Box(Modifier.testTag("b").size(60.dp).repeatable(s))
        }
        onNodeWithTag("b").performMouseInput { moveTo(center); press() }
        assertEquals(listOf(1), steps, "a mouse press steps at once")
        mainClock.advanceTimeBy(350)
        assertEquals(listOf(1), steps)
        mainClock.advanceTimeBy(100)
        assertTrue(state.isHeld)
        assertEquals(listOf(1, 2), steps)
        mainClock.advanceTimeBy(200)
        assertEquals(listOf(1, 2, 3, 4), steps)
        onNodeWithTag("b").performMouseInput { moveTo(Offset(300f, 300f)) }
        mainClock.advanceTimeBy(300)
        assertEquals(listOf(1, 2, 3, 4), steps, "steps wait while the pointer is off the button")
        onNodeWithTag("b").performMouseInput { release() }
        mainClock.advanceTimeBy(16)
        assertEquals(listOf(4), ends)
    }

    @Test
    fun aBareClickFromAnAssistiveTechnologyStepsOnce() = runComposeUiTest {
        val steps = mutableListOf<Int>()
        setContent {
            val s = rememberRepeat(onStep = { steps += it.count; true })
            Box(Modifier.testTag("b").size(60.dp).repeatable(s))
        }
        onNodeWithTag("b").performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        assertEquals(listOf(1), steps)
    }

    @Test
    fun aListThatScrollsUnderAFingerTakesTheRepeatAndTheHold() = runComposeUiTest {
        val steps = mutableListOf<Int>()
        val holds = mutableListOf<Int>()
        val ends = mutableListOf<String>()
        val list = LazyListState()
        mainClock.autoAdvance = false
        setContent {
            val repeat = rememberRepeat(delay = 400.milliseconds, onStep = { steps += it.count; true })
            val hold = rememberHold(delay = 500.milliseconds, tolerance = 1000.0, onHold = { holds += it.count; true }, onEnd = { ends += "canceled=${it.canceled}" })
            LazyColumn(Modifier.size(100.dp, 200.dp), state = list) {
                item { Box(Modifier.testTag("repeat").size(60.dp).repeatable(repeat)) }
                item { Box(Modifier.testTag("hold").size(60.dp).holdable(hold)) }
                items(20) { Box(Modifier.size(60.dp)) }
            }
        }
        onNodeWithTag("repeat").performTouchInput {
            down(center)
            moveBy(Offset(0f, -30f))
            moveBy(Offset(0f, -10f))
            // Resting before it lifts: a fling would carry the next button off the list, on some platforms all the way.
            advanceEventTime(200)
            up()
        }
        mainClock.advanceTimeBy(700)
        assertTrue(list.firstVisibleItemScrollOffset > 0, "the list scrolled")
        assertEquals(emptyList(), steps, "a scroll that starts on the button never steps")
        onNodeWithTag("hold").performTouchInput {
            down(center)
            moveBy(Offset(0f, -30f))
            moveBy(Offset(0f, -10f))
        }
        assertEquals(listOf("canceled=true"), ends, "while the finger is still down")
        mainClock.advanceTimeBy(700)
        assertEquals(emptyList(), holds)
        assertEquals(listOf("canceled=true"), ends)
    }

    @Test
    fun aParentOrAHostThatTakesTheGestureStepsNothing() = runComposeUiTest {
        val steps = mutableListOf<Int>()
        val ends = mutableListOf<Int>()
        var takes: (PointerInputChange) -> Boolean = { false }
        mainClock.autoAdvance = false
        setContent {
            val repeat = rememberRepeat(delay = 400.milliseconds, onStep = { steps += it.count; true }, onEnd = { ends += it.count })
            // A parent that consumes before its children see the event.
            Box(
                Modifier.size(200.dp).pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { if (takes(it)) it.consume() }
                        }
                    }
                },
            ) { Box(Modifier.testTag("b").size(60.dp).repeatable(repeat)) }
        }
        takes = { it.positionChanged() }
        onNodeWithTag("b").performTouchInput {
            down(center)
            moveBy(Offset(10f, 0f))
            up()
        }
        mainClock.advanceTimeBy(700)
        assertEquals(emptyList(), steps, "the parent took the pointer")
        // A release that arrives consumed, which is how Compose tells that a host view took the pointer over.
        takes = { it.previousPressed && !it.pressed }
        onNodeWithTag("b").performTouchInput {
            down(center)
            up()
        }
        mainClock.advanceTimeBy(700)
        assertEquals(emptyList(), steps, "a canceled touch is no tap")
        assertEquals(listOf(0, 0), ends)
        takes = { false }
        onNodeWithTag("b").performTouchInput { click() }
        mainClock.advanceTimeBy(100)
        assertEquals(listOf(1), steps)
    }

    @Test
    fun aFingerThatLiftsOffTheButtonStepsNothing() = runComposeUiTest {
        val steps = mutableListOf<Int>()
        mainClock.autoAdvance = false
        setContent {
            val repeat = rememberRepeat(delay = 400.milliseconds, onStep = { steps += it.count; true })
            Box(Modifier.size(200.dp)) { Box(Modifier.testTag("b").size(60.dp).repeatable(repeat)) }
        }
        onNodeWithTag("b").performTouchInput {
            down(center)
            moveBy(Offset(100f, 0f))
            up()
        }
        mainClock.advanceTimeBy(700)
        assertEquals(emptyList(), steps)
    }

    @Test
    fun aRepeatDisabledWhileHeldStopsAndPressesAgain() = runComposeUiTest {
        val steps = mutableListOf<Int>()
        val ends = mutableListOf<Int>()
        var enabled by mutableStateOf(true)
        mainClock.autoAdvance = false
        setContent {
            val repeat = rememberRepeat(delay = 400.milliseconds, repeat = 100.milliseconds, onStep = { steps += it.count; true }, onEnd = { ends += it.count })
            Box(Modifier.testTag("b").size(60.dp).repeatable(repeat, !enabled))
        }
        fun disableThen(lift: () -> Unit) {
            enabled = false
            mainClock.advanceTimeBy(100)
            lift()
            enabled = true
            mainClock.advanceTimeBy(100)
            val before = steps.size
            mainClock.advanceTimeBy(1_000)
            assertEquals(before, steps.size, "nothing repeats after the finger, button or key is up")
        }
        // A finger before the hold delay.
        onNodeWithTag("b").performTouchInput { down(center) }
        disableThen { onNodeWithTag("b").performTouchInput { up() } }
        assertEquals(emptyList(), steps)
        // A key.
        onNodeWithTag("b").requestFocus()
        onNodeWithTag("b").performKeyInput { keyDown(Key.Enter) }
        disableThen { onNodeWithTag("b").performKeyInput { keyUp(Key.Enter) } }
        assertEquals(2, ends.size)
        // A mouse that already repeats.
        onNodeWithTag("b").performMouseInput { moveTo(center); press() }
        mainClock.advanceTimeBy(600)
        disableThen { onNodeWithTag("b").performMouseInput { release() } }
        assertEquals(3, ends.size)
        val before = steps.size
        onNodeWithTag("b").performMouseInput { click() }
        mainClock.advanceTimeBy(1_000)
        assertEquals(before + 1, steps.size, "it presses again")
    }

    @Test
    fun aHoldDisabledWhileHeldNeverFiresAndPressesAgain() = runComposeUiTest {
        val holds = mutableListOf<Int>()
        val ends = mutableListOf<String>()
        var enabled by mutableStateOf(true)
        mainClock.autoAdvance = false
        setContent {
            val hold = rememberHold(delay = 500.milliseconds, repeat = 100.milliseconds, onHold = { holds += it.count; true }, onEnd = { ends += "canceled=${it.canceled}" })
            Box(Modifier.testTag("b").size(60.dp).holdable(hold, !enabled))
        }
        onNodeWithTag("b").performTouchInput { down(center) }
        mainClock.advanceTimeBy(100)
        enabled = false
        mainClock.advanceTimeBy(1_000)
        assertEquals(emptyList(), holds, "disabled before it was held")
        assertEquals(listOf("canceled=true"), ends)
        onNodeWithTag("b").performTouchInput { up() }
        enabled = true
        mainClock.advanceTimeBy(100)
        onNodeWithTag("b").performTouchInput { down(center) }
        mainClock.advanceTimeBy(650)
        assertTrue(holds.isNotEmpty(), "it presses again")
        enabled = false
        mainClock.advanceTimeBy(100)
        val held = holds.size
        mainClock.advanceTimeBy(1_000)
        assertEquals(held, holds.size, "no repeats once disabled")
        assertEquals(listOf("canceled=true", "canceled=true"), ends)
    }

    @Test
    fun aPressWhoseElementLeavesStopsAndTheStatePressesAgain() = runComposeUiTest {
        val steps = mutableListOf<Int>()
        val holds = mutableListOf<Int>()
        var shown by mutableStateOf(true)
        lateinit var repeat: RepeatHandle
        lateinit var hold: HoldHandle
        mainClock.autoAdvance = false
        setContent {
            // States that outlive their elements, as a button that is only there below its limit has them.
            repeat = rememberRepeat(delay = 400.milliseconds, repeat = 100.milliseconds, onStep = { steps += it.count; true })
            hold = rememberHold(delay = 500.milliseconds, repeat = 100.milliseconds, onHold = { holds += it.count; true })
            Row {
                if (shown) {
                    Box(Modifier.testTag("repeat").size(60.dp).repeatable(repeat))
                    Box(Modifier.testTag("hold").size(60.dp).holdable(hold))
                }
            }
        }
        fun removeAndReturn() {
            shown = false
            mainClock.advanceTimeBy(100)
            val before = steps.size to holds.size
            mainClock.advanceTimeBy(1_000)
            assertEquals(before, steps.size to holds.size, "nothing runs for an element that left")
            assertFalse(repeat.isHolding)
            assertFalse(hold.isHolding)
            shown = true
            mainClock.advanceTimeBy(100)
        }
        // Held by a key, then by a finger.
        for (tag in listOf("repeat", "hold")) {
            onNodeWithTag(tag).requestFocus()
            onNodeWithTag(tag).performKeyInput { keyDown(Key.Enter) }
            removeAndReturn()
            // The key comes up with nothing focused, so the element never hears it.
            onRoot().performKeyInput { keyUp(Key.Enter) }
            onNodeWithTag(tag).performTouchInput { down(center) }
            mainClock.advanceTimeBy(32)
            onNodeWithTag(tag).performTouchInput { up() }
            mainClock.advanceTimeBy(100)
            assertFalse(repeat.isHolding || hold.isHolding, "a finger's lift ends the press")
            onNodeWithTag(tag).performTouchInput { down(center) }
            mainClock.advanceTimeBy(32)
            removeAndReturn()
            onRoot().performTouchInput { up() }
        }
    }

    @Test
    fun aDisabledRepeatOrHoldIsAnnouncedAsDisabled() = runComposeUiTest {
        var enabled by mutableStateOf(true)
        var disabled by mutableStateOf(false)
        setContent {
            val repeat = rememberRepeat(disabled = disabled)
            val hold = rememberHold(disabled = disabled)
            Box(Modifier.testTag("repeat").size(60.dp).repeatable(repeat, !enabled))
            Box(Modifier.testTag("hold").size(60.dp).holdable(hold, !enabled))
        }
        fun assertAnnounced(off: Boolean) {
            waitForIdle()
            for (tag in listOf("repeat", "hold")) {
                val node = onNodeWithTag(tag)
                if (off) node.assertIsNotEnabled() else node.assertIsEnabled()
            }
        }
        assertAnnounced(false)
        // By the modifier.
        enabled = false
        assertAnnounced(true)
        enabled = true
        assertAnnounced(false)
        // By the state.
        disabled = true
        assertAnnounced(true)
        disabled = false
        assertAnnounced(false)
    }

    @Test
    fun aClickActionStepsAfterAPointerPressButNotWhileDisabled() = runComposeUiTest {
        val steps = mutableListOf<Int>()
        var enabled by mutableStateOf(true)
        setContent {
            val repeat = rememberRepeat(onStep = { steps += it.count; true })
            Box(Modifier.testTag("b").size(60.dp).repeatable(repeat, !enabled))
        }
        fun clickAction() {
            onNodeWithTag("b").performSemanticsAction(SemanticsActions.OnClick)
            waitForIdle()
        }
        onNodeWithTag("b").performTouchInput { click() }
        clickAction()
        assertEquals(2, steps.size, "a tap, then the action")
        onNodeWithTag("b").performMouseInput { click() }
        clickAction()
        assertEquals(4, steps.size, "a click, then the action")
        onNodeWithTag("b").requestFocus()
        onNodeWithTag("b").performKeyInput { pressKey(Key.Enter) }
        clickAction()
        assertEquals(6, steps.size, "a key, then the action")
        enabled = false
        waitForIdle()
        clickAction()
        assertEquals(6, steps.size, "a disabled element steps for nobody")
    }

    @Test
    fun aHoldIsCanceledByAParentOrAHostThatTakesTheGesture() = runComposeUiTest {
        val holds = mutableListOf<Int>()
        val ends = mutableListOf<String>()
        var takes: (PointerInputChange) -> Boolean = { false }
        mainClock.autoAdvance = false
        setContent {
            val hold = rememberHold(delay = 500.milliseconds, tolerance = 1000.0, onHold = { holds += it.count; true }, onEnd = { ends += "canceled=${it.canceled}" })
            Box(
                Modifier.size(200.dp).pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { if (takes(it)) it.consume() }
                        }
                    }
                },
            ) { Box(Modifier.testTag("b").size(60.dp).holdable(hold)) }
        }
        takes = { it.positionChanged() }
        onNodeWithTag("b").performTouchInput {
            down(center)
            moveBy(Offset(10f, 0f))
        }
        assertEquals(listOf("canceled=true"), ends, "while the finger is still down")
        mainClock.advanceTimeBy(700)
        assertEquals(emptyList(), holds)
        onNodeWithTag("b").performTouchInput { up() }
        takes = { it.previousPressed && !it.pressed }
        onNodeWithTag("b").performTouchInput {
            down(center)
            up()
        }
        mainClock.advanceTimeBy(700)
        assertEquals(listOf("canceled=true", "canceled=true"), ends, "a canceled touch is no release")
        assertEquals(emptyList(), holds)
    }

    @Test
    fun aFingerThatStopsAFlingNeitherStepsNorPresses() = runComposeUiTest {
        val steps = mutableListOf<Int>()
        var presses = 0
        val list = LazyListState()
        mainClock.autoAdvance = false
        setContent {
            val repeat = rememberRepeat(onStep = { steps += it.count; true })
            val hold = rememberHold(onPress = { presses++; true })
            LazyColumn(Modifier.size(150.dp, 200.dp).testTag("list"), state = list) {
                items(500) { index ->
                    Box(Modifier.size(150.dp, 60.dp)) {
                        Box(Modifier.align(Alignment.CenterStart).size(50.dp).repeatable(repeat))
                        Box(Modifier.align(Alignment.CenterEnd).size(50.dp).holdable(hold))
                    }
                }
            }
        }
        fun scrolled() = list.firstVisibleItemIndex * 60 + list.firstVisibleItemScrollOffset
        // Over the gap between the two columns of buttons, so the fling itself presses nothing.
        for (x in listOf(25f, 125f)) {
            onNodeWithTag("list").performTouchInput { swipeWithVelocity(Offset(75f, 180f), Offset(75f, 40f), 2000f) }
            mainClock.advanceTimeBy(100)
            val before = scrolled()
            mainClock.advanceTimeBy(50)
            assertTrue(scrolled() > before, "still flinging")
            onNodeWithTag("list").performTouchInput { down(Offset(x, center.y)) }
            mainClock.advanceTimeBy(32)
            onNodeWithTag("list").performTouchInput { up() }
            mainClock.advanceTimeBy(1_000)
            assertEquals(emptyList(), steps)
            assertEquals(0, presses)
        }
        // With the list at rest the same taps work.
        onNodeWithTag("list").performTouchInput { click(Offset(25f, center.y)) }
        onNodeWithTag("list").performTouchInput { click(Offset(125f, center.y)) }
        mainClock.advanceTimeBy(100)
        assertEquals(listOf(1), steps)
        assertEquals(1, presses)
    }
}
