package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Focus-out and outside-press dismissal: what counts as inside, however the popup was opened. */
@OptIn(ExperimentalTestApi::class)
class PopupDismissalTest {
    private fun androidx.compose.ui.test.ComposeUiTest.exists(tag: String): Boolean =
        onAllNodes(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.TestTag, tag)).fetchSemanticsNodes().isNotEmpty()

    // ---- focus-out ----------------------------------------------------------------------------------------------

    @Test
    fun focusMovingBetweenFocusablesInsideTheContentDoesNotCloseIt() = runComposeUiTest {
        val log = ChangeLog()
        setContent { PopupScene(popoverPreset, log) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input").assertIsFocused()
        repeat(3) {
            onNodeWithTag("input2").requestFocus()
            waitForIdle()
            onNodeWithTag("input").requestFocus()
            waitForIdle()
        }
        assertTrue(exists("content"), "node to node focus moves stay inside")
        assertEquals(listOf("true:trigger-press"), log.entries)
        onNodeWithTag("other").requestFocus()
        waitForIdle()
        assertFalse(exists("content"), "focus that really left closes it")
        assertEquals("false:focus-out", log.entries.last())
    }

    @Test
    fun focusReplacedAcrossRecompositionDoesNotCloseTheContent() = runComposeUiTest {
        // A calendar grid: the focused cell is replaced by another composable (new key) which then takes focus.
        val log = ChangeLog()
        val cell = mutableIntStateOf(0)
        setContent {
            PopupScene(
                popoverPreset,
                log,
                popupContent = { popup ->
                    PopupContent(popup) {
                        Box(Modifier.testTag("content").size(120.dp, 60.dp)) {
                            key(cell.intValue) {
                                val requester = remember { FocusRequester() }
                                LaunchedEffect(Unit) {
                                    if (cell.intValue > 0) {
                                        // Like the calendar: the new cell takes focus a few frames after it appeared.
                                        repeat(3) { withFrameNanos { } }
                                        requester.requestFocus()
                                    }
                                }
                                Box(
                                    Modifier.testTag("cell").size(30.dp)
                                        .focusRequester(requester)
                                        .focusable(),
                                )
                            }
                        }
                    }
                },
            )
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("cell").requestFocus()
        waitForIdle()
        repeat(4) {
            cell.intValue++
            waitForIdle()
        }
        onNodeWithTag("cell").assertIsFocused()
        assertTrue(exists("content"), "the transient focus loss while the cell was replaced must not dismiss")
        assertEquals(listOf("true:trigger-press"), log.entries)
    }

    @Test
    fun focusMovingIntoAChildPopupDoesNotCloseTheParent() = runComposeUiTest {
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
                        Box(Modifier.offset(100.dp).size(30.dp).testTag("inputA").focusable())
                    }
                    PopupContent(b) { Box(Modifier.testTag("contentB").size(50.dp)) { Box(Modifier.size(20.dp).focusable().testTag("inputB")) } }
                }
            }
        }
        onNodeWithTag("triggerA").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("triggerB").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("inputB").assertIsFocused()
        assertTrue(exists("contentA") && exists("contentB"), "the parent stays open while focus is in the child")
        assertEquals(listOf("true:trigger-press"), logA.entries)
        onNodeWithTag("inputA").requestFocus()
        waitForIdle()
        assertFalse(exists("contentB"), "focus back in the parent leaves the child")
        assertTrue(exists("contentA"))
        assertEquals(listOf("true:trigger-press"), logA.entries)
    }

    // ---- outside presses by how the popup opened ----------------------------------------------------------------

    private fun androidx.compose.ui.test.ComposeUiTest.assertPressInsideIsNotOutside(log: ChangeLog) {
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("content").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input2").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"), "a press inside the content never dismisses")
        assertEquals(emptyList(), log.entries)
        onNodeWithTag("outside", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals(listOf("false:outside-press"), log.entries)
    }

    @Test
    fun defaultOpenPopupTreatsPressesInsideItsContentAsInside() = runComposeUiTest {
        val log = ChangeLog()
        setContent { PopupScene(popoverPreset, log, rememberHandle = { rememberPopup(popoverPreset, defaultOpen = true, onOpenChange = log::record) }) }
        assertPressInsideIsNotOutside(log)
    }

    @Test
    fun defaultOpenModalDialogTreatsPressesInsideItsContentAsInside() = runComposeUiTest {
        val log = ChangeLog()
        setContent { PopupScene(dialogPreset, log, rememberHandle = { rememberPopup(dialogPreset, defaultOpen = true, onOpenChange = log::record) }) }
        assertPressInsideIsNotOutside(log)
    }

    @Test
    fun controlledOpenPopupTreatsPressesInsideItsContentAsInside() = runComposeUiTest {
        val log = ChangeLog()
        val open = mutableStateOf(true)
        setContent {
            PopupScene(
                popoverPreset,
                log,
                rememberHandle = { rememberPopup(popoverPreset, open = open.value, onOpenChange = { v, d -> log.record(v, d); open.value = v }) },
            )
        }
        assertPressInsideIsNotOutside(log)
    }

    @Test
    fun popupOpenedImperativelyTreatsPressesInsideItsContentAsInside() = runComposeUiTest {
        val log = ChangeLog()
        lateinit var handle: PopupHandle
        setContent { PopupScene(popoverPreset, log, onHandle = { handle = it }) }
        waitForIdle()
        handle.open()
        waitForIdle()
        log.entries.clear()
        assertPressInsideIsNotOutside(log)
    }

    @Test
    fun setOpenWithoutAPressOnTheTriggerTreatsPressesInsideAsInside() = runComposeUiTest {
        val log = ChangeLog()
        lateinit var handle: PopupHandle
        setContent { PopupScene(popoverPreset, log, onHandle = { handle = it }) }
        waitForIdle()
        handle.setOpen(true)
        waitForIdle()
        log.entries.clear()
        assertPressInsideIsNotOutside(log)
    }

    @Test
    fun defaultOpenPopupStillClosesOnAnOutsidePressAndOnEscape() = runComposeUiTest {
        val log = ChangeLog()
        setContent { PopupScene(popoverPreset, log, rememberHandle = { rememberPopup(popoverPreset, defaultOpen = true, onOpenChange = log::record) }) }
        waitForIdle()
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals(listOf("false:outside-press"), log.entries)
    }

    // ---- nested popups ------------------------------------------------------------------------------------------

    @Test
    fun pressesInAChildPopupNeverDismissTheParentEvenWhenBothStartedOpen() = runComposeUiTest {
        val logA = ChangeLog()
        val logB = ChangeLog()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val a = rememberPopup(popoverPreset, defaultOpen = true, onOpenChange = logA::record)
                Box(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).testTag("triggerA").popupTrigger(a))
                Box(Modifier.testTag("outside").offset(500.dp, 400.dp).size(60.dp))
                PopupContent(a) {
                    val b = rememberPopup(popoverPreset, defaultOpen = true, onOpenChange = logB::record)
                    Box(Modifier.testTag("contentA").size(200.dp, 100.dp)) {
                        Box(Modifier.size(60.dp, 30.dp).testTag("triggerB").popupTrigger(b))
                    }
                    PopupContent(b, sideOffset = 60.dp) {
                        Box(Modifier.testTag("contentB").size(50.dp)) { Box(Modifier.size(20.dp).focusable().testTag("inputB")) }
                    }
                }
            }
        }
        waitForIdle()
        assertTrue(exists("contentA") && exists("contentB"))
        onNodeWithTag("contentB").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("inputB").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("contentA") && exists("contentB"), "presses inside the child count as inside for both")
        assertEquals(emptyList(), logA.entries)
        assertEquals(emptyList(), logB.entries)
        // A press in the parent (outside the child) closes the child only.
        onNodeWithTag("contentA").performMouseInput { click(androidx.compose.ui.geometry.Offset(150f, 90f)) }
        waitForIdle()
        assertTrue(exists("contentA"), "the parent stays open")
        assertEquals(emptyList(), logA.entries)
    }
}
