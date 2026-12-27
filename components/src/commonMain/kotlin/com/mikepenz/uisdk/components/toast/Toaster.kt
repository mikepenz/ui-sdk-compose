package com.mikepenz.uisdk.components.toast

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.gesture.CoroutineScheduler
import com.mikepenz.uisdk.core.gesture.ScheduledTask
import com.mikepenz.uisdk.core.gesture.Scheduler
import com.mikepenz.uisdk.core.layer.ChangeReason
import com.mikepenz.uisdk.core.platform.Politeness
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The kind of a toast (`data-type`). A loading toast stays until it is updated or dismissed. */
public enum class ToastType { Default, Success, Info, Warning, Error, Loading }

/** How urgently a toast is announced: `Polite` waits for a pause, `Assertive` interrupts. */
public enum class ToastPriority { Polite, Assertive }

/** Why a toast was dismissed (ui-sdk toast reasons). */
public enum class ToastReason(override val id: String) : ChangeReason {
    /** Its duration elapsed. */
    Timeout("timeout"),

    /** A Close part was pressed. */
    ClosePress("close-press"),

    /** A swipe dismissed it. */
    Swipe("swipe"),

    /** Escape dismissed the focused toast. */
    EscapeKey("escape-key"),

    /** Its action finished (the action's `dismiss` option). */
    Action("action"),

    /** Code dismissed it (`dismiss()`). */
    Imperative("imperative"),
}

/** A toast's action button. [onAction] may suspend: the button is pending meanwhile and the toast stays; [href] makes it a link. */
public class ToastActionSpec(
    public val label: String,
    public val onAction: (suspend () -> Unit)? = null,
    public val href: String? = null,
    /** Whether finishing the action dismisses the toast (reason `action`). */
    public val dismiss: Boolean = true,
)

/** A toast's cancel button; [onAction] runs before the toast closes (and may suspend). */
public class ToastCancelSpec(public val label: String, public val onAction: (suspend () -> Unit)? = null)

/** What a toast shows and how long it stays. Every field but [title] and [description] has a ui-sdk default. */
public class ToastOptions(
    public val title: String? = null,
    public val description: String? = null,
    /** Reuses a toast: one with this id that is still showing is updated instead of duplicated. */
    public val id: String? = null,
    public val type: ToastType = ToastType.Default,
    /** How long it stays; [Duration.INFINITE] until dismissed. Defaults to the toaster's duration (5 s). */
    public val duration: Duration? = null,
    /** How it is announced; errors are assertive and everything else polite by default. */
    public val priority: ToastPriority? = null,
    public val action: ToastActionSpec? = null,
    public val cancel: ToastCancelSpec? = null,
    /** Whether swipe and Escape may dismiss it. Close parts, timers and `dismiss()` always can. */
    public val dismissible: Boolean = true,
    /** Anything for custom rendering. */
    public val data: Any? = null,
    /** Hears the dismissal before it applies; `details.cancel()` keeps the toast (a canceled timeout restarts its countdown). */
    public val onDismiss: ((ChangeDetails<ToastReason>) -> Unit)? = null,
)

/** The fields [Toaster.update] changes; `null` leaves a field as it is. */
public class ToastPatch(
    public val title: String? = null,
    public val description: String? = null,
    public val type: ToastType? = null,
    public val duration: Duration? = null,
    public val priority: ToastPriority? = null,
    public val action: ToastActionSpec? = null,
    public val cancel: ToastCancelSpec? = null,
    public val dismissible: Boolean? = null,
    public val data: Any? = null,
    public val onDismiss: ((ChangeDetails<ToastReason>) -> Unit)? = null,
)

/** An immutable snapshot of a toast in the queue. */
public data class ToastItem(
    val id: String,
    val title: String?,
    val description: String?,
    val type: ToastType,
    val duration: Duration,
    val priority: ToastPriority,
    val action: ToastActionSpec?,
    val cancel: ToastCancelSpec?,
    val dismissible: Boolean,
    val data: Any?,
) {
    /** Whether it stays until dismissed. */
    val persistent: Boolean get() = !duration.isFinite() || type == ToastType.Loading
}

/** A message for [Toaster.promise]: plain text or full options. */
public sealed interface ToastMessage {
    /** Just a title. */
    public data class Text(val title: String, val description: String? = null) : ToastMessage

    /** Full options (its `type` is replaced by the promise's phase). */
    public data class Options(val options: ToastOptions) : ToastMessage
}

/** An announcement a toast asked for; drained by the region and spoken through the live regions. */
public data class ToastAnnouncement(val text: String, val politeness: Politeness)

/** The progress of an action or close button of a toast. */
public data class ToastButtonState(val pending: Boolean, val error: Throwable?)

/**
 * The queue behind ui-sdk's toast (`createToaster`): which toasts exist (newest first), which of them are visible
 * ([maxVisible] -- the rest wait and their timers do not run), the pausing of timers, dismissal with reasons, pending
 * actions and the announcements. Reading its properties in composition observes them.
 *
 * Construct it anywhere, a ViewModel included, and call it on the main thread. Without a [scheduler] and [scope] of its
 * own it takes both from the [ToastRegion] that shows it: toasts wait, unexpired, and [promise] work starts once one is
 * there. Started work is not canceled when the region leaves. Pass a manual [scheduler] to be deterministic in tests.
 * Most apps use the shared [toaster] through [toast].
 *
 * To draw your own region instead of [ToastRegion]: lay out [visible], report [setPointerInside], [setFocusInside],
 * [setWindowActive] and [setSwiping], run its buttons and swipes through [pressAction], [pressClose] and [swipeDismiss]
 * ([resolveToastSwipe]), announce [drainAnnouncements] and give it your clock with [attach].
 */
@Stable
public class Toaster(
    /** The duration of toasts that do not set one. */
    public val defaultDuration: Duration = 5.seconds,
    /** How long a dismissed toast stays as [leaving] before it is removed (for an exit animation). */
    public val exitDuration: Duration = Duration.ZERO,
    private val scheduler: Scheduler? = null,
    private val scope: CoroutineScope? = null,
) {
    private var clock: Scheduler? = scheduler
    private val hosts = ArrayList<CoroutineScope>()
    private var hostDispatcher: CoroutineContext? = null
    private val waiting = ArrayList<suspend () -> Unit>()

    private class Entry(var item: ToastItem, var onDismiss: ((ChangeDetails<ToastReason>) -> Unit)?, var sequence: Long) {
        var remaining: Long = 0
        var task: ScheduledTask? = null
        var swiping = false
        var swipeDirection: ToastSwipeDirection? = null
        var leaving = false
        var action = ToastButtonState(false, null)
        var close = ToastButtonState(false, null)
        var removal: ScheduledTask? = null
    }

    private var version by mutableIntStateOf(0)
    private val entries = ArrayList<Entry>()
    private val announcements = ArrayList<ToastAnnouncement>()
    private var counter = 0L
    private var pointerInside = false
    private var focusInside = false
    private var windowActive = true
    private var suppressed = false
    private var agentPaused = false

    /** How many toasts show at once; the others wait. [ToastRegion] sets it from its parameters. */
    public var maxVisible: Int = 3
        set(value) {
            val next = value.coerceAtLeast(1)
            if (field == next) return
            field = next
            changed()
        }

    /** Pausing timers while the pointer is over the region. */
    public var pauseOnHover: Boolean = true

    /** Pausing timers while the window is not focused. */
    public var pauseOnWindowBlur: Boolean = true

    /** Keeps the stack expanded. */
    public var keepExpanded: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            changed()
        }

    private fun changed() {
        // A person's hover ends with the toasts it rests on; so does an agent's pause, lest it hold every later toast.
        if (entries.isEmpty()) agentPaused = false
        recompute()
        version++
    }

    /** All toasts, newest first, including queued ones beyond [maxVisible] and toasts that are leaving. Observable. */
    public val toasts: List<ToastItem>
        get() {
            version
            return entries.sortedByDescending { it.sequence }.map { it.item }
        }

    /**
     * The toasts that show, newest first: the newest [maxVisible] by arrival. Older ones wait with their timers stopped
     * (a toast that waits never expires unseen) and take a place when one is dismissed. Observable.
     */
    public val visible: List<ToastItem>
        get() {
            version
            return entries.sortedByDescending { it.sequence }.take(maxVisible).map { it.item }
        }

    /** Whether [id] waits in the queue behind [maxVisible] showing toasts. Observable. */
    public fun queued(id: String): Boolean {
        version
        val ordered = entries.sortedByDescending { it.sequence }
        val rank = ordered.indexOfFirst { it.item.id == id }
        return rank >= maxVisible
    }

    /** Whether the stack is expanded: asked for, or the pointer or keyboard focus is inside it. Observable. */
    public val expanded: Boolean
        get() {
            version
            return keepExpanded || pointerInside || focusInside
        }

    /** Whether timers are paused by the region (hover, focus, window blur) or by an agent. Observable. */
    public val paused: Boolean
        get() {
            version
            return globalPause()
        }

    private fun globalPause(): Boolean =
        suppressed || agentPaused || (pauseOnHover && pointerInside) || focusInside || (pauseOnWindowBlur && !windowActive)

    private fun find(id: String): Entry? = entries.firstOrNull { it.item.id == id }

    /** Whether [id] is paused: by the region, while swiped or while one of its buttons is pending. Observable. */
    public fun isPaused(id: String): Boolean {
        version
        val e = find(id) ?: return false
        return globalPause() || e.swiping || e.action.pending || e.close.pending
    }

    /** Whether [id] is dismissed and only waiting out [exitDuration]. Observable. */
    public fun leaving(id: String): Boolean {
        version
        return find(id)?.leaving == true
    }

    /** Whether [id] is being swiped. Observable. */
    public fun swiping(id: String): Boolean {
        version
        return find(id)?.swiping == true
    }

    /** The direction of the swipe that dismissed [id] (`data-swipe-direction`), or null. Observable. */
    public fun swipeDirection(id: String): ToastSwipeDirection? {
        version
        return find(id)?.swipeDirection
    }

    /** The state of the action button of [id]. Observable. */
    public fun actionState(id: String): ToastButtonState {
        version
        return find(id)?.action ?: ToastButtonState(false, null)
    }

    /** The state of the close button of [id]. Observable. */
    public fun closeState(id: String): ToastButtonState {
        version
        return find(id)?.close ?: ToastButtonState(false, null)
    }

    /** Time left of [id] (counted down in 50 ms steps while it runs), or null when it is persistent or unknown. Not observable per step: it is re-read when anything else changes (pause, resume, update). */
    public fun remaining(id: String): Duration? {
        val e = find(id) ?: return null
        if (e.item.persistent) return null
        return e.remaining.milliseconds
    }

    /** Takes the announcements raised since the last call (the region speaks them through the live regions). */
    public fun drainAnnouncements(): List<ToastAnnouncement> {
        if (announcements.isEmpty()) return emptyList()
        val out = announcements.toList()
        announcements.clear()
        return out
    }

    // ---- showing -----------------------------------------------------------------------------------------------

    /** Shows a toast and returns its id. An [ToastOptions.id] of a toast that still shows updates that one instead. */
    public fun show(options: ToastOptions): String {
        val existing = options.id?.let { find(it) }
        if (existing != null && !existing.leaving) {
            apply(existing, options)
            return existing.item.id
        }
        val id = options.id ?: "toast-${counter + 1}"
        val item = ToastItem(
            id = id,
            title = options.title,
            description = options.description,
            type = options.type,
            duration = options.duration ?: defaultDuration,
            priority = options.priority ?: defaultPriority(options.type),
            action = options.action,
            cancel = options.cancel,
            dismissible = options.dismissible,
            data = options.data,
        )
        val entry = Entry(item, options.onDismiss, counter++)
        entry.remaining = item.duration.inWholeMilliseconds.takeIf { item.duration.isFinite() } ?: 0
        entries += entry
        announce(item)
        changed()
        return id
    }

    /** Shows a toast with [title] and an optional [description]. */
    public fun show(title: String, description: String? = null): String = show(ToastOptions(title, description))

    /** Shows a success toast. */
    public fun success(title: String, description: String? = null): String = show(ToastOptions(title, description, type = ToastType.Success))

    /** Shows an info toast. */
    public fun info(title: String, description: String? = null): String = show(ToastOptions(title, description, type = ToastType.Info))

    /** Shows a warning toast. */
    public fun warning(title: String, description: String? = null): String = show(ToastOptions(title, description, type = ToastType.Warning))

    /** Shows an error toast (announced assertively). */
    public fun error(title: String, description: String? = null): String = show(ToastOptions(title, description, type = ToastType.Error))

    /** Shows a loading toast, which stays until updated or dismissed. */
    public fun loading(title: String, description: String? = null): String = show(ToastOptions(title, description, type = ToastType.Loading))

    private fun defaultPriority(type: ToastType) = if (type == ToastType.Error) ToastPriority.Assertive else ToastPriority.Polite

    private fun announce(item: ToastItem) {
        val text = listOfNotNull(item.title, item.description).joinToString(". ")
        if (text.isNotBlank()) {
            announcements += ToastAnnouncement(text, if (item.priority == ToastPriority.Assertive) Politeness.Assertive else Politeness.Polite)
        }
    }

    private fun apply(entry: Entry, o: ToastOptions) {
        val old = entry.item
        val duration = o.duration ?: old.duration
        entry.item = old.copy(
            title = o.title ?: old.title,
            description = o.description ?: old.description,
            type = if (o.type != ToastType.Default) o.type else old.type,
            duration = duration,
            priority = o.priority ?: if (o.type != ToastType.Default) defaultPriority(o.type) else old.priority,
            action = o.action ?: old.action,
            cancel = o.cancel ?: old.cancel,
            dismissible = o.dismissible,
            data = o.data ?: old.data,
        )
        o.onDismiss?.let { entry.onDismiss = it }
        restart(entry)
        announce(entry.item)
        changed()
    }

    /** Changes the toast [id] and restarts its timer. Returns whether it was still showing. */
    public fun update(id: String, patch: ToastPatch): Boolean {
        val entry = find(id)?.takeIf { !it.leaving } ?: return false
        val old = entry.item
        val type = patch.type ?: old.type
        entry.item = old.copy(
            title = patch.title ?: old.title,
            description = patch.description ?: old.description,
            type = type,
            duration = patch.duration ?: old.duration,
            priority = patch.priority ?: if (patch.type != null) defaultPriority(type) else old.priority,
            action = patch.action ?: old.action,
            cancel = patch.cancel ?: old.cancel,
            dismissible = patch.dismissible ?: old.dismissible,
            data = patch.data ?: old.data,
        )
        patch.onDismiss?.let { entry.onDismiss = it }
        restart(entry)
        announce(entry.item)
        changed()
        return true
    }

    private fun restart(entry: Entry) {
        entry.task?.cancel()
        entry.task = null
        entry.remaining = entry.item.duration.takeIf { it.isFinite() }?.inWholeMilliseconds ?: 0
    }

    /**
     * Shows a loading toast for [block] and, when it finishes, updates it to a success or error toast built from its
     * result. A toast dismissed while loading stays closed. Returns the toast's id; the work runs on the toaster's [scope], or on the dispatcher of its region.
     */
    public fun <T> promise(
        block: suspend () -> T,
        loading: ToastMessage,
        success: (T) -> ToastMessage,
        error: (Throwable) -> ToastMessage,
    ): String {
        val start = options(loading, ToastType.Loading)
        val id = show(
            ToastOptions(
                start.title, start.description, type = ToastType.Loading, action = start.action, cancel = start.cancel,
                dismissible = start.dismissible, data = start.data,
            ),
        )
        launchWork {
            val outcome = try {
                Result.success(block())
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                Result.failure(t)
            }
            val entry = find(id)
            if (entry == null || entry.leaving) return@launchWork
            val message = outcome.fold({ success(it) }, { error(it) })
            val type = if (outcome.isSuccess) ToastType.Success else ToastType.Error
            val next = options(message, type)
            update(id, ToastPatch(title = next.title, description = next.description, type = type, duration = next.duration ?: defaultDuration, action = next.action, cancel = next.cancel, data = next.data))
        }
        return id
    }

    private fun options(message: ToastMessage, type: ToastType): ToastOptions = when (message) {
        is ToastMessage.Text -> ToastOptions(message.title, message.description, type = type)
        is ToastMessage.Options -> message.options
    }

    // ---- dismissing --------------------------------------------------------------------------------------------

    /**
     * Dismisses the toast [id], or every toast when [id] is null, with [reason]. A toast that is not
     * [ToastItem.dismissible] refuses `swipe` and `escape-key`; `onDismiss` may cancel. Returns whether anything was dismissed.
     */
    public fun dismiss(id: String? = null, reason: ToastReason = ToastReason.Imperative, source: ChangeSource = ChangeSource.Programmatic): Boolean {
        val targets = if (id == null) entries.toList() else listOfNotNull(find(id))
        var any = false
        for (entry in targets) {
            if (dismissEntry(entry, reason, source)) any = true
        }
        return any
    }

    private fun dismissEntry(entry: Entry, reason: ToastReason, source: ChangeSource): Boolean {
        if (entry.leaving) return false
        if (!entry.item.dismissible && (reason == ToastReason.Swipe || reason == ToastReason.EscapeKey)) return false
        val details = ChangeDetails(reason, source)
        entry.onDismiss?.invoke(details)
        if (details.canceled) {
            if (reason == ToastReason.Timeout) {
                restart(entry)
                changed()
            }
            return false
        }
        entry.task?.cancel()
        entry.task = null
        val clock = clock
        if (exitDuration.isPositive() && clock != null) {
            entry.leaving = true
            entry.removal = clock.schedule(exitDuration.inWholeMilliseconds) {
                entries.remove(entry)
                changed()
            }
        } else {
            entries.remove(entry)
        }
        changed()
        return true
    }

    // ---- region events -----------------------------------------------------------------------------------------

    /** The pointer entered or left the region. */
    public fun setPointerInside(inside: Boolean) {
        if (pointerInside == inside) return
        pointerInside = inside
        changed()
    }

    /** Keyboard focus entered or left the region. */
    public fun setFocusInside(inside: Boolean) {
        if (focusInside == inside) return
        focusInside = inside
        changed()
    }

    /** The window gained or lost focus. */
    public fun setWindowActive(active: Boolean) {
        if (windowActive == active) return
        windowActive = active
        changed()
    }

    /** The region's host is suppressed (`LayerHost.suppressed`): nobody sees the toasts, so none times out. */
    public fun setSuppressed(value: Boolean) {
        if (suppressed == value) return
        suppressed = value
        changed()
    }

    /** `pause(paused)` of an agent: holds the timers as a pointer resting on the region does, until released. */
    public fun setAgentPaused(value: Boolean) {
        if (agentPaused == value) return
        agentPaused = value
        changed()
    }

    /** A swipe of [id] started or ended without dismissing; a swiping toast does not time out. */
    public fun setSwiping(id: String, swiping: Boolean) {
        val entry = find(id) ?: return
        if (entry.swiping == swiping) return
        entry.swiping = swiping
        changed()
    }

    /** A swipe in [direction] dismissed [id] (reason `swipe`). Returns whether it was dismissed. */
    public fun swipeDismiss(id: String, direction: ToastSwipeDirection): Boolean {
        val entry = find(id) ?: return false
        entry.swiping = false
        entry.swipeDirection = direction
        val done = dismissEntry(entry, ToastReason.Swipe, ChangeSource.Touch)
        if (!done) {
            entry.swipeDirection = null
            changed()
        }
        return done
    }

    // ---- buttons -----------------------------------------------------------------------------------------------

    /**
     * The action button of [id] was pressed. A suspending action keeps the toast open and the button pending; when it
     * finishes the toast is dismissed with `action` (unless the action's `dismiss` is off); when it throws the error is
     * kept in [actionState]. Presses while pending are ignored. [openLink] receives the action's `href`. A `ToastAction`
     * part overrides the toast's own: [onAction] runs in place of the action's, [dismiss] in place of its `dismiss`.
     */
    public fun pressAction(
        id: String,
        source: ChangeSource = ChangeSource.Mouse,
        openLink: (String) -> Unit = {},
        onAction: (suspend (ChangeSource) -> Unit)? = null,
        dismiss: Boolean? = null,
    ) {
        val entry = find(id) ?: return
        val action = entry.item.action ?: return
        if (entry.action.pending || entry.leaving) return
        entry.action = ToastButtonState(true, null)
        changed()
        launchWork {
            try {
                action.href?.let(openLink)
                if (onAction != null) onAction(source) else action.onAction?.invoke()
                entry.action = ToastButtonState(false, null)
                if (dismiss ?: action.dismiss) dismissEntry(entry, ToastReason.Action, source) else changed()
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                entry.action = ToastButtonState(false, t)
                changed()
            }
        }
    }

    /**
     * The close button of [id] was pressed. A toast with a cancel button runs its `onAction` first (pending meanwhile),
     * then closes with `close-press`; a failure keeps it open and is kept in [closeState]. Presses while pending are ignored.
     * [onAction], which a `ToastClose` part can give, runs before the toast's cancel handler.
     */
    public fun pressClose(id: String, source: ChangeSource = ChangeSource.Mouse, onAction: (suspend (ChangeSource) -> Unit)? = null) {
        val entry = find(id) ?: return
        if (entry.close.pending || entry.leaving) return
        val cancel = entry.item.cancel?.onAction
        if (cancel == null && onAction == null) {
            entry.close = ToastButtonState(false, null)
            dismissEntry(entry, ToastReason.ClosePress, source)
            return
        }
        entry.close = ToastButtonState(true, null)
        changed()
        launchWork {
            try {
                onAction?.invoke(source)
                cancel?.invoke()
                entry.close = ToastButtonState(false, null)
                dismissEntry(entry, ToastReason.ClosePress, source)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                entry.close = ToastButtonState(false, t)
                changed()
            }
        }
    }

    /**
     * Gives a region of your own the job of [ToastRegion]: timers run on [host] while it is attached and no [scheduler]
     * was passed, and waiting work starts. Returns the function that detaches it. [ToastRegion] does this itself.
     */
    public fun attach(host: CoroutineScope): () -> Unit {
        hosts += host
        hostDispatcher = host.coroutineContext[ContinuationInterceptor] ?: EmptyCoroutineContext
        if (clock == null) clock = CoroutineScheduler(host)
        val queued = waiting.toList()
        waiting.clear()
        queued.forEach(::launchWork)
        changed()
        return { detach(host) }
    }

    private fun detach(host: CoroutineScope) {
        val timed = hosts.firstOrNull() === host
        if (!hosts.remove(host)) return
        if (hosts.isEmpty()) {
            // No region is left to report the pointer or focus gone.
            pointerInside = false
            focusInside = false
            windowActive = true
        }
        if (timed && scheduler == null) {
            dispose()
            entries.removeAll { it.leaving }
            clock = hosts.firstOrNull()?.let(::CoroutineScheduler)
        }
        changed()
    }

    private fun launchWork(work: suspend () -> Unit) {
        val target = scope ?: hostDispatcher?.let { CoroutineScope(it) }
        if (target == null) {
            waiting += work
        } else {
            val _ = target.launch { work() }
        }
    }

    /** Cancels every timer; for the owner of a [scheduler] that goes away before the toasts do. */
    public fun dispose() {
        entries.forEach {
            it.task?.cancel()
            it.removal?.cancel()
            it.task = null
            it.removal = null
        }
    }

    // ---- timers ------------------------------------------------------------------------------------------------

    private fun recompute() {
        val ordered = entries.sortedByDescending { it.sequence }
        val globalPause = globalPause()
        ordered.forEachIndexed { index, entry ->
            val shouldRun = clock != null &&
                index < maxVisible &&
                !globalPause &&
                !entry.swiping &&
                !entry.action.pending &&
                !entry.close.pending &&
                !entry.leaving &&
                !entry.item.persistent
            val running = entry.task != null
            if (shouldRun && !running) {
                tick(entry)
            } else if (!shouldRun && running) {
                entry.task?.cancel()
                entry.task = null
            }
        }
    }

    /** Counts a toast down in slices of at most [TICK_MILLIS], so pausing is exact to a slice and needs no wall clock. */
    private fun tick(entry: Entry) {
        val slice = minOf(TICK_MILLIS, entry.remaining).coerceAtLeast(0)
        entry.task = clock?.schedule(slice) {
            entry.task = null
            entry.remaining = (entry.remaining - slice).coerceAtLeast(0)
            if (entry !in entries) return@schedule
            if (entry.remaining <= 0) {
                timeout(entry)
            } else {
                tick(entry)
            }
        }
    }

    private fun timeout(entry: Entry) {
        entry.remaining = 0
        dismissEntry(entry, ToastReason.Timeout, ChangeSource.Programmatic)
    }

    private companion object {
        const val TICK_MILLIS = 50L
    }
}

/** The toaster [toast] shows on and a `ToastRegion()` shows unless given another. */
public val toaster: Toaster = Toaster()

/** Shows a toast on the shared [toaster] and returns its id. Call it on the main thread, from a ViewModel too. */
public fun toast(title: String, description: String? = null): String = toaster.show(title, description)

/** [toast] with every option (ui-sdk `toast(options)`). */
public fun toast(options: ToastOptions): String = toaster.show(options)
