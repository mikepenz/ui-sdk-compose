package com.mikepenz.uisdk.components.numberinput

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.number.NumberFormatOptions
import com.mikepenz.uisdk.core.number.NumberInputReason
import com.mikepenz.uisdk.core.number.NumberStyle
import com.mikepenz.uisdk.core.number.NumberSymbols
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class NumberInputTest {
    @androidx.compose.runtime.Composable
    private fun NumberInputScope.Parts(withButtons: Boolean = true, scrub: Boolean = false) {
        Row {
            NumberInputGroup {
                Row {
                    NumberInputControl(Modifier.size(80.dp, 30.dp))
                    if (withButtons) {
                        Column {
                            NumberInputIncrement(Modifier.size(20.dp).testTag("inc")) { Box(Modifier.size(20.dp)) }
                            NumberInputDecrement(Modifier.size(20.dp).testTag("dec")) { Box(Modifier.size(20.dp)) }
                        }
                    }
                }
            }
            if (scrub) NumberInputScrubArea(Modifier.size(100.dp, 20.dp)) { Box(Modifier.size(1.dp)) }
        }
    }

    private fun ComposeUiTest.text(): String? = slot("number-input-control").editableText()

    @Test
    fun controlledIgnoresALateEchoOfAnEarlierKey() = runComposeUiTest {
        var value by mutableStateOf<Double?>(null)
        val reports = mutableListOf<Double?>()
        setContent { NumberInput(value = Controlled(value), onValueChange = { v, _ -> reports += v }) { Parts() } }
        slot("number-input-control").focus()
        mainClock.autoAdvance = false
        slot("number-input-control").performTextInput("1")
        slot("number-input-control").performTextInput("2")
        value = reports[0]
        mainClock.advanceTimeByFrame()
        assertEquals("12", text())
        value = reports[1]
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("12", text())
        assertEquals(listOf<Double?>(1.0, 12.0), reports)
    }

    /** An owner that answers many frames later (through a flow) costs no typed text. */
    @Test
    fun controlledKeepsTheTextOfAnOwnerThatAnswersAfterManyFrames() = runComposeUiTest {
        var value by mutableStateOf<Double?>(null)
        val reports = mutableListOf<Double?>()
        setContent { NumberInput(value = Controlled(value), onValueChange = { v, _ -> reports += v }) { Parts() } }
        slot("number-input-control").focus()
        mainClock.autoAdvance = false
        for (key in listOf("1", "2")) {
            slot("number-input-control").performTextInput(key)
            repeat(8) { mainClock.advanceTimeByFrame() }
        }
        assertEquals("12", text())
        value = reports.last()
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("12", text())
        assertEquals(listOf<Double?>(1.0, 12.0), reports)
    }

    @Test
    fun typingParsesAndReportsInputChange() = runComposeUiTest {
        val calls = mutableListOf<Pair<Double?, NumberInputReason>>()
        setContent { NumberInput(onValueChange = { v, d -> calls += v to d.reason }) { Parts() } }
        slot("number-input-control").performTextInput("12")
        assertEquals("12", text())
        assertEquals(12.0 to NumberInputReason.InputChange, calls.last())
    }

    @Test
    fun invalidCharactersAreRejectedAndPartialNumbersAccepted() = runComposeUiTest {
        setContent { NumberInput { Parts() } }
        slot("number-input-control").performTextInput("1")
        slot("number-input-control").performTextInput("x")
        assertEquals("1", text())
        slot("number-input-control").performTextInput(".")
        assertEquals("1.", text())
        slot("number-input-control").performTextInput("5")
        assertEquals("1.5", text())
    }

    @Test
    fun enterCommitsClampsAndFormats() = runComposeUiTest {
        val commits = mutableListOf<Pair<Double?, NumberInputReason>>()
        setContent { NumberInput(min = 0.0, max = 10.0, onValueCommit = { v, d -> commits += v to d.reason }) { Parts() } }
        slot("number-input-control").performTextInput("42")
        slot("number-input-control").focus()
        slot("number-input-control").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("10", text())
        assertEquals(10.0 to NumberInputReason.InputCommit, commits.last())
    }

    @Test
    fun blurCommitsAndRevertsGarbage() = runComposeUiTest {
        setContent {
            Column {
                NumberInput(defaultValue = 5.0) { Parts() }
                Box(Modifier.size(10.dp).focusable().testTag("other"))
            }
        }
        slot("number-input-control").focus()
        slot("number-input-control").performTextClearance()
        slot("number-input-control").performTextInput("-")
        assertEquals("-", text())
        onNodeWithTag("other").focus()
        waitForIdle()
        assertEquals("", text())
        slot("number-input-control").performTextInput("7")
        onNodeWithTag("other").focus()
        waitForIdle()
        assertEquals("7", text())
    }

    @Test
    fun arrowKeysStepWithStepKeyReasonAndCommitOnRelease() = runComposeUiTest {
        val calls = mutableListOf<Pair<Double?, NumberInputReason>>()
        val commits = mutableListOf<NumberInputReason>()
        setContent {
            NumberInput(defaultValue = 5.0, onValueChange = { v, d -> calls += v to d.reason }, onValueCommit = { _, d -> commits += d.reason }) { Parts() }
        }
        slot("number-input-control").focus()
        slot("number-input-control").performKeyInput { pressKey(Key.DirectionUp) }
        slot("number-input-control").performKeyInput { pressKey(Key.DirectionDown) }
        slot("number-input-control").performKeyInput { pressKey(Key.DirectionDown) }
        assertEquals("4", text())
        assertEquals(listOf(6.0, 5.0, 4.0), calls.map { it.first })
        assertTrue(calls.all { it.second == NumberInputReason.StepKey })
        assertEquals(listOf(NumberInputReason.StepKey, NumberInputReason.StepKey, NumberInputReason.StepKey), commits)
    }

    @Test
    fun shiftAndPageKeysTakeLargeStepsAltTakesSmallSteps() = runComposeUiTest {
        setContent { NumberInput(defaultValue = 50.0) { Parts() } }
        slot("number-input-control").focus()
        slot("number-input-control").performKeyInput { pressKey(Key.PageUp) }
        assertEquals("60", text())
        slot("number-input-control").performKeyInput { keyDown(Key.ShiftLeft); pressKey(Key.DirectionDown); keyUp(Key.ShiftLeft) }
        assertEquals("50", text())
        slot("number-input-control").performKeyInput { keyDown(Key.AltLeft); pressKey(Key.DirectionUp); keyUp(Key.AltLeft) }
        assertEquals("50.1", text())
        slot("number-input-control").performKeyInput { pressKey(Key.PageDown) }
        assertEquals("40", text())
    }

    @Test
    fun homeAndEndGoToTheBoundsOnlyWhenFinite() = runComposeUiTest {
        setContent {
            Column {
                NumberInput(defaultValue = 5.0, min = 0.0, max = 20.0) { Parts() }
                NumberInput(defaultValue = 5.0) { Parts(withButtons = false) }
            }
        }
        val first = onAllNodes(com.mikepenz.uisdk.components.controlsupport.hasSlot("number-input-control"))[0]
        first.focus()
        first.performKeyInput { pressKey(Key.MoveEnd) }
        assertEquals("20", first.editableText())
        first.performKeyInput { pressKey(Key.MoveHome) }
        assertEquals("0", first.editableText())
        val second = onAllNodes(com.mikepenz.uisdk.components.controlsupport.hasSlot("number-input-control"))[1]
        second.focus()
        second.performKeyInput { pressKey(Key.MoveEnd) }
        assertEquals("5", second.editableText())
    }

    @Test
    fun stepButtonsStepWithPressReasonsAndReportBounds() = runComposeUiTest {
        val calls = mutableListOf<NumberInputReason>()
        val commits = mutableListOf<NumberInputReason>()
        val bounds = mutableListOf<Pair<Boolean, Boolean>>()
        setContent {
            NumberInput(defaultValue = 9.0, max = 10.0, onValueChange = { _, d -> calls += d.reason }, onValueCommit = { _, d -> commits += d.reason }) {
                Row {
                    NumberInputControl(Modifier.size(80.dp, 30.dp))
                    NumberInputIncrement(Modifier.size(20.dp).testTag("inc")) { s -> bounds += s.atBound to false; Box(Modifier.size(20.dp)) }
                    NumberInputDecrement(Modifier.size(20.dp).testTag("dec")) { Box(Modifier.size(20.dp)) }
                }
            }
        }
        onNodeWithTag("inc").performMouseInput { click() }
        waitForIdle()
        assertEquals("10", text())
        assertTrue(bounds.last().first)
        onNodeWithTag("dec").performMouseInput { click() }
        waitForIdle()
        assertEquals("9", text())
        assertEquals(listOf(NumberInputReason.IncrementPress, NumberInputReason.DecrementPress), calls)
        assertEquals(listOf(NumberInputReason.IncrementPress, NumberInputReason.DecrementPress), commits)
    }

    @Test
    fun holdingAStepButtonRepeats() = runComposeUiTest {
        setContent { NumberInput(defaultValue = 0.0) { Parts() } }
        onNodeWithTag("inc").performMouseInput { moveTo(center); press() }
        waitForIdle()
        assertEquals("1", text())
        mainClock.advanceTimeBy(1000)
        waitForIdle()
        assertTrue((text()?.toInt() ?: 0) > 3)
        onNodeWithTag("inc").performMouseInput { release() }
        waitForIdle()
        val after = text()
        mainClock.advanceTimeBy(500)
        assertEquals(after, text())
    }

    /** An increment button that logs every change (with its source) and commit. */
    private class Stepped {
        val changes = mutableListOf<Pair<Double?, ChangeSource>>()
        val commits = mutableListOf<Double?>()
        val values: List<Double?> get() = changes.map { it.first }
    }

    @androidx.compose.runtime.Composable
    private fun Stepper(log: Stepped, size: Dp = 60.dp, disabled: Boolean = false) {
        NumberInput(defaultValue = 0.0, onValueChange = { v, d -> log.changes += v to d.source }, onValueCommit = { v, _ -> log.commits += v }) {
            NumberInputIncrement(Modifier.size(size).testTag("inc"), disabled = disabled) { Box(Modifier.size(size)) }
        }
    }

    @Test
    fun aTapStepsOnceWhenTheFingerLifts() = runComposeUiTest {
        val log = Stepped()
        mainClock.autoAdvance = false
        setContent { Stepper(log) }
        onNodeWithTag("inc").performTouchInput { down(center) }
        mainClock.advanceTimeBy(100)
        assertEquals(emptyList(), log.changes, "nothing on the way down")
        onNodeWithTag("inc").performTouchInput { up() }
        mainClock.advanceTimeBy(1_000)
        assertEquals(listOf<Pair<Double?, ChangeSource>>(1.0 to ChangeSource.Touch), log.changes)
        assertEquals(listOf<Double?>(1.0), log.commits)
    }

    @Test
    fun aHeldFingerStepsThenRepeatsAndItsLiftAddsNothing() = runComposeUiTest {
        val log = Stepped()
        mainClock.autoAdvance = false
        setContent { Stepper(log) }
        onNodeWithTag("inc").performTouchInput { down(center) }
        mainClock.advanceTimeBy(350)
        assertEquals(emptyList(), log.values)
        mainClock.advanceTimeBy(64)
        assertEquals(listOf<Double?>(1.0), log.values)
        mainClock.advanceTimeBy(130)
        assertEquals(listOf<Double?>(1.0, 2.0, 3.0), log.values)
        assertEquals(emptyList(), log.commits)
        onNodeWithTag("inc").performTouchInput { up() }
        mainClock.advanceTimeBy(500)
        assertEquals(listOf<Double?>(1.0, 2.0, 3.0), log.values)
        assertEquals(listOf<Double?>(3.0), log.commits)
    }

    @Test
    fun aSwipeWithNothingToScrollIsNoTap() = runComposeUiTest {
        val log = Stepped()
        mainClock.autoAdvance = false
        setContent { Box(Modifier.size(300.dp)) { Stepper(log) } }
        // Off the button and away.
        onNodeWithTag("inc").performTouchInput {
            down(center)
            moveBy(Offset(0f, 150f))
            up()
        }
        // Off the button and held there.
        onNodeWithTag("inc").performTouchInput {
            down(center)
            moveBy(Offset(150f, 0f))
        }
        mainClock.advanceTimeBy(1_000)
        onNodeWithTag("inc").performTouchInput { up() }
        mainClock.advanceTimeBy(500)
        assertEquals(emptyList(), log.changes)
        assertEquals(emptyList(), log.commits)
    }

    @Test
    fun aParentOrAHostThatTakesTheGestureChangesNothing() = runComposeUiTest {
        val log = Stepped()
        var pass = PointerEventPass.Initial
        var takes: (PointerInputChange) -> Boolean = { false }
        mainClock.autoAdvance = false
        setContent {
            Box(
                Modifier.size(300.dp).pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            for (next in listOf(PointerEventPass.Initial, PointerEventPass.Main)) {
                                val event = awaitPointerEvent(next)
                                if (next == pass) event.changes.forEach { if (takes(it)) it.consume() }
                            }
                        }
                    }
                },
            ) { Stepper(log) }
        }
        fun drag() {
            onNodeWithTag("inc").performTouchInput {
                down(center)
                moveBy(Offset(10f, 0f))
                up()
            }
            mainClock.advanceTimeBy(700)
        }
        takes = { it.positionChanged() }
        drag()
        pass = PointerEventPass.Main
        drag()
        // A release that arrives consumed, which is how Compose tells that a host view took the pointer over.
        pass = PointerEventPass.Initial
        takes = { it.previousPressed && !it.pressed }
        onNodeWithTag("inc").performTouchInput {
            down(center)
            up()
        }
        mainClock.advanceTimeBy(700)
        assertEquals(emptyList(), log.changes)
        assertEquals(emptyList(), log.commits)
        takes = { false }
        onNodeWithTag("inc").performTouchInput { click() }
        mainClock.advanceTimeBy(100)
        assertEquals(listOf<Double?>(1.0), log.values)
    }

    @Test
    fun aTapBesideASmallStepButtonInItsTouchTargetSteps() = runComposeUiTest {
        val log = Stepped()
        mainClock.autoAdvance = false
        setContent { Box(Modifier.size(200.dp).padding(50.dp)) { Stepper(log, size = 20.dp) } }
        onNodeWithTag("inc").performTouchInput {
            down(Offset(-6f, centerY))
            moveBy(Offset(0f, 1f))
            up()
        }
        mainClock.advanceTimeBy(500)
        assertEquals(listOf<Double?>(1.0), log.values)
    }

    @Test
    fun aMousePressStepsAtOnce() = runComposeUiTest {
        val log = Stepped()
        mainClock.autoAdvance = false
        setContent { Stepper(log) }
        onNodeWithTag("inc").performMouseInput { moveTo(center); press() }
        assertEquals(listOf<Pair<Double?, ChangeSource>>(1.0 to ChangeSource.Mouse), log.changes)
        assertEquals(emptyList(), log.commits)
        onNodeWithTag("inc").performMouseInput { release() }
        mainClock.advanceTimeBy(500)
        assertEquals(listOf<Double?>(1.0), log.values)
        assertEquals(listOf<Double?>(1.0), log.commits)
    }

    @Test
    fun aModifiedClickStepsAndAMouseDraggedOffKeepsRepeating() = runComposeUiTest {
        val log = Stepped()
        mainClock.autoAdvance = false
        setContent { Box(Modifier.size(300.dp)) { Stepper(log) } }
        onNodeWithTag("inc").performKeyInput { keyDown(Key.CtrlLeft) }
        onNodeWithTag("inc").performMouseInput { click() }
        onNodeWithTag("inc").performKeyInput { keyUp(Key.CtrlLeft) }
        assertEquals(listOf<Double?>(1.0), log.values)
        onNodeWithTag("inc").performMouseInput { moveTo(center); press(); moveTo(Offset(200f, 200f)) }
        mainClock.advanceTimeBy(800)
        onNodeWithTag("inc").performMouseInput { release() }
        assertTrue(log.values.size > 3, "${log.values}")
    }

    @Test
    fun aClickActionStepsAfterAnyPress() = runComposeUiTest {
        val log = Stepped()
        setContent { Stepper(log) }
        onNodeWithTag("inc").performTouchInput { click() }
        onNodeWithTag("inc").performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithTag("inc").performMouseInput { click() }
        onNodeWithTag("inc").performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        assertEquals(listOf<Double?>(1.0, 2.0, 3.0, 4.0), log.values)
        assertEquals(listOf<Double?>(1.0, 2.0, 3.0, 4.0), log.commits)
    }

    @Test
    fun aStepButtonDisabledWhileHeldStopsAndPressesAgain() = runComposeUiTest {
        val log = Stepped()
        var disabled by mutableStateOf(false)
        mainClock.autoAdvance = false
        setContent { Stepper(log, disabled = disabled) }
        onNodeWithTag("inc").performTouchInput { down(center) }
        mainClock.advanceTimeBy(450)
        disabled = true
        mainClock.advanceTimeByFrame()
        val steps = log.values.size
        mainClock.advanceTimeBy(500)
        assertEquals(steps, log.values.size)
        onNodeWithTag("inc").performTouchInput { up() }
        disabled = false
        mainClock.advanceTimeByFrame()
        onNodeWithTag("inc").performTouchInput { click() }
        mainClock.advanceTimeBy(500)
        assertEquals(steps + 1, log.values.size)
    }

    @Test
    fun aFingerThatStopsAFlingOnAStepButtonChangesNothing() = runComposeUiTest {
        val changes = mutableListOf<Double?>()
        val list = LazyListState()
        mainClock.autoAdvance = false
        setContent { StepperList(list) { changes += it } }
        fun scrolled() = list.firstVisibleItemIndex * 30 + list.firstVisibleItemScrollOffset
        // Beside the buttons, so the fling itself starts on none.
        onNodeWithTag("list").performTouchInput { swipeWithVelocity(Offset(150f, 180f), Offset(150f, 40f), 2000f) }
        mainClock.advanceTimeBy(100)
        val before = scrolled()
        mainClock.advanceTimeBy(50)
        assertTrue(scrolled() > before, "still flinging")
        onNodeWithTag("list").performTouchInput { down(Offset(10f, center.y)) }
        mainClock.advanceTimeBy(32)
        onNodeWithTag("list").performTouchInput { up() }
        mainClock.advanceTimeBy(1_000)
        assertEquals(emptyList(), changes)
    }

    /** A list of number inputs, each with its increment button along the left edge. */
    @androidx.compose.runtime.Composable
    private fun StepperList(list: LazyListState, onChange: (Double?) -> Unit) {
        LazyColumn(Modifier.size(200.dp).testTag("list"), state = list) {
            items(500) {
                NumberInput(onValueChange = { v, _ -> onChange(v) }) {
                    NumberInputIncrement(Modifier.size(100.dp, 30.dp)) {}
                }
            }
        }
    }

    @Test
    fun stepButtonsAreNotFocusable() = runComposeUiTest {
        setContent { NumberInput { Parts() } }
        assertTrue(!onNodeWithTag("inc").fetchSemanticsNode().config.contains(androidx.compose.ui.semantics.SemanticsActions.RequestFocus))
    }

    @Test
    fun wheelStepsOnlyWhenEnabledAndFocused() = runComposeUiTest {
        setContent {
            Column {
                NumberInput(defaultValue = 5.0, wheel = true) { Parts(withButtons = false) }
                NumberInput(defaultValue = 5.0, wheel = false) { Parts(withButtons = false) }
            }
        }
        val nodes = onAllNodes(com.mikepenz.uisdk.components.controlsupport.hasSlot("number-input-control"))
        nodes[0].performMouseInput { scroll(-1f) }
        assertEquals("5", nodes[0].editableText())
        nodes[0].focus()
        nodes[0].performMouseInput { scroll(-1f) }
        waitForIdle()
        assertEquals("6", nodes[0].editableText())
        nodes[1].focus()
        nodes[1].performMouseInput { scroll(-1f) }
        assertEquals("5", nodes[1].editableText())
    }

    @Test
    fun scrubbingChangesTheValueByDistanceAndCommitsOnce() = runComposeUiTest {
        val calls = mutableListOf<Pair<Double?, NumberInputReason>>()
        val commits = mutableListOf<Double?>()
        setContent {
            NumberInput(defaultValue = 0.0, onValueChange = { v, d -> calls += v to d.reason }, onValueCommit = { v, _ -> commits += v }) {
                Parts(withButtons = false, scrub = true)
            }
        }
        slot("number-input-scrub-area").performMouseInput {
            moveTo(Offset(10f, 10f))
            press()
            moveTo(Offset(10f + 24f, 10f))
            moveTo(Offset(10f + 40f, 10f))
        }
        waitForIdle()
        assertEquals("5", text())
        slot("number-input-scrub-area").performMouseInput { release() }
        waitForIdle()
        assertEquals(listOf(3.0, 4.0, 5.0).last(), calls.last().first)
        assertTrue(calls.all { it.second == NumberInputReason.Scrub })
        assertEquals(listOf<Double?>(5.0), commits)
    }

    @Test
    fun aScrubWithoutMovementCommitsNothing() = runComposeUiTest {
        val commits = mutableListOf<Double?>()
        setContent { NumberInput(defaultValue = 3.0, onValueCommit = { v, _ -> commits += v }) { Parts(withButtons = false, scrub = true) } }
        slot("number-input-scrub-area").performMouseInput { moveTo(Offset(10f, 10f)); press(); release() }
        waitForIdle()
        assertEquals(emptyList(), commits)
    }

    @Test
    fun scrubCursorOnlyWhileScrubbing() = runComposeUiTest {
        setContent {
            NumberInput(defaultValue = 0.0) {
                NumberInputScrubArea(Modifier.size(100.dp, 20.dp)) { Box(Modifier.size(1.dp)) }
                NumberInputScrubAreaCursor { Box(Modifier.size(5.dp)) }
            }
        }
        slot("number-input-scrub-area-cursor").assertDoesNotExist()
        slot("number-input-scrub-area").performMouseInput { moveTo(Offset(10f, 10f)); press(); moveTo(Offset(30f, 10f)) }
        waitForIdle()
        slot("number-input-scrub-area-cursor").assertExists()
        slot("number-input-scrub-area").performMouseInput { release() }
        waitForIdle()
        slot("number-input-scrub-area-cursor").assertDoesNotExist()
    }

    @Test
    fun controlledFollowsTheParentAndCanRefuse() = runComposeUiTest {
        var value by mutableStateOf<Double?>(1.0)
        var accept = false
        setContent { NumberInput(value = Controlled(value), onValueChange = { v, _ -> if (accept) value = v }) { Parts() } }
        slot("number-input-control").focus()
        slot("number-input-control").performKeyInput { pressKey(Key.DirectionUp) }
        waitForIdle()
        assertEquals("1", text())
        accept = true
        slot("number-input-control").performKeyInput { pressKey(Key.DirectionUp) }
        waitForIdle()
        assertEquals(2.0, value)
        assertEquals("2", text())
        value = null
        waitForIdle()
        assertEquals("", text())
    }

    @Test
    fun cancelRefusesTheChange() = runComposeUiTest {
        setContent { NumberInput(defaultValue = 1.0, onValueChange = { _, d -> d.cancel() }) { Parts() } }
        onNodeWithTag("inc").performMouseInput { click() }
        waitForIdle()
        assertEquals("1", text())
    }

    @Test
    fun disabledAndReadOnlyBlockStepping() = runComposeUiTest {
        setContent {
            Column {
                NumberInput(defaultValue = 1.0, disabled = true) { Parts() }
                NumberInput(defaultValue = 1.0, readOnly = true) { Parts(withButtons = false) }
            }
        }
        onNodeWithTag("inc").performMouseInput { click() }
        val second = onAllNodes(com.mikepenz.uisdk.components.controlsupport.hasSlot("number-input-control"))[1]
        second.focus()
        second.performKeyInput { pressKey(Key.DirectionUp) }
        assertEquals("1", second.editableText())
        assertEquals("1", onAllNodes(com.mikepenz.uisdk.components.controlsupport.hasSlot("number-input-control"))[0].editableText())
    }

    @Test
    fun localeFormattingAndParsing() = runComposeUiTest {
        setContent { NumberInput(defaultValue = 1234.5, step = 0.1, symbols = NumberSymbols.CommaDecimal, format = NumberFormatOptions(useGrouping = true)) { Parts() } }
        assertEquals("1.234,5", text())
    }

    @Test
    fun controllerIncrementsDecrementsAndSets() = runComposeUiTest {
        val reasons = mutableListOf<NumberInputReason>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<NumberInputApi>>()
        setContent {
            val c = rememberNumberInputController()
            apis += c
            NumberInput(defaultValue = 10.0, controller = c, onValueChange = { _, d -> reasons += d.reason }) { Parts() }
        }
        waitForIdle()
        assertEquals(true, apis.last().call { it.increment() })
        assertEquals(true, apis.last().call { it.increment(large = true) })
        assertEquals(true, apis.last().call { it.decrement() })
        assertEquals(true, apis.last().call { it.setValue(3.0) })
        assertEquals(3.0, apis.last().call { it.value })
        runOnIdle { apis.last().call { it.focus() } } // focus moves on the UI thread only
        waitForIdle()
        assertEquals("3", text())
        assertTrue(slot("number-input-control").hasFocus())
        assertTrue(reasons.all { it == NumberInputReason.Imperative })
        assertEquals(4, reasons.size)
    }

    @Test
    fun stepsAreMeasuredFromMin() = runComposeUiTest {
        setContent { NumberInput(defaultValue = 1.0, min = 1.0, step = 2.0) { Parts() } }
        slot("number-input-control").focus()
        slot("number-input-control").performKeyInput { pressKey(Key.DirectionUp) }
        assertEquals("3", text())
        slot("number-input-control").performKeyInput { pressKey(Key.PageUp) }
        assertEquals("23", text())
        assertEquals(Orientation.Horizontal, Orientation.Horizontal)
    }

    @Test
    fun aPercentFormatStepsByOnePercent() = runComposeUiTest {
        var last: Double? = null
        setContent {
            NumberInput(defaultValue = 0.15, format = NumberFormatOptions(style = NumberStyle.Percent), onValueChange = { v, _ -> last = v }) {
                Parts(withButtons = false)
            }
        }
        slot("number-input-control").focus()
        slot("number-input-control").performKeyInput { pressKey(Key.DirectionUp) }
        assertEquals(0.16, last)
    }
}
