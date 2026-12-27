package com.mikepenz.uisdk.components.popover

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.PartText
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.overlay.ContentOptions
import com.mikepenz.uisdk.components.overlay.OverlayApi
import com.mikepenz.uisdk.components.overlay.OverlayArrow
import com.mikepenz.uisdk.components.overlay.OverlayArrowState
import com.mikepenz.uisdk.components.overlay.OverlayClose
import com.mikepenz.uisdk.components.overlay.OverlayCloseState
import com.mikepenz.uisdk.components.overlay.OverlayContent
import com.mikepenz.uisdk.components.overlay.OverlayContentState
import com.mikepenz.uisdk.components.overlay.OverlayContext
import com.mikepenz.uisdk.components.overlay.OverlayDescription
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.overlay.OverlayShortcut
import com.mikepenz.uisdk.components.overlay.OverlayShortcutState
import com.mikepenz.uisdk.components.overlay.OverlayTitle
import com.mikepenz.uisdk.components.overlay.OverlayTrigger
import com.mikepenz.uisdk.components.overlay.OverlayTriggerState
import com.mikepenz.uisdk.components.overlay.rememberOverlay
import com.mikepenz.uisdk.components.overlay.rememberOverlayController
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.compose.popup.PopupFinalFocus
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlin.time.Duration

/** Why a [Popover] opened or closed (ui-sdk popover reasons, e.g. `trigger-press`, `escape-key`, `outside-press`). */
public typealias PopoverReason = PopupReason

/** State of the [Popover] root. */
public data class PopoverState(
    val open: Boolean,
    val modal: OverlayModal,
    val presentation: Presentation,
    val payload: Any?,
)

/** Creates the controller handed to a [Popover] (ui-sdk `createPopoverController`). */
@Composable
public fun rememberPopoverController(): Controller<OverlayApi> = rememberOverlayController()

/** State of the content of a popover (see [OverlayContentState]). */
public typealias PopoverContentState = OverlayContentState

/**
 * Parts of a [Popover]. Every element part takes `render` ([PartRender]) to draw its element yourself. The `render` of
 * `PopoverContent` draws the surface inside the content box, which stays the library's: it keeps the slot, the role and title,
 * the keys and the focus handling, so the `modifier` handed to `render` is empty.
 */
@UiPartScope
public class PopoverScope internal constructor(private val ctx: OverlayContext, private val modal: OverlayModal) {
    /** The controller of this popover, the one a `controller` passed to the root is attached to. */
    public val api: OverlayApi get() = ctx.api

    /**
     * `PopoverTrigger`: Enter/Space or a click toggles it. Give triggers of one popover distinct [id]s and each its own
     * [payload]; [shortcut] (`"mod+i"`) toggles it while focus is on the trigger and, inside a `ShortcutHost`, from anywhere (`a global shortcut binding`). [focusableWhenDisabled] keeps a
     * disabled trigger tabbable.
     */
    @Composable
    public fun PopoverTrigger(
        modifier: Modifier = Modifier,
        id: String = "trigger",
        disabled: Boolean = false,
        focusableWhenDisabled: Boolean = false,
        payload: Any? = null,
        shortcut: String? = null,
        render: PartRender<OverlayTriggerState>? = null,
        content: @Composable (OverlayTriggerState) -> Unit,
    ) {
        OverlayTrigger(
            ctx, "popover-trigger", modifier, disabled, focusableWhenDisabled, payload, id, shortcut,
            tabIntoContent = true, render = render, content = content,
        )
    }

    /**
     * `PopoverContent`: the panel, placed beside its trigger (flipping and shifting to stay in view). [side] defaults to
     * bottom; [initialFocus] and [finalFocus] choose where focus goes in and back. [arrowSize] reserves room for a
     * [PopoverArrow]. [anchor] positions it against something other than its trigger. [keepMounted] keeps the content
     * composed but hidden while closed, so its state survives between openings.
     */
    @Composable
    public fun PopoverContent(
        modifier: Modifier = Modifier,
        side: Side? = null,
        align: Align? = null,
        sideOffset: Dp = 4.dp,
        alignOffset: Dp = 0.dp,
        collisionPadding: Dp = 8.dp,
        arrowSize: DpSize? = null,
        arrowPadding: Dp = 6.dp,
        anchor: PopupAnchor = PopupAnchor.Trigger,
        initialFocus: PopupInitialFocus = PopupInitialFocus.Auto,
        finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
        keepMounted: Boolean = false,
        render: PartRender<PopoverContentState>? = null,
        content: @Composable (PopoverContentState) -> Unit,
    ) {
        OverlayContent(
            ctx, "popover-content", modifier,
            ContentOptions(anchor, side, align, sideOffset, alignOffset, collisionPadding, arrowSize, arrowPadding, initialFocus, finalFocus),
            role = UiRole.Dialog, trap = modal == OverlayModal.TrapFocus, bridge = true, keepMounted = keepMounted, render = render, content = content,
        )
    }

    /** `PopoverArrow`: exposes where the content landed (side, align, arrow offset) so a design system can draw the arrow. */
    @Composable
    public fun PopoverArrow(
        modifier: Modifier = Modifier,
        render: PartRender<OverlayArrowState>? = null,
        content: @Composable (OverlayArrowState) -> Unit = {},
    ) {
        OverlayArrow(ctx, "popover-arrow", modifier, render, content)
    }

    /** `PopoverTitle`: names the dialog. [text] is the accessible title (pane title); the content renders it. */
    @Composable
    public fun PopoverTitle(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<Unit>? = null,
        content: @Composable (text: String) -> Unit = { PartText(it) },
    ) {
        OverlayTitle(ctx, "popover-title", modifier, text, render, content)
    }

    /** `PopoverDescription`: describes the dialog ([text] is exposed as `uiDescription`). */
    @Composable
    public fun PopoverDescription(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<Unit>? = null,
        content: @Composable (text: String) -> Unit = { PartText(it) },
    ) {
        OverlayDescription(ctx, "popover-description", modifier, text, render, content)
    }

    /** `PopoverClose`: closes it with `close-press`; [value] is the return value handed to a pending `open()` promise. */
    @Composable
    public fun PopoverClose(
        modifier: Modifier = Modifier,
        value: Any? = null,
        disabled: Boolean = false,
        onAction: (suspend (ChangeSource) -> Unit)? = null,
        render: PartRender<OverlayCloseState>? = null,
        content: @Composable (OverlayCloseState) -> Unit,
    ) {
        OverlayClose(ctx, "popover-close", modifier, value, onAction, disabled, false, render, content)
    }

    /** Your enter or exit animation finished (`Popover(animated = true)`): after a close this removes the content. */
    public fun completeTransition() {
        ctx.handle.completeTransition()
    }

    /** `PopoverShortcut`: renders the platform text of [shortcut]. */
    @Composable
    public fun PopoverShortcut(
        shortcut: String,
        modifier: Modifier = Modifier,
        render: PartRender<OverlayShortcutState>? = null,
        content: @Composable (OverlayShortcutState) -> Unit,
    ) {
        OverlayShortcut("popover-shortcut", modifier, shortcut, render, content)
    }
}

/**
 * ui-sdk `Popover`: interactive content beside a trigger. [open]/[defaultOpen] control it and [onOpenChange] reports
 * `(open, details)` with a [PopoverReason] before the change applies (`details.cancel()` refuses it). [modal] chooses
 * between a free page, a focus trap and a fully modal page; [openOnHover] with [delay]/[closeDelay] adds hover opening;
 * [dismissible] = false refuses Escape, outside presses and focus loss ([onDismissAttempt] hears them).
 * With [animated] the content stays after closing (`data-ending-style`) until `completeTransition()` is called, and
 * [onOpenChangeComplete] waits for it in both directions. A sheet [presentation] can be swiped down to close (`swipe`).
 * Create it **inside** a `PopupHost`.
 * After a close, `details.returnValue` of [onOpenChange] is the value of the Close part or of `close(returnValue)`.
 * [onPayloadChange] hears a different payload before it applies (another trigger, or `open(payload)`);
 * `details.cancel()` keeps the previous one.
 *
 * For agents the triggers and the content declare the named action `setOpen(open)`, off until the app's policy lists
 * `popover.setOpen`. Opening from a trigger hands over its payload, as a press does. Closing dismisses as Escape does: a
 * popover that is not dismissible, runs a Close action, or whose [onOpenChange] cancels, stays. A disabled trigger does
 * nothing. Changes report [PopupReason.Imperative] with `ChangeSource.Agent`.
 *
 * The root is no layout node: only the parts placed in your layout (trigger, input) take room there, so it takes no
 * `modifier` and has no slot.
 */
@Composable
public fun Popover(
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<PopoverReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    onPayloadChange: ((Any?, ChangeDetails<PopupReason>) -> Unit)? = null,
    modal: OverlayModal = OverlayModal.False,
    openOnHover: Boolean = false,
    delay: Duration? = null,
    closeDelay: Duration? = null,
    presentation: Presentation = Presentation.Popover,
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopoverReason>) -> Unit)? = null,
    animated: Boolean = false,
    controller: Controller<OverlayApi>? = null,
    content: @Composable PopoverScope.(PopoverState) -> Unit,
) {
    // Focus cannot leave a trapping popover (the page is inert or Tab wraps), so focus loss must not close it.
    val preset = androidx.compose.runtime.remember(modal) {
        if (modal == OverlayModal.False) popoverPreset else popoverPreset.copy(closesOnFocusOut = false)
    }
    val ctx = rememberOverlay(
        preset = preset,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        onOpenChangeComplete = onOpenChangeComplete,
        onPayloadChange = onPayloadChange,
        modal = modal == OverlayModal.True,
        openOnHover = openOnHover,
        delay = delay,
        closeDelay = closeDelay,
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
        presentation = presentation,
        controller = controller,
        animated = animated,
    )
    val scope = androidx.compose.runtime.remember(ctx, modal) { PopoverScope(ctx, modal) }
    scope.content(PopoverState(ctx.handle.open, modal, presentation, ctx.handle.payload))
}
