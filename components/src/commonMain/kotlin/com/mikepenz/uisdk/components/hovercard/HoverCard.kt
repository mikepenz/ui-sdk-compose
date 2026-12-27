package com.mikepenz.uisdk.components.hovercard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.overlay.ContentOptions
import com.mikepenz.uisdk.components.overlay.OverlayApi
import com.mikepenz.uisdk.components.overlay.OverlayArrow
import com.mikepenz.uisdk.components.overlay.OverlayArrowState
import com.mikepenz.uisdk.components.overlay.OverlayContent
import com.mikepenz.uisdk.components.overlay.OverlayContentState
import com.mikepenz.uisdk.components.overlay.OverlayContext
import com.mikepenz.uisdk.components.overlay.OverlayTrigger
import com.mikepenz.uisdk.components.overlay.OverlayTriggerState
import com.mikepenz.uisdk.components.overlay.rememberOverlay
import com.mikepenz.uisdk.components.overlay.rememberOverlayController
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.compose.popup.PopupFinalFocus
import com.mikepenz.uisdk.compose.popup.PopupInitialFocus
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.hoverCardPreset
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Why a [HoverCard] opened or closed: `trigger-hover`, `trigger-focus`, `trigger-press`, `focus-out`, `escape-key`, `outside-press`, `window-blur`, `imperative`... */
public typealias HoverCardReason = PopupReason

/** State of the [HoverCard] root. */
public data class HoverCardState(val open: Boolean, val payload: Any?)

/** Creates the controller handed to a [HoverCard] (ui-sdk `createHoverCardController`). */
@Composable
public fun rememberHoverCardController(): Controller<OverlayApi> = rememberOverlayController()

/** State of the content of a hover card (see [OverlayContentState]). */
public typealias HoverCardContentState = OverlayContentState

/**
 * Parts of a [HoverCard]. Every element part takes `render` ([PartRender]) to draw its element yourself. The `render` of
 * `HoverCardContent` draws the surface inside the content box, which stays the library's: it keeps the slot, the role and title,
 * the keys and the focus handling, so the `modifier` handed to `render` is empty.
 */
@UiPartScope
public class HoverCardScope internal constructor(private val ctx: OverlayContext) {
    /** The controller of this hover card, the one a `controller` passed to the root is attached to. */
    public val api: OverlayApi get() = ctx.api

    /**
     * `HoverCardTrigger`: a link. Resting the pointer on it opens the card after the delay, keyboard focus opens it too
     * (a click that merely focuses it does not) and touch never does. A press follows the link: [onClick] runs, else [href]
     * is opened through the `UriHandler`.
     */
    @Composable
    public fun HoverCardTrigger(
        modifier: Modifier = Modifier,
        id: String = "trigger",
        href: String? = null,
        payload: Any? = null,
        onClick: (() -> Unit)? = null,
        render: PartRender<OverlayTriggerState>? = null,
        content: @Composable (OverlayTriggerState) -> Unit,
    ) {
        val uriHandler = LocalUriHandler.current
        OverlayTrigger(
            ctx, "hover-card-trigger", modifier, disabled = false, focusableWhenDisabled = false, payload = payload, id = id,
            shortcut = null, extra = Modifier.semantics { role = Role.Button },
            onPress = {
                if (onClick != null) onClick() else if (href != null) uriHandler.openUri(href)
            },
            tabIntoContent = true,
            render = render,
            content = content,
        )
    }

    /**
     * `HoverCardContent`: the preview, below its trigger by default. The pointer may cross the gap to it without closing it.
     * [keepMounted] keeps the content composed but hidden while closed, so its state survives between openings.
     */
    @Composable
    public fun HoverCardContent(
        modifier: Modifier = Modifier,
        side: Side? = null,
        align: Align? = null,
        sideOffset: Dp = 4.dp,
        alignOffset: Dp = 0.dp,
        collisionPadding: Dp = 8.dp,
        arrowSize: DpSize? = null,
        arrowPadding: Dp = 6.dp,
        anchor: PopupAnchor = PopupAnchor.Trigger,
        initialFocus: PopupInitialFocus = PopupInitialFocus.None,
        finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
        keepMounted: Boolean = false,
        render: PartRender<HoverCardContentState>? = null,
        content: @Composable (HoverCardContentState) -> Unit,
    ) {
        OverlayContent(
            ctx, "hover-card-content", modifier,
            ContentOptions(anchor, side, align, sideOffset, alignOffset, collisionPadding, arrowSize, arrowPadding, initialFocus, finalFocus),
            role = null, trap = false, bridge = true, keepMounted = keepMounted, render = render, content = content,
        )
    }

    /** Your enter or exit animation finished (`HoverCard(animated = true)`): after a close this removes the content. */
    public fun completeTransition() {
        ctx.handle.completeTransition()
    }

    /** `HoverCardArrow`: exposes where the card landed so a design system can draw its arrow. */
    @Composable
    public fun HoverCardArrow(
        modifier: Modifier = Modifier,
        render: PartRender<OverlayArrowState>? = null,
        content: @Composable (OverlayArrowState) -> Unit = {},
    ) {
        OverlayArrow(ctx, "hover-card-arrow", modifier, render, content)
    }
}

/**
 * ui-sdk `HoverCard`: a preview of a link's target. It opens after [delay] (600 ms) of hover or keyboard focus and closes
 * [closeDelay] (300 ms) after the pointer left both link and card; Escape closes it and returns focus to the link; Tab
 * moves into it. [disabled] leaves a plain link. With [animated] the content stays after closing until
 * `completeTransition()` is called. Create it **inside** a `PopupHost`.
 * [onPayloadChange] hears a different payload before it applies (another trigger, or `open(payload)`);
 * `details.cancel()` keeps the previous one.
 *
 * For agents the trigger and the content declare the named action `setOpen(open)`, off until the app's policy lists
 * `hover-card.setOpen`. Opening shows the card and follows no link; a [disabled] card does neither. Changes report
 * [PopupReason.Imperative] with `ChangeSource.Agent`.
 *
 * The root is no layout node: only the parts placed in your layout (trigger, input) take room there, so it takes no
 * `modifier` and has no slot.
 */
@Composable
public fun HoverCard(
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<HoverCardReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    onPayloadChange: ((Any?, ChangeDetails<PopupReason>) -> Unit)? = null,
    delay: Duration = 600.milliseconds,
    closeDelay: Duration = 300.milliseconds,
    animated: Boolean = false,
    disabled: Boolean = false,
    controller: Controller<OverlayApi>? = null,
    content: @Composable HoverCardScope.(HoverCardState) -> Unit,
) {
    val ctx = rememberOverlay(
        preset = hoverCardPreset,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        onOpenChangeComplete = onOpenChangeComplete,
        onPayloadChange = onPayloadChange,
        delay = delay,
        closeDelay = closeDelay,
        disabled = disabled,
        controller = controller,
        animated = animated,
    )
    val scope = remember(ctx) { HoverCardScope(ctx) }
    scope.content(HoverCardState(ctx.handle.open, ctx.handle.payload))
}
