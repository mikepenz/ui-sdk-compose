package com.mikepenz.uisdk.components.dialog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.PartText
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.overlay.ContentOptions
import com.mikepenz.uisdk.components.overlay.OverlayApi
import com.mikepenz.uisdk.components.overlay.OverlayBackdrop
import com.mikepenz.uisdk.components.overlay.OverlayBackdropState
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
import com.mikepenz.uisdk.components.overlay.OverlayViewport
import com.mikepenz.uisdk.components.overlay.rememberOverlay
import com.mikepenz.uisdk.components.overlay.rememberOverlayController
import com.mikepenz.uisdk.compose.popup.PopupFinalFocus
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.core.popup.dialogPreset

/**
 * Why a [Dialog] opened or closed: `trigger-press`, `close-press`, `outside-press`, `escape-key`, `parent-close`, `back`,
 * `action`, `shortcut`, `swipe`, `imperative`.
 */
public typealias DialogReason = PopupReason

/** State of the [Dialog] root. */
public data class DialogState(
    val open: Boolean,
    val modal: OverlayModal,
    val presentation: Presentation,
    val payload: Any?,
    val pending: Boolean,
    val nested: Boolean,
    val nestedOpen: Boolean,
    val stack: Int,
)

/** Creates the controller handed to a [Dialog] (ui-sdk `createDialogController`). */
@Composable
public fun rememberDialogController(): Controller<OverlayApi> = rememberOverlayController()

/** State of the content of a dialog (see [OverlayContentState]). */
public typealias DialogContentState = OverlayContentState

/**
 * Parts of a [Dialog]. Every element part takes `render` ([PartRender]) to draw its element yourself. The `render` of
 * `DialogContent` draws the surface inside the content box, which stays the library's: it keeps the slot, the role and title,
 * the keys and the focus handling, so the `modifier` handed to `render` is empty.
 */
@UiPartScope
public class DialogScope internal constructor(private val ctx: OverlayContext, private val modal: OverlayModal) {
    /** The controller of this dialog, the one a `controller` passed to the root is attached to. */
    public val api: OverlayApi get() = ctx.api

    /** `DialogTrigger`: Enter/Space or a click opens it; [shortcut] (`"mod+k"`) toggles it while focus is on the trigger and, inside a `ShortcutHost`, from anywhere (`globalShortcuts`). */
    @Composable
    public fun DialogTrigger(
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
            ctx, "dialog-trigger", modifier, disabled, focusableWhenDisabled, payload, id, shortcut,
            render = render, content = content,
        )
    }

    /** `DialogBackdrop`: the dim layer behind a dialog. A press on it is an outside press. Draws nothing itself. */
    @Composable
    public fun DialogBackdrop(
        modifier: Modifier = Modifier,
        render: PartRender<OverlayBackdropState>? = null,
        content: @Composable (OverlayBackdropState) -> Unit = {},
    ) {
        OverlayBackdrop(ctx, "dialog-backdrop", modifier, render, content)
    }

    /**
     * `DialogContent`: the panel, centered in the host. Opening moves focus to the first focusable element ([initialFocus]
     * overrides); closing hands it back to the trigger ([finalFocus] overrides). Semantics: dialog role, `paneTitle` from
     * the Title part, `uiDescription` from the Description part, modal flag. [keepMounted] keeps the content composed but
     * hidden while closed, so its state survives between openings. Like every popup content it stacks its children in a
     * `Column`; `render` lays them out in an element of the app.
     */
    @Composable
    public fun DialogContent(
        modifier: Modifier = Modifier,
        initialFocus: PopupInitialFocus = PopupInitialFocus.Auto,
        finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
        keepMounted: Boolean = false,
        render: PartRender<DialogContentState>? = null,
        content: @Composable (DialogContentState) -> Unit,
    ) {
        OverlayContent(
            ctx, "dialog-content", modifier,
            ContentOptions(sideOffset = 0.dp, alignOffset = 0.dp, collisionPadding = 0.dp, arrowPadding = 0.dp, initialFocus = initialFocus, finalFocus = finalFocus),
            role = UiRole.Dialog, trap = modal == OverlayModal.TrapFocus, keepMounted = keepMounted, render = render, content = content,
        )
    }

    /**
     * `DialogViewport`: a full size box around the `DialogContent` composed in [content]. [modifier] can make it scroll
     * (`Modifier.verticalScroll`) so a tall dialog stays reachable; [contentAlignment] places the dialog in it (a sheet
     * sits at the bottom). A press beside the dialog is still an outside press.
     */
    @Composable
    public fun DialogViewport(
        modifier: Modifier = Modifier,
        contentAlignment: Alignment = Alignment.Center,
        render: PartRender<Unit>? = null,
        content: @Composable () -> Unit,
    ) {
        OverlayViewport(ctx, "dialog-viewport", modifier, contentAlignment, render, content)
    }

    /** Your enter or exit animation finished (`Dialog(animated = true)`): after a close this removes the content. */
    public fun completeTransition() {
        ctx.handle.completeTransition()
    }

    /** `DialogTitle`: names the dialog ([text] becomes the pane title). */
    @Composable
    public fun DialogTitle(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<Unit>? = null,
        content: @Composable (text: String) -> Unit = { PartText(it) },
    ) {
        OverlayTitle(ctx, "dialog-title", modifier, text, render, content)
    }

    /** `DialogDescription`: describes the dialog ([text] is exposed as `uiDescription`). */
    @Composable
    public fun DialogDescription(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<Unit>? = null,
        content: @Composable (text: String) -> Unit = { PartText(it) },
    ) {
        OverlayDescription(ctx, "dialog-description", modifier, text, render, content)
    }

    /**
     * `DialogClose`: closes with `close-press` and hands [value] to a pending `open()` promise. With an [onAction] the
     * dialog stays open and pending while it runs, then closes with `action`; if it throws the error is kept in the state.
     */
    @Composable
    public fun DialogClose(
        modifier: Modifier = Modifier,
        value: Any? = null,
        disabled: Boolean = false,
        onAction: (suspend (ChangeSource) -> Unit)? = null,
        render: PartRender<OverlayCloseState>? = null,
        content: @Composable (OverlayCloseState) -> Unit,
    ) {
        OverlayClose(ctx, "dialog-close", modifier, value, onAction, disabled, false, render, content)
    }

    /** `DialogShortcut`: renders the platform text of [shortcut]. */
    @Composable
    public fun DialogShortcut(
        shortcut: String,
        modifier: Modifier = Modifier,
        render: PartRender<OverlayShortcutState>? = null,
        content: @Composable (OverlayShortcutState) -> Unit,
    ) {
        OverlayShortcut("dialog-shortcut", modifier, shortcut, render, content)
    }
}

/**
 * ui-sdk `Dialog`: a modal task that holds focus. [modal] (default [OverlayModal.True]) makes the page inert; Tab stays
 * inside; Escape closes the topmost dialog and returns focus to the trigger. [closeOnOutsidePress] lets a press outside
 * close it; [dismissible] = false refuses Escape and outside presses ([onDismissAttempt] hears them) while Close parts and
 * the controller still close it. Nested dialogs close with `parent-close` when their parent closes.
 * [pendingAnnouncement] is announced when a Close action runs longer than a second.
 * With [animated] the content stays after closing (`data-ending-style`) until `completeTransition()` is called, and
 * [onOpenChangeComplete] waits for it in both directions. A sheet [presentation] can be swiped down to close (`swipe`).
 * Create it **inside** a `PopupHost`.
 * After a close, `details.returnValue` of [onOpenChange] is the value of the Close part or of `close(returnValue)`.
 * [onPayloadChange] hears a different payload before it applies (another trigger, or `open(payload)`);
 * `details.cancel()` keeps the previous one.
 *
 * For agents the trigger and the content declare the named action `setOpen(open)`, off until the app's policy lists
 * `dialog.setOpen`. Closing dismisses as Escape does: a dialog that is not dismissible, runs a Close action, or whose
 * [onOpenChange] cancels, stays. Only a trigger opens it, and a disabled one opens nothing. Changes report
 * [PopupReason.Imperative] with `ChangeSource.Agent`.
 *
 * The root is no layout node: only the parts placed in your layout (trigger, input) take room there, so it takes no
 * `modifier` and has no slot.
 */
@Composable
public fun Dialog(
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<DialogReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    onPayloadChange: ((Any?, ChangeDetails<PopupReason>) -> Unit)? = null,
    modal: OverlayModal = OverlayModal.True,
    closeOnOutsidePress: Boolean = true,
    presentation: Presentation = Presentation.Popover,
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<DialogReason>) -> Unit)? = null,
    pendingAnnouncement: String? = null,
    animated: Boolean = false,
    controller: Controller<OverlayApi>? = null,
    content: @Composable DialogScope.(DialogState) -> Unit,
) {
    val preset = remember(closeOnOutsidePress) { dialogPreset.copy(closesOnOutsidePress = closeOnOutsidePress) }
    val ctx = rememberOverlay(
        preset = preset,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        onOpenChangeComplete = onOpenChangeComplete,
        onPayloadChange = onPayloadChange,
        modal = modal == OverlayModal.True,
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
        presentation = presentation,
        pendingAnnouncement = pendingAnnouncement,
        controller = controller,
        animated = animated,
    )
    val scope = remember(ctx, modal) { DialogScope(ctx, modal) }
    scope.content(
        DialogState(
            ctx.handle.open, modal, presentation, ctx.handle.payload, ctx.pending,
            ctx.parent != null, ctx.nestedOpen, ctx.stack,
        ),
    )
}
