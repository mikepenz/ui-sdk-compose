package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.dialog.DialogScope
import com.mikepenz.uisdk.components.drawer.Drawer
import com.mikepenz.uisdk.components.drawer.DrawerOutlet
import com.mikepenz.uisdk.components.drawer.rememberDrawerController
import com.mikepenz.uisdk.components.hovercard.HoverCard
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.roving.press
import com.mikepenz.uisdk.components.tooltip.Tooltip
import com.mikepenz.uisdk.components.tooltip.TooltipType
import com.mikepenz.uisdk.compose.popup.PopupSemantics
import com.mikepenz.uisdk.compose.semantics.AgentConfirmKey
import com.mikepenz.uisdk.compose.semantics.AgentOpensKey
import com.mikepenz.uisdk.compose.semantics.AgentSecretKey
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentSecret
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private fun <S> pass(rendered: Boolean) = if (rendered) passThrough<S>() else null

/** A trigger of the app's own, written the way an app would: an extension of the scope. */
@Composable
private fun DialogScope.DesignTrigger() = DialogTrigger(
    render = { wiring, _, content -> Box(wiring.testTag("design-trigger").size(60.dp, 24.dp)) { content() } },
) { state -> BasicText(if (api.isOpen && state.open) "Close" else "Open") }

@OptIn(ExperimentalTestApi::class)
class OverlayPartRenderTest {
    @Test
    fun dialogWithPassThroughElements() = assertPassThroughChangesNothing(
        "dialog-trigger", "dialog-backdrop", "dialog-viewport", "dialog-content", "dialog-title", "dialog-description",
        "dialog-close", "dialog-shortcut",
    ) { rendered ->
        OverlayPage {
            Dialog(defaultOpen = true) {
                DialogTrigger(render = pass(rendered)) { BasicText("Open") }
                DialogBackdrop(Modifier.size(10.dp), render = pass(rendered)) { BasicText("dim") }
                DialogViewport(render = pass(rendered)) {
                    DialogContent(render = pass(rendered)) {
                        Column {
                            DialogTitle(text = "Title", render = pass(rendered)) { BasicText("Title") }
                            DialogDescription(text = "About", render = pass(rendered)) { BasicText("About") }
                            DialogShortcut("mod+k", render = pass(rendered)) { BasicText(it.text) }
                            DialogClose(render = pass(rendered)) { BasicText("Done") }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun alertDialogWithPassThroughElements() = assertPassThroughChangesNothing(
        "alert-dialog-trigger", "alert-dialog-backdrop", "alert-dialog-content", "alert-dialog-title",
        "alert-dialog-description", "alert-dialog-close", "alert-dialog-shortcut",
    ) { rendered ->
        OverlayPage {
            AlertDialog(defaultOpen = true) {
                AlertDialogTrigger(render = pass(rendered)) { BasicText("Open") }
                AlertDialogBackdrop(Modifier.size(10.dp), render = pass(rendered)) { BasicText("dim") }
                AlertDialogContent(render = pass(rendered)) {
                    Column {
                        AlertDialogTitle(text = "Title", render = pass(rendered)) { BasicText("Title") }
                        AlertDialogDescription(text = "About", render = pass(rendered)) { BasicText("About") }
                        AlertDialogShortcut("mod+k", render = pass(rendered)) { BasicText(it.text) }
                        AlertDialogClose(render = pass(rendered)) { BasicText("Cancel") }
                    }
                }
            }
        }
    }

    @Test
    fun popoverWithPassThroughElements() = assertPassThroughChangesNothing(
        "popover-trigger", "popover-content", "popover-arrow", "popover-title", "popover-description", "popover-close",
        "popover-shortcut",
    ) { rendered ->
        OverlayPage {
            // Switching the elements takes focus off the old ones, which closes a popover that is not refusing.
            Popover(defaultOpen = true, onOpenChange = { _, details -> details.cancel() }) {
                PopoverTrigger(render = pass(rendered)) { BasicText("Open") }
                PopoverContent(render = pass(rendered)) {
                    Column {
                        PopoverArrow(render = pass(rendered)) { BasicText("^") }
                        PopoverTitle(text = "Title", render = pass(rendered)) { BasicText("Title") }
                        PopoverDescription(text = "About", render = pass(rendered)) { BasicText("About") }
                        PopoverShortcut("mod+i", render = pass(rendered)) { BasicText(it.text) }
                        PopoverClose(render = pass(rendered)) { BasicText("Done") }
                    }
                }
            }
        }
    }

    @Test
    fun tooltipAndHoverCardWithPassThroughElements() = assertPassThroughChangesNothing(
        "tooltip-trigger", "tooltip-content", "tooltip-arrow", "tooltip-shortcut",
        "hover-card-trigger", "hover-card-content", "hover-card-arrow",
    ) { rendered ->
        OverlayPage {
            Column {
                Tooltip(defaultOpen = true, text = "Save", type = TooltipType.Label, shortcut = "mod+s") {
                    TooltipTrigger(render = pass(rendered)) { BasicText("S") }
                    TooltipContent(render = pass(rendered)) {
                        Column {
                            TooltipArrow(render = pass(rendered)) { BasicText("^") }
                            TooltipShortcut(render = pass(rendered)) { BasicText(it.text) }
                        }
                    }
                }
                HoverCard(defaultOpen = true) {
                    HoverCardTrigger(render = pass(rendered)) { BasicText("Link") }
                    HoverCardContent(render = pass(rendered)) {
                        HoverCardArrow(render = pass(rendered)) { BasicText("^") }
                    }
                }
            }
        }
    }

    @Test
    fun drawerWithPassThroughElements() = assertPassThroughChangesNothing(
        "drawer-trigger", "drawer-backdrop", "drawer-viewport", "drawer-content", "drawer-handle", "drawer-outlet",
        "drawer-title", "drawer-description", "drawer-close", "drawer-shortcut",
    ) { rendered ->
        val controller = rememberDrawerController()
        OverlayPage {
            DrawerOutlet(controller, render = pass(rendered)) { BasicText("outside ${it.open}") }
            Drawer(defaultOpen = true, controller = controller) {
                DrawerTrigger(render = pass(rendered)) { BasicText("Open") }
                DrawerOutlet(render = pass(rendered)) { BasicText("inside ${it.open}") }
                DrawerBackdrop(Modifier.size(10.dp), render = pass(rendered)) { BasicText("dim") }
                DrawerViewport(render = pass(rendered)) {
                    DrawerContent(render = pass(rendered)) {
                        Column {
                            DrawerHandle(Modifier.size(30.dp, 8.dp), render = pass(rendered)) { BasicText("-") }
                            DrawerTitle(text = "Title", render = pass(rendered)) { BasicText("Title") }
                            DrawerDescription(text = "About", render = pass(rendered)) { BasicText("About") }
                            DrawerShortcut("mod+d", render = pass(rendered)) { BasicText(it.text) }
                            DrawerClose(render = pass(rendered)) { BasicText("Done") }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun partsOfTheAppOpenAndCloseWithTheSameReasons() = runComposeUiTest {
        val log = ChangeLog()
        setContent {
            OverlayPage {
                Dialog(onOpenChange = log::record) {
                    DesignTrigger()
                    DialogContent {
                        DialogClose(render = tagged("design-close")) { BasicText("Done") }
                    }
                }
            }
        }
        onNodeWithTag("design-trigger").assert(SemanticsMatcher.expectValue(UiSlotKey, "dialog-trigger"))
        onNodeWithTag("design-trigger").performMouseInput { click() }
        onNodeWithTag("design-close").assert(SemanticsMatcher.expectValue(UiSlotKey, "dialog-close"))
        onNodeWithTag("design-close").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("design-trigger").focus()
        press(Key.Enter)
        onNodeWithTag("design-close").focus()
        press(Key.Spacebar)
        waitForIdle()
        assertEquals(listOf("true:trigger-press", "false:close-press", "true:trigger-press", "false:close-press"), log.entries)
    }

    @Test
    fun tooltipDescriptionStaysInsideTheElementOfTheApp() = runComposeUiTest {
        setContent {
            OverlayPage {
                Tooltip(text = "Saves it", type = TooltipType.Description) {
                    TooltipTrigger(render = tagged("design-trigger")) { BasicText("Save") }
                }
            }
        }
        val described = SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Saves it"))
        onNode(described and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("design-trigger")), useUnmergedTree = true).assertExists()
        assertEquals("Saves it", onNodeWithTag("design-trigger").prop(UiDescriptionKey))
    }

    @Test
    fun aDroppedWiringCannotLeaveTheMarks() = runComposeUiTest {
        setContent {
            OverlayPage {
                Popover(defaultOpen = true) {
                    PopoverTrigger(Modifier.agentSecret(), render = rogue("trigger")) { BasicText("Open") }
                    PopoverContent {
                        PopoverClose(Modifier.agentConfirm("Really?"), render = rogue("close")) { BasicText("Done") }
                    }
                }
            }
        }
        onNode(hasTestTag("trigger") and inside(AgentSecretKey)).assertExists()
        onNode(hasTestTag("close") and inside(AgentConfirmKey)).assertExists()
        // The node the app cannot touch still says which popup it opens: its content takes these marks.
        onNode(SemanticsMatcher.keyIsDefined(AgentSecretKey) and SemanticsMatcher.keyIsDefined(AgentOpensKey), useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun aDroppedWiringStaysBehindTheModalContent() = runComposeUiTest {
        setContent {
            OverlayPage {
                Dialog(defaultOpen = true) {
                    DialogContent(render = rogue("surface")) { BasicText("never drawn") }
                }
            }
        }
        val node = onNodeWithTag("surface").fetchSemanticsNode()
        assertEquals(true, node.inherited(PopupSemantics.Modal))
        assertEquals("dialog-content", node.inherited(UiSlotKey))
        assertNotNull(node.inherited(SemanticsProperties.IsDialog))
    }

    @Test
    fun theSurfaceTakesTheSizeAskedOfTheContent() = runComposeUiTest {
        setContent {
            OverlayPage {
                Popover(defaultOpen = true) {
                    PopoverTrigger { BasicText("Open") }
                    PopoverContent(Modifier.size(140.dp, 90.dp), render = tagged("surface")) { BasicText("Hi") }
                }
            }
        }
        onNodeWithTag("surface").assertWidthIsEqualTo(140.dp).assertHeightIsEqualTo(90.dp)
        assertEquals("popover-content", slot("popover-content").prop(UiSlotKey))
    }
}
