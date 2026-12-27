package com.mikepenz.uisdk.core.motion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class PanelStateTest {
    private val settled = mutableListOf<Pair<String, Boolean>>()
    private fun panels(initial: List<String> = emptyList(), exclusive: Boolean = false) = PanelState(initial, exclusive) { k, o -> settled += k to o }

    @Test fun openOnMountDoesNotSettle() {
        val p = panels(listOf("a"))
        assertEquals(PanelOpening.Mount, p.opening)
        assertTrue(p.isOpen("a"))
        assertTrue(settled.isEmpty())
        assertEquals(PanelSize.Auto, p.size("a"))
        assertFalse(p.startingStyle("a"))
    }

    @Test fun animatedOpenGoesThroughStartingFrame() {
        val p = panels()
        assertTrue(p.toggle("a"))
        assertEquals(PanelOpening.Animate, p.opening)
        assertTrue(p.isOpen("a"))
        assertTrue(p.startingStyle("a"))
        assertEquals(PanelSize.Zero, p.size("a", 120.0))
        p.frame()
        assertFalse(p.startingStyle("a"))
        assertEquals(PanelSize.Px(120.0), p.size("a", 120.0))
        assertTrue(settled.isEmpty())
        p.opened("a")
        assertEquals(PanelSize.Auto, p.size("a", 120.0))
        assertEquals(listOf("a" to true), settled)
        p.opened("a")
        assertEquals(1, settled.size, "settles once")
    }

    @Test fun animatedCloseMovesToExiting() {
        val p = panels(listOf("a"))
        assertTrue(p.toggle("a"))
        assertFalse(p.isOpen("a"))
        assertTrue(p.isExiting("a"))
        assertTrue(p.isPresent("a"))
        assertTrue(p.endingStyle("a"))
        assertTrue(p.inert("a"))
        assertEquals(PanelSize.Zero, p.size("a", 90.0))
        assertEquals(PanelHidden.None, p.hidden("a", findable = true), "still shown while exiting")
        p.exited("a")
        assertFalse(p.isPresent("a"))
        assertFalse(p.inert("a"))
        assertEquals(listOf("a" to false), settled)
        assertEquals(PanelHidden.UntilFound, p.hidden("a", findable = true))
        assertEquals(PanelHidden.Hidden, p.hidden("a", findable = false))
    }

    @Test fun instantCloseSettlesAtOnceWithoutExiting() {
        val p = panels(listOf("a"))
        assertTrue(p.close("a", PanelOpening.Instant))
        assertFalse(p.isExiting("a"))
        assertEquals(listOf("a" to false), settled)
    }

    @Test fun reopeningWhileExitingCancelsExit() {
        val p = panels(listOf("a"))
        p.toggle("a")
        p.toggle("a")
        assertTrue(p.isOpen("a"))
        assertFalse(p.isExiting("a"))
        assertFalse(p.open("a"), "already open")
    }

    @Test fun exclusiveOpensOneAtATime() {
        val p = panels(listOf("a"), exclusive = true)
        p.toggle("b")
        assertEquals(listOf("b"), p.open)
        assertEquals(listOf("a"), p.exiting)
        assertEquals(listOf("a"), PanelState(listOf("a", "b"), exclusive = true).open)
        val instant = panels(listOf("a"), exclusive = true)
        instant.reveal("b")
        assertEquals(listOf("b"), instant.open)
        assertTrue(instant.exiting.isEmpty())
    }

    @Test fun revealOpensInstantlyAndOpenAll() {
        val p = panels()
        assertTrue(p.reveal("a"))
        assertEquals(PanelOpening.Instant, p.opening)
        assertFalse(p.startingStyle("a"))
        assertEquals(PanelSize.Auto, p.size("a"))
        assertEquals(listOf("a" to true), settled)
        p.openAll(listOf("a", "b", "c"))
        assertEquals(listOf("a", "b", "c"), p.open)
        assertEquals(3, settled.size)
        assertEquals(PanelOpening.Instant, p.opening)
        assertTrue(p.toggle("zz"))
    }

    @Test fun focusRestoreOnlyWhenClosingWithFocusInside() {
        val p = panels(listOf("a"))
        p.close("a")
        assertTrue(p.focusTriggerOnClose("a", focusInside = true))
        assertFalse(p.focusTriggerOnClose("a", focusInside = false))
        val open = panels(listOf("a"))
        assertFalse(open.focusTriggerOnClose("a", focusInside = true), "still open")
    }

    @Test fun closeMissingKeyIsNoOp() {
        assertFalse(panels().close("x"))
    }

    @Test fun hiddenAttrsTable() {
        assertEquals(PanelHidden.None, hiddenAttrs(true, true))
        assertEquals(PanelHidden.None, hiddenAttrs(true, false))
        assertEquals(PanelHidden.UntilFound, hiddenAttrs(false, true))
        assertEquals(PanelHidden.Hidden, hiddenAttrs(false, false))
    }
}

class EnterExitStateTest {
    @Test fun entranceMarksStartingFrameThenFinishes() {
        val s = EnterExitState()
        var done = 0
        s.animateIn(200.milliseconds) { done++ }
        assertTrue(s.startingStyle)
        assertEquals(EnterExitPhase.Starting, s.phase)
        s.frame()
        assertFalse(s.startingStyle)
        assertEquals(EnterExitPhase.Entering, s.phase)
        assertEquals(0, done)
        s.animationsFinished()
        assertEquals(EnterExitPhase.Rest, s.phase)
        assertEquals(1, done)
    }

    @Test fun entranceWithNothingToWaitForFinishesAfterTheStartingFrame() {
        val s = EnterExitState()
        var done = 0
        s.animateIn(0.milliseconds) { done++ }
        assertTrue(s.startingStyle)
        assertEquals(0, done)
        s.frame()
        assertEquals(1, done)
        assertEquals(EnterExitPhase.Rest, s.phase)
    }

    @Test fun stoppedEntranceNeverCallsDone() {
        val s = EnterExitState()
        var done = 0
        s.animateIn(200.milliseconds) { done++ }
        s.frame()
        s.stop()
        s.animationsFinished()
        assertEquals(0, done)
        assertEquals(EnterExitPhase.Rest, s.phase)
    }

    @Test fun exitSetsEndingStyleAndInertThenCallsDone() {
        val s = EnterExitState()
        var removed = 0
        assertTrue(s.animateOut(300.milliseconds) { removed++ })
        assertTrue(s.endingStyle)
        assertTrue(s.inert)
        assertEquals(0, removed)
        s.animationsFinished()
        assertEquals(1, removed)
        assertTrue(s.endingStyle, "kept until the element is removed")
        assertTrue(s.inert)
    }

    @Test fun nothingRunningCallsDoneSynchronouslyWithAttributesGone() {
        val s = EnterExitState()
        var attrsAtDone: Pair<Boolean, Boolean>? = null
        s.animateOut(0.milliseconds) { attrsAtDone = s.endingStyle to s.inert }
        assertEquals(false to false, attrsAtDone)
    }

    @Test fun hardLimitIsLongestPlusFifty() {
        val s = EnterExitState()
        var removed = 0
        s.animateOut(300.milliseconds) { removed++ }
        s.elapse(349)
        assertEquals(0, removed)
        s.elapse(1)
        assertEquals(1, removed)
    }

    @Test fun doubleExitIsIgnored() {
        val s = EnterExitState()
        var removed = 0
        s.animateOut(300.milliseconds) { removed++ }
        assertFalse(s.animateOut(300.milliseconds) { removed += 10 })
        s.animationsFinished()
        assertEquals(1, removed)
    }

    @Test fun attributesLeaveTwoFramesAfterAnExitThatKeptTheElement() {
        val s = EnterExitState()
        s.animateOut(100.milliseconds) {}
        s.animationsFinished()
        s.frame()
        assertTrue(s.endingStyle)
        s.frame()
        assertFalse(s.endingStyle)
        assertFalse(s.inert)
        assertEquals(EnterExitPhase.Rest, s.phase)
    }

    @Test fun stopReversesAnExit() {
        val s = EnterExitState()
        var removed = 0
        s.animateOut(300.milliseconds) { removed++ }
        s.stop()
        assertFalse(s.endingStyle)
        assertFalse(s.inert)
        s.animationsFinished()
        assertEquals(0, removed)
    }

    @Test fun enteringAnExitingElementEasesBackWithoutStartingFrame() {
        val s = EnterExitState()
        s.animateOut(300.milliseconds) {}
        s.elapse(100)
        s.animateIn(300.milliseconds)
        assertFalse(s.startingStyle)
        assertEquals(EnterExitPhase.Entering, s.phase)
        assertFalse(s.endingStyle)
        s.animationsFinished()
        assertEquals(EnterExitPhase.Rest, s.phase)
    }

    @Test fun enteringAtRestReplaysTheEntrance() {
        val s = EnterExitState()
        s.animateIn(100.milliseconds)
        s.frame()
        s.animationsFinished()
        s.animateIn(100.milliseconds)
        assertTrue(s.startingStyle)
    }

    @Test fun preExistingInertIsPreserved() {
        val s = EnterExitState(initiallyInert = true)
        assertTrue(s.inert)
        s.animateOut(100.milliseconds) {}
        s.stop()
        assertTrue(s.inert)
        assertFalse(s.endingStyle)
    }

    @Test fun elapseIgnoredWhenNotAnimating() {
        val s = EnterExitState()
        s.elapse(10_000)
        assertEquals(EnterExitPhase.Rest, s.phase)
    }

    @Test fun entranceTimesOut() {
        val s = EnterExitState()
        var done = 0
        s.animateIn(100.milliseconds) { done++ }
        s.frame()
        s.elapse(150)
        assertEquals(1, done)
    }
}
