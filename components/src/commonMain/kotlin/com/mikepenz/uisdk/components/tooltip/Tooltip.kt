package com.mikepenz.uisdk.components.tooltip

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.LocalOfferedName
import com.mikepenz.uisdk.components.common.OfferedName
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.overlay.ContentOptions
import com.mikepenz.uisdk.components.overlay.OverlayApi
import com.mikepenz.uisdk.components.overlay.OverlayArrow
import com.mikepenz.uisdk.components.overlay.OverlayArrowState
import com.mikepenz.uisdk.components.overlay.OverlayContent
import com.mikepenz.uisdk.components.overlay.OverlayContentState
import com.mikepenz.uisdk.components.overlay.OverlayContext
import com.mikepenz.uisdk.components.overlay.OverlayShortcut
import com.mikepenz.uisdk.components.overlay.OverlayShortcutState
import com.mikepenz.uisdk.components.overlay.OverlayTrigger
import com.mikepenz.uisdk.components.overlay.OverlayTriggerState
import com.mikepenz.uisdk.components.overlay.rememberOverlay
import com.mikepenz.uisdk.components.overlay.rememberOverlayController
import com.mikepenz.uisdk.compose.keys.isPressKey
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.gesture.CoroutineScheduler
import com.mikepenz.uisdk.core.popup.PopupGroup
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.tooltipPreset
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlinx.coroutines.CoroutineScope
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Why a [Tooltip] opened or closed: `trigger-hover`, `trigger-focus`, `trigger-press`, `focus-out`, `escape-key`, `outside-press`, `window-blur`, `imperative`... */
public typealias TooltipReason = PopupReason

/** How a tooltip relates to its trigger for assistive technology. */
public enum class TooltipType {
    /** The tooltip names the trigger (an icon-only button): its text becomes the trigger's `contentDescription`. */
    Label,

    /**
     * The tooltip describes the trigger, which keeps its name: its text is exposed as `uiDescription` of the trigger and,
     * for screen readers, as an element of its own inside it.
     */
    Description,
}

/** State of the [Tooltip] root. */
public data class TooltipState(val open: Boolean, val instant: Boolean, val payload: Any?)

/** Creates the controller handed to a [Tooltip] (ui-sdk `createTooltipController`). */
@Composable
public fun rememberTooltipController(): Controller<OverlayApi> = rememberOverlayController()

/** State of the content of a tooltip (see [OverlayContentState]; `instant` is `data-instant`). */
public typealias TooltipContentState = OverlayContentState

private val LocalTooltipGroup: ProvidableCompositionLocal<PopupGroup?> = staticCompositionLocalOf { null }

private object NoHostKey

private class GroupEntry(val group: PopupGroup, var users: Int)

private object TooltipGroups {
    private val entries = HashMap<Any, GroupEntry>()

    fun acquire(key: Any, skipDelay: Duration): PopupGroup {
        val entry = entries.getOrPut(key) {
            GroupEntry(PopupGroup(CoroutineScheduler(CoroutineScope(EmptyCoroutineContext)), skipDelay), 0)
        }
        entry.users++
        return entry.group
    }

    fun release(key: Any) {
        val entry = entries[key] ?: return
        entry.users--
        if (entry.users <= 0) entries.remove(key)
    }
}

/**
 * Groups the tooltips below it with their own [skipDelay] window (ui-sdk: opening within 400 ms of another closing
 * skips the delay). Tooltips without a provider already group per `PopupHost` with the default window.
 */
@Composable
public fun TooltipProvider(skipDelay: Duration = DEFAULT_SKIP_DELAY, content: @Composable () -> Unit) {
    val group = remember(skipDelay) {
        PopupGroup(CoroutineScheduler(CoroutineScope(EmptyCoroutineContext)), skipDelay)
    }
    CompositionLocalProvider(LocalTooltipGroup provides group, content = content)
}

/** The default window (ms) after a tooltip closed in which the next one opens without a delay. */
public val DEFAULT_SKIP_DELAY: Duration = 400.milliseconds

@Composable
private fun rememberTooltipGroup(): PopupGroup {
    LocalTooltipGroup.current?.let { return it }
    val key: Any = LocalLayerHost.current?.stack ?: NoHostKey
    val group = remember(key) { TooltipGroups.acquire(key, DEFAULT_SKIP_DELAY) }
    DisposableEffect(key) { onDispose { TooltipGroups.release(key) } }
    return group
}

/**
 * Parts of a [Tooltip]. Every element part takes `render` ([PartRender]) to draw its element yourself. The `render` of
 * `TooltipContent` draws the surface inside the content box, which stays the library's: it keeps the slot, the role and title,
 * the keys and the focus handling, so the `modifier` handed to `render` is empty.
 */
@UiPartScope
public class TooltipScope internal constructor(
    private val ctx: OverlayContext,
    private val text: String?,
    private val type: TooltipType?,
    private val shortcut: String?,
    private val closeOnPress: Boolean,
) {
    /** The controller of this tooltip, the one a `controller` passed to the root is attached to. */
    public val api: OverlayApi get() = ctx.api

    /**
     * `TooltipTrigger`: opens on hover after the delay and at once on keyboard focus; press (also Enter/Space) closes it
     * unless `closeOnPress` is off. Set [focusable] to `false` when it wraps something that is already focusable. A
     * `Label` tooltip then names the first ui-sdk control inside (a button, toggle, switch, checkbox, or the trigger of
     * a popover, dialog or menu); give any other element its `contentDescription` yourself. With a [render], the
     * `content` it is handed also emits the description of a `Description` tooltip, as an element of no size.
     */
    @Composable
    public fun TooltipTrigger(
        modifier: Modifier = Modifier,
        id: String = "trigger",
        payload: Any? = null,
        focusable: Boolean = true,
        render: PartRender<OverlayTriggerState>? = null,
        content: @Composable (OverlayTriggerState) -> Unit,
    ) {
        val handle = ctx.handle
        // Known once the trigger is measured.
        val showsText = remember { mutableStateOf(false) }
        // Wrapping a focusable control, the label has to be on that control: it is offered to the one inside.
        val offered = remember { OfferedName() }
        val resolved = tooltipType(type, showsText.value)
        offered.name = text?.takeIf { !focusable && resolved == TooltipType.Label }
        // A trigger a press opens is a control itself and keeps its name whatever is inside.
        val givenUp = offered.takeIf { !handle.preset.opensOnPress }
        val semanticsModifier = if (text != null) Modifier.tooltipText(text, type, showsText, givenUp) else Modifier
        val spoken = text?.takeIf { resolved == TooltipType.Description }
        val keys = Modifier.onPreviewKeyEvent { event ->
            val press = event.isPressKey
            if (press && event.type == KeyEventType.KeyDown && closeOnPress && handle.open) {
                handle.triggerPressFromKeyboard(id)
            }
            false
        }
        OverlayTrigger(
            ctx, "tooltip-trigger", modifier, disabled = false, focusableWhenDisabled = false, payload = payload, id = id,
            shortcut = null, extra = semanticsModifier.then(keys), wrapsFocusable = !focusable, description = spoken,
            render = render,
            content = if (focusable) {
                content
            } else {
                { state -> CompositionLocalProvider(LocalOfferedName provides offered) { content(state) } }
            },
        )
    }

    /** `TooltipContent`: the label, above its trigger by default and flipping when there is no room. Plain text, never focused. */
    @Composable
    public fun TooltipContent(
        modifier: Modifier = Modifier,
        side: Side? = null,
        align: Align? = null,
        sideOffset: Dp = 4.dp,
        alignOffset: Dp = 0.dp,
        collisionPadding: Dp = 8.dp,
        arrowSize: DpSize? = null,
        arrowPadding: Dp = 6.dp,
        anchor: PopupAnchor = PopupAnchor.Trigger,
        render: PartRender<TooltipContentState>? = null,
        content: @Composable (TooltipContentState) -> Unit,
    ) {
        OverlayContent(
            ctx, "tooltip-content", modifier,
            ContentOptions(anchor, side, align, sideOffset, alignOffset, collisionPadding, arrowSize, arrowPadding),
            role = null, trap = false, render = render, content = content,
        )
    }

    /** Your enter or exit animation finished (`Tooltip(animated = true)`): after a close this removes the content. */
    public fun completeTransition() {
        ctx.handle.completeTransition()
    }

    /** `TooltipArrow`: exposes where the tooltip landed so a design system can draw its arrow. */
    @Composable
    public fun TooltipArrow(
        modifier: Modifier = Modifier,
        render: PartRender<OverlayArrowState>? = null,
        content: @Composable (OverlayArrowState) -> Unit = {},
    ) {
        OverlayArrow(ctx, "tooltip-arrow", modifier, render, content)
    }

    /** `TooltipShortcut`: the platform text of the `shortcut` hint given to the root (or [shortcut] here). */
    @Composable
    public fun TooltipShortcut(
        modifier: Modifier = Modifier,
        shortcut: String? = null,
        render: PartRender<OverlayShortcutState>? = null,
        content: @Composable (OverlayShortcutState) -> Unit,
    ) {
        val spec = shortcut ?: this.shortcut ?: return
        OverlayShortcut("tooltip-shortcut", modifier, spec, render, content)
    }
}

private fun com.mikepenz.uisdk.compose.popup.PopupHandle.triggerPressFromKeyboard(id: String) {
    // A press closes a tooltip whose preset closes on trigger press; this only reports through core.
    setOpen(false, PopupReason.TriggerPress, ChangeSource.Keyboard)
    @Suppress("UNUSED_EXPRESSION")
    id
}

/**
 * ui-sdk `Tooltip`: a short plain-text label on hover or keyboard focus. Hover opens after [delay] (600 ms), focus opens
 * at once and closing follows [closeDelay]. [text] is the label the trigger is named ([TooltipType.Label]) or described
 * ([TooltipType.Description]) by. Without a [type] it names a trigger that shows no text (an icon-only button) and
 * describes any other. Only visible text is seen: give [TooltipType.Description] to a trigger whose icon has a
 * `contentDescription` of its own, and [TooltipType.Label] to one whose icon is drawn as a text glyph. [toggleable] lets a press open and close it (touch too); [closeOnPress] = false keeps it
 * open when the trigger is pressed; [disabled] stops it opening. [shortcut] is only displayed by `TooltipShortcut`.
 * Tooltips of one `PopupHost` open instantly right after a sibling closed ([TooltipProvider] tunes the window).
 * With [animated] the content stays after closing until `completeTransition()` is called.
 * Touch screens have no hover, so a finger never opens a plain tooltip (as in ui-sdk). [openOnLongPress] opts in to
 * opening it by holding a finger or pen on the trigger; lifting it then does not click what the trigger wraps, and the
 * tooltip stays until Escape, Back or a press elsewhere.
 * Create it **inside** a `PopupHost`.
 * [onPayloadChange] hears a different payload before it applies (another trigger, or `open(payload)`);
 * `details.cancel()` keeps the previous one.
 *
 * For agents the trigger and the content declare the named action `setOpen(open)`, off until the app's policy lists
 * `tooltip.setOpen`; the trigger then has a line of its own, also around a control, so leave `agentLabel` off a trigger
 * that would then be named like what it wraps. A [disabled] tooltip does neither. Changes report
 * [PopupReason.Imperative] with `ChangeSource.Agent`.
 *
 * The root is no layout node: only the parts placed in your layout (trigger, input) take room there, so it takes no
 * `modifier` and has no slot.
 */
@Composable
public fun Tooltip(
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<TooltipReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    onPayloadChange: ((Any?, ChangeDetails<PopupReason>) -> Unit)? = null,
    delay: Duration = 600.milliseconds,
    closeDelay: Duration = Duration.ZERO,
    toggleable: Boolean = false,
    closeOnPress: Boolean = true,
    type: TooltipType? = null,
    text: String? = null,
    shortcut: String? = null,
    animated: Boolean = false,
    openOnLongPress: Boolean = false,
    disabled: Boolean = false,
    controller: Controller<OverlayApi>? = null,
    content: @Composable TooltipScope.(TooltipState) -> Unit,
) {
    val preset = remember(toggleable, closeOnPress) {
        tooltipPreset.copy(opensOnPress = toggleable, closesOnTriggerPress = closeOnPress || toggleable)
    }
    val group = rememberTooltipGroup()
    val ctx = rememberOverlay(
        preset = preset,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = onOpenChange,
        onOpenChangeComplete = onOpenChangeComplete,
        onPayloadChange = onPayloadChange,
        delay = delay,
        closeDelay = closeDelay,
        disabled = disabled,
        group = group,
        controller = controller,
        animated = animated,
    )
    ctx.openOnLongPress = openOnLongPress
    val scope = remember(ctx, text, type, shortcut, closeOnPress) { TooltipScope(ctx, text, type, shortcut, closeOnPress) }
    scope.content(TooltipState(ctx.handle.open, ctx.handle.instant, ctx.handle.payload))
}
