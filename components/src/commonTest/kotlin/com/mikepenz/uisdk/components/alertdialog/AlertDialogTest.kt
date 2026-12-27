package com.mikepenz.uisdk.components.alertdialog

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.overlay.ChangeLog
import com.mikepenz.uisdk.components.overlay.OverlayApi
import com.mikepenz.uisdk.components.overlay.OverlayPage
import com.mikepenz.uisdk.components.overlay.exists
import com.mikepenz.uisdk.compose.popup.PopupSemantics
import com.mikepenz.uisdk.core.change.Controller
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AlertDialogTest {
    @Composable
    private fun Sample(log: ChangeLog = ChangeLog(), controller: Controller<OverlayApi>? = null) {
        OverlayPage {
            AlertDialog(onOpenChange = log::record, controller = controller) {
                AlertDialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                AlertDialogBackdrop { }
                AlertDialogContent(Modifier.testTag("content")) {
                    Column {
                        AlertDialogTitle(text = "Delete item?") { Box(Modifier.size(10.dp)) }
                        AlertDialogDescription(text = "This cannot be undone") { Box(Modifier.size(10.dp)) }
                        Box(Modifier.testTag("before").size(10.dp).focusable())
                        AlertDialogClose(Modifier.testTag("cancel")) { Box(Modifier.size(30.dp)) }
                        AlertDialogClose(Modifier.testTag("confirm"), value = CONFIRM_VALUE) { Box(Modifier.size(30.dp)) }
                    }
                }
            }
        }
    }

    @Test
    fun opensWithFocusOnTheFirstCloseAndAlertDialogRole() = runComposeUiTest {
        setContent { Sample() }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("cancel").assertIsFocused()
        val content = slot("alert-dialog-content")
        assertEquals("alertdialog", content.prop(PopupSemantics.Role))
        assertEquals(true, content.prop(PopupSemantics.Modal))
        assertEquals("Delete item?", content.prop(SemanticsProperties.PaneTitle))
        listOf("alert-dialog-trigger", "alert-dialog-title", "alert-dialog-description", "alert-dialog-close").forEach {
            assertTrue(onAllNodesCount(it) >= 1, it)
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.onAllNodesCount(slotName: String): Int =
        // Unmerged: the trigger is part of the page, which has no merged semantics behind a modal on iOS and web.
        onAllNodes(com.mikepenz.uisdk.components.controlsupport.hasSlot(slotName), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun outsidePressNeverClosesButEscapeDoes() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log) }
        onNodeWithTag("trigger", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("outside", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("cancel").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(exists("content"))
        onNodeWithTag("trigger", useUnmergedTree = true).assertIsFocused()
        assertEquals(listOf("true:trigger-press", "false:escape-key"), log.entries)
    }

    @Test
    fun tabStaysInside() = runComposeUiTest {
        setContent { Sample() }
        onNodeWithTag("trigger", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        repeat(6) {
            onNodeWithTag("cancel").performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            onNodeWithTag("other", useUnmergedTree = true).assertIsNotFocused()
            onNodeWithTag("trigger", useUnmergedTree = true).assertIsNotFocused()
        }
    }

    @Test
    fun closePartsReportClosePress() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("confirm").performMouseInput { click() }
        waitForIdle()
        assertEquals("false:close-press", log.entries.last())
    }
}
