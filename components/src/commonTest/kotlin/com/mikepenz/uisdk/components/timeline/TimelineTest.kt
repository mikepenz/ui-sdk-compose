package com.mikepenz.uisdk.components.timeline

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.StepStatus
import com.mikepenz.uisdk.components.controlsupport.IgnoreWithArrowFocusTraversal
import com.mikepenz.uisdk.components.roving.hasSlot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TimelineTest {
    private val states = mutableMapOf<String, TimelineItemState>()

    @Composable
    private fun Demo(
        orientation: Orientation = Orientation.Vertical,
        loop: Boolean = true,
        feed: Boolean = false,
        busy: Boolean = false,
        current: String? = "c",
        withLink: Boolean = false,
        controller: com.mikepenz.uisdk.core.change.Controller<TimelineApi>? = null,
    ) {
        Column {
            Timeline(Modifier.testTag("timeline"), orientation, loop, feed, busy, controller) {
                listOf("a", "b", "c", "d").forEach { v ->
                    TimelineItem(
                        Modifier.testTag(v).size(40.dp),
                        value = v,
                        status = when {
                            current == null -> null
                            v < current -> StepStatus.Complete
                            v == current -> StepStatus.Current
                            else -> StepStatus.Upcoming
                        },
                    ) { state ->
                        SideEffect { states[v] = state }
                        TimelineMarker(Modifier.size(2.dp))
                        TimelineConnector(Modifier.size(2.dp))
                        TimelineTime(Modifier.size(2.dp)) {}
                        TimelineTitle(Modifier.size(2.dp)) {}
                        TimelineDescription(Modifier.size(2.dp)) {
                            if (v == "b" && withLink) Box(Modifier.testTag("link").size(5.dp).focusable())
                        }
                    }
                }
            }
            Box(Modifier.testTag("after").size(10.dp).focusable())
        }
    }

    @Test
    fun tabEntersOnTheCurrentEventAndLeavesOnTheNextTab() = runComposeUiTest {
        setContent { Demo() }
        press(Key.Tab)
        onNodeWithTag("c").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("c").assertIsFocused()
    }

    @Test
    fun tabEntersOnTheFirstEventWithoutACurrentOne() = runComposeUiTest {
        setContent { Demo(current = null) }
        press(Key.Tab)
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun arrowsHomeEndMoveBetweenEventsAndLoop() = runComposeUiTest {
        setContent { Demo() }
        press(Key.Tab)
        press(Key.DirectionDown)
        onNodeWithTag("d").assertIsFocused()
        press(Key.DirectionDown) // wraps
        onNodeWithTag("a").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("d").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("a").assertIsFocused()
        press(Key.MoveEnd)
        onNodeWithTag("d").assertIsFocused()
        press(Key.DirectionRight) // wrong axis
        onNodeWithTag("d").assertIsFocused()
    }

    @Test
    fun loopFalseStopsAtTheEnds() = runComposeUiTest {
        setContent { Demo(loop = false, current = "d") }
        press(Key.Tab)
        press(Key.DirectionDown)
        onNodeWithTag("d").assertIsFocused()
        press(Key.MoveHome)
        press(Key.DirectionUp)
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun horizontalTimelineUsesLeftAndRightAndRtlSwapsThem() = runComposeUiTest {
        setContent { Demo(orientation = Orientation.Horizontal, loop = false) }
        press(Key.Tab)
        press(Key.DirectionLeft)
        onNodeWithTag("b").assertIsFocused()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        onNodeWithTag("d").assertIsFocused()
    }

    @Test
    fun rtlSwapsLeftAndRight() = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Demo(orientation = Orientation.Horizontal) } }
        press(Key.Tab)
        press(Key.DirectionLeft)
        onNodeWithTag("d").assertIsFocused()
    }

    @Test
    fun controlsInsideAnEventKeepTheirKeys() = runComposeUiTest {
        setContent { Demo(withLink = true) }
        onNodeWithTag("link").requestFocus()
        onNodeWithTag("link").assertIsFocused()
        press(Key.MoveEnd)
        onNodeWithTag("link").assertIsFocused()
    }

    @Test
    @IgnoreWithArrowFocusTraversal
    fun arrowsInsideAControlAreNotHandledByTheTimeline() = runComposeUiTest {
        setContent { Demo(withLink = true) }
        onNodeWithTag("link").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("link").assertIsFocused()
    }

    @Test
    fun tabMovesFromAnEventIntoItsControls() = runComposeUiTest {
        setContent { Demo(current = "b", withLink = true) }
        press(Key.Tab)
        onNodeWithTag("b").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("link").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun pageKeysOnlyActInAFeedAndWorkFromInsideAnArticle() = runComposeUiTest {
        setContent { Demo(feed = true, current = "a", withLink = true) }
        press(Key.Tab)
        onNodeWithTag("a").assertIsFocused()
        press(Key.PageDown)
        onNodeWithTag("b").assertIsFocused()
        onNodeWithTag("link").requestFocus()
        press(Key.PageDown) // from a control inside the article
        onNodeWithTag("c").assertIsFocused()
        press(Key.MoveEnd)
        press(Key.PageDown) // stays on the last article
        onNodeWithTag("d").assertIsFocused()
        press(Key.PageUp)
        onNodeWithTag("c").assertIsFocused()
    }

    @Test
    @IgnoreWithArrowFocusTraversal // Android moves focus with the page keys too
    fun pageKeysDoNothingInAList() = runComposeUiTest {
        setContent { Demo(feed = false, current = "a") }
        press(Key.Tab)
        press(Key.PageDown)
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun itemStateCarriesStatusIndexFirstAndLast() = runComposeUiTest {
        setContent { Demo() }
        waitForIdle()
        assertEquals(StepStatus.Complete, states.getValue("a").status)
        assertEquals(StepStatus.Current, states.getValue("c").status)
        assertEquals(StepStatus.Upcoming, states.getValue("d").status)
        assertEquals(0, states.getValue("a").index)
        assertTrue(states.getValue("a").first)
        assertTrue(states.getValue("d").last)
        assertEquals(4, states.getValue("b").count)
    }

    @Test
    fun exposesCurrentStepBusyFeedAndSlots() = runComposeUiTest {
        setContent { Demo(feed = true, busy = true) }
        waitForIdle()
        onNodeWithTag("c").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "current step"))
        onNodeWithTag("timeline").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "busy"))
        onNodeWithTag("timeline").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.CollectionInfo))
        listOf("timeline", "timeline-item", "timeline-marker", "timeline-connector", "timeline-time", "timeline-title", "timeline-description").forEach {
            assertTrue(onAllNodes(hasSlot(it)).fetchSemanticsNodes().isNotEmpty(), it)
        }
    }

    @Test
    fun controllerFocusesAnEventOrTheTabStop() = runComposeUiTest {
        lateinit var api: TimelineApi
        setContent {
            val c = rememberTimelineController()
            Demo(controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        waitForIdle()
        runOnIdle { api.focus("a") } // focus moves on the UI thread only
        waitForIdle()
        onNodeWithTag("a").assertIsFocused()
        press(Key.Tab)
        press(Key.Tab, shift = true)
        runOnIdle { api.focus() } // focus moves on the UI thread only
        waitForIdle()
        onNodeWithTag("a").assertIsFocused()
    }

    @Test
    fun anItemIsNamedByItsTitleTimeAndDescription() = runComposeUiTest {
        setContent {
            Timeline {
                TimelineItem(Modifier.testTag("named")) {
                    TimelineTime(text = "9 am") { Box(Modifier.size(1.dp)) }
                    TimelineTitle(text = "Shipped") { Box(Modifier.size(1.dp)) }
                    TimelineDescription(text = "Out for delivery") { Box(Modifier.size(1.dp)) }
                }
            }
        }
        waitForIdle()
        val names = onNodeWithTag("named").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription]
        kotlin.test.assertEquals(listOf("Shipped", "9 am", "Out for delivery"), names)
    }
}
