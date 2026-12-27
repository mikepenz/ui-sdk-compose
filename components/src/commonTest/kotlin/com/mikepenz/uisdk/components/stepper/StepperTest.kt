package com.mikepenz.uisdk.components.stepper

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.IgnoreWithArrowFocusTraversal
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.compose.change.Controlled
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class StepperTest {
    @androidx.compose.runtime.Composable
    private fun StepperScope.Steps(
        completed: Set<String> = emptySet(),
        disabled: Set<String> = emptySet(),
        ids: List<String> = listOf("a", "b", "c", "d"),
    ) {
        Row {
            StepperList {
                Row {
                    ids.forEach { id ->
                        StepperItem(id, completed = id in completed, disabled = id in disabled) {
                            StepperTrigger(Modifier.testTag("t-$id")) {
                                StepperIndicator { Box(Modifier.size(10.dp)) }
                                StepperTitle { Box(Modifier.size(10.dp)) }
                                StepperDescription { Box(Modifier.size(1.dp)) }
                            }
                            StepperSeparator { Box(Modifier.size(1.dp)) }
                        }
                    }
                }
            }
            StepperPrevious(Modifier.size(20.dp).testTag("prev")) { Box(Modifier.size(20.dp)) }
            StepperNext(Modifier.size(20.dp).testTag("next")) { Box(Modifier.size(20.dp)) }
        }
        ids.forEach { id -> StepperPanel(id) { Box(Modifier.size(5.dp).testTag("p-$id")) } }
    }

    private fun ComposeUiTest.status(id: String): String? = onNodeWithTag("t-$id").stateText()

    @Test
    fun firstStepIsCurrentAndPanelsFollow() = runComposeUiTest {
        setContent { Stepper { Steps() } }
        assertEquals("current step", status("a"))
        assertEquals("upcoming", status("b"))
        onNodeWithTag("p-a").assertExists()
        onNodeWithTag("p-b").assertDoesNotExist()
        assertEquals(true, onNodeWithTag("t-a").prop(SemanticsProperties.Selected))
    }

    @Test
    fun linearAllowsOnlyTheNextStepAndPrevious() = runComposeUiTest {
        val calls = mutableListOf<Pair<String?, StepperReason>>()
        setContent { Stepper(onValueChange = { v, d -> calls += v to d.reason }) { Steps() } }
        onNodeWithTag("t-c").performMouseInput { click() }
        assertEquals("upcoming", status("c"))
        assertNotNull(onNodeWithTag("t-c").prop(SemanticsProperties.Disabled))
        onNodeWithTag("t-b").performMouseInput { click() }
        assertEquals("current step", status("b"))
        assertEquals("completed", status("a"))
        onNodeWithTag("t-a").performMouseInput { click() }
        assertEquals("current step", status("a"))
        assertEquals(listOf<Pair<String?, StepperReason>>("b" to StepperReason.ItemPress, "a" to StepperReason.ItemPress), calls)
    }

    @Test
    fun completedStepsCanBeJumpedPast() = runComposeUiTest {
        setContent { Stepper { Steps(completed = setOf("b")) } }
        assertEquals("completed", status("b"))
        onNodeWithTag("t-c").performMouseInput { click() }
        assertEquals("current step", status("c"))
    }

    @Test
    fun nonLinearReachesAnyEnabledStepButNotDisabled() = runComposeUiTest {
        setContent { Stepper(linear = false) { Steps(disabled = setOf("b")) } }
        onNodeWithTag("t-b").performMouseInput { click() }
        assertEquals("upcoming", status("b"))
        onNodeWithTag("t-d").performMouseInput { click() }
        assertEquals("current step", status("d"))
    }

    @Test
    fun nextAndPreviousButtonsSkipDisabledStepsAndReportReasons() = runComposeUiTest {
        val calls = mutableListOf<Pair<String?, StepperReason>>()
        setContent { Stepper(linear = false, onValueChange = { v, d -> calls += v to d.reason }) { Steps(disabled = setOf("b")) } }
        assertNotNull(onNodeWithTag("prev").prop(SemanticsProperties.Disabled))
        onNodeWithTag("next").performMouseInput { click() }
        assertEquals("current step", status("c"))
        onNodeWithTag("prev").performMouseInput { click() }
        assertEquals("current step", status("a"))
        assertEquals(listOf<Pair<String?, StepperReason>>("c" to StepperReason.NextPress, "a" to StepperReason.PreviousPress), calls)
    }

    @Test
    fun lastStepDisablesNext() = runComposeUiTest {
        setContent { Stepper(defaultValue = "d") { Steps() } }
        assertNotNull(onNodeWithTag("next").prop(SemanticsProperties.Disabled))
        assertNull(onNodeWithTag("prev").prop(SemanticsProperties.Disabled))
    }

    @Test
    fun keyboardRovingFocusEnterAndSpace() = runComposeUiTest {
        setContent { Stepper { Steps() } }
        onNodeWithTag("t-a").focus()
        onNodeWithTag("t-a").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertTrue(onNodeWithTag("t-b").hasFocus())
        onNodeWithTag("t-b").performKeyInput { pressKey(Key.Enter) }
        assertEquals("current step", status("b"))
        onNodeWithTag("t-b").performKeyInput { pressKey(Key.MoveEnd) }
        waitForIdle()
        assertTrue(onNodeWithTag("t-d").hasFocus())
        onNodeWithTag("t-d").performKeyInput { pressKey(Key.Spacebar) }
        assertEquals("current step", status("b"))
        onNodeWithTag("t-d").performKeyInput { pressKey(Key.MoveHome) }
        waitForIdle()
        assertTrue(onNodeWithTag("t-a").hasFocus())
    }

    @Test
    fun verticalUsesUpDownAndLoopWraps() = runComposeUiTest {
        setContent { Stepper(orientation = Orientation.Vertical, loop = true) { Steps() } }
        onNodeWithTag("t-a").focus()
        onNodeWithTag("t-a").performKeyInput { pressKey(Key.DirectionUp) }
        waitForIdle()
        assertTrue(onNodeWithTag("t-d").hasFocus())
    }

    @Test
    @IgnoreWithArrowFocusTraversal
    fun verticalLeavesLeftAndRightAlone() = runComposeUiTest {
        setContent { Stepper(orientation = Orientation.Vertical, loop = true) { Steps() } }
        onNodeWithTag("t-a").focus()
        onNodeWithTag("t-a").performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertTrue(onNodeWithTag("t-a").hasFocus())
    }

    @Test
    fun theTabStopFollowsTheCurrentStep() = runComposeUiTest {
        setContent { Stepper(defaultValue = "c") { Steps() } }
        // Only the current step is focusable through the roving group until focus moved.
        onNodeWithTag("t-c").focus()
        assertTrue(onNodeWithTag("t-c").hasFocus())
        onNodeWithTag("t-a").focus()
        assertFalse(onNodeWithTag("t-a").hasFocus())
    }

    @Test
    fun controlledValueAndCancel() = runComposeUiTest {
        var value by mutableStateOf<String?>("a")
        var accept = false
        setContent { Stepper(value = Controlled(value), onValueChange = { v, _ -> if (accept) value = v }) { Steps() } }
        onNodeWithTag("next").performMouseInput { click() }
        waitForIdle()
        assertEquals("current step", status("a"))
        accept = true
        onNodeWithTag("next").performMouseInput { click() }
        waitForIdle()
        assertEquals("b", value)
        value = "c"
        waitForIdle()
        assertEquals("current step", status("c"))
        onNodeWithTag("p-c").assertExists()
    }

    @Test
    fun cancelKeepsTheStep() = runComposeUiTest {
        setContent { Stepper(onValueChange = { _, d -> d.cancel() }) { Steps() } }
        onNodeWithTag("next").performMouseInput { click() }
        assertEquals("current step", status("a"))
    }

    @Test
    fun keepMountedPanelsStayComposedButHidden() = runComposeUiTest {
        setContent {
            Stepper {
                StepperItem("a") {}
                StepperItem("b") {}
                StepperPanel("b", keepMounted = true) { Box(Modifier.size(5.dp).testTag("kept")) }
            }
        }
        onNodeWithTag("kept", useUnmergedTree = true).assertExists()
        assertEquals(0, slot("stepper-panel").fetchSemanticsNode().size.width)
    }

    @Test
    fun removingTheCurrentStepMovesToItsNeighbour() = runComposeUiTest {
        var ids by mutableStateOf(listOf("a", "b", "c"))
        val calls = mutableListOf<Pair<String?, StepperReason>>()
        setContent { Stepper(defaultValue = "b", onValueChange = { v, d -> calls += v to d.reason }) { Steps(ids = ids) } }
        ids = listOf("a", "c")
        waitForIdle()
        assertEquals(listOf<Pair<String?, StepperReason>>("a" to StepperReason.ItemRemoved), calls)
        assertEquals("current step", status("a"))
    }

    @Test
    fun controllerNavigatesAndRefusesUnreachable() = runComposeUiTest {
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<StepperApi>>()
        val reasons = mutableListOf<StepperReason>()
        setContent {
            val c = rememberStepperController()
            apis += c
            Stepper(controller = c, onValueChange = { _, d -> reasons += d.reason }) { Steps() }
        }
        waitForIdle()
        assertEquals(false, apis.last().call { it.setValue("d") })
        assertEquals(false, apis.last().call { it.setValue("zzz") })
        assertEquals(true, apis.last().call { it.next() })
        assertEquals(true, apis.last().call { it.setValue("c") })
        assertEquals(true, apis.last().call { it.previous() })
        assertEquals("b", apis.last().call { it.value })
        assertEquals(listOf(StepperReason.Imperative, StepperReason.Imperative, StepperReason.Imperative), reasons)
        runOnIdle { apis.last().call { it.focus() } } // focus moves on the UI thread only
    }

    @Test
    fun slotsAreExposed() = runComposeUiTest {
        setContent { Stepper { Steps() } }
        listOf("stepper", "stepper-list", "stepper-item", "stepper-trigger", "stepper-indicator", "stepper-title", "stepper-description", "stepper-separator", "stepper-previous", "stepper-next", "stepper-panel").forEach {
            onAllNodes(hasSlot(it)).assertCountEquals(onAllNodes(hasSlot(it)).fetchSemanticsNodes().size.coerceAtLeast(1))
        }
        slot("stepper").assertExists()
    }

    @Test
    fun previousAndNextStayFocusableWithNoStepToMoveTo() = runComposeUiTest {
        var changes = 0
        setContent { Stepper(onValueChange = { _, _ -> changes++ }) { Steps(ids = listOf("a")) } }
        for (tag in listOf("prev", "next")) {
            assertNotNull(onNodeWithTag(tag).prop(SemanticsProperties.Disabled))
            onNodeWithTag(tag).focus()
            assertTrue(onNodeWithTag(tag).hasFocus(), tag)
            onNodeWithTag(tag).performKeyInput { pressKey(Key.Enter) }
        }
        assertEquals(0, changes)
    }

    @Test
    fun aDisabledStepDoesNotBlockNextInALinearStepper() = runComposeUiTest {
        setContent { Stepper { Steps(disabled = setOf("b")) } }
        onNodeWithTag("next").performMouseInput { click() }
        assertEquals("current step", status("c"))
    }

    @Test
    fun arrowsWrapByDefaultAndReachADisabledStep() = runComposeUiTest {
        setContent { Stepper { Steps(disabled = setOf("d")) } }
        onNodeWithTag("t-a").requestFocus()
        onNodeWithTag("t-a").performKeyInput { pressKey(Key.DirectionLeft) }
        onNodeWithTag("t-d").assertIsFocused()
    }

    @Test
    fun aTriggerIsNamedByTitleAndDescription() = runComposeUiTest {
        setContent {
            Stepper {
                StepperList {
                    StepperItem("a") {
                        StepperTrigger(Modifier.testTag("t-a")) { Box(Modifier.size(10.dp)) }
                        StepperTitle(text = "Account") { Box(Modifier.size(10.dp)) }
                        StepperDescription(text = "Your login") { Box(Modifier.size(1.dp)) }
                    }
                }
            }
        }
        waitForIdle()
        assertEquals(listOf("Account", "Your login"), onNodeWithTag("t-a").prop(SemanticsProperties.ContentDescription))
    }
}
