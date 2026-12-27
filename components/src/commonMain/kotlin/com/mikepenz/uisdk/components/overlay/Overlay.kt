package com.mikepenz.uisdk.components.overlay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.platform.Announcer
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.platform.Politeness
import com.mikepenz.uisdk.core.popup.AbortSignal
import com.mikepenz.uisdk.core.popup.PopupGroup
import com.mikepenz.uisdk.core.popup.PopupPreset
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.PopupResult
import com.mikepenz.uisdk.core.popup.PopupRole
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.PositionResult
import com.mikepenz.uisdk.core.position.Side
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration

/** How much of the page a popover or dialog takes over (ui-sdk `modal`: `false`, `"trap-focus"`, `true`). */
public enum class OverlayModal {
    /** The page stays usable and focus loss closes it. */
    False,

    /** Tab stays inside, the page still takes clicks and scrolls. */
    TrapFocus,

    /** Focus is trapped, the page is inert and an outside press only closes it. */
    True,
}

/** Semantics key carrying what `aria-describedby` points to: the text of the overlay's Description part. */
public val UiDescriptionKey: SemanticsPropertyKey<String> = SemanticsPropertyKey("UiSdkDescription")

/** Writes [UiDescriptionKey]. */
public var SemanticsPropertyReceiver.uiDescription: String by UiDescriptionKey

/** Delay (ms) before a pending Close action is announced (`pendingAnnouncement`). */
internal const val PENDING_ANNOUNCE_DELAY_MS: Long = 1000

/**
 * Imperative API of a popover, dialog, alert dialog, drawer, tooltip or hover card (ui-sdk `create*Controller`).
 * Hand a [Controller] to the root and call it from anywhere. Closing through it always succeeds, even while the
 * overlay is not dismissible or an action is running.
 */
@Stable
public class OverlayApi internal constructor(internal val ctx: OverlayContext) {
    internal val handle: PopupHandle get() = ctx.handle

    /** Whether it is open. Observable. */
    public val isOpen: Boolean get() = handle.open

    /** The payload it opened with. Observable. */
    public val payload: Any? get() = handle.payload

    /** Opens or closes it with [reason] (default `imperative`). Returns false when canceled or unchanged. */
    public fun setOpen(
        open: Boolean,
        reason: PopupReason = PopupReason.Imperative,
        payload: Any? = null,
        trigger: String? = null,
    ): Boolean = handle.setOpen(open, reason, ChangeSource.Programmatic, trigger, payload)

    /** Opens it with [payload] and returns a promise that resolves once with the reason and return value when it closes. */
    public fun open(
        payload: Any? = null,
        trigger: String? = null,
        anchor: Rect? = null,
        signal: AbortSignal? = null,
        reason: PopupReason = PopupReason.Imperative,
    ): Deferred<PopupResult> = handle.open(
        trigger, payload,
        anchor?.let { com.mikepenz.uisdk.core.geometry.Rect(it.left.toDouble(), it.top.toDouble(), it.right.toDouble(), it.bottom.toDouble()) },
        signal,
        reason,
    )

    /** Closes it handing [returnValue] to the promise [open] returned. */
    public fun close(returnValue: Any? = null, reason: PopupReason = PopupReason.Imperative): Boolean = handle.close(returnValue, reason)

    /** Opens it when closed, closes it when open. */
    public fun toggle(reason: PopupReason = PopupReason.Imperative): Boolean = handle.toggle(reason)

    /** Moves focus to the trigger that opened it. */
    public fun focus(): Boolean = handle.focusTrigger()

    /**
     * Your enter or exit animation finished (roots with `animated = true`): runs `onOpenChangeComplete` and, after a close,
     * removes the content.
     */
    public fun completeTransition() {
        handle.completeTransition()
    }
}

/** Creates the controller handed to a popover, dialog, alert dialog, drawer, tooltip or hover card. */
@Composable
public fun rememberOverlayController(): Controller<OverlayApi> = rememberController()

/**
 * What the content of an overlay exposes for styling (the `data-*` attributes and variables of the ui-sdk Content part).
 * [side] and [align] are where it ended up after flipping, [presentation] is `Sheet` when it shows as a bottom sheet.
 */
public data class OverlayContentState(
    /** `data-open` / `data-closed`. */
    val open: Boolean,
    /** Whether the page is inert while it is open. */
    val modal: Boolean,
    /** Whether another overlay of the same kind contains it. */
    val nested: Boolean,
    /** Whether a nested overlay is open (`data-nested-open`). */
    val nestedOpen: Boolean,
    /** How many overlays are open above it (`--dialog-stack`). */
    val stack: Int,
    /** The payload the trigger handed over. */
    val payload: Any?,
    /** `popover` or `sheet`. */
    val presentation: Presentation,
    /** `data-starting-style`. */
    val startingStyle: Boolean,
    /** `data-ending-style`. */
    val endingStyle: Boolean,
    /** `data-instant`: opened without its delay. */
    val instant: Boolean,
    /** A Close action is running (`data-pending`). */
    val pending: Boolean,
    /** The placement (side, align, anchor and available size, arrow offset), or null before the first placement. */
    val placement: PositionResult?,
    /**
     * `--transform-origin` as fractions of the content's size: the point facing the trigger, for
     * `graphicsLayer { transformOrigin = state.transformOrigin }` on a scale animation.
     */
    val transformOrigin: TransformOrigin = TransformOrigin.Center,
    /** `--drawer-progress` of a sheet: 0 closed to 1 fully shown, lower while it is swiped down. */
    val sheetProgress: Float = if (open) 1f else 0f,
    /** `data-dragging`: a sheet is being swiped. */
    val dragging: Boolean = false,
) {
    /** `data-closed`. */
    val closed: Boolean get() = !open

    /** The side it landed on (`data-side`), `Bottom` before placement. */
    val side: Side get() = placement?.side ?: Side.Bottom

    /** The alignment it landed on (`data-align`). */
    val align: Align get() = placement?.align ?: Align.Center
}

/**
 * Compose-side glue shared by every overlay root: the popup handle, the title/description/backdrop the parts register,
 * the nesting chain (`parent-close`, `nested`, `stack`) and the pending state of Close actions.
 */
@Stable
internal class OverlayContext(val parent: OverlayContext?) : SheetDragState {
    override lateinit var handle: PopupHandle

    /** The controller of this overlay, also handed to the scope of its parts. */
    val api: OverlayApi by lazy { OverlayApi(this) }

    /** Whether holding a finger on the trigger opens it (tooltips opt in). */
    var openOnLongPress: Boolean = false

    /**
     * Whether no agent action may open or close it: a disabled tooltip or hover card, or a suppressed `PopupHost`, where
     * a person changes no popup either.
     */
    var disabled by mutableStateOf(false)
    var title by mutableStateOf<String?>(null)
    var description by mutableStateOf<String?>(null)
    var backdrop by mutableStateOf<(@Composable () -> Unit)?>(null)
    var pending by mutableStateOf(false)
    var error by mutableStateOf<Throwable?>(null)
    var announcer: Announcer? = null
    var pendingAnnouncement: String? = null
    var scope: kotlinx.coroutines.CoroutineScope? = null
    val children = mutableStateListOf<OverlayContext>()

    /** How far (px) a sheet presentation is swiped down, its height when the swipe started and whether one is running. */
    override var sheetDrag by mutableDoubleStateOf(0.0)
    override var sheetHeight by mutableDoubleStateOf(0.0)
    override var sheetDragging by mutableStateOf(false)

    val sheetProgress: Float
        get() = when {
            !handle.open -> 0f
            sheetHeight <= 0.0 -> 1f
            else -> (1.0 - sheetDrag / sheetHeight).coerceIn(0.0, 1.0).toFloat()
        }
    private var firstClose: FocusRequester? = null
    private var firstCloseClaimed = false
    private var running: Job? = null

    /** The focus group wrapped around the content of a non-modal overlay, so focus can be sent into it from the trigger. */
    val contentRequester = FocusRequester()

    val depth: Int get() = if (parent == null) 0 else parent.depth + 1

    /** The Close part that comes first receives initial focus in an alert dialog (Cancel). */
    val firstCloseRequester: FocusRequester get() = firstClose ?: FocusRequester().also { firstClose = it }

    fun claimCloseRequester(): FocusRequester {
        if (!firstCloseClaimed) {
            firstCloseClaimed = true
            return firstCloseRequester
        }
        return FocusRequester()
    }

    fun releaseCloseRequester(requester: FocusRequester) {
        if (requester === firstClose) firstCloseClaimed = false
    }

    val nestedOpen: Boolean get() = children.any { it.handle.open }

    /** How many overlays are open anywhere below this one. */
    val stack: Int get() = children.sumOf { (if (it.handle.open) 1 else 0) + it.stack }

    fun contentState(): OverlayContentState = OverlayContentState(
        open = handle.open,
        modal = handle.modal,
        nested = parent != null,
        nestedOpen = nestedOpen,
        stack = stack,
        payload = handle.payload,
        presentation = if (handle.presentedAsSheet) Presentation.Sheet else Presentation.Popover,
        startingStyle = handle.startingStyle,
        endingStyle = handle.endingStyle,
        instant = handle.instant,
        pending = pending,
        placement = handle.placement,
        transformOrigin = handle.transformOrigin,
        sheetProgress = sheetProgress,
        dragging = sheetDragging,
    )

    /**
     * A Close part was pressed. Without an [action] it closes with `close-press`. With one, the overlay stays open
     * and pending while it runs, closes with `action` when it returns and records the error when it throws.
     */
    fun pressClose(value: Any?, source: ChangeSource, action: (suspend (ChangeSource) -> Unit)?) {
        if (pending) return
        error = null
        if (action == null) {
            handle.closePress(value, source)
            return
        }
        val launcher = scope ?: return
        pending = true
        running = launcher.launch {
            val announce = pendingAnnouncement
            val watcher = if (announce.isNullOrEmpty()) {
                null
            } else {
                launch {
                    delay(PENDING_ANNOUNCE_DELAY_MS)
                    announcer?.announce(announce, Politeness.Polite)
                }
            }
            try {
                action(source)
                watcher?.cancel()
                pending = false
                handle.close(value, PopupReason.Action)
            } catch (c: CancellationException) {
                watcher?.cancel()
                pending = false
                throw c
            } catch (t: Throwable) {
                watcher?.cancel()
                pending = false
                error = t
            }
        }
    }

    fun dispose() {
        running?.cancel()
        running = null
    }
}

internal val LocalOverlayContext: ProvidableCompositionLocal<OverlayContext?> = staticCompositionLocalOf { null }

/**
 * Creates the popup behind an overlay root with ui-sdk's options, a context that tracks nesting (a child closes with
 * `parent-close` when its parent closes) and attaches [controller].
 */
@Composable
internal fun rememberOverlay(
    preset: PopupPreset,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<PopupReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    onPayloadChange: ((Any?, ChangeDetails<PopupReason>) -> Unit)? = null,
    modal: Boolean? = null,
    modalProvider: (() -> Boolean)? = null,
    openOnHover: Boolean? = null,
    delay: Duration? = null,
    closeDelay: Duration? = null,
    dismissible: Boolean = true,
    onDismissAttempt: ((ChangeDetails<PopupReason>) -> Unit)? = null,
    presentation: Presentation = Presentation.Popover,
    disabled: Boolean = false,
    role: PopupRole? = null,
    group: PopupGroup? = null,
    pendingAnnouncement: String? = null,
    controller: Controller<OverlayApi>? = null,
    animated: Boolean = false,
): OverlayContext {
    val parent = LocalOverlayContext.current
    val ctx = remember { OverlayContext(parent) }
    val latestChange by rememberUpdatedState(onOpenChange)
    val handle = rememberPopup(
        preset = preset,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = { value, details ->
            latestChange?.invoke(value, details)
            if (!details.canceled && !value) {
                ctx.children.toList().forEach { it.handle.setOpen(false, PopupReason.ParentClose) }
            }
        },
        onOpenChangeComplete = onOpenChangeComplete,
        modal = modalProvider?.invoke() ?: modal,
        openOnHover = openOnHover,
        delay = delay,
        closeDelay = closeDelay,
        dismissible = dismissible && !ctx.pending,
        onDismissAttempt = onDismissAttempt,
        presentation = presentation,
        disabled = disabled,
        role = role,
        group = group,
        animated = animated,
    )
    ctx.handle = handle
    // Nothing of a hidden overlay is spoken.
    val hidden = com.mikepenz.uisdk.compose.layer.LocalLayerHost.current?.suppressed == true
    ctx.announcer = com.mikepenz.uisdk.compose.platform.LocalAnnouncer.current.takeUnless { hidden }
    ctx.disabled = disabled || hidden
    ctx.pendingAnnouncement = pendingAnnouncement
    ctx.scope = rememberCoroutineScope()
    val latestPayload by rememberUpdatedState(onPayloadChange)
    handle.options.onPayloadChange = { payload, details -> latestPayload?.invoke(payload, details) }
    DisposableEffect(ctx, parent) {
        parent?.children?.add(ctx)
        onDispose {
            parent?.children?.remove(ctx)
            ctx.dispose()
        }
    }
    controller?.AttachEffect(ctx.api)
    return ctx
}
