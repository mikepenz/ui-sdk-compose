package com.mikepenz.uisdk.components.collapsible

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CollapsibleTest {
    @Test
    fun triggerTogglesWithEnterAndSpaceAndClick() = runComposeUiTest {
        val calls = mutableListOf<Pair<Boolean, CollapsibleReason>>()
        setContent {
            Collapsible(onOpenChange = { o, d -> calls += o to d.reason }) {
                Column {
                    CollapsibleTrigger { Box(Modifier.size(20.dp)) }
                    CollapsiblePanel { Box(Modifier.size(10.dp).testTag("panel")) }
                }
            }
        }
        onNodeWithTag("panel").assertDoesNotExist()
        assertEquals("Collapsed", slot("collapsible-trigger").stateText())
        slot("collapsible-trigger").focus()
        slot("collapsible-trigger").performKeyInput { pressKey(Key.Enter) }
        onNodeWithTag("panel").assertExists()
        assertEquals("Expanded", slot("collapsible-trigger").stateText())
        slot("collapsible-trigger").performKeyInput { pressKey(Key.Spacebar) }
        onNodeWithTag("panel").assertDoesNotExist()
        slot("collapsible-trigger").performMouseInput { click() }
        onNodeWithTag("panel").assertExists()
        assertEquals(listOf(true, false, true), calls.map { it.first })
        assertTrue(calls.all { it.second == CollapsibleReason.TriggerPress })
    }

    @Test
    fun controlledOpenAndCancel() = runComposeUiTest {
        var open by mutableStateOf(false)
        setContent {
            Collapsible(open = open, onOpenChange = { o, _ -> open = o }) {
                Column {
                    CollapsibleTrigger { Box(Modifier.size(20.dp)) }
                    CollapsiblePanel { Box(Modifier.size(10.dp).testTag("panel")) }
                }
            }
        }
        slot("collapsible-trigger").performMouseInput { click() }
        assertTrue(open)
        open = false
        waitForIdle()
        onNodeWithTag("panel").assertDoesNotExist()
    }

    @Test
    fun cancelKeepsItClosed() = runComposeUiTest {
        setContent {
            Collapsible(onOpenChange = { _, d -> d.cancel() }) {
                Column {
                    CollapsibleTrigger { Box(Modifier.size(20.dp)) }
                    CollapsiblePanel { Box(Modifier.size(10.dp).testTag("panel")) }
                }
            }
        }
        slot("collapsible-trigger").performMouseInput { click() }
        onNodeWithTag("panel").assertDoesNotExist()
    }

    @Test
    fun disabledTriggerDoesNothing() = runComposeUiTest {
        setContent {
            Collapsible(disabled = true) {
                Column {
                    CollapsibleTrigger { Box(Modifier.size(20.dp)) }
                    CollapsiblePanel { Box(Modifier.size(10.dp).testTag("panel")) }
                }
            }
        }
        slot("collapsible-trigger").performMouseInput { click() }
        onNodeWithTag("panel").assertDoesNotExist()
    }

    @Test
    fun keepMountedKeepsThePanelComposed() = runComposeUiTest {
        setContent {
            Collapsible {
                Column {
                    CollapsibleTrigger { Box(Modifier.size(20.dp)) }
                    CollapsiblePanel(keepMounted = true) { state -> Box(Modifier.size(10.dp).testTag("panel")); assertEquals(state.open, state.open) }
                }
            }
        }
        onNodeWithTag("panel").assertExists()
    }

    @Test
    fun closingWithFocusInsideReturnsFocusToTheTrigger() = runComposeUiTest {
        setContent {
            Collapsible(defaultOpen = true) {
                Column {
                    CollapsibleTrigger { Box(Modifier.size(20.dp)) }
                    CollapsiblePanel { Box(Modifier.size(10.dp).testTag("inner").focusable()) }
                }
            }
        }
        onNodeWithTag("inner").focus()
        assertTrue(onNodeWithTag("inner").hasFocus())
        slot("collapsible-trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(slot("collapsible-trigger").hasFocus())
    }

    @Test
    fun onOpenChangeCompleteFiresAfterApplyingNotAtStart() = runComposeUiTest {
        val done = mutableListOf<Boolean>()
        setContent {
            Collapsible(onOpenChangeComplete = { done += it }) {
                CollapsibleTrigger { Box(Modifier.size(20.dp)) }
            }
        }
        assertEquals(emptyList(), done)
        slot("collapsible-trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(true), done)
    }

    @Test
    fun controllerOpensClosesAndToggles() = runComposeUiTest {
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<CollapsibleApi>>()
        setContent {
            val c = rememberCollapsibleController()
            apis += c
            Collapsible(controller = c) { CollapsiblePanel { Box(Modifier.size(10.dp).testTag("panel")) } }
        }
        waitForIdle()
        assertEquals(true, apis.last().call { it.open() })
        waitForIdle()
        onNodeWithTag("panel").assertExists()
        assertEquals(true, apis.last().call { it.isOpen })
        apis.last().call { it.toggle() }
        waitForIdle()
        onNodeWithTag("panel").assertDoesNotExist()
        apis.last().call { it.close() }
    }

    @Test
    fun aDisabledTriggerStaysInTheTabOrderAndReportsDisabled() = runComposeUiTest {
        setContent {
            Column {
                Box(Modifier.size(20.dp).testTag("before").focusable())
                Collapsible(disabled = true) {
                    CollapsibleTrigger { Box(Modifier.size(20.dp)) }
                }
            }
        }
        onNodeWithTag("before").focus()
        onNodeWithTag("before").performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        assertTrue(slot("collapsible-trigger").hasFocus())
        assertNotNull(slot("collapsible-trigger").prop(SemanticsProperties.Disabled))
        slot("collapsible-trigger").performKeyInput { pressKey(Key.Enter) }
        assertEquals("Collapsed", slot("collapsible-trigger").stateText())
    }

    @Test
    fun aDisabledTriggerCanLeaveTheTabOrder() = runComposeUiTest {
        setContent {
            Column {
                Box(Modifier.size(20.dp).testTag("before").focusable())
                Collapsible(disabled = true) {
                    CollapsibleTrigger(focusableWhenDisabled = false) { Box(Modifier.size(20.dp)) }
                }
            }
        }
        onNodeWithTag("before").focus()
        onNodeWithTag("before").performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        assertFalse(slot("collapsible-trigger").hasFocus())
    }

    @Test
    fun onOpenChangeCompleteWaitsForAnAnimatedExit() = runComposeUiTest {
        val done = mutableListOf<Boolean>()
        var finish: () -> Unit = {}
        setContent {
            Collapsible(defaultOpen = true, onOpenChangeComplete = { done += it }) {
                CollapsibleTrigger(Modifier.testTag("t").size(40.dp, 20.dp)) {}
                CollapsiblePanel(animated = true) { finish = it.completeTransition }
            }
        }
        onNodeWithTag("t").performMouseInput { click() }
        waitForIdle()
        assertTrue(done.isEmpty())
        runOnIdle { finish() }
        waitForIdle()
        assertEquals(listOf(false), done)
    }
}
