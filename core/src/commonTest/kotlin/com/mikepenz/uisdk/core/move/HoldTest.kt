package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.drag.key
import com.mikepenz.uisdk.core.drag.ptr
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.ManualScheduler
import com.mikepenz.uisdk.core.gesture.PointerKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class HoldTest {
    private val sched = ManualScheduler()
    private val holds = mutableListOf<HoldCount>()
    private val ends = mutableListOf<HoldEndDetails>()
    private val presses = mutableListOf<HoldInput>()

    private fun hold(
        delay: Long = 500,
        repeat: Long? = null,
        tolerance: Double = 10.0,
        keys: List<String> = listOf(" ", "Enter"),
        disabled: () -> Boolean = { false },
        onPress: (HoldDetails) -> Boolean = { true },
        onHold: (HoldCount) -> Boolean = { true },
    ) = HoldState(
        HoldOptions(
            delay = delay.milliseconds, repeat = repeat?.milliseconds, tolerance = tolerance, keys = keys, disabled = disabled,
            onPress = { presses += it.input; onPress(it) },
            onHold = { holds += it; onHold(it) },
            onEnd = { ends += it },
        ),
        sched,
    )

    @Test
    fun heldPressRunsOnHoldOnceAfterTheDelay() {
        val h = hold(delay = 1500)
        assertTrue(h.pointerDown(ptr(0.0, 0.0)))
        assertTrue(h.isHolding)
        assertFalse(h.isHeld)
        assertEquals(1500.milliseconds, h.delay)
        sched.advanceBy(1499)
        assertTrue(holds.isEmpty())
        sched.advanceBy(1)
        assertTrue(h.isHeld)
        assertEquals(listOf(HoldCount(HoldInput.Mouse, 1)), holds)
        sched.advanceBy(10_000)
        assertEquals(1, holds.size)
        h.pointerUp(ptr(0.0, 0.0))
        assertEquals(listOf(HoldEndDetails(HoldInput.Mouse, held = true, canceled = false)), ends)
        assertFalse(h.isHolding || h.isHeld)
        assertTrue(h.consumeClick())
        assertFalse(h.consumeClick())
    }

    @Test
    fun shortPressStillClicks() {
        val h = hold()
        h.pointerDown(ptr(0.0, 0.0))
        sched.advanceBy(100)
        h.pointerUp(ptr(0.0, 0.0))
        assertEquals(HoldEndDetails(HoldInput.Mouse, held = false, canceled = false), ends.single())
        assertFalse(h.consumeClick())
        sched.advanceBy(10_000)
        assertTrue(holds.isEmpty())
    }

    @Test
    fun movingBeyondTheToleranceBeforeHeldCancels() {
        val h = hold(tolerance = 10.0)
        h.pointerDown(ptr(0.0, 0.0))
        h.pointerMove(ptr(10.0, 0.0))
        assertTrue(h.isHolding)
        h.pointerMove(ptr(11.0, 0.0))
        assertFalse(h.isHolding)
        assertEquals(HoldEndDetails(HoldInput.Mouse, held = false, canceled = true), ends.single())
        assertTrue(h.consumeClick())
        sched.advanceBy(1000)
        assertTrue(holds.isEmpty())
    }

    @Test
    fun onceHeldThePointerMayMoveAsFarAsItLikes() {
        val h = hold()
        h.pointerDown(ptr(0.0, 0.0))
        sched.advanceBy(500)
        h.pointerMove(ptr(500.0, 500.0))
        assertTrue(h.isHolding)
    }

    @Test
    fun escapeFocusLossScrollAndKeyCancelEndTheirPress() {
        val h = hold()
        h.pointerDown(ptr(0.0, 0.0))
        assertTrue(h.escape())
        assertFalse(h.escape())
        h.pointerDown(ptr(0.0, 0.0))
        h.focusLost()
        h.pointerDown(ptr(0.0, 0.0))
        h.pointerCancel()
        assertEquals(3, ends.size)
        assertTrue(ends.all { it.canceled && !it.held })
        h.pointerDown(ptr(0.0, 0.0))
        sched.advanceBy(500)
        h.escape()
        assertEquals(HoldEndDetails(HoldInput.Mouse, held = true, canceled = true), ends.last())
    }

    @Test
    fun repeatRunsOnHoldAgainWhileHeldAndFalseStopsIt() {
        val h = hold(delay = 300, repeat = 1000, onHold = { it.count < 3 })
        h.pointerDown(ptr(0.0, 0.0))
        sched.advanceBy(300)
        sched.advanceBy(1000)
        sched.advanceBy(1000)
        sched.advanceBy(5000)
        assertEquals(listOf(1, 2, 3), holds.map { it.count })
        assertTrue(h.isHolding)
        h.pointerUp(ptr(0.0, 0.0))
        assertEquals(1, ends.size)
    }

    @Test
    fun disabledRefusesPressesAndStopsARepeatingHold() {
        var off = false
        val h = hold(delay = 100, repeat = 100, disabled = { off })
        off = true
        assertFalse(h.pointerDown(ptr(0.0, 0.0)))
        off = false
        h.pointerDown(ptr(0.0, 0.0))
        sched.advanceBy(100)
        off = true
        sched.advanceBy(1000)
        assertEquals(1, holds.size)
    }

    @Test
    fun onPressCanIgnoreAPress() {
        val h = hold(onPress = { it.input == HoldInput.Touch })
        assertFalse(h.pointerDown(ptr(0.0, 0.0)))
        assertTrue(h.pointerDown(ptr(0.0, 0.0, kind = PointerKind.Touch)))
        assertEquals(listOf(HoldInput.Mouse, HoldInput.Touch), presses)
    }

    @Test
    fun otherButtonsSecondFingersModifiersAndPreventedEventsAreLeftAlone() {
        val h = hold()
        assertFalse(h.pointerDown(ptr(0.0, 0.0, button = 2)))
        assertFalse(h.pointerDown(ptr(0.0, 0.0).copy(alt = true)))
        assertFalse(h.pointerDown(ptr(0.0, 0.0).copy(ctrl = true)))
        assertFalse(h.pointerDown(ptr(0.0, 0.0).copy(meta = true)))
        assertFalse(h.pointerDown(ptr(0.0, 0.0).copy(defaultPrevented = true)))
        assertTrue(h.pointerDown(ptr(0.0, 0.0, id = 1)))
        assertFalse(h.pointerDown(ptr(0.0, 0.0, id = 2)))
        h.pointerUp(ptr(0.0, 0.0, id = 2))
        assertTrue(h.isHolding)
        h.pointerMove(ptr(100.0, 0.0, id = 2))
        assertTrue(h.isHolding)
    }

    @Test
    fun spaceAndEnterPressWhileFocusedAndShortPressesClick() {
        val h = hold()
        assertTrue(h.keyDown(KeyInput(" ")))
        assertFalse(h.keyDown(KeyInput(" ", repeat = true)))
        sched.advanceBy(500)
        assertEquals(HoldInput.Keyboard, holds.single().input)
        h.keyUp(KeyInput(" "))
        assertEquals(HoldEndDetails(HoldInput.Keyboard, held = true, canceled = false), ends.single())
        assertTrue(h.consumeClick())
        assertTrue(h.keyDown(KeyInput("Enter")))
        h.keyUp(KeyInput("Enter"))
        assertFalse(h.consumeClick())
    }

    @Test
    fun keysAreConfigurableAndEmptyLeavesThemAlone() {
        val none = hold(keys = emptyList())
        assertFalse(none.keyDown(KeyInput(" ")))
        val other = hold(keys = listOf("x"))
        assertTrue(other.keyDown(KeyInput("x")))
        other.keyUp(KeyInput("y"))
        assertTrue(other.isHolding)
        other.keyUp(KeyInput("x"))
        assertFalse(other.isHolding)
        assertFalse(hold().keyDown(key(" ", alt = true)))
    }

    @Test
    fun disposeEndsWithoutOnEnd() {
        val h = hold()
        h.pointerDown(ptr(0.0, 0.0))
        h.dispose()
        sched.advanceBy(1000)
        assertTrue(ends.isEmpty() && holds.isEmpty())
        assertNotNull(createHold(sched, HoldOptions()))
    }

    // ---- repeat ----------------------------------------------------------------------------------------------

    private val steps = mutableListOf<HoldCount>()
    private val repeatEnds = mutableListOf<RepeatEndDetails>()

    private fun repeat(
        delay: Long = 400,
        repeat: Long = 60,
        disabled: () -> Boolean = { false },
        keys: List<String> = listOf(" ", "Enter"),
        onStep: (HoldCount) -> Boolean = { true },
    ) = RepeatState(
        RepeatOptions(delay.milliseconds, repeat.milliseconds, keys, disabled, onStep = { steps += it; onStep(it) }, onEnd = { repeatEnds += it }),
        sched,
    )

    @Test
    fun aMousePressStepsAtOnceThenRepeatsAfterTheDelay() {
        val r = repeat(delay = 400, repeat = 100)
        r.pointerDown(ptr(0.0, 0.0))
        assertEquals(1, steps.size)
        sched.advanceBy(399)
        assertEquals(1, steps.size)
        sched.advanceBy(1)
        assertEquals(2, steps.size)
        assertTrue(r.isHeld)
        sched.advanceBy(300)
        assertEquals(5, steps.size)
        r.pointerUp(ptr(0.0, 0.0))
        assertEquals(RepeatEndDetails(HoldInput.Mouse, 5), repeatEnds.single())
        sched.advanceBy(1000)
        assertEquals(5, steps.size)
        assertFalse(r.click()) // the click after a press that stepped doesn't step again
    }

    @Test
    fun aTapStepsOnce() {
        val r = repeat()
        r.pointerDown(ptr(0.0, 0.0))
        r.pointerUp(ptr(0.0, 0.0))
        assertEquals(1, steps.size)
        assertEquals(1, repeatEnds.single().count)
    }

    @Test
    fun aFingerStepsWhenItLiftsOrOnceHeldNeverOnPress() {
        val r = repeat(delay = 400, repeat = 100)
        r.pointerDown(ptr(0.0, 0.0, kind = PointerKind.Touch))
        assertTrue(steps.isEmpty())
        r.pointerUp(ptr(0.0, 0.0, kind = PointerKind.Touch))
        assertEquals(1, steps.size)
        assertEquals(HoldInput.Touch, steps.single().input)
        r.pointerDown(ptr(0.0, 0.0, kind = PointerKind.Touch))
        sched.advanceBy(400)
        assertEquals(2, steps.size)
        sched.advanceBy(100)
        assertEquals(3, steps.size)
        r.pointerUp(ptr(0.0, 0.0, kind = PointerKind.Touch))
        assertEquals(3, steps.size) // a held press doesn't step again on lift
    }

    @Test
    fun aScrollThatStartsOnTheButtonNeverSteps() {
        val r = repeat()
        r.pointerDown(ptr(0.0, 0.0, kind = PointerKind.Touch))
        r.pointerCancel()
        assertTrue(steps.isEmpty())
        assertEquals(RepeatEndDetails(HoldInput.Touch, 0), repeatEnds.single())
        r.pointerDown(ptr(0.0, 0.0, kind = PointerKind.Touch))
        r.escape()
        assertTrue(steps.isEmpty())
        assertTrue(r.click()) // a canceled press leaves no click behind: a bare click steps
    }

    @Test
    fun falseFromOnStepStopsRepeatingButThePressGoesOn() {
        val r = repeat(delay = 100, repeat = 50, onStep = { it.count < 3 })
        r.pointerDown(ptr(0.0, 0.0))
        sched.advanceBy(100)
        sched.advanceBy(1000)
        assertEquals(3, steps.size)
        assertTrue(r.isHolding)
        r.pointerUp(ptr(0.0, 0.0))
        assertEquals(3, repeatEnds.single().count)
    }

    @Test
    fun disabledTurnsDownAPressAndStopsAHeldOne() {
        var off = true
        val r = repeat(delay = 100, repeat = 50, disabled = { off })
        assertFalse(r.pointerDown(ptr(0.0, 0.0)))
        off = false
        r.pointerDown(ptr(0.0, 0.0))
        off = true
        sched.advanceBy(1000)
        assertEquals(1, steps.size)
    }

    @Test
    fun repeatsWaitWhileThePointerIsOffTheButtonAndTheLiftOffDoesNotStepForTouch() {
        val r = repeat(delay = 100, repeat = 100)
        r.pointerDown(ptr(0.0, 0.0))
        sched.advanceBy(100)
        assertEquals(2, steps.size)
        r.setPointerOver(false)
        sched.advanceBy(500)
        assertEquals(2, steps.size)
        r.setPointerOver(true)
        sched.advanceBy(100)
        assertEquals(3, steps.size)
        r.pointerUp(ptr(0.0, 0.0))
        val t = repeat()
        steps.clear()
        t.pointerDown(ptr(0.0, 0.0, kind = PointerKind.Touch))
        t.setPointerOver(false)
        t.pointerUp(ptr(0.0, 0.0, kind = PointerKind.Touch))
        assertTrue(steps.isEmpty())
    }

    @Test
    fun keysStepAsTheyGoDownAndHeldKeysRepeatAtTheSamePace() {
        val r = repeat(delay = 200, repeat = 50)
        assertTrue(r.keyDown(KeyInput("Enter")))
        assertFalse(r.keyDown(KeyInput("Enter", repeat = true)))
        assertEquals(HoldInput.Keyboard, steps.single().input)
        sched.advanceBy(300)
        assertEquals(4, steps.size)
        r.keyUp(KeyInput("Enter"))
        assertEquals(4, repeatEnds.single().count)
        assertFalse(r.click())
        assertFalse(repeat(keys = emptyList()).keyDown(KeyInput(" ")))
    }

    @Test
    fun aBareClickStepsOnceAndEmptyKeysStillStepPerClick() {
        val r = repeat(keys = emptyList())
        assertTrue(r.click())
        assertEquals(HoldInput.Click, steps.single().input)
        assertEquals(RepeatEndDetails(HoldInput.Click, 1), repeatEnds.single())
        assertTrue(r.click())
        assertEquals(2, steps.size)
    }

    @Test
    fun escapeAndFocusLossEndAPress() {
        val r = repeat()
        r.pointerDown(ptr(0.0, 0.0))
        assertTrue(r.escape())
        assertFalse(r.escape())
        r.pointerDown(ptr(0.0, 0.0))
        r.focusLost()
        assertEquals(2, repeatEnds.size)
        assertFalse(r.isHolding)
        r.dispose()
        assertNotNull(createRepeat(sched, RepeatOptions()))
    }

    @Test
    fun otherButtonsAndModifiersAreIgnored() {
        val r = repeat()
        assertFalse(r.pointerDown(ptr(0.0, 0.0, button = 2)))
        assertFalse(r.pointerDown(ptr(0.0, 0.0).copy(ctrl = true)))
        assertFalse(r.keyDown(key(" ", meta = true)))
        assertTrue(steps.isEmpty())
    }
}
