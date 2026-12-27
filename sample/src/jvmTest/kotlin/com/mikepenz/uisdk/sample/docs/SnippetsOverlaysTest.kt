package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.alertdialog.CONFIRM_VALUE
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.combobox.MultiCombobox
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.command.CommandGroup
import com.mikepenz.uisdk.components.command.CommandSeparator
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.drawer.Drawer
import com.mikepenz.uisdk.components.drawer.DrawerDriver
import com.mikepenz.uisdk.components.drawer.rememberDrawerController
import com.mikepenz.uisdk.components.hovercard.HoverCard
import com.mikepenz.uisdk.components.listpopup.OptionsStatus
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.menu.MenuItemIndicator
import com.mikepenz.uisdk.components.menu.MenuOpenFocus
import com.mikepenz.uisdk.components.menu.MenuSub
import com.mikepenz.uisdk.components.menu.rememberMenuController
import com.mikepenz.uisdk.components.menubar.Menubar
import com.mikepenz.uisdk.components.overlay.ConfirmOptions
import com.mikepenz.uisdk.components.overlay.OverlayApi
import com.mikepenz.uisdk.components.overlay.OverlayHost
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.overlay.UiDescriptionKey
import com.mikepenz.uisdk.components.overlay.confirm
import com.mikepenz.uisdk.components.overlay.rememberOverlayController
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.select.MultiSelect
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.select.SelectReason
import com.mikepenz.uisdk.components.toast.ToastActionSpec
import com.mikepenz.uisdk.components.toast.ToastMessage
import com.mikepenz.uisdk.components.toast.ToastOptions
import com.mikepenz.uisdk.components.toast.ToastRegion
import com.mikepenz.uisdk.components.toast.ToastSide
import com.mikepenz.uisdk.components.toast.ToastType
import com.mikepenz.uisdk.components.toast.Toaster
import com.mikepenz.uisdk.components.toast.rememberToastRegionController
import com.mikepenz.uisdk.components.toast.toastShortcut
import com.mikepenz.uisdk.components.tooltip.Tooltip
import com.mikepenz.uisdk.components.tooltip.TooltipProvider
import com.mikepenz.uisdk.components.triggermenu.TriggerArgument
import com.mikepenz.uisdk.components.triggermenu.TriggerBoundary
import com.mikepenz.uisdk.components.triggermenu.TriggerDefinition
import com.mikepenz.uisdk.components.triggermenu.TriggerItem
import com.mikepenz.uisdk.components.triggermenu.TriggerMenu
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.interaction.InputModalityProvider
import com.mikepenz.uisdk.compose.layer.InertKey
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.list.OptionListSemantics
import com.mikepenz.uisdk.compose.platform.ProvideIsApple
import com.mikepenz.uisdk.compose.platform.shortcut
import com.mikepenz.uisdk.compose.popup.PopupFinalFocus
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.popup.PopupSemantics
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.gesture.SheetPhysics
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.list.ListSeparator
import com.mikepenz.uisdk.core.list.listOptionsOf
import com.mikepenz.uisdk.core.list.noFilter
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import com.mikepenz.uisdk.sample.allNodes
import com.mikepenz.uisdk.sample.allTexts
import com.mikepenz.uisdk.sample.focusedNode
import com.mikepenz.uisdk.sample.hasSlot
import com.mikepenz.uisdk.sample.insideSlot
import com.mikepenz.uisdk.sample.press
import com.mikepenz.uisdk.sample.slot
import com.mikepenz.uisdk.sample.slots
import com.mikepenz.uisdk.sample.textExists
import com.mikepenz.uisdk.sample.texts
import com.mikepenz.uisdk.sample.typeText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

// ---------------------------------------------------------------------------------------------------------------
// Every Kotlin example of the Overlays and Selection component pages (site/content/components/*.md) lives here as a
// real composable between region markers, driven by real input in the tests below. When you change an
// example on a page, change it here (and the other way round). The tests compose each snippet inside the standard
// root providers (`OverlaysRoot`): ProvideIsApple, InputModalityProvider and a PopupHost, as the pages tell readers to.
// ---------------------------------------------------------------------------------------------------------------

/** The root every snippet is composed in: Ctrl is the primary modifier, a [PopupHost] renders every popup. */
@Composable
private fun OverlaysRoot(content: @Composable () -> Unit) {
    ProvideIsApple(false) { InputModalityProvider { PopupHost(Modifier.fillMaxSize()) { content() } } }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.overlaysClick(node: SemanticsNodeInteraction) {
    node.performMouseInput { click() }
    waitForIdle()
}

/** A mouse press on empty page area, far from every snippet. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.overlaysClickAway(x: Float = 900f, y: Float = 700f) {
    onRoot().performMouseInput { click(Offset(x, y)) }
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.overlaysText(text: String): SemanticsNodeInteraction =
    onNode(androidx.compose.ui.test.hasText(text), useUnmergedTree = true)

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.overlaysFocusIn(slot: String): Boolean = focusedNode()?.insideSlot(slot) == true

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.overlaysOpen(slot: String): Boolean = slots(slot).isNotEmpty()

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.overlaysFocusedText(): String? =
    focusedNode()?.config?.getOrNull(SemanticsProperties.EditableText)?.text

/** Asserts that a node shows exactly [text]; the failure lists every text on screen. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.assertText(text: String) {
    assertTrue(textExists(text), "expected \"$text\" among ${allNodes().flatMap { it.texts() }}")
}

/** The slot node [slot] that has [text] among its descendants (an item of a list or menu). */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.overlaysItem(slot: String, text: String): SemanticsNodeInteraction =
    onNode(hasSlot(slot).and(hasAnyDescendant(androidx.compose.ui.test.hasText(text))), useUnmergedTree = true)

/** The label of the option or item of [slot] that holds the (virtual) highlight, or null. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.overlaysHighlighted(slot: String): String? = slots(slot)
    .firstOrNull { it.config.getOrNull(OptionListSemantics.Highlighted) == true }
    ?.allTexts()?.firstOrNull()

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.overlaysInert(): Boolean =
    onAllNodes(SemanticsMatcher.keyIsDefined(InertKey), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

// ======================================== Popover ========================================

// region popover-basic
@Composable
fun OverlaysPopoverBasic() {
    val width = rememberTextFieldState("100")
    Popover {
        PopoverTrigger { BasicText("Dimensions") }
        PopoverContent {
            Column {
                PopoverTitle(text = "Dimensions") { BasicText("Set the dimensions") }
                BasicTextField(width) // the first focusable element receives focus when the popover opens
                PopoverClose { BasicText("Done") }
            }
        }
    }
}
// endregion popover-basic

// region popover-controlled
@Composable
fun OverlaysPopoverControlled() {
    var open by remember { mutableStateOf(false) }
    var why by remember { mutableStateOf("none") }
    Column {
        BasicText("Toggle from outside", Modifier.clickable { open = !open })
        BasicText("last change: $why")
        Popover(
            open = open,
            onOpenChange = { value, details ->
                why = details.reason.id
                open = value // not storing the value refuses the change
            },
        ) {
            PopoverTrigger { BasicText("Open popover") }
            PopoverContent { PopoverClose { BasicText("Close popover") } }
        }
    }
}
// endregion popover-controlled

// region popover-modal
@Composable
fun OverlaysPopoverModal(modal: OverlayModal) {
    var pageClicks by remember { mutableIntStateOf(0) }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Popover(modal = modal) {
            PopoverTrigger { BasicText("Open") }
            PopoverContent {
                Column {
                    BasicTextField(rememberTextFieldState("first"))
                    BasicTextField(rememberTextFieldState("second"))
                }
            }
        }
        BasicText("Page button", Modifier.clickable { pageClicks++ })
        BasicText("page clicks: $pageClicks")
    }
}
// endregion popover-modal

// region popover-hover
@Composable
fun OverlaysPopoverHover() {
    Popover(openOnHover = true, delay = 200.milliseconds, closeDelay = 100.milliseconds) {
        PopoverTrigger { BasicText("Hover me") }
        PopoverContent { BasicText("Opened by hover") }
    }
}
// endregion popover-hover

// region popover-position
@Composable
fun OverlaysPopoverPosition() {
    Popover {
        PopoverTrigger { BasicText("Right side") }
        PopoverContent(
            side = Side.Right,
            align = Align.Start,
            sideOffset = 8.dp,
            collisionPadding = 12.dp,
            arrowSize = DpSize(12.dp, 6.dp),
        ) { state ->
            Row {
                PopoverArrow { arrow -> BasicText("arrow on ${arrow.side}") }
                BasicText("landed on ${state.side}")
            }
        }
    }
}
// endregion popover-position

// region popover-flip
@Composable
fun OverlaysPopoverFlip() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) { // no room below the trigger
        Popover {
            PopoverTrigger { BasicText("Near the bottom edge") }
            PopoverContent { state -> BasicText("landed on ${state.side}") } // asked for Bottom, flipped to Top
        }
    }
}
// endregion popover-flip

// region popover-focus
@Composable
fun OverlaysPopoverFocus() {
    val second = remember { FocusRequester() }
    Popover {
        PopoverTrigger { BasicText("Rename") }
        PopoverContent(
            initialFocus = PopupInitialFocus.Element(second), // default is Auto: the first focusable element
            finalFocus = PopupFinalFocus.None, // default is Trigger: focus goes back to the trigger
        ) {
            Column {
                BasicTextField(rememberTextFieldState("first"))
                BasicTextField(rememberTextFieldState("second"), Modifier.focusRequester(second))
            }
        }
    }
}
// endregion popover-focus

// region popover-payload
@Composable
fun OverlaysPopoverPayload() {
    var last by remember { mutableStateOf("nobody") }
    Popover(onPayloadChange = { next, _ -> last = next as String }) { state ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PopoverTrigger(id = "ada", payload = "Ada") { BasicText("Ada") }
            PopoverTrigger(id = "grace", payload = "Grace") { BasicText("Grace") }
        }
        PopoverContent { BasicText("Profile of ${state.payload}") }
        BasicText("last payload: $last")
    }
}
// endregion popover-payload

// region popover-controller
@Composable
fun OverlaysPopoverController() {
    val controller = rememberOverlayController()
    Column {
        BasicText("Open from code", Modifier.clickable { controller.call { it.setOpen(true) } })
        BasicText("Toggle from code", Modifier.clickable { controller.call { it.toggle() } })
        Popover(controller = controller) { state ->
            BasicText(if (state.open) "state: open" else "state: closed")
            PopoverTrigger { BasicText("Trigger") }
            PopoverContent { PopoverClose { BasicText("Close it") } }
        }
    }
}
// endregion popover-controller

@OptIn(ExperimentalTestApi::class)
class OverlaysPopoverSnippetsTest {
    @Test
    fun basicOpensWithEnterFocusesTheFieldAndEscapeReturnsFocusToTheTrigger() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysPopoverBasic() } }
        assertFalse(overlaysOpen("popover-content"))
        slot("popover-trigger").requestFocus()
        waitForIdle()
        press(Key.Enter)
        assertTrue(overlaysOpen("popover-content"), "Enter on the focused trigger opens it")
        assertEquals("100", overlaysFocusedText(), "focus moved to the first focusable element")
        assertEquals("Dimensions", slot("popover-content").fetchSemanticsNode().config.getOrNull(SemanticsProperties.PaneTitle))
        assertEquals("dialog", slot("popover-content").fetchSemanticsNode().config.getOrNull(PopupSemantics.Role))
        press(Key.Escape)
        assertFalse(overlaysOpen("popover-content"), "Escape closes it")
        assertTrue(overlaysFocusIn("popover-trigger"), "focus is back on the trigger")
    }

    @Test
    fun basicCloseButtonClosesAndOutsidePressClosesWithoutMovingFocusBack() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysPopoverBasic() } }
        overlaysClick(slot("popover-trigger"))
        assertTrue(overlaysOpen("popover-content"))
        overlaysClick(slot("popover-close"))
        assertFalse(overlaysOpen("popover-content"))
        overlaysClick(slot("popover-trigger"))
        overlaysClickAway()
        assertFalse(overlaysOpen("popover-content"), "a press outside closes a non-modal popover")
    }

    @Test
    fun controlledOwnerOpensItAndEveryChangeReportsItsReason() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysPopoverControlled() } }
        overlaysClick(overlaysText("Toggle from outside"))
        assertTrue(overlaysOpen("popover-content"), "the owner flipped `open`")
        overlaysClick(slot("popover-close"))
        assertFalse(overlaysOpen("popover-content"))
        assertText("last change: close-press")
        overlaysClick(slot("popover-trigger"))
        assertText("last change: trigger-press")
        press(Key.Escape)
        assertText("last change: escape-key")
        assertFalse(overlaysOpen("popover-content"))
        overlaysClick(slot("popover-trigger"))
        overlaysClickAway()
        assertText("last change: outside-press")
    }

    private fun ComposeUiTest.clicksOnPage(): String =
        listOf(0, 1, 2).map { "page clicks: $it" }.first { textExists(it) }

    @Test
    fun nonModalOutsidePressClosesAndStillReachesThePage() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysPopoverModal(OverlayModal.False) } }
        overlaysClick(slot("popover-trigger"))
        assertTrue(overlaysOpen("popover-content"))
        assertFalse(overlaysInert())
        overlaysClick(overlaysText("Page button"))
        assertFalse(overlaysOpen("popover-content"))
        assertEquals("page clicks: 1", clicksOnPage(), "the press that dismissed it also reached the page")
    }

    @Test
    fun trapFocusKeepsTabInsideButTheOutsidePressStillReachesThePage() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysPopoverModal(OverlayModal.TrapFocus) } }
        overlaysClick(slot("popover-trigger"))
        assertEquals("first", overlaysFocusedText())
        repeat(6) {
            press(Key.Tab)
            assertTrue(overlaysFocusIn("popover-content"), "Tab #${it + 1} stays inside")
        }
        assertFalse(overlaysInert(), "the page is not inert")
        assertEquals(false, slot("popover-content").fetchSemanticsNode().config.getOrNull(PopupSemantics.Modal))
        overlaysClick(overlaysText("Page button"))
        assertFalse(overlaysOpen("popover-content"))
        assertEquals("page clicks: 1", clicksOnPage())
    }

    @Test
    fun modalMakesThePageInertAndAnOutsidePressOnlyClosesIt() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysPopoverModal(OverlayModal.True) } }
        overlaysClick(slot("popover-trigger"))
        assertTrue(overlaysInert(), "the rest of the tree is marked inert")
        assertEquals(true, slot("popover-content").fetchSemanticsNode().config.getOrNull(PopupSemantics.Modal))
        overlaysClick(overlaysText("Page button"))
        assertFalse(overlaysOpen("popover-content"))
        assertEquals("page clicks: 0", clicksOnPage(), "the press never reached the page")
        assertFalse(overlaysInert(), "inert again once closed")
        overlaysClick(overlaysText("Page button"))
        assertEquals("page clicks: 1", clicksOnPage())
    }

    @Test
    fun hoverOpensAfterTheDelayAndClosesAfterTheCloseDelay() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { OverlaysRoot { OverlaysPopoverHover() } }
        slot("popover-trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(150)
        assertFalse(overlaysOpen("popover-content"), "not before the 200 ms delay")
        mainClock.advanceTimeBy(100)
        assertTrue(overlaysOpen("popover-content"))
        slot("popover-trigger").performMouseInput { moveTo(Offset(-300f, -300f)) }
        mainClock.advanceTimeBy(50)
        assertTrue(overlaysOpen("popover-content"), "still open inside the 100 ms close delay")
        mainClock.advanceTimeBy(100)
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(overlaysOpen("popover-content"))
    }

    @Test
    fun positionPlacesTheContentOnTheRequestedSideAndReportsWhereItLanded() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysPopoverPosition() } }
        overlaysClick(slot("popover-trigger"))
        val trigger = slot("popover-trigger").fetchSemanticsNode().boundsInRoot
        val content = slot("popover-content").fetchSemanticsNode().boundsInRoot
        assertTrue(content.left >= trigger.right + 8f - 0.5f, "right of the trigger plus the 8 dp side offset: $content vs $trigger")
        assertText("landed on Right")
        assertText("arrow on Right")
    }

    @Test
    fun aContentWithoutRoomBelowFlipsToTheTop() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysPopoverFlip() } }
        overlaysClick(slot("popover-trigger"))
        assertText("landed on Top")
        val trigger = slot("popover-trigger").fetchSemanticsNode().boundsInRoot
        val content = slot("popover-content").fetchSemanticsNode().boundsInRoot
        assertTrue(content.bottom <= trigger.top + 0.5f)
    }

    @Test
    fun initialFocusElementReceivesFocusAndFinalFocusNoneLeavesTheTriggerUnfocused() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysPopoverFocus() } }
        overlaysClick(slot("popover-trigger"))
        assertEquals("second", overlaysFocusedText(), "initialFocus = Element(second)")
        press(Key.Escape)
        assertFalse(overlaysOpen("popover-content"))
        assertFalse(overlaysFocusIn("popover-trigger"), "finalFocus = None leaves focus alone")
    }

    @Test
    fun severalTriggersShareOnePopoverAndHandOverTheirPayload() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysPopoverPayload() } }
        overlaysClick(overlaysText("Ada"))
        assertText("Profile of Ada")
        overlaysClick(overlaysText("Grace"))
        assertText("Profile of Grace")
        assertText("last payload: Grace")
    }

    @Test
    fun controllerOpensItFromCodeAndReportsTheState() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysPopoverController() } }
        assertText("state: closed")
        overlaysClick(overlaysText("Open from code"))
        assertTrue(overlaysOpen("popover-content"))
        assertText("state: open")
        overlaysClick(slot("popover-close"))
        assertText("state: closed")
    }
}

// ======================================== Dialog ========================================

// region dialog-basic
@Composable
fun OverlaysDialogBasic() {
    Dialog {
        DialogTrigger { BasicText("Edit profile") }
        DialogBackdrop(Modifier.background(Color(0x66000000))) // the dim layer: it draws what you style it with
        DialogContent(Modifier.background(Color.White).padding(16.dp)) {
            Column {
                DialogTitle(text = "Edit profile") { BasicText("Edit profile heading") }
                DialogDescription(text = "Make changes to your profile.")
                BasicTextField(rememberTextFieldState("Ada"))
                BasicTextField(rememberTextFieldState("ada@example.com"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DialogClose(value = "cancel") { BasicText("Cancel") }
                    DialogClose(value = "save") { BasicText("Save") }
                }
            }
        }
    }
}
// endregion dialog-basic

// region dialog-guard
@Composable
fun OverlaysDialogGuard() {
    var attempts by remember { mutableStateOf("") }
    Dialog(dismissible = false, onDismissAttempt = { attempts += "${it.reason.id};" }) {
        DialogTrigger { BasicText("Unsaved work") }
        DialogContent {
            Column {
                BasicText("attempts: $attempts")
                DialogClose { BasicText("Discard") } // Close parts and the controller always close it
            }
        }
    }
}
// endregion dialog-guard

// region dialog-outside
@Composable
fun OverlaysDialogOutside() {
    Dialog(closeOnOutsidePress = false) { // Escape and Close parts still close it
        DialogTrigger { BasicText("Open form") }
        DialogContent { DialogClose { BasicText("Close form") } }
    }
}
// endregion dialog-outside

// region dialog-async
@Composable
fun OverlaysDialogAsync(save: suspend () -> Unit) {
    var closedBy by remember { mutableStateOf("still open") }
    Column {
        BasicText("closed by: $closedBy")
        Dialog(
            onOpenChange = { open, details -> if (!open) closedBy = details.reason.id },
            pendingAnnouncement = "Saving changes", // spoken when the action runs longer than a second
        ) {
            DialogTrigger { BasicText("Review") }
            DialogContent {
                Column {
                    DialogClose(onAction = { save() }) { state -> // the dialog stays open and pending while this runs
                        BasicText(if (state.pending) "Saving..." else "Save")
                        state.error?.let { BasicText("Failed: ${it.message}") }
                    }
                    DialogClose { BasicText("Cancel") }
                }
            }
        }
    }
}
// endregion dialog-async

// region dialog-nested
@Composable
fun OverlaysDialogNested(outer: Controller<OverlayApi> = rememberOverlayController()) {
    var innerClosedBy by remember { mutableStateOf("-") }
    Column {
        BasicText("inner closed by: $innerClosedBy")
        Dialog(controller = outer) {
            DialogTrigger { BasicText("Open outer") }
            DialogContent { content ->
                Column {
                    BasicText("nested open: ${content.nestedOpen}")
                    Dialog(onOpenChange = { open, details -> if (!open) innerClosedBy = details.reason.id }) {
                        DialogTrigger { BasicText("Open inner") }
                        DialogContent { DialogClose { BasicText("Close inner") } }
                    }
                }
            }
        }
    }
}
// endregion dialog-nested

// region dialog-promise
@Composable
fun OverlaysDialogPromise() {
    val controller = rememberOverlayController()
    val scope = rememberCoroutineScope()
    var answer by remember { mutableStateOf("none") }
    Column {
        BasicText(
            "Ask",
            Modifier.clickable {
                scope.launch {
                    val result = controller.call { it.open(payload = "invoice-7") }?.await() // resolves once, when it closes
                    answer = "${result?.reason?.id}:${result?.returnValue}"
                }
            },
        )
        BasicText("answer: $answer")
        Dialog(controller = controller) { state ->
            DialogContent {
                Column {
                    BasicText("About ${state.payload}")
                    DialogClose(value = "saved") { BasicText("Save it") }
                }
            }
        }
    }
}
// endregion dialog-promise

// region dialog-sheet
@Composable
fun OverlaysDialogSheet() {
    Dialog(presentation = Presentation.Sheet) { // a bottom sheet instead of a centered dialog
        DialogTrigger { BasicText("Open sheet") }
        DialogContent(Modifier.fillMaxWidth().height(200.dp).background(Color.White)) { state ->
            Column {
                BasicText("presentation: ${state.presentation}")
                DialogClose { BasicText("Dismiss sheet") }
            }
        }
    }
}
// endregion dialog-sheet

@OptIn(ExperimentalTestApi::class)
class OverlaysDialogSnippetsTest {
    @Test
    fun basicTrapsFocusMakesThePageInertAndEscapeReturnsFocusToTheTrigger() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDialogBasic() } }
        slot("dialog-trigger").requestFocus()
        waitForIdle()
        press(Key.Enter)
        assertTrue(overlaysOpen("dialog-content"))
        assertEquals("Ada", overlaysFocusedText(), "focus moved to the first focusable element")
        val content = slot("dialog-content").fetchSemanticsNode().config
        assertEquals("Edit profile", content.getOrNull(SemanticsProperties.PaneTitle))
        assertEquals("Make changes to your profile.", content.getOrNull(UiDescriptionKey))
        assertEquals("dialog", content.getOrNull(PopupSemantics.Role))
        assertEquals(true, content.getOrNull(PopupSemantics.Modal))
        assertTrue(overlaysInert(), "the page behind is inert")
        repeat(8) {
            press(Key.Tab)
            assertTrue(overlaysFocusIn("dialog-content"), "Tab #${it + 1} stays inside the dialog")
        }
        repeat(4) {
            press(Key.Tab, shift = true)
            assertTrue(overlaysFocusIn("dialog-content"), "Shift+Tab #${it + 1} stays inside the dialog")
        }
        press(Key.Escape)
        assertFalse(overlaysOpen("dialog-content"))
        assertTrue(overlaysFocusIn("dialog-trigger"), "focus is restored to the trigger")
        assertFalse(overlaysInert())
    }

    @Test
    fun basicOutsidePressAndTheCloseButtonsClose() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDialogBasic() } }
        overlaysClick(slot("dialog-trigger"))
        overlaysClickAway()
        assertFalse(overlaysOpen("dialog-content"), "a press on the backdrop closes it")
        overlaysClick(slot("dialog-trigger"))
        overlaysClick(overlaysText("Cancel"))
        assertFalse(overlaysOpen("dialog-content"))
    }

    @Test
    fun notDismissibleRefusesEscapeAndOutsidePressButReportsTheAttempts() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDialogGuard() } }
        overlaysClick(slot("dialog-trigger"))
        press(Key.Escape)
        overlaysClickAway()
        assertTrue(overlaysOpen("dialog-content"), "still open")
        assertText("attempts: escape-key;outside-press;")
        overlaysClick(overlaysText("Discard"))
        assertFalse(overlaysOpen("dialog-content"), "a Close part still closes it")
    }

    @Test
    fun closeOnOutsidePressFalseKeepsItOpenButEscapeStillCloses() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDialogOutside() } }
        overlaysClick(slot("dialog-trigger"))
        overlaysClickAway()
        assertTrue(overlaysOpen("dialog-content"))
        press(Key.Escape)
        assertFalse(overlaysOpen("dialog-content"))
    }

    @Test
    fun anAsyncCloseActionKeepsTheDialogOpenAndPendingThenClosesWithTheActionReason() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        setContent { OverlaysRoot { OverlaysDialogAsync { gate.await() } } }
        overlaysClick(slot("dialog-trigger"))
        overlaysClick(overlaysText("Save"))
        assertText("Saving...")
        assertEquals("Busy", slots("dialog-close").first().config.getOrNull(SemanticsProperties.StateDescription))
        press(Key.Escape)
        overlaysClickAway()
        assertTrue(overlaysOpen("dialog-content"), "dismissals are refused while the action runs")
        gate.complete(Unit)
        waitForIdle()
        assertFalse(overlaysOpen("dialog-content"))
        assertText("closed by: action")
    }

    @Test
    fun aFailingCloseActionKeepsTheDialogOpenAndExposesTheError() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDialogAsync { error("boom") } } }
        overlaysClick(slot("dialog-trigger"))
        overlaysClick(overlaysText("Save"))
        assertText("Failed: boom")
        assertTrue(overlaysOpen("dialog-content"))
        assertText("closed by: still open")
    }

    @Test
    fun escapeClosesOnlyTheInnermostAndClosingTheOuterClosesTheInnerWithParentClose() = runComposeUiTest {
        var outer: Controller<OverlayApi>? = null
        setContent {
            val controller = rememberOverlayController()
            outer = controller
            OverlaysRoot { OverlaysDialogNested(controller) }
        }
        overlaysClick(slot("dialog-trigger"))
        assertText("nested open: false")
        overlaysClick(overlaysText("Open inner"))
        assertEquals(2, slots("dialog-content").size)
        assertText("nested open: true")
        press(Key.Escape)
        assertEquals(1, slots("dialog-content").size, "only the innermost closed")
        assertText("inner closed by: escape-key")
        overlaysClick(overlaysText("Open inner"))
        assertEquals(2, slots("dialog-content").size)
        runOnIdle { outer!!.call { it.close() } }
        waitForIdle()
        assertEquals(0, slots("dialog-content").size, "closing the parent closes the child")
        assertText("inner closed by: parent-close")
    }

    @Test
    fun theControllerPromiseResolvesWithTheReasonAndTheCloseValue() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDialogPromise() } }
        overlaysClick(overlaysText("Ask"))
        assertText("About invoice-7")
        overlaysClick(overlaysText("Save it"))
        assertText("answer: close-press:saved")
        assertFalse(overlaysOpen("dialog-content"))
    }

    @Test
    fun theSheetPresentationSitsAtTheBottomEdge() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDialogSheet() } }
        overlaysClick(slot("dialog-trigger"))
        assertText("presentation: Sheet")
        val content = slot("dialog-content").fetchSemanticsNode().boundsInRoot
        val root = onRoot().fetchSemanticsNode().boundsInRoot
        assertEquals(root.bottom, content.bottom, "flush with the bottom edge")
        assertTrue(content.top > root.height / 2f)
    }
}

// ======================================== Alert dialog ========================================

// region alert-dialog-basic
@Composable
fun OverlaysAlertDialogBasic() {
    AlertDialog {
        AlertDialogTrigger { BasicText("Delete account") }
        AlertDialogBackdrop(Modifier.background(Color(0x66000000)))
        AlertDialogContent(Modifier.background(Color.White).padding(16.dp)) {
            Column {
                AlertDialogTitle(text = "Delete account?") { BasicText("Are you sure?") }
                AlertDialogDescription(text = "This cannot be undone.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlertDialogClose { BasicText("Cancel") } // the first Close part receives initial focus
                    AlertDialogClose(value = CONFIRM_VALUE) { BasicText("Delete") }
                }
            }
        }
    }
}
// endregion alert-dialog-basic

// region overlay-host
@Composable
fun OverlaysOverlayHost() {
    val scope = rememberCoroutineScope()
    var answer by remember { mutableStateOf("unanswered") }
    Column {
        BasicText(
            "Delete task",
            Modifier.clickable {
                scope.launch {
                    // From anywhere, a ViewModel included: no controller and no dialog of its own.
                    val yes = confirm(ConfirmOptions("Delete task?", "It cannot be restored.", confirmLabel = "Delete"))
                    answer = if (yes) "deleted" else "kept"
                }
            },
        )
        BasicText("answer: $answer")
    }
    // Once in the app, inside the PopupHost and your theme. It takes no room in the layout.
    OverlayHost { options ->
        AlertDialogBackdrop(Modifier.background(Color(0x66000000)))
        AlertDialogContent(Modifier.background(Color.White).padding(16.dp)) {
            Column {
                AlertDialogTitle(text = options.title)
                options.description?.let { description -> AlertDialogDescription(text = description) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlertDialogClose { BasicText(options.cancelLabel ?: "Cancel") }
                    AlertDialogClose(value = CONFIRM_VALUE) { BasicText(options.confirmLabel ?: "OK") }
                }
            }
        }
    }
}
// endregion overlay-host

@OptIn(ExperimentalTestApi::class)
class OverlaysAlertDialogSnippetsTest {
    @Test
    fun theOverlayHostAsksWhatConfirmIsCalledWith() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysOverlayHost() } }
        overlaysClick(overlaysText("Delete task"))
        assertText("It cannot be restored.")
        overlaysClick(overlaysText("Delete"))
        assertText("answer: deleted")
        overlaysClick(overlaysText("Delete task"))
        overlaysClick(overlaysText("Cancel"))
        assertText("answer: kept")
    }

    @Test
    fun opensWithFocusOnCancelHasTheAlertDialogRoleAndIgnoresOutsidePresses() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysAlertDialogBasic() } }
        overlaysClick(slot("alert-dialog-trigger"))
        assertTrue(focusedNode()!!.allTexts().contains("Cancel"), "initial focus is on the first Close part")
        val content = slot("alert-dialog-content").fetchSemanticsNode().config
        assertEquals("alertdialog", content.getOrNull(PopupSemantics.Role))
        assertEquals(true, content.getOrNull(PopupSemantics.Modal))
        assertEquals("Delete account?", content.getOrNull(SemanticsProperties.PaneTitle))
        overlaysClickAway()
        assertTrue(overlaysOpen("alert-dialog-content"), "an outside press never closes it")
        repeat(6) {
            press(Key.Tab)
            assertTrue(overlaysFocusIn("alert-dialog-content"), "Tab #${it + 1} stays inside")
        }
        press(Key.Escape)
        assertFalse(overlaysOpen("alert-dialog-content"), "Escape closes it")
        assertTrue(overlaysFocusIn("alert-dialog-trigger"))
    }
}

// ======================================== Drawer ========================================

// region drawer-basic
@Composable
fun OverlaysDrawerBasic() {
    var closedBy by remember { mutableStateOf("-") }
    Column {
        BasicText("closed by: $closedBy")
        Drawer(onOpenChange = { open, details -> if (!open) closedBy = details.reason.id }) {
            DrawerTrigger { BasicText("Open filters") }
            DrawerBackdrop(Modifier.background(Color(0x66000000)))
            DrawerContent(Modifier.fillMaxWidth().height(300.dp).background(Color.White)) {
                Column {
                    DrawerTitle(text = "Filters")
                    BasicTextField(rememberTextFieldState("query"))
                    DrawerClose { BasicText("Apply") }
                }
            }
        }
    }
}
// endregion drawer-basic

// region drawer-snap
@Composable
fun OverlaysDrawerSnap() {
    var snap by remember { mutableStateOf("-") }
    Drawer(
        snapPoints = listOf(UiSize.Dp(100.dp), UiSize.Dp(200.dp), UiSize.Dp(300.dp)),
        defaultSnapPoint = UiSize.Dp(100.dp), // applied each time it opens
        onSnapPointChange = { point, details -> snap = "${(point as UiSize.Dp).value.value.toInt()} ${details.reason.id}" },
    ) {
        DrawerTrigger { BasicText("Open player") }
        DrawerContent(Modifier.fillMaxWidth().height(300.dp).background(Color.White)) { state ->
            Column {
                DrawerHandle { BasicText(if (state.expanded) "handle (expanded)" else "handle") }
                BasicText("snap: $snap")
            }
        }
    }
}
// endregion drawer-snap

// region drawer-side
@Composable
fun OverlaysDrawerSide() {
    var closedBy by remember { mutableStateOf("-") }
    Column {
        BasicText("closed by: $closedBy")
        Drawer(
            side = Side.End, // Start and End follow the layout direction
            snapPoints = listOf(UiSize.Dp(300.dp)),
            onOpenChange = { open, details -> if (!open) closedBy = details.reason.id },
        ) {
            DrawerTrigger { BasicText("Open menu") }
            DrawerOutlet { state -> BasicText("outlet progress: ${(state.progress * 100).toInt()}") }
            DrawerContent(Modifier.fillMaxHeight().width(300.dp).background(Color.White)) {
                DrawerClose { BasicText("Close menu") }
            }
        }
    }
}
// endregion drawer-side

// region drawer-modal-above
@Composable
fun OverlaysDrawerModalAbove() {
    var pageClicks by remember { mutableIntStateOf(0) }
    Column {
        BasicText("Page button", Modifier.clickable { pageClicks++ })
        BasicText("page clicks: $pageClicks")
        Drawer(
            snapPoints = listOf(UiSize.Dp(150.dp), UiSize.Dp(300.dp)),
            modalAbove = UiSize.Dp(150.dp), // at or below this snap point the page stays usable
        ) {
            DrawerTrigger { BasicText("Open mini player") }
            DrawerContent(Modifier.fillMaxWidth().height(300.dp).background(Color.White)) { state ->
                Column {
                    DrawerHandle { BasicText("handle") }
                    BasicText("interactive page: ${state.interactive}")
                }
            }
        }
    }
}
// endregion drawer-modal-above

// region drawer-viewport
@Composable
fun OverlaysDrawerViewport() {
    Drawer(
        driver = DrawerDriver.Pointer, // default Auto: scroll-snap for a bottom drawer opened by touch
        physics = SheetPhysics(response = 0.25), // a quicker spring than the iOS one
    ) {
        DrawerTrigger { BasicText("Write a comment") }
        // The sheet is laid out inside the viewport, so it stays above the keyboard.
        DrawerViewport(Modifier.imePadding()) {
            DrawerContent(Modifier.fillMaxWidth().height(200.dp).background(Color.White)) { state ->
                Column {
                    BasicText("moved by: ${state.driver}")
                    DrawerClose { BasicText("Done") }
                }
            }
        }
    }
}
// endregion drawer-viewport

// region drawer-controller
@Composable
fun OverlaysDrawerController() {
    val controller = rememberDrawerController()
    Column {
        BasicText("Open from code", Modifier.clickable { controller.call { it.overlayApi.setOpen(true) } })
        BasicText("Expand from code", Modifier.clickable { controller.call { it.setSnapPoint(UiSize.Dp(300.dp)) } })
        Drawer(
            modal = OverlayModal.False,
            closeOnOutsidePress = false, // the buttons above are outside presses
            snapPoints = listOf(UiSize.Dp(150.dp), UiSize.Dp(300.dp)),
            controller = controller,
        ) { state ->
            DrawerContent(Modifier.fillMaxWidth().height(300.dp).background(Color.White)) {
                BasicText("snap: ${(state.snapPoint as UiSize.Dp).value.value.toInt()}")
            }
        }
    }
}
// endregion drawer-controller

@OptIn(ExperimentalTestApi::class)
class OverlaysDrawerSnippetsTest {
    @Test
    fun aViewportAndADriverOfYourChoice() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDrawerViewport() } }
        overlaysClick(slot("drawer-trigger"))
        assertText("moved by: Pointer")
        slot("drawer-viewport").assertExists()
        press(Key.Escape)
        assertFalse(overlaysOpen("drawer-content"))
    }

    @Test
    fun opensTrapsFocusAndEscapeBackdropCloseAndSwipeEachReportTheirReason() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDrawerBasic() } }
        slot("drawer-trigger").requestFocus()
        waitForIdle()
        press(Key.Enter)
        assertTrue(overlaysOpen("drawer-content"))
        assertEquals("query", overlaysFocusedText(), "focus moved into the sheet")
        assertEquals("Filters", slot("drawer-content").fetchSemanticsNode().config.getOrNull(SemanticsProperties.PaneTitle))
        assertTrue(overlaysInert(), "a modal drawer makes the page inert")
        press(Key.Escape)
        assertFalse(overlaysOpen("drawer-content"))
        assertText("closed by: escape-key")
        assertTrue(overlaysFocusIn("drawer-trigger"), "focus returns to the trigger")

        overlaysClick(slot("drawer-trigger"))
        overlaysClickAway(900f, 100f)
        assertFalse(overlaysOpen("drawer-content"))
        assertText("closed by: outside-press")

        overlaysClick(slot("drawer-trigger"))
        overlaysClick(overlaysText("Apply"))
        assertText("closed by: close-press")

        overlaysClick(slot("drawer-trigger"))
        slot("drawer-content").performTouchInput { swipe(center, center + Offset(0f, 150f), 80) }
        waitForIdle()
        assertFalse(overlaysOpen("drawer-content"), "a quick swipe toward the edge dismisses it")
        assertText("closed by: swipe")
    }

    @Test
    fun theHandleStepsThroughTheSnapPointsWithPressAndKeys() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDrawerSnap() } }
        overlaysClick(slot("drawer-trigger"))
        assertText("handle")
        slot("drawer-handle").requestFocus()
        waitForIdle()
        press(Key.Enter)
        assertText("snap: 200 handle-press")
        press(Key.Spacebar)
        assertText("snap: 300 handle-press")
        assertText("handle (expanded)")
        press(Key.Enter)
        assertText("snap: 100 handle-press") // Enter and Space wrap to the smallest point
        press(Key.DirectionDown)
        assertText("snap: 100 handle-press") // arrows never wrap: nothing changed
        press(Key.DirectionUp)
        assertText("snap: 200 handle-key")
        press(Key.MoveEnd)
        assertText("snap: 300 handle-key")
        press(Key.MoveHome)
        assertText("snap: 100 handle-key")
        overlaysClick(slot("drawer-handle"))
        assertText("snap: 200 handle-press")
        press(Key.Escape)
        overlaysClick(slot("drawer-trigger"))
        assertText("snap: 200 handle-press") // the label is what the app stored; the point itself reset below
        assertFalse(textExists("handle (expanded)"))
    }

    @Test
    fun aSlowDragSettlesOnTheNearestSnapPoint() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDrawerSnap() } }
        overlaysClick(slot("drawer-trigger"))
        slot("drawer-handle").requestFocus()
        press(Key.MoveEnd)
        assertText("snap: 300 handle-key")
        slot("drawer-content").performTouchInput { swipe(center, center + Offset(0f, 90f), 1500) }
        waitForIdle()
        assertTrue(overlaysOpen("drawer-content"), "a slow drag does not dismiss")
        assertText("snap: 200 swipe")
    }

    @Test
    fun aSideDrawerOpensFromItsEdgeAndDismissesBySwipingTowardIt() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDrawerSide() } }
        overlaysClick(slot("drawer-trigger"))
        assertText("outlet progress: 100")
        val sheet = slot("drawer-content").fetchSemanticsNode().boundsInRoot
        val root = onRoot().fetchSemanticsNode().boundsInRoot
        assertEquals(root.right, sheet.right, "flush with the end edge")
        slot("drawer-content").performTouchInput { swipe(center, center + Offset(150f, 0f), 80) }
        waitForIdle()
        assertFalse(overlaysOpen("drawer-content"))
        assertText("closed by: swipe")
    }

    @Test
    fun atOrBelowModalAboveThePageStaysUsableUntilTheSheetGrows() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDrawerModalAbove() } }
        overlaysClick(slot("drawer-trigger"))
        assertText("interactive page: true")
        assertFalse(overlaysInert())
        overlaysClick(overlaysText("Page button"))
        assertText("page clicks: 1")
        assertTrue(overlaysOpen("drawer-content"), "no dismissal while the page is usable")
        overlaysClick(slot("drawer-handle"))
        assertText("interactive page: false")
        assertTrue(overlaysInert())
        overlaysClick(overlaysText("Page button"))
        assertFalse(overlaysOpen("drawer-content"), "now an outside press dismisses it")
        assertText("page clicks: 1") // and the press does not reach the page
    }

    @Test
    fun theControllerOpensItAndMovesTheSnapPoint() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysDrawerController() } }
        overlaysClick(overlaysText("Open from code"))
        assertText("snap: 150")
        overlaysClick(overlaysText("Expand from code"))
        assertText("snap: 300")
    }
}

// ======================================== Tooltip ========================================

// region tooltip-basic
@Composable
fun OverlaysTooltipBasic() {
    var last by remember { mutableStateOf("-") }
    Column {
        BasicText("last: $last")
        Tooltip(
            text = "Save file",
            shortcut = "mod+s",
            onOpenChange = { open, details -> last = "$open ${details.reason.id}" },
        ) {
            TooltipTrigger { BasicText("Save") }
            TooltipContent {
                Row {
                    BasicText("Save file")
                    TooltipShortcut { shortcut -> BasicText(shortcut.text) }
                }
            }
        }
    }
}
// endregion tooltip-basic

// region tooltip-label
@Composable
fun OverlaysTooltipLabel() {
    Tooltip(text = "Settings") { // the trigger shows no text, so the tooltip names it
        TooltipTrigger { Box(Modifier.size(16.dp).background(Color.Gray)) }
        TooltipContent { BasicText("Settings") }
    }
}
// endregion tooltip-label

// region tooltip-group
@Composable
fun OverlaysTooltipGroup() {
    TooltipProvider(skipDelay = 800.milliseconds) { // opening within 800 ms of another one closing skips the delay
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Tooltip(text = "Bold") {
                TooltipTrigger { BasicText("B") }
                TooltipContent { BasicText("Bold") }
            }
            Tooltip(text = "Italic") {
                TooltipTrigger { BasicText("I") }
                TooltipContent { BasicText("Italic") }
            }
        }
    }
}
// endregion tooltip-group

// region tooltip-toggleable
@Composable
fun OverlaysTooltipToggleable() {
    Tooltip(toggleable = true, text = "Tap to see") { // a press opens and closes it (touch too)
        TooltipTrigger { BasicText("Info") }
        TooltipContent { BasicText("Opened by a press") }
    }
}
// endregion tooltip-toggleable

@OptIn(ExperimentalTestApi::class)
class OverlaysTooltipSnippetsTest {
    @Test
    fun hoverOpensAfter600MsAndClosesWhenThePointerLeaves() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { OverlaysRoot { OverlaysTooltipBasic() } }
        slot("tooltip-trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(500)
        assertFalse(overlaysOpen("tooltip-content"), "not before the 600 ms delay")
        mainClock.advanceTimeBy(200)
        assertTrue(overlaysOpen("tooltip-content"))
        assertText("last: true trigger-hover")
        slot("tooltip-trigger").performMouseInput { moveTo(Offset(-300f, -300f)) }
        mainClock.advanceTimeBy(50)
        assertFalse(overlaysOpen("tooltip-content"), "closes at once")
        assertText("last: false trigger-hover")
        mainClock.autoAdvance = true
    }

    @Test
    fun keyboardFocusOpensAtOnceEscapeClosesAndFocusStaysOnTheTrigger() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysTooltipBasic() } }
        slot("tooltip-trigger").requestFocus()
        waitForIdle()
        assertTrue(overlaysOpen("tooltip-content"), "focus opens it without a delay")
        assertText("last: true trigger-focus")
        assertEquals("tooltip", slot("tooltip-content").fetchSemanticsNode().config.getOrNull(PopupSemantics.Role))
        assertTrue(allNodes().flatMap { it.texts() }.any { it.replace("\u200E", "") == "Ctrl+S" }, "the shortcut hint is formatted for the platform (Ctrl here)")
        press(Key.Escape)
        assertFalse(overlaysOpen("tooltip-content"))
        assertText("last: false escape-key")
        assertTrue(overlaysFocusIn("tooltip-trigger"), "focus stays on the trigger")
    }

    @Test
    fun pressingTheTriggerClosesIt() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysTooltipBasic() } }
        slot("tooltip-trigger").requestFocus()
        waitForIdle()
        assertTrue(overlaysOpen("tooltip-content"))
        press(Key.Enter)
        assertFalse(overlaysOpen("tooltip-content"), "Enter on the focused trigger closes it")
        assertText("last: false trigger-press")
        // The pointer: rest on the trigger first (it is open again by focus, then a press closes it).
        slot("tooltip-trigger").requestFocus()
        onRoot().performMouseInput { moveTo(Offset(-300f, -300f)) }
        waitForIdle()
        slot("tooltip-trigger").performMouseInput { moveTo(center) }
        slot("tooltip-trigger").performMouseInput { click() }
        waitForIdle()
        assertFalse(overlaysOpen("tooltip-content"), "a click closes it")
    }

    @Test
    fun theTextDescribesTheTriggerByDefaultAndNamesItForALabel() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysTooltipBasic() } }
        assertEquals("Save file", slot("tooltip-trigger").fetchSemanticsNode().config.getOrNull(UiDescriptionKey))
    }

    @Test
    fun aLabelTooltipNamesTheTrigger() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysTooltipLabel() } }
        val description = slot("tooltip-trigger").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)
        assertEquals(listOf("Settings"), description)
    }

    @Test
    fun theProviderLetsTheNextTooltipOpenWithoutItsDelayInsideTheWindow() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { OverlaysRoot { OverlaysTooltipGroup() } }
        val away = Offset(-300f, -300f)
        slots("tooltip-trigger").size.let { assertEquals(2, it) }
        val bold = onAllNodes(com.mikepenz.uisdk.sample.hasSlot("tooltip-trigger"), useUnmergedTree = true)[0]
        val italic = onAllNodes(com.mikepenz.uisdk.sample.hasSlot("tooltip-trigger"), useUnmergedTree = true)[1]
        bold.performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(700)
        assertTrue(textExists("Bold"))
        bold.performMouseInput { moveTo(away) }
        mainClock.advanceTimeBy(500) // longer than the default 400 ms window, shorter than the configured 800 ms
        assertFalse(textExists("Bold"))
        italic.performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(50)
        assertTrue(textExists("Italic"), "opened without waiting for the 600 ms delay")
        mainClock.autoAdvance = true
    }

    @Test
    fun aToggleablePressOpensAndClosesIt() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysTooltipToggleable() } }
        overlaysClick(slot("tooltip-trigger"))
        assertTrue(overlaysOpen("tooltip-content"))
        overlaysClick(slot("tooltip-trigger"))
        assertFalse(overlaysOpen("tooltip-content"))
    }
}

// ======================================== Hover card ========================================

// region hover-card-basic
@Composable
fun OverlaysHoverCardBasic() {
    var visits by remember { mutableIntStateOf(0) }
    var follows by remember { mutableIntStateOf(0) }
    Column {
        BasicText("visits: $visits follows: $follows")
        HoverCard {
            HoverCardTrigger(onClick = { visits++ }) { BasicText("@ada") } // a press follows the link
            HoverCardContent {
                Column {
                    BasicText("Ada Lovelace, mathematician")
                    BasicText("Follow", Modifier.clickable { follows++ })
                }
            }
        }
    }
}
// endregion hover-card-basic

@OptIn(ExperimentalTestApi::class)
class OverlaysHoverCardSnippetsTest {
    private val away = Offset(-300f, -300f)

    @Test
    fun hoverOpensAfter600MsAndStaysWhileThePointerIsOnTheCardThenClosesAfter300Ms() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { OverlaysRoot { OverlaysHoverCardBasic() } }
        slot("hover-card-trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(500)
        assertFalse(overlaysOpen("hover-card-content"))
        mainClock.advanceTimeBy(150)
        assertTrue(overlaysOpen("hover-card-content"))
        slot("hover-card-trigger").performMouseInput { moveTo(away) }
        mainClock.advanceTimeBy(100)
        slot("hover-card-content").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1000)
        assertTrue(overlaysOpen("hover-card-content"), "the pointer on the card keeps it open")
        slot("hover-card-content").performMouseInput { moveTo(away) }
        mainClock.advanceTimeBy(200)
        assertTrue(overlaysOpen("hover-card-content"), "closes only after the 300 ms close delay")
        mainClock.advanceTimeBy(200)
        assertFalse(overlaysOpen("hover-card-content"))
        mainClock.autoAdvance = true
    }

    @Test
    fun keyboardFocusOpensItAfterTheDelayWithoutMovingFocusAndEscapeReturnsToTheLink() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { OverlaysRoot { OverlaysHoverCardBasic() } }
        slot("hover-card-trigger").requestFocus()
        mainClock.advanceTimeBy(300)
        assertFalse(overlaysOpen("hover-card-content"))
        mainClock.advanceTimeBy(400)
        assertTrue(overlaysOpen("hover-card-content"))
        assertTrue(overlaysFocusIn("hover-card-trigger"), "focus did not move")
        mainClock.autoAdvance = true
        press(Key.Tab)
        assertTrue(overlaysOpen("hover-card-content"), "moving focus into the card keeps it open")
        assertTrue(overlaysFocusIn("hover-card-content"))
        press(Key.Tab, shift = true)
        assertTrue(overlaysFocusIn("hover-card-trigger"), "Shift+Tab from the card returns to the link")
        press(Key.Escape)
        assertFalse(overlaysOpen("hover-card-content"))
        assertTrue(overlaysFocusIn("hover-card-trigger"))
    }

    @Test
    fun aClickFollowsTheLinkWithoutOpeningTheCardAndEnterOnTheFocusedLinkToo() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { OverlaysRoot { OverlaysHoverCardBasic() } }
        slot("hover-card-trigger").performMouseInput { click() }
        mainClock.advanceTimeBy(100)
        slot("hover-card-trigger").performMouseInput { moveTo(away) }
        mainClock.advanceTimeBy(2000)
        assertFalse(overlaysOpen("hover-card-content"), "a click that merely focuses does not open it")
        assertText("visits: 1 follows: 0")
        mainClock.autoAdvance = true
        slot("hover-card-trigger").requestFocus()
        press(Key.Enter)
        assertText("visits: 2 follows: 0")
    }

    @Test
    fun touchNeverOpensIt() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { OverlaysRoot { OverlaysHoverCardBasic() } }
        slot("hover-card-trigger").performTouchInput { down(center) }
        mainClock.advanceTimeBy(2000)
        slot("hover-card-trigger").performTouchInput { up() }
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(overlaysOpen("hover-card-content"))
    }
}

// ======================================== Toast ========================================

// region toast-basic
@Composable
fun OverlaysToastBasic() {
    val toaster = remember { Toaster() } // 5 s per toast by default
    var why by remember { mutableStateOf("-") }
    Box(Modifier.fillMaxSize()) {
        Column {
            BasicText(
                "Save",
                Modifier.clickable {
                    toaster.show(
                        ToastOptions(
                            title = "Saved",
                            description = "Your changes are stored",
                            type = ToastType.Success,
                            onDismiss = { why = it.reason.id },
                        ),
                    )
                },
            )
            BasicText("dismissed by: $why")
        }
        ToastRegion(toaster) { item, _ ->
            Toast(item) {
                Row {
                    Column {
                        ToastTitle { BasicText(it.text) }
                        ToastDescription { BasicText(it.text) }
                    }
                    ToastClose { BasicText("Dismiss") }
                }
            }
        }
    }
}
// endregion toast-basic

// region toast-action
@Composable
fun OverlaysToastAction(undo: suspend () -> Unit) {
    val toaster = remember { Toaster() }
    var why by remember { mutableStateOf("-") }
    Box(Modifier.fillMaxSize()) {
        Column {
            BasicText(
                "Archive",
                Modifier.clickable {
                    toaster.show(
                        ToastOptions(
                            title = "Message archived",
                            action = ToastActionSpec("Undo", onAction = { undo() }), // the toast stays and the button is pending meanwhile
                            duration = Duration.INFINITE,
                            onDismiss = { why = it.reason.id },
                        ),
                    )
                },
            )
            BasicText("dismissed by: $why")
        }
        ToastRegion(toaster) { item, _ ->
            Toast(item) {
                Row {
                    ToastTitle { BasicText(it.text) }
                    ToastAction { state -> BasicText(if (state.pending) "Undoing..." else state.label) }
                }
            }
        }
    }
}
// endregion toast-action

// region toast-promise
@Composable
fun OverlaysToastPromise(work: suspend () -> String) {
    val toaster = remember { Toaster() }
    Box(Modifier.fillMaxSize()) {
        BasicText(
            "Upload",
            Modifier.clickable {
                toaster.promise(
                    block = { work() },
                    loading = ToastMessage.Text("Uploading..."),
                    success = { ToastMessage.Text("Uploaded", it) },
                    error = { ToastMessage.Text("Upload failed", it.message) },
                )
            },
        )
        ToastRegion(toaster) { item, _ ->
            Toast(item) { state ->
                Column {
                    BasicText("type: ${state.type}")
                    ToastTitle { BasicText(it.text) }
                    ToastDescription { BasicText(it.text) }
                }
            }
        }
    }
}
// endregion toast-promise

// region toast-stack
@Composable
fun OverlaysToastStack() {
    val toaster = remember { Toaster(defaultDuration = Duration.INFINITE) }
    var count by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize()) {
        BasicText("Notify", Modifier.clickable { toaster.info("Message ${++count}") })
        ToastRegion(toaster, side = ToastSide.Top, align = Align.Center, maxVisible = 2) { item, _ ->
            Toast(item) {
                Row {
                    ToastTitle { BasicText(it.text) }
                    ToastClose { BasicText("x") }
                }
            }
        }
    }
}
// endregion toast-stack

// region toast-keyboard
@Composable
fun OverlaysToastKeyboard() {
    val toaster = remember { Toaster(defaultDuration = Duration.INFINITE) }
    val region = rememberToastRegionController()
    Box(Modifier.fillMaxSize()) {
        Column {
            // F6 anywhere in the app: first press focuses the newest toast, the next one hands focus back
            BasicText("Page", Modifier.toastShortcut(region).focusable())
            BasicText("Notify", Modifier.clickable { toaster.show("Heads up") })
        }
        ToastRegion(toaster, controller = region) { item, _ ->
            Toast(item) { ToastTitle { BasicText(it.text) } }
        }
    }
}
// endregion toast-keyboard

@OptIn(ExperimentalTestApi::class)
class OverlaysToastSnippetsTest {
    private fun ComposeUiTest.clickFrames(node: SemanticsNodeInteraction) {
        node.performMouseInput { click() }
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
    }

    @Test
    fun aToastShowsItsPartsAndTimesOutAfterFiveSeconds() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { OverlaysRoot { OverlaysToastBasic() } }
        mainClock.advanceTimeByFrame()
        clickFrames(overlaysText("Save"))
        assertText("Saved")
        assertText("Your changes are stored")
        listOf("toast-region", "toast", "toast-title", "toast-description", "toast-close").forEach {
            assertTrue(overlaysOpen(it), it)
        }
        mainClock.advanceTimeBy(4_900)
        assertTrue(overlaysOpen("toast"))
        mainClock.advanceTimeBy(200)
        assertFalse(overlaysOpen("toast"))
        assertText("dismissed by: timeout")
        mainClock.autoAdvance = true
    }

    @Test
    fun hoveringPausesTheTimerAndTheCloseButtonDismissesWithClosePress() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { OverlaysRoot { OverlaysToastBasic() } }
        mainClock.advanceTimeByFrame()
        clickFrames(overlaysText("Save"))
        mainClock.advanceTimeBy(2_000)
        slot("toast").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(20_000)
        assertTrue(overlaysOpen("toast"), "paused while the pointer is over the region")
        clickFrames(slot("toast-close"))
        assertFalse(overlaysOpen("toast"))
        assertText("dismissed by: close-press")
        mainClock.autoAdvance = true
    }

    @Test
    fun escapeDismissesAFocusedToastAndASwipeTowardTheSideDoesToo() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { OverlaysRoot { OverlaysToastBasic() } }
        mainClock.advanceTimeByFrame()
        clickFrames(overlaysText("Save"))
        slot("toast").requestFocus()
        mainClock.advanceTimeByFrame()
        press(Key.Escape)
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        assertFalse(overlaysOpen("toast"))
        assertText("dismissed by: escape-key")
        clickFrames(overlaysText("Save"))
        slot("toast").performTouchInput { swipe(center, center + Offset(0f, 120f), 120) }
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        assertFalse(overlaysOpen("toast"))
        assertText("dismissed by: swipe")
        mainClock.autoAdvance = true
    }

    @Test
    fun aSuspendingActionKeepsTheToastPendingThenDismissesItWithTheActionReason() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        setContent { OverlaysRoot { OverlaysToastAction { gate.await() } } }
        overlaysClick(overlaysText("Archive"))
        assertText("Message archived")
        overlaysClick(overlaysText("Undo"))
        assertText("Undoing...")
        assertEquals("Busy", slot("toast-action").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        gate.complete(Unit)
        waitForIdle()
        assertFalse(overlaysOpen("toast"))
        assertText("dismissed by: action")
    }

    @Test
    fun promiseShowsALoadingToastThenUpdatesTheSameToastToSuccessOrError() = runComposeUiTest {
        val gate = CompletableDeferred<String>()
        setContent { OverlaysRoot { OverlaysToastPromise { gate.await() } } }
        overlaysClick(overlaysText("Upload"))
        assertText("Uploading...")
        assertText("type: Loading")
        gate.complete("3 files")
        waitForIdle()
        assertEquals(1, slots("toast").size, "the same toast was updated")
        assertText("Uploaded")
        assertText("3 files")
        assertText("type: Success")
    }

    @Test
    fun aFailingPromiseEndsAsAnErrorToast() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysToastPromise { error("disk full") } } }
        overlaysClick(overlaysText("Upload"))
        waitForIdle()
        assertText("Upload failed")
        assertText("disk full")
        assertText("type: Error")
    }

    @Test
    fun onlyMaxVisibleShowAtATimeAndAWaitingToastTakesAFreedPlace() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysToastStack() } }
        repeat(3) { overlaysClick(overlaysText("Notify")) }
        assertEquals(2, slots("toast").size)
        assertText("Message 3")
        assertText("Message 2")
        assertFalse(slots("toast").flatMap { it.allTexts() }.contains("Message 1"), "the oldest waits in the queue")
        val toast = slots("toast").first().boundsInRoot
        val root = onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue(toast.top < 50f, "side = Top")
        assertTrue(kotlin.math.abs((toast.left + toast.right) / 2f - (root.left + root.right) / 2f) < 2f, "align = Center")
        overlaysClick(onAllNodes(com.mikepenz.uisdk.sample.hasSlot("toast-close"), useUnmergedTree = true)[0])
        assertText("Message 1")
        assertEquals(2, slots("toast").size)
    }

    @Test
    fun f6MovesFocusToTheNewestToastAndBack() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysToastKeyboard() } }
        overlaysClick(overlaysText("Notify"))
        overlaysText("Page").requestFocus()
        waitForIdle()
        press(Key.F6)
        assertTrue(overlaysFocusIn("toast"), "F6 focuses the newest toast")
        press(Key.F6)
        assertFalse(overlaysFocusIn("toast"), "F6 again hands focus back")
    }
}

// ======================================== Select ========================================

// region select-basic
@Composable
fun OverlaysSelectBasic() {
    val fruit = listOf(
        ListOption("apple", "Apple"),
        ListOption("banana", "Banana", disabled = true),
        ListOption("cherry", "Cherry"),
        ListOption("date", "Date"),
    )
    var last by remember { mutableStateOf("-") }
    Column {
        BasicText("last: $last")
        Select(
            items = fruit,
            onValueChange = { key, details -> last = "$key ${details.reason}" },
        ) {
            SelectTrigger { SelectValue(placeholder = "Pick a fruit") }
            SelectContent {
                SelectList { option ->
                    SelectItem(option.value) {
                        Row {
                            SelectItemText()
                            SelectItemIndicator { BasicText(" (selected)") }
                        }
                    }
                }
            }
        }
    }
}
// endregion select-basic

// region select-multiple
@Composable
fun OverlaysSelectMultiple() {
    val fruit = listOf(
        ListOption("apple", "Apple"),
        ListOption("banana", "Banana", disabled = true),
        ListOption("cherry", "Cherry"),
        ListOption("date", "Date"),
        ListOption("elder", "Elderberry", keywords = listOf("sambucus")),
    )
    MultiSelect(items = fruit, defaultValue = setOf("apple")) {
        SelectTrigger { SelectValue(placeholder = "Pick fruit", maxLabels = 2) } // "Apple, Cherry, and 1 more"
        SelectContent {
            Column {
                SelectSelectAll { state -> BasicText(if (state.checked) "Clear all" else "Select all") }
                SelectList { option -> SelectItem(option.value) { SelectItemText() } }
            }
        }
    }
}
// endregion select-multiple

// region select-search
@Composable
fun OverlaysSelectSearch() {
    val items = listOf(
        ListGroup("Citrus", listOf(ListOption("lemon", "Lemon"), ListOption("lime", "Lime"))),
        ListSeparator,
        ListGroup("Berries", listOf(ListOption("straw", "Strawberry"), ListOption("elder", "Elderberry"))),
    )
    Select(items = items) {
        SelectTrigger { SelectValue(placeholder = "Pick") }
        SelectContent {
            Column {
                SelectInput() // a search field: filters the list, focus moves here when it opens
                SelectList { option -> SelectItem(option.value) { SelectItemText() } } // groups and separators render themselves
                SelectEmpty { BasicText("Nothing found") }
            }
        }
    }
}
// endregion select-search

// region select-controlled
@Composable
fun OverlaysSelectControlled() {
    val fruit = listOf(
        ListOption("apple", "Apple"),
        ListOption("banana", "Banana", disabled = true),
        ListOption("cherry", "Cherry"),
        ListOption("date", "Date"),
        ListOption("elder", "Elderberry", keywords = listOf("sambucus")),
    )
    var picked by remember { mutableStateOf<String?>("cherry") }
    Column {
        BasicText("Reset to Apple", Modifier.clickable { picked = "apple" })
        Select(
            items = fruit,
            value = Controlled(picked),
            onValueChange = { key, details -> if (details.reason != SelectReason.ListNavigation) picked = key },
        ) {
            Row {
                SelectTrigger { SelectValue(placeholder = "Pick") }
                SelectClear { BasicText("clear") }
            }
            SelectContent { SelectList { option -> SelectItem(option.value) { SelectItemText() } } }
        }
    }
}
// endregion select-controlled

// region select-async
@Composable
fun OverlaysSelectAsync() {
    var items by remember { mutableStateOf(listOf(ListOption("a", "Page 1 / A"), ListOption("b", "Page 1 / B"))) }
    var loaded by remember { mutableStateOf(false) }
    Select(
        items = items,
        status = if (loaded) OptionsStatus.Idle else OptionsStatus.Loading,
        onLoadMore = { // runs when the highlight reaches the last option
            items = items + ListOption("c", "Page 2 / C")
            loaded = true
        },
    ) {
        SelectTrigger { SelectValue(placeholder = "Pick") }
        SelectContent {
            Column {
                SelectList { option -> SelectItem(option.value) { SelectItemText() } }
                SelectStatus { status -> BasicText("${status.count} options${if (status.loading) ", more loading" else ""}") }
            }
        }
    }
}
// endregion select-async

@OptIn(ExperimentalTestApi::class)
class OverlaysSelectSnippetsTest {
    @Test
    fun keyboardOpensSkipsDisabledChoosesWithEnterAndReturnsFocusToTheTrigger() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysSelectBasic() } }
        assertText("Pick a fruit")
        slot("select-trigger").requestFocus()
        waitForIdle()
        press(Key.DirectionDown)
        assertTrue(overlaysOpen("select-content"), "ArrowDown opens it")
        assertEquals("Apple", overlaysHighlighted("select-item"))
        press(Key.DirectionDown)
        assertEquals("Cherry", overlaysHighlighted("select-item"), "the disabled Banana is skipped")
        assertTrue(overlaysFocusIn("select-content"), "real focus is on the content; the highlight is virtual")
        press(Key.Enter)
        assertFalse(overlaysOpen("select-content"))
        assertText("last: cherry ItemPress")
        assertText("Cherry")
        assertTrue(overlaysFocusIn("select-trigger"))
    }

    @Test
    fun clickChoosesTypeaheadSelectsOnTheClosedTriggerAndEscapeChoosesNothing() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysSelectBasic() } }
        slot("select-trigger").requestFocus()
        press(Key.D)
        assertText("last: date ListNavigation")
        assertFalse(overlaysOpen("select-content"), "typeahead on the closed trigger does not open it")
        overlaysClick(slot("select-trigger"))
        assertTrue(overlaysOpen("select-content"))
        assertEquals("Date", overlaysHighlighted("select-item"), "opens on the selected option")
        assertTrue(textExists(" (selected)"), "the indicator shows on the selected item")
        press(Key.MoveHome)
        assertEquals("Apple", overlaysHighlighted("select-item"))
        press(Key.MoveEnd)
        assertEquals("Date", overlaysHighlighted("select-item"))
        press(Key.Escape)
        assertFalse(overlaysOpen("select-content"))
        assertText("last: date ListNavigation")
        overlaysClick(slot("select-trigger"))
        overlaysClick(overlaysItem("select-item", "Apple"))
        assertText("last: apple ItemPress")
        overlaysClick(slot("select-trigger"))
        overlaysClick(overlaysItem("select-item", "Banana"))
        assertTrue(overlaysOpen("select-content"), "a disabled option cannot be chosen")
        overlaysClickAway()
        assertFalse(overlaysOpen("select-content"))
        assertText("last: apple ItemPress")
    }

    @Test
    fun spaceAndAltArrowUpChooseTheHighlight() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysSelectBasic() } }
        slot("select-trigger").requestFocus()
        press(Key.Enter)
        press(Key.DirectionDown)
        press(Key.Spacebar)
        assertText("last: cherry ItemPress")
        press(Key.Enter)
        press(Key.DirectionDown)
        press(Key.DirectionUp, alt = true)
        assertText("last: date ItemPress")
        assertFalse(overlaysOpen("select-content"))
    }

    @Test
    fun multipleKeepsTheListOpenTogglesAndCollapsesTheValueLabels() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysSelectMultiple() } }
        assertText("Apple")
        overlaysClick(slot("select-trigger"))
        overlaysClick(overlaysItem("select-item", "Cherry"))
        assertTrue(overlaysOpen("select-content"), "multiple stays open")
        assertTrue(textExists("Apple, Cherry"))
        overlaysClick(overlaysItem("select-item", "Date"))
        assertTrue(textExists("Apple, Cherry, and 1 more"), "maxLabels = 2 collapses the rest")
        overlaysClick(overlaysItem("select-item", "Cherry"))
        assertTrue(textExists("Apple, Date"))
        overlaysClick(slot("select-select-all"))
        assertText("Clear all") // every enabled option is selected now
        overlaysClick(slot("select-select-all"))
        assertText("Select all")
    }

    @Test
    fun searchFiltersGroupsHidesEmptyOnesAndEnterChoosesFromTheKeyboard() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysSelectSearch() } }
        overlaysClick(slot("select-trigger"))
        assertEquals(2, slots("select-group-label").size)
        assertText("Citrus")
        assertTrue(overlaysOpen("select-separator"))
        assertTrue(overlaysFocusIn("select-content"), "focus is in the search field")
        typeText("ber")
        assertEquals(1, slots("select-group-label").size, "the Citrus group has no match left and disappears")
        assertFalse(textExists("Lemon"))
        assertFalse(overlaysOpen("select-separator"), "a separator only stays between remaining entries")
        press(Key.DirectionDown)
        press(Key.Enter)
        assertFalse(overlaysOpen("select-content"))
        assertText("Elderberry")
        overlaysClick(slot("select-trigger"))
        typeText("zzz")
        assertText("Nothing found")
    }

    @Test
    fun controlledValueFollowsTheOwnerAndClearReportsClearPress() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysSelectControlled() } }
        assertText("Cherry")
        overlaysClick(overlaysText("Reset to Apple"))
        assertText("Apple")
        overlaysClick(slot("select-clear"))
        assertText("Pick")
        slot("select-trigger").requestFocus()
        press(Key.E)
        assertText("Pick") // typeahead is a ListNavigation change: the owner above refuses it
        overlaysClick(slot("select-trigger"))
        overlaysClick(overlaysItem("select-item", "Date"))
        assertText("Date")
    }

    @Test
    fun reachingTheLastOptionAsksForMoreAndTheStatusReportsTheCount() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysSelectAsync() } }
        overlaysClick(slot("select-trigger"))
        assertText("2 options, more loading")
        press(Key.MoveEnd)
        assertText("3 options")
        assertTrue(overlaysItem("select-item", "Page 2 / C").fetchSemanticsNode().config.contains(SemanticsProperties.Selected))
    }
}

// ======================================== Combobox ========================================

// region combobox-basic
@Composable
fun OverlaysComboboxBasic() {
    val countries = listOf(
        ListOption("fr", "France"),
        ListOption("de", "Germany"),
        ListOption("it", "Italy"),
        ListOption("jp", "Japan", keywords = listOf("nippon")), // keywords are matched too
    )
    var last by remember { mutableStateOf("-") }
    Column {
        BasicText("last: $last")
        Combobox(items = countries, onValueChange = { key, details -> last = "$key ${details.reason}" }) {
            Row {
                ComboboxInput()
                ComboboxTrigger { BasicText("v") }
                ComboboxClear { BasicText("x") }
            }
            ComboboxContent {
                ComboboxList { option -> ComboboxItem(option.value) { ComboboxItemText() } }
                ComboboxEmpty { BasicText("No results") }
            }
        }
    }
}
// endregion combobox-basic

// region combobox-multiple
@Composable
fun OverlaysComboboxMultiple() {
    val countries = listOf(
        ListOption("fr", "France"),
        ListOption("de", "Germany"),
        ListOption("it", "Italy"),
        ListOption("jp", "Japan", keywords = listOf("nippon")),
    )
    var picked by remember { mutableStateOf(setOf<String>()) }
    MultiCombobox(
        items = countries,
        maxSelected = 3, // unselected options are disabled once reached
        value = picked,
        onValueChange = { keys, _ -> picked = keys },
    ) {
        ComboboxChips {
            Row {
                picked.forEach { key ->
                    ComboboxChip(key) { chip ->
                        Row {
                            BasicText(chip.label)
                            ComboboxChipRemove(key) { BasicText("remove ${chip.label}") }
                        }
                    }
                }
                ComboboxInput()
            }
        }
        ComboboxContent {
            ComboboxList { option -> ComboboxItem(option.value) { ComboboxItemText() } }
        }
    }
}
// endregion combobox-multiple

// region combobox-custom
@Composable
fun OverlaysComboboxCustom() {
    val countries = listOf(
        ListOption("fr", "France"),
        ListOption("de", "Germany"),
        ListOption("it", "Italy"),
        ListOption("jp", "Japan", keywords = listOf("nippon")),
    )
    var last by remember { mutableStateOf("-") }
    Column {
        BasicText("last: $last")
        Combobox(
            items = countries,
            allowCustomValue = { text -> text }, // unmatched text becomes the value on Enter or when the list closes
            onValueChange = { keys, details -> last = "$keys ${details.reason}" },
        ) {
            ComboboxInput()
            ComboboxContent {
                ComboboxList { option -> ComboboxItem(option.value) { ComboboxItemText() } }
                ComboboxEmpty { BasicText("Press Enter to add it") }
            }
        }
    }
}
// endregion combobox-custom

// region combobox-async
@Composable
fun OverlaysComboboxAsync() {
    val countries = listOf(
        ListOption("fr", "France"),
        ListOption("de", "Germany"),
        ListOption("it", "Italy"),
        ListOption("jp", "Japan", keywords = listOf("nippon")),
    )
    var text by remember { mutableStateOf("") }
    // Stands in for a server: the app filters, so the component's own filter is switched off.
    val results = remember(text) { countries.filter { it.label.contains(text, ignoreCase = true) } }
    Combobox(
        items = results,
        filter = noFilter(),
        status = if (text.length < 2) OptionsStatus.Loading else OptionsStatus.Idle,
        onQueryChange = { query, _ -> text = query },
    ) {
        ComboboxInput()
        ComboboxContent {
            Column {
                ComboboxStatus { status -> BasicText("${status.count} results${if (status.loading) " (type more)" else ""}") }
                ComboboxList { option -> ComboboxItem(option.value) { ComboboxItemText() } }
            }
        }
    }
}
// endregion combobox-async

@OptIn(ExperimentalTestApi::class)
class OverlaysComboboxSnippetsTest {
    private fun ComposeUiTest.input() = slot("combobox-input")

    @Test
    fun typingFiltersAndOpensEnterChoosesTheHighlightAndTheInputShowsTheLabel() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysComboboxBasic() } }
        input().requestFocus()
        waitForIdle()
        input().performTextInput("ja")
        waitForIdle()
        assertTrue(overlaysOpen("combobox-content"), "typing opens the list")
        assertEquals(1, slots("combobox-item").size, "only Japan matches")
        assertTrue(overlaysFocusIn("combobox-input"), "focus stays in the input")
        press(Key.DirectionDown)
        assertEquals("Japan", overlaysHighlighted("combobox-item"))
        assertEquals("Japan", slot("combobox-input").fetchSemanticsNode().config.getOrNull(com.mikepenz.uisdk.components.listpopup.PickerSemantics.ActiveDescendant))
        press(Key.Enter)
        assertText("last: jp ItemPress")
        assertFalse(overlaysOpen("combobox-content"))
        assertEquals("Japan", overlaysFocusedText())
    }

    @Test
    fun keywordsMatchNoMatchShowsEmptyAndEscapePutsTheLabelBack() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysComboboxBasic() } }
        input().requestFocus()
        input().performTextInput("nippon")
        waitForIdle()
        assertEquals(1, slots("combobox-item").size, "the keyword matched Japan")
        input().performTextReplacement("zzz")
        waitForIdle()
        assertText("No results")
        press(Key.Escape)
        assertFalse(overlaysOpen("combobox-content"))
        overlaysClick(slot("combobox-trigger"))
        assertTrue(overlaysOpen("combobox-content"), "the trigger toggles the list")
        overlaysClick(overlaysItem("combobox-item", "Italy"))
        assertText("last: it ItemPress")
        input().performTextReplacement("Ita")
        waitForIdle()
        press(Key.Escape)
        assertEquals("Italy", slot("combobox-input").fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text, "Escape restores the selected label")
        overlaysClick(slot("combobox-clear"))
        assertText("last: null ClearPress")
        assertEquals("", slot("combobox-input").fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text)
    }

    @Test
    fun multipleKeepsItOpenEmptiesTheInputAndChipsAreRemovable() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysComboboxMultiple() } }
        input().requestFocus()
        input().performTextInput("i")
        waitForIdle()
        overlaysClick(overlaysItem("combobox-item", "Italy"))
        assertTrue(overlaysOpen("combobox-content"), "multiple stays open")
        assertEquals("", slot("combobox-input").fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text)
        assertTrue(textExists("Italy"))
        overlaysClick(overlaysItem("combobox-item", "France"))
        overlaysClick(overlaysItem("combobox-item", "Japan"))
        val disabled = overlaysItem("combobox-item", "Germany").fetchSemanticsNode().config.contains(SemanticsProperties.Disabled)
        assertTrue(disabled, "maxSelected = 3 disables the rest")
        overlaysClick(overlaysText("remove France"))
        assertFalse(textExists("remove France"))
        input().requestFocus()
        waitForIdle()
        press(Key.Backspace)
        assertTrue(textExists("remove Italy") || textExists("remove Japan"))
        assertEquals(1, slots("combobox-chip").size, "Backspace in the empty input removed the last chip")
    }

    @Test
    fun allowCustomValueCommitsUnmatchedTextOnEnter() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysComboboxCustom() } }
        input().requestFocus()
        input().performTextInput("Atlantis")
        waitForIdle()
        assertText("Press Enter to add it")
        press(Key.Enter)
        assertText("last: Atlantis InputChange")
        assertFalse(overlaysOpen("combobox-content"))
    }

    @Test
    fun withTheComponentFilterOffTheAppSuppliesTheMatches() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysComboboxAsync() } }
        input().requestFocus()
        input().performTextInput("a")
        waitForIdle()
        assertText("4 results (type more)")
        input().performTextInput("p")
        waitForIdle()
        assertText("1 results")
        assertEquals(1, slots("combobox-item").size)
        assertTrue(textExists("Japan"))
    }
}

// ======================================== Autocomplete ========================================

// region autocomplete-basic
@Composable
fun OverlaysAutocompleteBasic() {
    var last by remember { mutableStateOf("-") }
    var submitted by remember { mutableStateOf("-") }
    Column {
        BasicText("last: $last")
        BasicText("submitted: $submitted")
        Autocomplete(
            items = listOptionsOf("Apple", "Banana", "Blueberry", "Cherry"),
            onValueChange = { text, details -> last = "$text ${details.reason}" },
            onSubmit = { text, _ -> submitted = text }, // Enter with nothing highlighted submits what was typed
        ) {
            Row {
                AutocompleteInput()
                AutocompleteClear { BasicText("x") }
            }
            AutocompleteContent {
                AutocompleteList { option -> AutocompleteItem(option.value) { AutocompleteItemText() } }
            }
        }
    }
}
// endregion autocomplete-basic

// region autocomplete-inline
@Composable
fun OverlaysAutocompleteInline() {
    var last by remember { mutableStateOf("-") }
    Column {
        BasicText("last: $last")
        Autocomplete(
            items = listOptionsOf("banana", "blueberry", "cherry"),
            inlineComplete = true, // the rest of the first match is appended as selected text
            onValueChange = { text, details -> last = "$text ${details.reason}" },
        ) {
            AutocompleteInput()
            AutocompleteContent { AutocompleteList { option -> AutocompleteItem(option.value) { AutocompleteItemText() } } }
        }
    }
}
// endregion autocomplete-inline

// region autocomplete-recent
@Composable
fun OverlaysAutocompleteRecent() {
    Autocomplete(
        items = listOptionsOf("kotlin", "kotlinx", "ktor"),
        emptyItems = listOptionsOf("recent: compose", "recent: ktor"), // shown while the field is empty
        openOnFocus = true,
    ) {
        AutocompleteInput()
        AutocompleteContent { AutocompleteList { option -> AutocompleteItem(option.value) { AutocompleteItemText() } } }
    }
}
// endregion autocomplete-recent

@OptIn(ExperimentalTestApi::class)
class OverlaysAutocompleteSnippetsTest {
    private fun ComposeUiTest.input() = slot("autocomplete-input")

    @Test
    fun typingSuggestsWithoutRestrictingEnterFillsTheHighlightOrSubmitsTheText() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysAutocompleteBasic() } }
        input().requestFocus()
        input().performTextInput("b")
        waitForIdle()
        assertEquals(2, slots("autocomplete-item").size, "Banana and Blueberry")
        assertEquals("b", overlaysFocusedText(), "typing leaves the text as typed")
        press(Key.DirectionDown)
        assertEquals("Banana", overlaysHighlighted("autocomplete-item"))
        assertEquals("b", overlaysFocusedText(), "the highlight does not change the text")
        press(Key.Enter)
        assertEquals("Banana", overlaysFocusedText())
        assertText("last: Banana ItemPress")
        assertText("submitted: -")
        assertFalse(overlaysOpen("autocomplete-content"))
        input().performTextReplacement("kiwi")
        waitForIdle()
        press(Key.Enter)
        assertText("submitted: kiwi")
        input().performTextReplacement("b")
        waitForIdle()
        press(Key.Escape)
        assertFalse(overlaysOpen("autocomplete-content"))
        assertEquals("b", overlaysFocusedText(), "Escape closes and keeps the text")
    }

    @Test
    fun inlineCompleteAppendsTheRestAsSelectedTextAndEndAcceptsIt() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysAutocompleteInline() } }
        input().requestFocus()
        input().performTextInput("ban")
        waitForIdle()
        assertEquals("banana", overlaysFocusedText())
        val selection = slot("autocomplete-input").fetchSemanticsNode().config.getOrNull(SemanticsProperties.TextSelectionRange)
        assertEquals(3, selection?.min)
        assertEquals(6, selection?.max)
        assertText("last: ban InputChange")
        press(Key.MoveEnd)
        assertText("last: banana ListNavigation")
        input().performTextReplacement("")
        input().performTextInput("ban")
        waitForIdle()
        press(Key.Escape)
        assertEquals("ban", overlaysFocusedText(), "Escape removes the completion")
    }

    @Test
    fun emptyItemsShowWhileTheFieldIsEmptyAndFocusOpensTheList() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysAutocompleteRecent() } }
        input().requestFocus()
        waitForIdle()
        assertTrue(overlaysOpen("autocomplete-content"), "openOnFocus")
        assertTrue(textExists("recent: compose"))
        input().performTextInput("kot")
        waitForIdle()
        assertFalse(textExists("recent: compose"))
        assertTrue(textExists("kotlinx"))
    }
}

// ======================================== Command ========================================

// region command-basic
@Composable
fun OverlaysCommandBasic() {
    val commands = listOf(
        CommandGroup(
            "File",
            listOf(
                CommandAction("new-file", "New file", shortcut = "mod+n"), // runs from anywhere inside the Command
                CommandAction("open", "Open recent", items = listOf(CommandAction("p1", "Project one"), CommandAction("p2", "Project two"))),
            ),
        ),
        CommandSeparator,
        CommandGroup(
            "Edit",
            listOf(
                CommandAction("copy", "Copy", shortcut = "mod+shift+c"),
                CommandAction("paste", "Paste", disabled = true),
                CommandAction("find", "Find in files", keywords = listOf("search")),
            ),
        ),
    )
    var ran by remember { mutableStateOf("-") }
    Column {
        BasicText("ran: $ran")
        Command(
            items = commands,
            onAction = { value, details -> ran = "$value ${details.reason} ${details.source}" },
        ) { state ->
            Column {
                BasicText("page: ${state.page}")
                CommandInput()
                CommandList { option ->
                    CommandItem(option.value) {
                        Row {
                            CommandItemText()
                            CommandShortcut()
                        }
                    }
                }
                CommandEmpty { BasicText("No results") }
            }
        }
    }
}
// endregion command-basic

// region command-async
@Composable
fun OverlaysCommandAsync(run: suspend (String) -> Unit) {
    Command(
        items = listOf(CommandAction("deploy", "Deploy"), CommandAction("lint", "Lint")),
        onAction = { value, _ -> run(value) }, // suspends: the item is pending meanwhile, a throw ends up in state.error
    ) {
        Column {
            CommandInput()
            CommandList { option ->
                CommandItem(option.value) { state ->
                    Row {
                        CommandItemText()
                        if (state.pending) BasicText(" running")
                        if (state.error != null) BasicText(" failed")
                    }
                }
            }
        }
    }
}
// endregion command-async

// region command-palette
@Composable
fun OverlaysCommandPalette() {
    val commands = listOf(
        CommandAction("new-file", "New file", shortcut = "mod+n"),
        CommandAction("copy", "Copy", shortcut = "mod+shift+c"),
        CommandAction("find", "Find in files", keywords = listOf("search")),
    )
    var open by remember { mutableStateOf(false) }
    var ran by remember { mutableStateOf("-") }
    Column {
        BasicText("Press Ctrl+K", Modifier.shortcut("mod+k") { open = true }.focusable())
        BasicText("ran: $ran")
        Dialog(open = open, onOpenChange = { value, _ -> open = value }) {
            DialogContent {
                Command(items = commands, onAction = { value, _ ->
                    ran = value
                    open = false // running a command closes the palette
                }) {
                    Column {
                        CommandInput()
                        CommandList { option -> CommandItem(option.value) { CommandItemText() } }
                    }
                }
            }
        }
    }
}
// endregion command-palette

@OptIn(ExperimentalTestApi::class)
class OverlaysCommandSnippetsTest {
    @Test
    fun fuzzyTypingRanksFirstEnterRunsTheBestMatchAndHiddenShortcutsStillRun() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysCommandBasic() } }
        assertEquals("New file", overlaysHighlighted("command-item"), "the first command starts highlighted")
        slot("command-input").requestFocus()
        waitForIdle()
        typeText("nf")
        assertTrue(textExists("New file"))
        assertTrue(textExists("Find in files"), "letters in order match, so n.f also finds Find in files")
        assertFalse(textExists("Copy"))
        press(Key.Enter)
        assertText("ran: new-file ItemPress Keyboard")
        press(Key.Escape) // clears the search first
        typeText("zzz")
        assertText("No results")
        press(Key.C, ctrl = true, shift = true)
        assertText("ran: copy Shortcut Keyboard")
    }

    @Test
    fun keywordsMatchArrowsSkipDisabledItemsAndAPressRunsTheCommand() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysCommandBasic() } }
        slot("command-input").requestFocus()
        typeText("search")
        assertEquals("Find in files", overlaysHighlighted("command-item"))
        press(Key.Escape)
        assertEquals("New file", overlaysHighlighted("command-item"))
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        assertEquals("Copy", overlaysHighlighted("command-item"))
        press(Key.DirectionDown)
        assertEquals("Find in files", overlaysHighlighted("command-item"), "disabled Paste is skipped")
        overlaysClick(overlaysItem("command-item", "Copy"))
        assertText("ran: copy ItemPress Mouse")
        assertTrue(slots("command-shortcut").any { it.allTexts().any { t -> t.replace("\u200E", "") == "Ctrl+N" } }, "shortcut part shows the platform text")
    }

    @Test
    fun aCommandWithItemsOpensAPageEscapeClearsTheSearchThenGoesBackBackspaceToo() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysCommandBasic() } }
        assertText("page: null")
        slot("command-input").requestFocus()
        typeText("recent")
        press(Key.Enter)
        assertText("page: open")
        assertTrue(textExists("Project one"))
        assertFalse(textExists("New file"))
        typeText("two")
        assertFalse(textExists("Project one"))
        press(Key.Escape)
        assertText("page: open") // the first Escape only cleared the search
        assertTrue(textExists("Project one"))
        press(Key.Escape)
        assertText("page: null")
        assertEquals("recent", overlaysFocusedText(), "going back restores the search typed before the page opened")
        assertTrue(textExists("Open recent"))
        press(Key.Enter)
        assertText("page: open")
        press(Key.Backspace)
        assertText("page: null") // the search is empty on a page, so Backspace goes back
    }

    @Test
    fun aSuspendingActionMarksTheItemPendingAndAFailureMarksItFailed() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        setContent { OverlaysRoot { OverlaysCommandAsync { if (it == "lint") error("boom") else gate.await() } } }
        overlaysClick(overlaysItem("command-item", "Deploy"))
        assertTrue(textExists(" running"))
        gate.complete(Unit)
        waitForIdle()
        assertFalse(textExists(" running"))
        overlaysClick(overlaysItem("command-item", "Lint"))
        assertTrue(textExists(" failed"))
    }

    @Test
    fun aPaletteInADialogOpensWithTheShortcutAndClosesWhenACommandRuns() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysCommandPalette() } }
        overlaysText("Press Ctrl+K").requestFocus()
        waitForIdle()
        press(Key.K, ctrl = true)
        assertTrue(overlaysOpen("dialog-content"))
        assertTrue(overlaysFocusIn("command-input"), "initial focus lands in the search field")
        typeText("copy")
        press(Key.Enter)
        assertText("ran: copy")
        assertFalse(overlaysOpen("dialog-content"))
    }
}

// ======================================== Menu ========================================

// region menu-basic
@Composable
fun OverlaysMenuBasic() {
    var last by remember { mutableStateOf("-") }
    Column {
        BasicText("last: $last")
        Menu(onAction = { value, details -> last = "$value ${details.source}" }) {
            MenuTrigger { BasicText("Actions") }
            MenuContent {
                Column {
                    MenuItem("new") { BasicText("New file") }
                    MenuItem("open") { BasicText("Open") }
                    MenuItem("archive", disabled = true) { BasicText("Archive") } // focusable, but does nothing
                    MenuSeparator()
                    MenuItem("delete", destructive = true) { BasicText("Delete") }
                }
            }
        }
    }
}
// endregion menu-basic

// region menu-checkbox-radio
@Composable
fun OverlaysMenuCheckRadio() {
    var last by remember { mutableStateOf("-") }
    Column {
        BasicText("last: $last")
        Menu(
            onCheckedChange = { checked, details -> last = "${details.value}:$checked" },
            onValueChange = { value, details -> last = "${details.group}:$value" },
        ) {
            MenuTrigger { BasicText("View") }
            MenuContent {
                Column {
                    MenuCheckboxItem("grid", defaultChecked = true) { // stays open on select by default
                        Row {
                            MenuItemIndicator { BasicText("[x] ") }
                            BasicText("Show grid")
                        }
                    }
                    MenuSeparator()
                    MenuGroup {
                        MenuGroupLabel { BasicText("Density") }
                        MenuRadioGroup(name = "density", defaultValue = "compact") {
                            MenuRadioItem("compact") { Row { MenuItemIndicator { BasicText("(o) ") }; BasicText("Compact") } }
                            MenuRadioItem("comfy") { Row { MenuItemIndicator { BasicText("(o) ") }; BasicText("Comfortable") } }
                        }
                    }
                }
            }
        }
    }
}
// endregion menu-checkbox-radio

// region menu-submenu
@Composable
fun OverlaysMenuSubmenu() {
    var last by remember { mutableStateOf("-") }
    Column {
        BasicText("last: $last")
        Menu(onAction = { value, _ -> last = value }) {
            MenuTrigger { BasicText("Share") }
            MenuContent {
                Column {
                    MenuItem("copy") { BasicText("Copy link") }
                    MenuSub { // opens on hover (after the menu's delay), ArrowRight, Enter, Space or a press
                        MenuSubTrigger(label = "Send to") { BasicText("Send to >") }
                        MenuSubContent {
                            Column {
                                MenuItem("email") { BasicText("Email") }
                                MenuItem("chat") { BasicText("Chat") }
                            }
                        }
                    }
                }
            }
        }
    }
}
// endregion menu-submenu

// region menu-context
@Composable
fun OverlaysMenuContext() {
    var last by remember { mutableStateOf("-") }
    Column {
        BasicText("last: $last")
        Menu(onAction = { value, _ -> last = value }) {
            MenuContextTrigger(Modifier.size(300.dp, 200.dp)) { BasicText("Right-click here") }
            MenuContent {
                Column {
                    MenuItem("copy") { BasicText("Copy") }
                    MenuItem("paste") { BasicText("Paste") }
                }
            }
        }
    }
}
// endregion menu-context

// region menu-controller
@Composable
fun OverlaysMenuController() {
    val controller = rememberMenuController()
    Column {
        BasicText("Open at the last item", Modifier.clickable { controller.call { it.open(MenuOpenFocus.Last, payload = "row-7") } })
        Menu(controller = controller) {
            MenuTrigger { BasicText("Row menu") }
            MenuContent { state ->
                Column {
                    BasicText("payload: ${state.payload}")
                    MenuItem("rename") { BasicText("Rename") }
                    MenuItem("remove") { BasicText("Remove") }
                }
            }
        }
    }
}
// endregion menu-controller

@OptIn(ExperimentalTestApi::class)
class OverlaysMenuSnippetsTest {
    private fun ComposeUiTest.focusedTexts(): List<String> = focusedNode()?.allTexts().orEmpty()

    @Test
    fun enterOpensAtTheFirstItemArrowsIncludeDisabledItemsAndEnterRunsTheAction() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysMenuBasic() } }
        slot("menu-trigger").requestFocus()
        waitForIdle()
        press(Key.Enter)
        assertTrue(overlaysOpen("menu-content"))
        assertEquals(listOf("New file"), focusedTexts(), "keyboard opening focuses the first item")
        assertEquals(1, onAllNodes(SemanticsMatcher.expectValue(PopupSemantics.Role, "menu"), useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(4, slot("menu-content").fetchSemanticsNode().config.getOrNull(SemanticsProperties.CollectionInfo)?.rowCount, "four items, separators do not count")
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        assertEquals(listOf("Archive"), focusedTexts(), "a disabled item is a focus stop")
        press(Key.Enter)
        assertTrue(overlaysOpen("menu-content"), "but choosing it does nothing")
        assertText("last: -")
        press(Key.DirectionDown)
        assertEquals(listOf("Delete"), focusedTexts(), "separators are not focus stops")
        press(Key.DirectionDown)
        assertEquals(listOf("New file"), focusedTexts(), "the arrows wrap")
        press(Key.MoveEnd)
        assertEquals(listOf("Delete"), focusedTexts())
        press(Key.MoveHome)
        press(Key.O)
        assertEquals(listOf("Open"), focusedTexts(), "typeahead focuses the item whose label starts with the letter")
        press(Key.Enter)
        assertText("last: open Keyboard")
        assertFalse(overlaysOpen("menu-content"), "choosing an item closes the menu")
        assertTrue(overlaysFocusIn("menu-trigger"), "and returns focus to the trigger")
    }

    @Test
    fun arrowUpOpensAtTheLastItemEscapeTabAndOutsidePressClose() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysMenuBasic() } }
        slot("menu-trigger").requestFocus()
        waitForIdle()
        press(Key.DirectionUp)
        assertEquals(listOf("Delete"), focusedTexts())
        press(Key.Escape)
        assertFalse(overlaysOpen("menu-content"))
        assertTrue(overlaysFocusIn("menu-trigger"))
        press(Key.DirectionDown)
        press(Key.Tab)
        assertFalse(overlaysOpen("menu-content"), "Tab closes the menu")
        overlaysClick(slot("menu-trigger"))
        assertTrue(overlaysOpen("menu-content"))
        overlaysClickAway()
        assertFalse(overlaysOpen("menu-content"))
        assertText("last: -")
        overlaysClick(slot("menu-trigger"))
        overlaysClick(overlaysItem("menu-item", "Open"))
        assertText("last: open Mouse")
    }

    @Test
    fun checkboxAndRadioItemsStayOpenAndReportThroughTheMenuCallbacks() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysMenuCheckRadio() } }
        overlaysClick(slot("menu-trigger"))
        assertTrue(textExists("[x] "), "defaultChecked shows the indicator")
        overlaysClick(slot("menu-checkbox-item"))
        assertText("last: grid:false")
        assertTrue(overlaysOpen("menu-content"), "it stays open")
        assertFalse(textExists("[x] "))
        slot("menu-checkbox-item").requestFocus()
        waitForIdle()
        press(Key.Spacebar)
        assertText("last: grid:true")
        overlaysClick(overlaysItem("menu-radio-item", "Comfortable"))
        assertText("last: density:comfy")
        assertTrue(overlaysOpen("menu-content"))
        assertTrue("(o) " in overlaysItem("menu-radio-item", "Comfortable").fetchSemanticsNode().allTexts(), "the indicator moved to the chosen radio item")
        assertFalse("(o) " in overlaysItem("menu-radio-item", "Compact").fetchSemanticsNode().allTexts())
    }

    @Test
    fun arrowRightOpensTheSubmenuArrowLeftAndEscapeCloseOneLevelAtATime() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysMenuSubmenu() } }
        slot("menu-trigger").requestFocus()
        waitForIdle()
        press(Key.Enter)
        press(Key.DirectionDown)
        assertEquals(listOf("Send to >"), focusedTexts())
        press(Key.DirectionRight)
        assertTrue(overlaysOpen("menu-sub-content"))
        assertEquals(listOf("Email"), focusedTexts(), "the submenu opens at its first item")
        press(Key.DirectionLeft)
        assertFalse(overlaysOpen("menu-sub-content"), "ArrowLeft closes only the submenu")
        assertTrue(overlaysOpen("menu-content"))
        assertEquals(listOf("Send to >"), focusedTexts(), "focus is back on its trigger")
        press(Key.Enter)
        assertTrue(overlaysOpen("menu-sub-content"))
        press(Key.Escape)
        assertFalse(overlaysOpen("menu-sub-content"))
        assertTrue(overlaysOpen("menu-content"), "Escape closes one level")
        press(Key.Enter)
        press(Key.DirectionDown)
        press(Key.Enter)
        assertText("last: chat")
        assertFalse(overlaysOpen("menu-content"), "choosing a submenu item closes everything")
        assertFalse(overlaysOpen("menu-sub-content"))
        assertTrue(overlaysFocusIn("menu-trigger"))
    }

    @Test
    fun hoveringTheSubTriggerOpensTheSubmenuAfterTheDelayWithoutMovingFocus() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { OverlaysRoot { OverlaysMenuSubmenu() } }
        slot("menu-trigger").performMouseInput { click() }
        mainClock.advanceTimeBy(200)
        assertTrue(overlaysOpen("menu-content"))
        slot("menu-sub-trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(50)
        assertFalse(overlaysOpen("menu-sub-content"), "not before the 100 ms delay")
        mainClock.advanceTimeBy(150)
        assertTrue(overlaysOpen("menu-sub-content"))
        mainClock.autoAdvance = true
    }

    @Test
    fun rightClickOpensAtThePointerAndShiftF10OpensFromTheKeyboard() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysMenuContext() } }
        val area = slot("menu-context-trigger")
        area.performMouseInput { click() }
        waitForIdle()
        assertFalse(overlaysOpen("menu-content"), "a left click does not open it")
        area.performMouseInput { rightClick(Offset(100f, 80f)) }
        waitForIdle()
        assertTrue(overlaysOpen("menu-content"))
        val bounds = area.fetchSemanticsNode().boundsInRoot
        val content = slot("menu-content").fetchSemanticsNode().boundsInRoot
        assertEquals(bounds.left + 100f, content.left, 2f, "placed at the pointer")
        press(Key.Escape)
        assertFalse(overlaysOpen("menu-content"))
        assertTrue(overlaysFocusIn("menu-context-trigger"), "focus returns to the area")
        press(Key.F10, shift = true)
        assertTrue(overlaysOpen("menu-content"))
        assertEquals(listOf("Copy"), focusedTexts())
        press(Key.Enter)
        assertText("last: copy")
        assertTrue(overlaysFocusIn("menu-context-trigger"))
    }

    @Test
    fun theControllerOpensItAtTheLastItemWithAPayload() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysMenuController() } }
        overlaysClick(overlaysText("Open at the last item"))
        assertTrue(overlaysOpen("menu-content"))
        assertText("payload: row-7")
        assertEquals(listOf("Remove"), focusedTexts())
    }
}

// ======================================== Menubar ========================================

// region menubar-basic
@Composable
fun OverlaysMenubarBasic() {
    var last by remember { mutableStateOf("-") }
    Column {
        BasicText("last: $last")
        Menubar { // one tab stop; the menus below join the bar automatically
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Menu(onAction = { value, _ -> last = value }) {
                    MenuTrigger(label = "File") { BasicText("File") }
                    MenuContent {
                        Column {
                            MenuItem("new") { BasicText("New") }
                            MenuItem("quit") { BasicText("Quit") }
                        }
                    }
                }
                Menu(onAction = { value, _ -> last = value }) {
                    MenuTrigger(label = "Edit") { BasicText("Edit") }
                    MenuContent {
                        Column {
                            MenuItem("copy") { BasicText("Copy") }
                            MenuItem("paste") { BasicText("Paste") }
                        }
                    }
                }
                Menu {
                    MenuTrigger(label = "View", disabled = true) { BasicText("View") }
                    MenuContent { MenuItem("zoom") { BasicText("Zoom") } }
                }
            }
        }
    }
}
// endregion menubar-basic

// region menubar-vertical
@Composable
fun OverlaysMenubarVertical() {
    Menubar(orientation = Orientation.Vertical, loop = false) {
        Menu {
            MenuTrigger(label = "Project") { BasicText("Project") }
            MenuContent { MenuItem("settings") { BasicText("Settings") } }
        }
        Menu {
            MenuTrigger(label = "Team") { BasicText("Team") }
            MenuContent { MenuItem("invite") { BasicText("Invite") } }
        }
    }
}
// endregion menubar-vertical

@OptIn(ExperimentalTestApi::class)
class OverlaysMenubarSnippetsTest {
    private fun ComposeUiTest.focusedTexts(): List<String> = focusedNode()?.allTexts().orEmpty()

    private fun ComposeUiTest.trigger(label: String) = overlaysItem("menu-trigger", label)

    @Test
    fun theBarIsOneTabStopArrowsHomeEndAndLettersMoveBetweenTriggers() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysMenubarBasic() } }
        trigger("File").requestFocus()
        waitForIdle()
        press(Key.DirectionRight)
        assertEquals(listOf("Edit"), focusedTexts())
        press(Key.DirectionRight)
        assertEquals(listOf("View"), focusedTexts(), "a disabled trigger stays focusable")
        press(Key.DirectionRight)
        assertEquals(listOf("File"), focusedTexts(), "loop wraps")
        press(Key.MoveEnd)
        assertEquals(listOf("View"), focusedTexts())
        press(Key.MoveHome)
        assertEquals(listOf("File"), focusedTexts())
        press(Key.E)
        assertEquals(listOf("Edit"), focusedTexts(), "typing a letter finds a trigger by its label")
        press(Key.DirectionDown)
        assertTrue(overlaysOpen("menu-content"))
        assertEquals(listOf("Copy"), focusedTexts(), "Down opens at the first item")
    }

    @Test
    fun leftAndRightInAnOpenMenuSwitchMenusSkippingDisabledOnesAndEscapeReturnsToTheTrigger() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysMenubarBasic() } }
        trigger("File").requestFocus()
        waitForIdle()
        press(Key.Enter)
        assertEquals(listOf("New"), focusedTexts())
        press(Key.DirectionRight)
        assertEquals(listOf("Copy"), focusedTexts(), "the neighbouring menu opens at its first item")
        assertEquals(1, slots("menu-content").size)
        press(Key.DirectionRight)
        assertEquals(listOf("New"), focusedTexts(), "the disabled View is skipped")
        press(Key.DirectionLeft)
        assertEquals(listOf("Copy"), focusedTexts())
        press(Key.Escape)
        assertFalse(overlaysOpen("menu-content"))
        assertEquals(listOf("Edit"), focusedTexts(), "focus returns to the trigger")
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        press(Key.Enter)
        assertText("last: paste")
        assertEquals(listOf("Edit"), focusedTexts())
    }

    @Test
    fun aDisabledTriggerNeverOpensAndPointingAtAnotherTriggerSwitchesAfterResting() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { OverlaysRoot { OverlaysMenubarBasic() } }
        trigger("View").performMouseInput { click() }
        mainClock.advanceTimeBy(300)
        assertFalse(overlaysOpen("menu-content"), "a disabled trigger never opens")
        trigger("File").performMouseInput { click() }
        mainClock.advanceTimeBy(300)
        assertTrue(textExists("New"), "File is open")
        trigger("Edit").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(50)
        assertTrue(textExists("New"), "not switched yet")
        mainClock.advanceTimeBy(250)
        assertTrue(textExists("Copy"), "resting 100 ms on another trigger switches menus")
        assertFalse(textExists("New"))
        mainClock.autoAdvance = true
    }

    @Test
    fun aVerticalBarUsesUpAndDownBetweenTriggersAndTheForwardArrowOpens() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysMenubarVertical() } }
        trigger("Project").requestFocus()
        waitForIdle()
        press(Key.DirectionDown)
        assertEquals(listOf("Team"), focusedNodeTexts())
        press(Key.DirectionDown)
        assertEquals(listOf("Team"), focusedNodeTexts(), "loop = false stops at the end")
        press(Key.DirectionRight)
        assertTrue(overlaysOpen("menu-content"))
        assertEquals(listOf("Invite"), focusedNodeTexts())
        press(Key.DirectionLeft)
        assertFalse(overlaysOpen("menu-content"))
    }

    private fun ComposeUiTest.focusedNodeTexts(): List<String> = focusedNode()?.allTexts().orEmpty()
}

// ======================================== Trigger menu ========================================

// region trigger-menu-basic
@Composable
fun OverlaysTriggerMenuBasic() {
    val people = listOf(
        TriggerItem("alice", "Alice"),
        TriggerItem("albert", "Albert", disabled = true), // listed, but the highlight skips it
        TriggerItem("alan", "Alan"),
        TriggerItem("bob", "Bob", keywords = listOf("robert")),
    )
    var picked by remember { mutableStateOf("-") }
    Column {
        BasicText("picked: $picked")
        TriggerMenu(
            triggers = listOf(TriggerDefinition("@", items = people)), // "@" at the start or after a space
            onSelect = { value, _ -> picked = value },
        ) {
            TriggerMenuInput()
            TriggerMenuContent {
                TriggerMenuList { item -> TriggerMenuItem(item.value) { TriggerMenuItemText() } }
            }
        }
    }
}
// endregion trigger-menu-basic

// region trigger-menu-command
@Composable
fun OverlaysTriggerMenuCommand() {
    val ban = TriggerItem(
        "ban",
        "ban",
        arguments = listOf(
            TriggerArgument("user", items = listOf("alice", "bob")), // asked first, with suggestions
            TriggerArgument("reason", required = false), // free text, Enter may finish without it
        ),
    )
    val slash = TriggerDefinition("/", boundary = TriggerBoundary.Start, items = listOf(ban, TriggerItem("help", "help")))
    var done by remember { mutableStateOf("-") }
    Column {
        BasicText("done: $done")
        TriggerMenu(
            triggers = listOf(slash),
            onSelect = { value, details -> done = "$value ${details.arguments}" },
        ) { state ->
            Column {
                TriggerMenuInput()
                BasicText("asking: ${state.argument}")
                TriggerMenuHint()
                TriggerMenuContent {
                    TriggerMenuList { item -> TriggerMenuItem(item.value) { TriggerMenuItemText() } }
                }
            }
        }
    }
}
// endregion trigger-menu-command

// region trigger-menu-loader
@Composable
fun OverlaysTriggerMenuLoader() {
    val tags = listOf("kotlin", "kotlinx", "ktor", "compose")
    val hashtag = TriggerDefinition(
        "#",
        loader = { query ->
            delay(50) // a request; its results are not filtered again
            tags.filter { it.startsWith(query) }.map { TriggerItem(it) }
        },
    )
    TriggerMenu(triggers = listOf(hashtag)) {
        Column {
            TriggerMenuInput()
            TriggerMenuContent {
                TriggerMenuList { item -> TriggerMenuItem(item.value) { TriggerMenuItemText() } }
            }
        }
    }
}
// endregion trigger-menu-loader

@OptIn(ExperimentalTestApi::class)
class OverlaysTriggerMenuSnippetsTest {
    @Test
    fun typingATriggerOpensTheMenuEnterInsertsTheItemAndFocusNeverLeavesTheEditor() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysTriggerMenuBasic() } }
        slot("trigger-menu-input").requestFocus()
        waitForIdle()
        typeText("hi @al")
        assertTrue(overlaysOpen("trigger-menu-content"))
        assertEquals(3, slots("trigger-menu-item").size, "Alice, Albert (disabled) and Alan")
        assertTrue(overlaysFocusIn("trigger-menu-input"))
        assertEquals("Alice", overlaysHighlighted("trigger-menu-item"), "the first match is highlighted")
        press(Key.DirectionDown)
        assertEquals("Alan", overlaysHighlighted("trigger-menu-item"), "the disabled Albert is skipped")
        press(Key.Enter)
        assertEquals("hi @Alan ", overlaysFocusedText(), "the trigger text and query were replaced by the item")
        assertText("picked: alan")
        assertFalse(overlaysOpen("trigger-menu-content"))
    }

    @Test
    fun noMenuWithoutAWordBoundaryEscapeDismissesAndTheShortcutReopens() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysTriggerMenuBasic() } }
        slot("trigger-menu-input").requestFocus()
        waitForIdle()
        typeText("mail@al")
        assertFalse(overlaysOpen("trigger-menu-content"), "an @ inside a word is not a trigger")
        typeText(" @rob")
        assertTrue(overlaysOpen("trigger-menu-content"))
        assertEquals(1, slots("trigger-menu-item").size, "the keyword robert matches Bob")
        press(Key.Escape)
        assertFalse(overlaysOpen("trigger-menu-content"))
        typeText("e")
        assertFalse(overlaysOpen("trigger-menu-content"), "typing does not reopen a dismissed match")
        press(Key.Spacebar, ctrl = true)
        assertTrue(overlaysOpen("trigger-menu-content"), "Ctrl+Space reopens it")
        press(Key.DirectionDown)
        press(Key.Tab)
        assertText("picked: bob")
    }

    @Test
    fun movingTheCaretAwayClosesTheMenu() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysTriggerMenuBasic() } }
        slot("trigger-menu-input").requestFocus()
        typeText("a @al")
        assertTrue(overlaysOpen("trigger-menu-content"))
        press(Key.MoveHome)
        assertFalse(overlaysOpen("trigger-menu-content"))
    }

    @Test
    fun aSlashCommandAsksItsArgumentsInOrder() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysTriggerMenuCommand() } }
        slot("trigger-menu-input").requestFocus()
        waitForIdle()
        typeText(" /b")
        assertFalse(overlaysOpen("trigger-menu-content"), "Start boundary: a leading space escapes the command")
        press(Key.MoveHome)
        press(Key.Delete)
        press(Key.MoveEnd)
        typeText("a")
        assertTrue(overlaysOpen("trigger-menu-content"))
        press(Key.Enter)
        assertEquals("/ban ", overlaysFocusedText())
        assertText("asking: user")
        assertText("done: -")
        assertTrue(textExists("alice"), "the argument's suggestions show")
        assertTrue(overlaysOpen("trigger-menu-hint"), "the hint shows the pending argument")
        press(Key.Tab)
        assertEquals("/ban alice ", overlaysFocusedText())
        assertText("asking: reason")
        press(Key.Enter)
        assertText("done: ban {user=alice}")
    }

    @Test
    fun aLoaderSuppliesTheItemsForTheQuery() = runComposeUiTest {
        setContent { OverlaysRoot { OverlaysTriggerMenuLoader() } }
        slot("trigger-menu-input").requestFocus()
        waitForIdle()
        typeText("see #ko")
        waitForIdle()
        assertTrue(overlaysOpen("trigger-menu-content"))
        assertEquals(2, slots("trigger-menu-item").size, "kotlin and kotlinx")
        overlaysClick(overlaysItem("trigger-menu-item", "kotlinx"))
        assertEquals("see #kotlinx ", overlaysFocusedText())
    }
}
