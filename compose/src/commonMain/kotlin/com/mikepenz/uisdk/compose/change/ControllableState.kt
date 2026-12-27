package com.mikepenz.uisdk.compose.change

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeResult
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Controllable
import com.mikepenz.uisdk.core.change.DevelopmentWarnings

/**
 * Compose-observable wrapper around the core [Controllable]: reading [value] inside composition subscribes to it, so
 * both controlled (the caller passes a new value) and uncontrolled (the holder writes after [change]) modes recompose.
 *
 * Create it with [rememberControllable]; it is also a [State], so `val v by rememberControllable(...)` works.
 */
@Stable
public class ControllableState<T, R : Any> internal constructor(initial: T) : State<T> {
    internal val core: Controllable<T, R> = Controllable(initial)
    private var mirror: T by mutableStateOf(initial)

    private var owner: Boolean? = null

    /** The current value: the caller's value when controlled, the internally stored one otherwise. */
    override val value: T get() = mirror

    /** Whether the caller currently owns the value (`controlled` of [rememberControllable]). */
    public val isControlled: Boolean get() = core.isControlled

    /**
     * Requests a change to [newValue] (see [Controllable.request]): calls the `onChange` callback first; an uncontrolled
     * holder then stores the value unless the callback canceled it, a controlled holder waits for the caller to pass
     * the new value back. Says whether nothing changed, the callback refused, or the change was made or asked for.
     */
    public fun request(newValue: T, reason: R, source: ChangeSource? = null): ChangeResult {
        val result = core.request(newValue, reason, source ?: core.sourceResolver())
        if (mirror != core.value) mirror = core.value
        return result
    }

    /** [request] as a yes or no: `false` when nothing changed or the callback canceled the change, controlled or not. */
    public fun change(newValue: T, reason: R, source: ChangeSource? = null): Boolean =
        request(newValue, reason, source) == ChangeResult.Requested

    /** Stores [newValue] silently, without invoking `onChange` (ui-sdk `store.set`). */
    public fun set(newValue: T) {
        core.set(newValue)
        mirror = core.value
    }

    /** Whether the control takes changes now; see [ChangeReporter.editable]. */
    public var editable: () -> Boolean = { true }

    internal var reporter: ChangeReporter? = null

    /** The state key observers see these changes under: `value`, `checked`, `pressed`, `open`... */
    public var observedKey: String = "value"

    /** Tells observers about every accepted or requested change of [key]. */
    internal fun observe(reporter: ChangeReporter) {
        this.reporter = reporter
        reporter.editable = { editable() }
        core.onAccepted = { next, previous, details ->
            reporter.report(next, previous, details, observedKey) { restored ->
                @Suppress("UNCHECKED_CAST")
                val target = restored as T
                // Puts it back the way it got there, so the owner hears the same kind of request.
                core.value == target || change(target, details.reason, ChangeSource.Programmatic)
            }
        }
    }

    internal fun update(
        controlled: Boolean,
        controlledValue: T?,
        onChange: ((T, ChangeDetails<R>) -> Unit)?,
        sourceResolver: () -> ChangeSource,
    ) {
        core.onChange = onChange
        core.sourceResolver = sourceResolver
        if (owner != null && owner != controlled) {
            val from = if (controlled) "uncontrolled to controlled" else "controlled to uncontrolled"
            DevelopmentWarnings.warn("A component changed from $from. Pick one for its lifetime; `null` means uncontrolled.")
        }
        owner = controlled
        if (controlled) {
            @Suppress("UNCHECKED_CAST")
            core.sync(controlledValue as T)
            if (mirror != core.value) mirror = core.value
        } else {
            core.release()
        }
    }
}

/**
 * Binds a controlled/uncontrolled value (ui-sdk `createControllable`) to composition.
 *
 * - [controlled]: the caller owns the value. The result always reflects [value]; [ControllableState.change] only reports
 *   through [onChange], the caller stores the new value and passes it back.
 * - not [controlled]: the holder owns it. It is seeded from [defaultValue] once, writes un-canceled changes itself and
 *   leaves [value] unread.
 *
 * [controlled] defaults to `value != null`, so `null` means "uncontrolled". Where `null` is itself a value ("nothing
 * chosen", `T` nullable), pass `controlled = true` to keep owning it; with a non-null `T` a controlled [value] must not
 * be `null`. [onChange] and [sourceResolver] may change between recompositions; the latest ones are used.
 *
 * Changes requested through the result are reported to the surrounding [ObserveChanges] under
 * [ControllableState.observedKey].
 */
@Composable
public fun <T, R : Any> rememberControllable(
    value: T?,
    defaultValue: T,
    onChange: ((T, ChangeDetails<R>) -> Unit)? = null,
    sourceResolver: () -> ChangeSource = { ChangeSource.Programmatic },
    controlled: Boolean = value != null,
): ControllableState<T, R> {
    val state = remember<ControllableState<T, R>> {
        @Suppress("UNCHECKED_CAST")
        ControllableState(if (controlled) value as T else defaultValue)
    }
    state.update(controlled, value, onChange, sourceResolver)
    state.observe(rememberChangeReporter())
    return state
}

/**
 * Reports value changes to [state] (ui-sdk `createChange` result). Invoke it as `change(value, reason)`; it returns
 * `false` when nothing changed or the callback canceled the change.
 */
@Stable
public class StateChange<T, R : Any> internal constructor(
    private val state: ControllableState<T, R>,
    private val sourceResolver: () -> ChangeSource?,
) {
    /** See [ControllableState.change]; [source] defaults to the resolver given to [rememberChange]. */
    public operator fun invoke(value: T, reason: R, source: ChangeSource? = null): Boolean =
        state.change(value, reason, source ?: sourceResolver())
}

/**
 * Creates a [StateChange] function bound to [state] (ui-sdk `createChange`). The optional [sourceResolver] supplies the
 * [ChangeSource] for changes that do not name one.
 */
@Composable
public fun <T, R : Any> rememberChange(
    state: ControllableState<T, R>,
    sourceResolver: (() -> ChangeSource)? = null,
): StateChange<T, R> {
    val resolver by rememberUpdatedState(sourceResolver)
    return remember(state) { StateChange(state) { resolver?.invoke() } }
}
