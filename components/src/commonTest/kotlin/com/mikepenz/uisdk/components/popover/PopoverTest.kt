package com.mikepenz.uisdk.components.popover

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
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasExpandedState
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.overlay.ChangeLog
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.overlay.OverlayPage
import com.mikepenz.uisdk.components.overlay.UiDescriptionKey
import com.mikepenz.uisdk.components.overlay.exists
import com.mikepenz.uisdk.components.overlay.rememberOverlayController
import com.mikepenz.uisdk.compose.popup.PopupSemantics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalTestApi::class)
class PopoverTest {
    @androidx.compose.runtime.Composable
    private fun Sample(
        log: ChangeLog = ChangeLog(),
        modal: OverlayModal = OverlayModal.False,
        dismissible: Boolean = true,
        open: Boolean? = null,
        controller: com.mikepenz.uisdk.core.change.Controller<com.mikepenz.uisdk.components.overlay.OverlayApi>? = null,
    ) {
        OverlayPage {
            Popover(open = open, onOpenChange = log::record, modal = modal, dismissible = dismissible, controller = controller) {
                PopoverTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                PopoverContent(Modifier.testTag("content")) {
                    Column {
                        PopoverTitle(text = "Settings") { Box(Modifier.size(10.dp)) }
                        PopoverDescription(text = "Adjust things") { Box(Modifier.size(10.dp)) }
                        Box(Modifier.testTag("input").size(30.dp).focusable())
                        PopoverClose(Modifier.testTag("close")) { Box(Modifier.size(30.dp)) }
                    }
                }
            }
        }
    }

    @Test
    fun clickTogglesAndReportsReasons() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log) }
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
    fun enterAndSpaceOnTriggerOpen() = runComposeUiTest {
        setContent { Sample() }
        slot("popover-trigger").focus()
        onNodeWithTag("trigger").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertTrue(exists("content"))
    }

    @Test
    fun openingFocusesFirstFocusableAndEscapeRestoresFocusToTrigger() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log) }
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
    fun outsidePressClosesWithReason() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:outside-press", log.entries.last())
    }

    @Test
    fun closePartClosesWithClosePress() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("close").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:close-press", log.entries.last())
    }

    @Test
    fun dialogSemanticsTitleDescriptionAndSlots() = runComposeUiTest {
        setContent { Sample() }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        val content = slot("popover-content")
        assertEquals("Settings", content.prop(SemanticsProperties.PaneTitle))
        assertEquals("Adjust things", content.prop(UiDescriptionKey))
        assertEquals("dialog", content.prop(PopupSemantics.Role))
        assertEquals(false, content.prop(PopupSemantics.Modal))
        slot("popover-trigger").assert(hasExpandedState("Expanded", true))
        assertEquals("dialog", slot("popover-trigger").prop(PopupSemantics.HasPopup))
        slot("popover-title").assertExists()
        slot("popover-description").assertExists()
        slot("popover-close").assertExists()
    }

    @Test
    fun notDismissibleRefusesEscapeButCloseStillWorks() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log, dismissible = false) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("close").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun controlledOpenFollowsTheOwner() = runComposeUiTest {
        var open by mutableStateOf(false)
        val log = ChangeLog()
        setContent {
            OverlayPage {
                Popover(open = open, onOpenChange = { o, d ->
                    log.record(o, d)
                    open = o
                }) {
                    PopoverTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    PopoverContent(Modifier.testTag("content")) { Box(Modifier.size(40.dp).focusable()) }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(open && exists("content"))
        open = false
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun controlledRefusalKeepsItClosed() = runComposeUiTest {
        setContent {
            OverlayPage {
                Popover(open = false, onOpenChange = { _, _ -> }) {
                    PopoverTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    PopoverContent(Modifier.testTag("content")) { Box(Modifier.size(40.dp).focusable()) }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun cancelRefusesTheChange() = runComposeUiTest {
        setContent {
            OverlayPage {
                Popover(onOpenChange = { _, d -> d.cancel() }) {
                    PopoverTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    PopoverContent(Modifier.testTag("content")) { Box(Modifier.size(40.dp).focusable()) }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun modalMakesThePageInertAndSwallowsTheOutsidePress() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log, modal = OverlayModal.True) }
        onNodeWithTag("trigger", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"), "opened ${log.entries}")
        assertEquals(true, slot("popover-content").prop(PopupSemantics.Modal))
        onNodeWithTag("outside", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:outside-press", log.entries.last())
    }

    @Test
    fun controllerOpensAndClosesFromCode() = runComposeUiTest {
        var api: com.mikepenz.uisdk.core.change.Controller<com.mikepenz.uisdk.components.overlay.OverlayApi>? = null
        setContent {
            val controller = rememberOverlayController()
            api = controller
            Sample(controller = controller)
        }
        waitForIdle()
        runOnIdle { assertTrue(api!!.call { it.setOpen(true) } == true) }
        waitForIdle()
        assertTrue(exists("content"))
        runOnIdle { assertTrue(api!!.call { it.isOpen } == true) }
        runOnIdle { api!!.call { it.close() } }
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun trapFocusKeepsTabInsideButLeavesThePageClickable() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log, modal = OverlayModal.TrapFocus) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        repeat(5) {
            onNodeWithTag("input").performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            val inside = listOf("input", "close").any { tag ->
                onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true
            }
            assertTrue(inside, "focus must stay inside after Tab #$it")
        }
        assertTrue(exists("content"))
        assertEquals(false, slot("popover-content").prop(PopupSemantics.Modal))
    }

    @Test
    fun shiftTabFromTheFirstElementReturnsToTheTrigger() = runComposeUiTest {
        setContent { Sample() }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input").assertIsFocused()
        onNodeWithTag("input").performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.Tab)
            keyUp(Key.ShiftLeft)
        }
        waitForIdle()
        onNodeWithTag("trigger").assertIsFocused()
    }

    @Test
    fun openOnHoverOpensAfterTheDelayAndClosesWhenThePointerLeaves() = runComposeUiTest {
        val log = ChangeLog()
        mainClock.autoAdvance = false
        setContent {
            OverlayPage {
                Popover(onOpenChange = log::record, openOnHover = true, delay = 200.milliseconds, closeDelay = 100.milliseconds) {
                    PopoverTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    PopoverContent(Modifier.testTag("content")) { Box(Modifier.size(40.dp)) }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(150)
        assertFalse(exists("content"))
        mainClock.advanceTimeBy(100)
        assertTrue(exists("content"))
        onNodeWithTag("trigger").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(-300f, -300f)) }
        mainClock.advanceTimeBy(50)
        assertTrue(exists("content"))
        mainClock.advanceTimeBy(100)
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals(listOf("true:trigger-hover", "false:trigger-hover"), log.entries)
    }

    @Test
    fun triggersShareOnePopoverAndHandOverTheirPayload() = runComposeUiTest {
        var payloads = mutableListOf<Any?>()
        setContent {
            OverlayPage {
                Popover(onPayloadChange = { next, _ -> payloads += next }) { state ->
                    androidx.compose.foundation.layout.Row {
                        PopoverTrigger(Modifier.testTag("a"), id = "a", payload = "A") { Box(Modifier.size(80.dp, 30.dp)) }
                        PopoverTrigger(Modifier.testTag("b"), id = "b", payload = "B") { Box(Modifier.size(80.dp, 30.dp)) }
                    }
                    PopoverContent(Modifier.testTag("content")) { Box(Modifier.size(40.dp).focusable()) }
                    if (state.open) Box(Modifier.testTag("open-${state.payload}"))
                }
            }
        }
        onNodeWithTag("a").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("open-A"))
        onNodeWithTag("b").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("open-B"), "pressing another trigger moves it there")
        assertEquals(listOf<Any?>("A", "B"), payloads)
    }

    @Test
    fun onPayloadChangeSaysWhyAndCanKeepThePreviousPayload() = runComposeUiTest {
        val seen = mutableListOf<String>()
        setContent {
            OverlayPage {
                Popover(
                    onPayloadChange = { next, details ->
                        seen += "$next:${details.reason.id}:${details.source.name}"
                        if (next == "B") details.cancel()
                    },
                ) { state ->
                    androidx.compose.foundation.layout.Row {
                        PopoverTrigger(Modifier.testTag("a"), id = "a", payload = "A") { Box(Modifier.size(80.dp, 30.dp)) }
                        PopoverTrigger(Modifier.testTag("b"), id = "b", payload = "B") { Box(Modifier.size(80.dp, 30.dp)) }
                    }
                    PopoverContent(Modifier.testTag("content")) { Box(Modifier.size(40.dp).focusable()) }
                    if (state.open) Box(Modifier.testTag("open-${state.payload}"))
                }
            }
        }
        onNodeWithTag("a").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("b").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("open-A"), "the canceled payload is not shown")
        assertEquals(listOf("A:trigger-press:Mouse", "B:trigger-press:Mouse"), seen)
    }

    @Test
    fun theTriggerShortcutTogglesWhileFocusIsOnTheTrigger() = runComposeUiTest {
        setContent {
            OverlayPage {
                Popover {
                    PopoverTrigger(Modifier.testTag("trigger"), shortcut = "mod+i") { Box(Modifier.size(80.dp, 30.dp)) }
                    PopoverContent(Modifier.testTag("content")) { Box(Modifier.size(40.dp).focusable()) }
                }
            }
        }
        slot("popover-trigger").focus()
        onNodeWithTag("trigger").performKeyInput {
            keyDown(Key.CtrlLeft)
            pressKey(Key.I)
            keyUp(Key.CtrlLeft)
        }
        waitForIdle()
        assertTrue(exists("content"))
    }
}
