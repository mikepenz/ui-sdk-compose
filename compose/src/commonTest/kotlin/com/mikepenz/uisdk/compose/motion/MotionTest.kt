package com.mikepenz.uisdk.compose.motion

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.motion.EnterExitPhase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalTestApi::class)
class MotionTest {
    @Test
    fun animatedPanelExposesStartingAndEndingFlagsAndStaysPresentUntilExited() = runComposeUiTest {
        lateinit var panel: PanelHandle<String>
        val settled = mutableListOf<String>()
        setContent {
            val p = rememberPanel<String>(animate = true, onSettled = { k, o -> settled += "$k:$o" })
            panel = p
            if (p.isPresent("a")) Box(Modifier.testTag("a").size(10.dp).panelPresence(p, "a"))
        }
        panel.open("a")
        // the first frame carries the starting flag, which the presence modifier clears after that frame
        waitForIdle()
        assertTrue(panel.isOpen("a"))
        assertFalse(panel.startingStyle("a"))
        panel.opened("a")
        assertEquals(listOf("a:true"), settled)
        panel.close("a")
        waitForIdle()
        assertFalse(panel.isOpen("a"))
        assertTrue(panel.endingStyle("a") && panel.inert("a") && panel.isPresent("a"))
        onNodeWithTag("a").assertExists()
        onNode(SemanticsMatcher.keyIsDefined(PanelInertKey)).assertExists()
        panel.exited("a")
        waitForIdle()
        assertFalse(panel.isPresent("a"))
        onNodeWithTag("a").assertDoesNotExist()
        assertEquals(listOf("a:true", "a:false"), settled)
    }

    @Test
    fun withoutAnimationPanelsSettleAtOnceAndExclusiveKeepsOneOpen() = runComposeUiTest {
        lateinit var panel: PanelHandle<String>
        val settled = mutableListOf<String>()
        setContent {
            panel = rememberPanel(initialOpen = listOf("a"), exclusive = true, onSettled = { k, o -> settled += "$k:$o" })
        }
        waitForIdle()
        assertTrue(panel.isOpen("a"))
        panel.toggle("b")
        waitForIdle()
        assertEquals(listOf("b"), panel.open)
        assertTrue(panel.exiting.isEmpty())
        assertEquals(listOf("a:false", "b:true"), settled)
        assertFalse(panel.startingStyle("b"))
    }

    @Test
    fun enterExitDrivesItsFramesAndHardLimitFromTheClock() = runComposeUiTest {
        lateinit var h: EnterExitHandle
        var entered = false
        var removed = false
        mainClock.autoAdvance = false
        setContent { h = rememberEnterExit() }
        mainClock.advanceTimeByFrame()
        h.animateIn(wait = 100.milliseconds) { entered = true }
        assertEquals(EnterExitPhase.Starting, h.phase)
        assertTrue(h.startingStyle)
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        assertEquals(EnterExitPhase.Entering, h.phase)
        mainClock.advanceTimeBy(400)
        assertTrue(entered, "the hard limit finished the entrance")
        assertEquals(EnterExitPhase.Rest, h.phase)
        assertTrue(h.animateOut(wait = 100.milliseconds) { removed = true })
        assertTrue(h.endingStyle && h.inert)
        h.animationsFinished()
        assertTrue(removed)
    }
}
