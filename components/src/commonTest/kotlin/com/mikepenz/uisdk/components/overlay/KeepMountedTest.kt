package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.dialog.rememberDialogController
import com.mikepenz.uisdk.components.drawer.Drawer
import com.mikepenz.uisdk.components.hovercard.HoverCard
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.compose.layer.InertKey
import com.mikepenz.uisdk.core.change.Controller
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** A field whose text lives inside the content, so it survives only when the content stays composed. */
@Composable
private fun StatefulField(name: String, onText: (String) -> Unit) {
    val field = rememberTextFieldState()
    BasicTextField(field, Modifier.testTag(name).size(100.dp, 20.dp))
    onText(field.text.toString())
}

private class Text {
    var value = ""
}

@OptIn(ExperimentalTestApi::class)
class KeepMountedTest {
    private fun ComposeUiTest.click(tag: String) {
        onNodeWithTag(tag).performMouseInput { click() }
        waitForIdle()
    }

    private fun ComposeUiTest.escape(tag: String) {
        onNodeWithTag(tag).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
    }

    private fun ComposeUiTest.type(tag: String, text: String) {
        onNodeWithTag(tag).performTextInput(text)
        waitForIdle()
    }

    @Composable
    private fun DialogPage(keep: Boolean, text: Text, log: ChangeLog = ChangeLog()) {
        OverlayPage {
            Dialog(onOpenChange = log::record) {
                DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                DialogBackdrop(Modifier.testTag("backdrop")) { }
                DialogContent(Modifier.testTag("content"), keepMounted = keep) {
                    Column {
                        StatefulField("field") { text.value = it }
                        DialogClose(Modifier.testTag("close")) { Box(Modifier.size(30.dp)) }
                    }
                }
            }
        }
    }

    @Test
    fun keptDialogContentKeepsItsStateAndIsGoneWhileClosed() = runComposeUiTest {
        val text = Text()
        val log = ChangeLog()
        setContent { DialogPage(keep = true, text, log) }
        assertFalse(exists("content"), "closed content has no semantics")
        assertFalse(exists("field"))
        onNodeWithTag("trigger").assertExists()
        click("trigger")
        assertTrue(exists("content"))
        type("field", "Ada")
        escape("field")
        assertFalse(exists("content"))
        assertFalse(exists("field"))
        onNodeWithTag("trigger").assertIsFocused()
        click("trigger")
        assertEquals("Ada", text.value)
        assertTrue(exists("field"))
        click("close")
        assertFalse(exists("content"))
        assertEquals(listOf("true:trigger-press", "false:escape-key", "true:trigger-press", "false:close-press"), log.entries)
    }

    @Test
    fun aKeptDialogLeavesThePageAloneWhileClosed() = runComposeUiTest {
        var pressed = 0
        setContent {
            OverlayPage {
                Box(Modifier.testTag("button").size(40.dp).clickable { pressed++ })
                Dialog {
                    DialogBackdrop(Modifier.testTag("backdrop")) { Box(Modifier.fillMaxSize()) }
                    DialogContent(Modifier.testTag("content").size(600.dp), keepMounted = true) { Box(Modifier.size(600.dp).clickable { }) }
                }
            }
        }
        waitForIdle()
        click("button")
        assertEquals(1, pressed, "the hidden content and backdrop take no press")
        assertTrue(
            onAllNodes(androidx.compose.ui.test.SemanticsMatcher.expectValue(InertKey, true)).fetchSemanticsNodes().isEmpty(),
            "a closed modal dialog does not make the page inert",
        )
    }

    @Test
    fun contentWithoutKeepMountedStartsOver() = runComposeUiTest {
        val text = Text()
        setContent { DialogPage(keep = false, text) }
        click("trigger")
        type("field", "Ada")
        escape("field")
        click("trigger")
        assertEquals("", text.value)
    }

    @Test
    fun popoverAlertDialogAndDrawerKeepTheirContent() = runComposeUiTest {
        val texts = List(3) { Text() }
        setContent {
            OverlayPage {
                Column {
                    Popover {
                        PopoverTrigger(Modifier.testTag("popover")) { Box(Modifier.size(80.dp, 30.dp)) }
                        PopoverContent(keepMounted = true) { StatefulField("popover-field") { texts[0].value = it } }
                    }
                    AlertDialog {
                        AlertDialogTrigger(Modifier.testTag("alert")) { Box(Modifier.size(80.dp, 30.dp)) }
                        AlertDialogContent(keepMounted = true) {
                            Column {
                                AlertDialogClose(Modifier.testTag("cancel")) { Box(Modifier.size(30.dp)) }
                                StatefulField("alert-field") { texts[1].value = it }
                            }
                        }
                    }
                    Drawer {
                        DrawerTrigger(Modifier.testTag("drawer")) { Box(Modifier.size(80.dp, 30.dp)) }
                        DrawerContent(Modifier.size(200.dp), keepMounted = true) { StatefulField("drawer-field") { texts[2].value = it } }
                    }
                }
            }
        }
        listOf("popover" to "popover-field", "alert" to "alert-field", "drawer" to "drawer-field").forEachIndexed { i, (trigger, field) ->
            assertFalse(exists(field))
            click(trigger)
            if (trigger == "alert") onNodeWithTag("cancel").assertIsFocused()
            type(field, "text$i")
            escape(field)
            assertFalse(exists(field))
            onNodeWithTag(trigger).assertIsFocused()
            click(trigger)
            assertEquals("text$i", texts[i].value)
            if (trigger == "alert") onNodeWithTag("cancel").assertIsFocused()
            escape(field)
        }
    }

    @Test
    fun aKeptHoverCardKeepsItsContent() = runComposeUiTest {
        val text = Text()
        setContent {
            OverlayPage {
                HoverCard(delay = 0.milliseconds, closeDelay = 0.milliseconds) {
                    HoverCardTrigger(Modifier.testTag("link")) { Box(Modifier.size(80.dp, 30.dp)) }
                    HoverCardContent(Modifier.testTag("card"), keepMounted = true) { StatefulField("field") { text.value = it } }
                }
            }
        }
        onNodeWithTag("link").performMouseInput { moveTo(center) }
        waitForIdle()
        type("field", "kept")
        onNodeWithTag("outside").performMouseInput { moveTo(center) }
        waitForIdle()
        assertFalse(exists("card"))
        onNodeWithTag("link").performMouseInput { moveTo(center) }
        waitForIdle()
        assertTrue(exists("card"))
        assertEquals("kept", text.value)
    }

    @Test
    fun aKeptDialogOpenedLaterSitsAboveOneDeclaredAfterIt() = runComposeUiTest {
        var first: Controller<OverlayApi>? = null
        var second: Controller<OverlayApi>? = null
        var pressed = ""
        setContent {
            val a = rememberDialogController()
            val b = rememberDialogController()
            first = a
            second = b
            OverlayPage {
                Dialog(controller = a, modal = OverlayModal.False, closeOnOutsidePress = false) {
                    DialogContent(keepMounted = true) { Box(Modifier.testTag("a").size(100.dp).clickable { pressed = "a" }) }
                }
                Dialog(controller = b, modal = OverlayModal.False, closeOnOutsidePress = false) {
                    DialogContent(keepMounted = true) { Box(Modifier.testTag("b").size(100.dp).clickable { pressed = "b" }) }
                }
            }
        }
        runOnIdle { second!!.call { it.open() } }
        waitForIdle()
        runOnIdle { first!!.call { it.open() } }
        waitForIdle()
        click("a")
        assertEquals("a", pressed)
    }

    @Test
    fun aClosedKeptDialogDoesNotPullFocusForEscape() = runComposeUiTest {
        setContent {
            OverlayPage {
                Dialog { DialogContent(keepMounted = true) { Box(Modifier.size(40.dp)) } }
            }
        }
        waitForIdle()
        val focused = onAllNodes(androidx.compose.ui.test.SemanticsMatcher.expectValue(SemanticsProperties.Focused, true))
        assertTrue(focused.fetchSemanticsNodes().isEmpty())
        assertEquals(0, onAllNodes(androidx.compose.ui.test.isDialog()).fetchSemanticsNodes().size)
    }
}
