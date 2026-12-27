package com.mikepenz.uisdk.components.alertdialog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.mikepenz.uisdk.components.overlay.OverlayShortcut
import com.mikepenz.uisdk.components.overlay.OverlayShortcutState
import com.mikepenz.uisdk.components.overlay.OverlayTitle
import com.mikepenz.uisdk.components.overlay.OverlayTrigger
import com.mikepenz.uisdk.components.overlay.OverlayTriggerState
import com.mikepenz.uisdk.components.overlay.rememberOverlay
import com.mikepenz.uisdk.components.overlay.rememberOverlayController
import com.mikepenz.uisdk.compose.popup.PopupFinalFocus
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.PopupRole
import com.mikepenz.uisdk.core.popup.dialogPreset

/** Why an [AlertDialog] opened or closed (the dialog reasons; an outside press never closes it). */
public typealias AlertDialogReason = PopupReason

/** State of the [AlertDialog] root. */
public data class AlertDialogState(
    val open: Boolean,
    val payload: Any?,
    val pending: Boolean,
    val nested: Boolean,
    val nestedOpen: Boolean,
    val stack: Int,
)

/** Creates the controller handed to an [AlertDialog] (ui-sdk `createAlertDialogController`). */
@Composable
public fun rememberAlertDialogController(): Controller<OverlayApi> = rememberOverlayController()

/** State of the content of an alert dialog (see [OverlayContentState]). */
public typealias AlertDialogContentState = OverlayContentState

/**
 * Parts of an [AlertDialog]. Every element part takes `render` ([PartRender]) to draw its element yourself. The `render` of
 * `AlertDialogContent` draws the surface inside the content box, which stays the library's: it keeps the slot, the role and title,
 * the keys and the focus handling, so the `modifier` handed to `render` is empty.
 */
@UiPartScope
public class AlertDialogScope internal constructor(private val ctx: OverlayContext) {
    /** The controller of this alert dialog, the one a `controller` passed to the root is attached to. */
    public val api: OverlayApi get() = ctx.api

    /** `AlertDialogTrigger`: Enter/Space or a click opens it with focus on the first Close part. */
    @Composable
    public fun AlertDialogTrigger(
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
            ctx, "alert-dialog-trigger", modifier, disabled, focusableWhenDisabled, payload, id, shortcut,
            render = render, content = content,
        )
    }

    /** `AlertDialogBackdrop`: dims the page. Presses on it do nothing. */
    @Composable
    public fun AlertDialogBackdrop(
        modifier: Modifier = Modifier,
        render: PartRender<OverlayBackdropState>? = null,
        content: @Composable (OverlayBackdropState) -> Unit = {},
    ) {
        OverlayBackdrop(ctx, "alert-dialog-backdrop", modifier, render, content)
    }

    /**
     * `AlertDialogContent`: the dialog surface, role `alertdialog`. Opening focuses the first Close part (put Cancel
     * first); [initialFocus] overrides. [keepMounted] keeps the content composed but hidden while closed.
     */
    @Composable
    public fun AlertDialogContent(
        modifier: Modifier = Modifier,
        initialFocus: PopupInitialFocus? = null,
        finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
        keepMounted: Boolean = false,
        render: PartRender<AlertDialogContentState>? = null,
        content: @Composable (AlertDialogContentState) -> Unit,
    ) {
        OverlayContent(
            ctx, "alert-dialog-content", modifier,
            ContentOptions(
                sideOffset = 0.dp, alignOffset = 0.dp, collisionPadding = 0.dp, arrowPadding = 0.dp,
                initialFocus = initialFocus ?: PopupInitialFocus.Element(ctx.firstCloseRequester), finalFocus = finalFocus,
            ),
            role = UiRole.AlertDialog, trap = false, keepMounted = keepMounted, render = render, content = content,
        )
    }

    /** Your enter or exit animation finished (`AlertDialog(animated = true)`): after a close this removes the content. */
    public fun completeTransition() {
        ctx.handle.completeTransition()
    }

    /** `AlertDialogTitle`: names the dialog. */
    @Composable
    public fun AlertDialogTitle(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<Unit>? = null,
        content: @Composable (text: String) -> Unit = { PartText(it) },
    ) {
        OverlayTitle(ctx, "alert-dialog-title", modifier, text, render, content)
    }

    /** `AlertDialogDescription`: describes the dialog. */
    @Composable
    public fun AlertDialogDescription(
        modifier: Modifier = Modifier,
        text: String? = null,
        render: PartRender<Unit>? = null,
        content: @Composable (text: String) -> Unit = { PartText(it) },
    ) {
        OverlayDescription(ctx, "alert-dialog-description", modifier, text, render, content)
    }

    /** `AlertDialogClose`: one per answer; [value] is the return value (`"confirm"` for [com.mikepenz.uisdk.components.overlay.confirm]). */
    @Composable
    public fun AlertDialogClose(
        modifier: Modifier = Modifier,
        value: Any? = null,
        disabled: Boolean = false,
        onAction: (suspend (ChangeSource) -> Unit)? = null,
        render: PartRender<OverlayCloseState>? = null,
        content: @Composable (OverlayCloseState) -> Unit,
    ) {
        OverlayClose(ctx, "alert-dialog-close", modifier, value, onAction, disabled, true, render, content)
    }

    /** `AlertDialogShortcut`: renders the platform text of [shortcut]. */
    @Composable
    public fun AlertDialogShortcut(
        shortcut: String,
        modifier: Modifier = Modifier,
        render: PartRender<OverlayShortcutState>? = null,
        content: @Composable (OverlayShortcutState) -> Unit,
    ) {
        OverlayShortcut("alert-dialog-shortcut", modifier, shortcut, render, content)
    }
}

/**
 * ui-sdk `AlertDialog`: a dialog that interrupts and needs an answer. It is always modal, never closes on an outside
 * press, has no sheet presentation and focuses the first Close part when it opens (Cancel).
 * With [animated] the content stays after closing until `completeTransition()` is called.
 * Create it **inside** a `PopupHost`.
 * After a close, `details.returnValue` of [onOpenChange] is the value of the Close part or of `close(returnValue)`.
 * [onPayloadChange] hears a different payload before it applies (another trigger, or `open(payload)`);
 * `details.cancel()` keeps the previous one.
 *
 * For agents the trigger and the content declare the named action `setOpen(open)`, off until the app's policy lists
 * `alert-dialog.setOpen`. Closing dismisses as Escape does, so it never answers [com.mikepenz.uisdk.components.overlay.confirm] with `true`: a dialog that is
 * not dismissible, runs a Close action, or whose [onOpenChange] cancels, stays. Only a trigger opens it, and a disabled
 * one opens nothing. Changes report [PopupReason.Imperative] with `ChangeSource.Agent`.
 *
 * The root is no layout node: only the parts placed in your layout (trigger, input) take room there, so it takes no
 * `modifier` and has no slot.
 */
@Composable
public fun AlertDialog(
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<AlertDialogReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    onPayloadChange: ((Any?, ChangeDetails<PopupReason>) -> Unit)? = null,
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<AlertDialogReason>) -> Unit)? = null,
    pendingAnnouncement: String? = null,
    animated: Boolean = false,
    controller: Controller<OverlayApi>? = null,
    content: @Composable AlertDialogScope.(AlertDialogState) -> Unit,
) {
    val preset = remember { dialogPreset.copy(name = "alert-dialog", closesOnOutsidePress = false) }
    val ctx = rememberOverlay(
        preset = preset,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        onOpenChangeComplete = onOpenChangeComplete,
        onPayloadChange = onPayloadChange,
        modal = true,
        dismissible = dismissible,
        onDismissAttempt = onDismissAttempt,
        role = PopupRole.AlertDialog,
        pendingAnnouncement = pendingAnnouncement,
        controller = controller,
        animated = animated,
    )
    val scope = remember(ctx) { AlertDialogScope(ctx) }
    scope.content(AlertDialogState(ctx.handle.open, ctx.handle.payload, ctx.pending, ctx.parent != null, ctx.nestedOpen, ctx.stack))
}

/** The [AlertDialogScope.AlertDialogClose] value that answers [com.mikepenz.uisdk.components.overlay.confirm] with `true`. */
public const val CONFIRM_VALUE: String = "confirm"
