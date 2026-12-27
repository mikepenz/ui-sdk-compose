package com.mikepenz.uisdk.compose.change

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeObserver
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.ObservedChange
import com.mikepenz.uisdk.core.change.ValueWrapper
import com.mikepenz.uisdk.core.history.REDACTED_VALUE

/** The observer that hears the changes made below it; provide it with [ObserveChanges]. */
public val LocalChangeObserver: ProvidableCompositionLocal<ChangeObserver?> = staticCompositionLocalOf<ChangeObserver?> { null }

/** How the control below a [ChangeScope] is reported. */
public class ChangeScopeInfo(
    /** The stable ref, or `null` to give every control its own. */
    public val ref: String?,
    /** The readable name. */
    public val label: String?,
    /** The kind of component. */
    public val component: String?,
    /** Whether values are withheld. */
    public val redacted: Boolean,
)

/** The nearest [ChangeScope], or `null`. */
public val LocalChangeScope: ProvidableCompositionLocal<ChangeScopeInfo?> = compositionLocalOf<ChangeScopeInfo?> { null }

/**
 * Reports every change the controls in [content] request to [observer] (ui-sdk `observe`): the components' values, the
 * `open` state of popups, and the `:compose` behaviors (reorder, transfer, resize, move, selection, tree, ...). Values of
 * password and one-time-code fields are reported as `"[redacted]"`. Canceled changes are not reported, and
 * neither are values the app sets itself. Observers nest: an outer one hears the changes too.
 *
 * Feed [com.mikepenz.uisdk.core.history.HistoryRecorder] for undo. Put this **above** `PopupHost`, whose popup content
 * only sees the composition locals provided around it.
 */
@Composable
public fun ObserveChanges(observer: ChangeObserver, content: @Composable () -> Unit) {
    val parent = LocalChangeObserver.current
    val latest by rememberUpdatedState(observer)
    val chained = remember(parent) {
        object : ChangeObserver {
            override fun onChange(change: ObservedChange) {
                latest.onChange(change)
                parent?.onChange(change)
            }

            override fun onRemoved(ref: String) {
                latest.onRemoved(ref)
                parent?.onRemoved(ref)
            }
        }
    }
    CompositionLocalProvider(LocalChangeObserver provides chained, content = content)
}

/**
 * Names the control in [content] for observers: a stable [ref] (ui-sdk's instance id), the [label] people know it by and
 * its [component] kind. Wrap one control per scope, since they would share [ref]; controls told apart by their state key
 * are fine. With [redacted] the values are reported as `"[redacted]"`, for passwords and card numbers.
 *
 * A scope inside another replaces its [ref], [label] and [component], but never its redaction: everything inside a
 * redacted scope stays redacted.
 */
@Composable
public fun ChangeScope(
    ref: String? = null,
    label: String? = null,
    component: String? = null,
    redacted: Boolean = false,
    content: @Composable () -> Unit,
) {
    val withheld = redacted || LocalChangeScope.current?.redacted == true
    val info = remember(ref, label, component, withheld) { ChangeScopeInfo(ref, label, component, withheld) }
    CompositionLocalProvider(LocalChangeScope provides info, content = content)
}

private var nextRef = 0

/**
 * What a custom component or behavior calls to tell observers about its changes; make one with [rememberChangeReporter].
 * Without an [ObserveChanges] above it does nothing.
 */
@Stable
public class ChangeReporter internal constructor() {
    private val ownRef = "control-${++nextRef}"
    internal var observer: ChangeObserver? = null
    internal var scope: ChangeScopeInfo? = null
    internal var secret: Boolean = false
    private var bridgeRef: String? = null
    private var bridgeLabel: String? = null
    internal val refsUsed: MutableSet<String> = mutableSetOf()

    /**
     * Whether the control takes changes now. While it says `false` (disabled, read-only) the
     * [ObservedChange.restore] of its changes refuses, so undo leaves it alone.
     */
    public var editable: () -> Boolean = { true }

    /** The ref changes are reported with: the [ChangeScope]'s, else the agent bridge's once it has read the control. */
    public val ref: String get() = scope?.ref ?: bridgeRef ?: ownRef

    /** How the agent bridge knows the control marked with [observedControl]; its changes are reported that way. */
    public fun identify(ref: String, label: String?) {
        bridgeRef = ref
        bridgeLabel = label
    }

    /**
     * Reports that [key] is asked to go from [previous] to [value] because of [details]; does nothing when the change was
     * canceled or changes nothing. [restore] takes a value again (for undo) and returns whether it was accepted.
     * [item] tells apart the values of one control, such as the rows of an editable list; it is appended to the ref.
     */
    public fun report(
        value: Any?,
        previous: Any?,
        details: ChangeDetails<Any>,
        key: String = "value",
        item: Any? = null,
        restore: ((Any?) -> Boolean)? = null,
    ) {
        val target = observer ?: return
        if (details.canceled || value == previous) return
        val redacted = secret || scope?.redacted == true
        val wrapper = value as? ValueWrapper
        val restoreUnwrapped = restore?.let { raw ->
            { next: Any? -> editable() && raw(if (wrapper != null) wrapper.rewrap(next) else next) }
        }

        fun shown(state: Any?): Any? = when {
            redacted -> REDACTED_VALUE
            state is ValueWrapper -> state.unwrapped
            else -> state
        }
        val reported = if (item == null) ref else "$ref/$item"
        refsUsed += reported
        target.onChange(
            ObservedChange(
                ref = reported,
                component = scope?.component,
                label = scope?.label ?: bridgeLabel,
                key = key,
                value = shown(value),
                previous = shown(previous),
                reason = details.reason,
                source = details.source,
                redacted = redacted,
                restore = if (redacted) null else restoreUnwrapped,
            ),
        )
    }
}

/** The reporter of the control a node shows; the agent bridge reads it to give changes its own refs and labels. */
public val ObservedControlKey: SemanticsPropertyKey<ChangeReporter> = SemanticsPropertyKey("UiObservedControl")

/** Marks the node that shows the control [reporter] reports for. */
public fun Modifier.observedControl(reporter: ChangeReporter?): Modifier =
    if (reporter == null) this else semantics { this[ObservedControlKey] = reporter }

/** Marks the node that shows the control [state] holds the value of. */
public fun Modifier.observedControl(state: ControllableState<*, *>): Modifier = observedControl(state.reporter)

/**
 * Remembers a [ChangeReporter] bound to the surrounding [ObserveChanges] and [ChangeScope]. With [redacted] its values
 * are always reported as `"[redacted]"`, whatever the scope says: for passwords, one-time codes and other secrets.
 */
@Composable
public fun rememberChangeReporter(redacted: Boolean = false): ChangeReporter {
    val reporter = remember { ChangeReporter() }
    reporter.secret = redacted
    val observer = LocalChangeObserver.current
    // Read by event handlers only, so plain fields suffice.
    reporter.observer = observer
    reporter.scope = LocalChangeScope.current
    DisposableEffect(reporter, observer) { onDispose {
        (reporter.refsUsed + reporter.ref).forEach { observer?.onRemoved(it) }
    } }
    return reporter
}

/**
 * For bindings that own a value: reports the accepted change to [next] and offers to restore it later. Restoring asks
 * the owner through [ask] with the same reason, then stores through [write] (which leaves controlled values alone).
 */
internal fun <T, R : Any> ChangeReporter.reportValue(
    next: T,
    current: () -> T,
    details: ChangeDetails<R>,
    ask: (T, ChangeDetails<R>) -> Unit,
    write: (T) -> Unit,
    key: String = "value",
    item: Any? = null,
    previous: T = current(),
) {
    report(next, previous, details, key, item = item) { restored ->
        @Suppress("UNCHECKED_CAST")
        val target = restored as T
        if (current() == target) return@report true
        val again = ChangeDetails(details.reason, ChangeSource.Programmatic)
        ask(target, again)
        if (again.canceled) return@report false
        reportValue(target, current, again, ask, write, key, item)
        write(target)
        true
    }
}
