package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.center
import androidx.compose.ui.test.click
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.hasExpandedState
import com.mikepenz.uisdk.compose.layer.InertKey
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.hoverCardPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.popup.tooltipPreset
import com.mikepenz.uisdk.core.position.Side
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalTestApi::class)
class PopupTest {
    private fun androidx.compose.ui.test.ComposeUiTest.exists(tag: String): Boolean =
        onAllNodesWithTagCount(tag) > 0

    private fun androidx.compose.ui.test.ComposeUiTest.onAllNodesWithTagCount(tag: String): Int =
        onAllNodes(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.TestTag, tag)).fetchSemanticsNodes().size

    @Test
    fun clickOpensAndClosesAndReportsReasons() = runComposeUiTest {
        val log = ChangeLog()
        setContent { PopupScene(popoverPreset, log) }
        assertFalse(exists("content"))
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals(listOf("true:trigger-press", "false:trigger-press"), log.entries)
    }

    @Test
    fun escapeClosesTopmostAndRestoresFocusToTheTrigger() = runComposeUiTest {
        val log = ChangeLog()
        setContent { PopupScene(popoverPreset, log) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input").assertIsFocused()
        onNodeWithTag("input").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:escape-key", log.entries.last())
        onNodeWithTag("trigger").assertIsFocused()
    }

    @Test
    fun outsideClickClosesAndLeavesFocusAlone() = runComposeUiTest {
        val log = ChangeLog()
        setContent { PopupScene(popoverPreset, log) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("content").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"), "a press inside never dismisses")
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:outside-press", log.entries.last())
        onNodeWithTag("trigger").assertIsNotFocused()
    }

    @Test
    fun touchPressOutsideDismissesOnReleaseButNotWhenScrolling() = runComposeUiTest {
        val log = ChangeLog()
        setContent { PopupScene(popoverPreset, log) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("outside").performTouchInput { swipe(center, center + Offset(0f, 60f)) }
        waitForIdle()
        assertTrue(exists("content"), "a finger that scrolled leaves it open")
        onNodeWithTag("outside").performTouchInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:outside-press", log.entries.last())
    }

    @Test
    fun notDismissibleRefusesEscapeAndOutsidePressAndReportsAttempts() = runComposeUiTest {
        val attempts = mutableListOf<String>()
        setContent {
            PopupScene(
                popoverPreset,
                rememberHandle = { rememberPopup(popoverPreset, dismissible = false, onDismissAttempt = { attempts += it.reason.id }) },
            )
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"))
        assertEquals(listOf("escape-key", "outside-press"), attempts)
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"), "the trigger still closes it")
    }

    @Test
    fun tooltipOpensAfterTheDelayOnHoverAndClosesOnLeaveAfterTheGapGrace() = runComposeUiTest {
        val log = ChangeLog()
        mainClock.autoAdvance = false
        setContent { PopupScene(tooltipPreset, log) }
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(500)
        assertFalse(exists("content"))
        mainClock.advanceTimeBy(200)
        mainClock.autoAdvance = true
        waitForIdle()
        assertTrue(exists("content"))
        assertEquals("true:trigger-hover", log.entries.last())
        onNodeWithTag("trigger").performMouseInput { moveTo(Offset(300f, 300f)) }
        waitForIdle()
        mainClock.advanceTimeBy(200)
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:trigger-hover", log.entries.last())
    }

    @Test
    fun tooltipOpensOnKeyboardFocusImmediatelyAndClosesOnFocusOut() = runComposeUiTest {
        val log = ChangeLog()
        setContent { PopupScene(tooltipPreset, log) }
        onNodeWithTag("trigger").requestFocus()
        waitForIdle()
        assertTrue(exists("content"))
        assertEquals("true:trigger-focus", log.entries.last())
        onNodeWithTag("other").requestFocus()
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:focus-out", log.entries.last())
    }

    @Test
    fun escapeClosesAHoverOpenedTooltipEvenWithNothingFocused() = runComposeUiTest {
        val log = ChangeLog()
        mainClock.autoAdvance = false
        setContent { PopupScene(tooltipPreset, log) }
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(700)
        mainClock.autoAdvance = true
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("outside").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:escape-key", log.entries.last())
    }

    @Test
    fun hoverCardStaysOpenWhileThePointerMovesOntoItsContent() = runComposeUiTest {
        val log = ChangeLog()
        mainClock.autoAdvance = false
        setContent { PopupScene(hoverCardPreset, log, popupContent = { p -> PopupContent(p, sideOffset = 0.dp) { Box(Modifier.testTag("content").size(120.dp, 60.dp)) } }) }
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(700)
        assertEquals("true:trigger-hover", log.entries.last())
        onNodeWithTag("trigger").performMouseInput { moveTo(Offset(300f, 300f)) }
        mainClock.advanceTimeBy(100)
        onNodeWithTag("content").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1000)
        mainClock.autoAdvance = true
        waitForIdle()
        assertTrue(exists("content"), "entering the content cancels the close delay")
        onNodeWithTag("content").performMouseInput { moveTo(Offset(400f, 400f)) }
        mainClock.autoAdvance = false
        mainClock.advanceTimeBy(250)
        assertTrue(log.entries.last() == "true:trigger-hover")
        mainClock.advanceTimeBy(100)
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("false:trigger-hover", log.entries.last())
    }

    @Test
    fun modalDialogCentersMakesThePageInertAndSwallowsTheDismissingPress() = runComposeUiTest {
        val log = ChangeLog()
        var baseClicks = 0
        setContent {
            PopupScene(
                dialogPreset,
                log,
                content = {
                    Box(
                        Modifier.offset(600.dp, 100.dp).size(60.dp).testTag("base")
                            .clickable { baseClicks++ },
                    )
                },
            )
        }
        onNodeWithTag("trigger", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"))
        onNode(SemanticsMatcher.keyIsDefined(InertKey)).assertExists()
        val bounds = onNodeWithTag("content").fetchSemanticsNode().boundsInRoot
        assertNear(512f, bounds.center.x)
        assertNear(384f, bounds.center.y)
        onNodeWithTag("base", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertEquals(0, baseClicks, "the press that dismisses a modal never reaches the page")
        assertFalse(exists("content"))
        onNodeWithTag("base", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertEquals(1, baseClicks)
        assertEquals(listOf("true:trigger-press", "false:outside-press"), log.entries)
    }

    @Test
    fun modalDialogHoldsTabInsideAndRestoresFocusOnEscape() = runComposeUiTest {
        setContent { PopupScene(dialogPreset) }
        onNodeWithTag("trigger", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input").assertIsFocused()
        repeat(5) {
            onNodeWithTag("input").performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            val inside = onNodeWithTag("input").fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false } ||
                onNodeWithTag("input2").fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false }
            if (!inside) println("DBG focused: " + onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Focused, true), useUnmergedTree = true).fetchSemanticsNodes().map { n -> n.config.getOrNull(SemanticsProperties.TestTag) + n.boundsInRoot })
            assertTrue(inside, "focus must stay inside the modal after Tab #$it")
            onNodeWithTag("other", useUnmergedTree = true).assertIsNotFocused()
        }
        onNodeWithTag("input").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(exists("content"))
        onNodeWithTag("trigger", useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun popoverFlipsAboveTheTriggerNearTheBottomEdgeAndShiftsNearTheRightEdge() = runComposeUiTest {
        var handle: PopupHandle? = null
        setContent { PopupScene(popoverPreset, x = 940.dp, y = 700.dp, onHandle = { handle = it }) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        val placement = assertNotNull(handle?.placement)
        assertEquals(Side.Top, placement.side)
        val content = onNodeWithTag("content").fetchSemanticsNode().boundsInRoot
        val trigger = onNodeWithTag("trigger").fetchSemanticsNode().boundsInRoot
        assertTrue(content.bottom <= trigger.top, "flipped above: ${content.bottom} <= ${trigger.top}")
        assertTrue(content.right <= 1024f - 8f + 0.5f, "shifted inside the collision padding: ${content.right}")
        assertTrue(placement.availableHeight > 0.0)
        assertEquals(80.0, placement.anchorWidth)
    }

    @Test
    fun popoverOpensBelowWhenThereIsRoomAndExposesAnchorSize() = runComposeUiTest {
        var handle: PopupHandle? = null
        setContent { PopupScene(popoverPreset, onHandle = { handle = it }) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        val placement = assertNotNull(handle?.placement)
        assertEquals(Side.Bottom, placement.side)
        val content = onNodeWithTag("content").fetchSemanticsNode().boundsInRoot
        assertEquals(100f + 30f + 4f, content.top, 1f)
        assertEquals(30.0, placement.anchorHeight)
    }

    @Test
    fun nestedPopupsCloseTopmostFirstOnEscape() = runComposeUiTest {
        val logA = ChangeLog()
        val logB = ChangeLog()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val a = rememberPopup(popoverPreset, onOpenChange = logA::record)
                Box(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).testTag("triggerA").popupTrigger(a))
                PopupContent(a) {
                    val b = rememberPopup(popoverPreset, onOpenChange = logB::record)
                    Box(Modifier.testTag("contentA").size(200.dp, 100.dp)) {
                        Box(Modifier.size(60.dp, 30.dp).testTag("triggerB").popupTrigger(b))
                    }
                    PopupContent(b) { Box(Modifier.testTag("contentB").size(50.dp)) { Box(Modifier.size(20.dp).focusable().testTag("inputB")) } }
                }
            }
        }
        onNodeWithTag("triggerA").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("triggerB").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("contentA") && exists("contentB"))
        onNodeWithTag("inputB").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(exists("contentB"))
        assertTrue(exists("contentA"), "only the topmost closes")
        assertEquals("false:escape-key", logB.entries.last())
        assertEquals(listOf("true:trigger-press"), logA.entries)
    }

    @Test
    fun controlledPopupOnlyChangesWhenTheOwnerPassesTheValueBack() = runComposeUiTest {
        val open = mutableStateOf(false)
        val log = ChangeLog()
        setContent {
            PopupScene(popoverPreset, rememberHandle = { rememberPopup(popoverPreset, open = open.value, onOpenChange = log::record) })
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"), "controlled: nothing happens until the owner agrees")
        assertEquals(listOf("true:trigger-press"), log.entries)
        open.value = true
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"))
        assertEquals("false:outside-press", log.entries.last())
        open.value = false
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun canceledChangeKeepsAnUncontrolledPopupClosed() = runComposeUiTest {
        setContent {
            PopupScene(popoverPreset, rememberHandle = { rememberPopup(popoverPreset, onOpenChange = { _, d -> d.cancel() }) })
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun animatedPopupStaysMountedThroughExitUntilTheTransitionCompletes() = runComposeUiTest {
        var handle: PopupHandle? = null
        setContent {
            PopupScene(popoverPreset, onHandle = { handle = it }, rememberHandle = { rememberPopup(popoverPreset, animated = true) })
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        val h = assertNotNull(handle)
        assertTrue(h.open && h.mounted)
        assertFalse(h.startingStyle, "the starting frame is over")
        h.setOpen(false)
        waitForIdle()
        assertFalse(h.open)
        assertTrue(h.mounted && h.endingStyle)
        assertTrue(exists("content"))
        h.completeTransition()
        waitForIdle()
        assertFalse(h.mounted)
        assertFalse(exists("content"))
    }

    @Test
    fun anAnimatedPopupDismissedByEscapeIsObservedAsClosed() = runComposeUiTest {
        var seen = emptyList<Boolean>()
        setContent {
            PopupScene(popoverPreset, rememberHandle = {
                rememberPopup(popoverPreset, animated = true).also { handle ->
                    LaunchedEffect(handle) { snapshotFlow { handle.open }.collect { seen = seen + it } }
                }
            })
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf(false, true, false), seen)
    }

    @Test
    fun triggerExposesExpandedAndHasPopupSemantics() = runComposeUiTest {
        setContent { PopupScene(dialogPreset) }
        onNodeWithTag("trigger", useUnmergedTree = true).assert(SemanticsMatcher.expectValue(PopupSemantics.Expanded, false))
        onNodeWithTag("trigger", useUnmergedTree = true).assert(SemanticsMatcher.expectValue(PopupSemantics.HasPopup, "dialog"))
        onNodeWithTag("trigger", useUnmergedTree = true).assert(hasExpandedState("Collapsed", false))
        onNodeWithTag("trigger", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("trigger", useUnmergedTree = true).assert(SemanticsMatcher.expectValue(PopupSemantics.Expanded, true))
        onNodeWithTag("trigger", useUnmergedTree = true).assert(hasExpandedState("Expanded", true))
        onNode(SemanticsMatcher.expectValue(PopupSemantics.Modal, true)).assertExists()
        onNode(SemanticsMatcher.expectValue(PopupSemantics.Role, "dialog")).assertExists()
    }

    @Test
    fun severalTriggersShareOnePopupAndHandThePayloadOver() = runComposeUiTest {
        var handle: PopupHandle? = null
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val popup = rememberPopup(popoverPreset)
                handle = popup
                Box(Modifier.offset(100.dp, 100.dp).size(60.dp, 30.dp).testTag("t1").popupTrigger(popup, key = "t1", payload = "one"))
                Box(Modifier.offset(300.dp, 100.dp).size(60.dp, 30.dp).testTag("t2").popupTrigger(popup, key = "t2", payload = "two"))
                PopupContent(popup) { Box(Modifier.testTag("content").size(80.dp)) }
            }
        }
        onNodeWithTag("t1").performMouseInput { click() }
        waitForIdle()
        assertEquals("one", handle?.payload)
        onNodeWithTag("t2").performMouseInput { click() }
        waitForIdle()
        assertEquals("two", handle?.payload)
        assertEquals("t2", handle?.trigger)
        assertTrue(exists("content"), "pressing another trigger moves it instead of closing")
        val content = onNodeWithTag("content").fetchSemanticsNode().boundsInRoot
        assertTrue(content.left > 250f, "placed at the second trigger: ${content.left}")
    }

    @Test
    fun withoutAHostItFallsBackToAPopupWindowAndStillHandlesEscape() = runComposeUiTest {
        val log = ChangeLog()
        setContent { PopupScene(popoverPreset, log, withHost = false) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("input").requestFocus()
        onNodeWithTag("input").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:escape-key", log.entries.last())
    }

    @Test
    fun anchorCanBeAPointInTheWindow() = runComposeUiTest {
        setContent {
            PopupScene(
                popoverPreset,
                popupContent = { popup ->
                    PopupContent(popup, anchor = PopupAnchor.At(Offset(200f, 200f)), sideOffset = 0.dp) {
                        Box(Modifier.testTag("content").size(100.dp, 40.dp))
                    }
                },
            )
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        val bounds = onNodeWithTag("content").fetchSemanticsNode().boundsInRoot
        assertNear(200f, bounds.top)
        assertNear(150f, bounds.left)
    }

    @Test
    fun openOnHoverWithADelayOpensAPopoverAfterThatDelay() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            PopupScene(popoverPreset, rememberHandle = { rememberPopup(popoverPreset, openOnHover = true, delay = 100.milliseconds) })
        }
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(60)
        assertFalse(exists("content"))
        mainClock.advanceTimeBy(60)
        mainClock.autoAdvance = true
        waitForIdle()
        assertTrue(exists("content"))
    }

    @Test
    fun aGroupLetsTheNextTooltipOpenWithoutWaitingAgain() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val group = rememberPopupGroup()
                val a = rememberPopup(tooltipPreset, group = group)
                val b = rememberPopup(tooltipPreset, group = group)
                Box(Modifier.offset(100.dp, 100.dp).size(60.dp, 30.dp).testTag("a").popupTrigger(a))
                Box(Modifier.offset(300.dp, 100.dp).size(60.dp, 30.dp).testTag("b").popupTrigger(b))
                PopupContent(a) { Box(Modifier.testTag("contentA").size(40.dp)) }
                PopupContent(b) { Box(Modifier.testTag("contentB").size(40.dp)) }
            }
        }
        onNodeWithTag("a").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(700)
        mainClock.autoAdvance = true
        waitForIdle()
        assertTrue(exists("contentA"))
        onNodeWithTag("b").performMouseInput { moveTo(center) }
        waitForIdle()
        assertFalse(exists("contentA"), "the sibling closes the leaving tooltip at once")
        assertTrue(exists("contentB"), "the sibling opens instantly, without the 600 ms delay")
    }

    @Test
    fun availableSizeModifierKeepsTallContentInsideTheRoomLeft() = runComposeUiTest {
        var handle: PopupHandle? = null
        setContent {
            PopupScene(
                popoverPreset,
                y = 500.dp,
                onHandle = { handle = it },
                popupContent = { popup ->
                    PopupContent(popup) {
                        Box(Modifier.popupAvailableSize(popup).testTag("content").size(100.dp, 700.dp))
                    }
                },
            )
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        waitForIdle()
        val placement = assertNotNull(handle?.placement)
        val height = onNodeWithTag("content").fetchSemanticsNode().boundsInRoot.height
        assertTrue(height < 700f && height <= placement.availableHeight.toFloat() + 1f, "height $height within ${placement.availableHeight}")
    }
}

internal fun assertNear(expected: Float, actual: Float, tolerance: Float = 1f) {
    assertTrue(kotlin.math.abs(expected - actual) <= tolerance, "expected $expected but was $actual")
}
