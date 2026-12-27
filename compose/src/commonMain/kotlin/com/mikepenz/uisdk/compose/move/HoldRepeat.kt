package com.mikepenz.uisdk.compose.move

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.compose.drag.PointerFrame
import com.mikepenz.uisdk.compose.drag.toInput
import com.mikepenz.uisdk.compose.drag.toKeyInput
import com.mikepenz.uisdk.compose.drag.trackFrame
import com.mikepenz.uisdk.compose.keys.toPointerKind
import com.mikepenz.uisdk.core.gesture.CoroutineScheduler
import com.mikepenz.uisdk.core.gesture.ScheduledTask
import com.mikepenz.uisdk.core.gesture.Scheduler
import com.mikepenz.uisdk.core.interaction.PointerKind
import com.mikepenz.uisdk.core.move.HoldCount
import com.mikepenz.uisdk.core.move.HoldDetails
import com.mikepenz.uisdk.core.move.HoldEndDetails
import com.mikepenz.uisdk.core.move.HoldOptions
import com.mikepenz.uisdk.core.move.HoldState
import com.mikepenz.uisdk.core.move.RepeatEndDetails
import com.mikepenz.uisdk.core.move.RepeatOptions
import com.mikepenz.uisdk.core.move.RepeatState
import com.mikepenz.uisdk.core.move.createHold
import com.mikepenz.uisdk.core.move.createRepeat
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Tells the owning state when a timer fired, so `isHolding`/`isHeld` read in composition update. */
private class ObservedScheduler(private val delegate: Scheduler, private val onFired: () -> Unit) : Scheduler {
    override fun nowMillis(): Long = delegate.nowMillis()

    override fun schedule(delayMillis: Long, task: () -> Unit): ScheduledTask =
        delegate.schedule(delayMillis) {
            task()
            onFired()
        }
}

/**
 * The Compose side of ui-sdk `bindHold`: runs an action once a press has been held. [isHolding] (`data-holding`) and
 * [isHeld] (`data-held`) are observable, [delayMillis] is `--hold-delay`. Apply with [holdable].
 */
@Stable
public class HoldHandle internal constructor() {
    internal lateinit var core: HoldState
    private val obs = Observable()

    /** The `disabled` of [rememberHold], for [holdable] to announce. */
    internal var disabled: Boolean by mutableStateOf(false)

    internal fun touch() = obs.touch()

    internal fun sync() = obs.touchIfChanged { listOf(core.isHolding, core.isHeld) }

    /** Whether the element is pressed (`data-holding`). Observable. */
    public val isHolding: Boolean get() = obs.observe { core.isHolding }

    /** Whether the press has lasted past the delay (`data-held`). Observable. */
    public val isHeld: Boolean get() = obs.observe { core.isHeld }

    /** The delay in milliseconds (`--hold-delay`). */
    public val delay: Duration get() = core.delay
}

/**
 * Creates a hold behavior. [onHold] runs once the press is held for [delay] ms, then every [repeat] ms while held
 * (return false to stop repeating); a pointer that moves more than [tolerance] pixels before it is held cancels the
 * press. [keys] press it from the keyboard. [onEnd] reports whether the press was held or canceled.
 */
@Composable
public fun rememberHold(
    delay: Duration = 500.milliseconds,
    repeat: Duration? = null,
    tolerance: Double = 10.0,
    keys: List<String> = listOf(" ", "Enter"),
    disabled: Boolean = false,
    onPress: (HoldDetails) -> Boolean = { true },
    onHold: (HoldCount) -> Boolean = { true },
    onEnd: (HoldEndDetails) -> Unit = {},
): HoldHandle {
    val scope = rememberCoroutineScope()
    val latestDisabled by rememberUpdatedState(disabled)
    val latestPress by rememberUpdatedState(onPress)
    val latestHold by rememberUpdatedState(onHold)
    val latestEnd by rememberUpdatedState(onEnd)
    val state = remember(delay, repeat, tolerance, keys) {
        val created = HoldHandle()
        created.core = createHold(
            ObservedScheduler(CoroutineScheduler(scope), created::touch),
            HoldOptions(
                delay = delay,
                repeat = repeat,
                tolerance = tolerance,
                keys = keys,
                disabled = { latestDisabled },
                onPress = { latestPress(it).also { created.touch() } },
                onHold = { latestHold(it) },
                onEnd = {
                    latestEnd(it)
                    created.touch()
                },
            ),
        )
        created
    }
    state.disabled = disabled
    DisposableEffect(state) { onDispose { state.core.dispose() } }
    return state
}

/** Whether something around the element consumed the pointer's movement in the current event: a list or a swipe. */
private suspend fun AwaitPointerEventScope.takenByAncestor(id: PointerId): Boolean {
    val consumedHere = awaitPointerEvent(PointerEventPass.Main).changes.any { it.id == id && it.isConsumed }
    val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == id } ?: return false
    return !consumedHere && change.isConsumed && change.pressed && change.previousPressed
}

/**
 * Whether this was consumed before it got here, after the press: a parent's drag, or the release that stands for a host
 * view taking the pointer. Both are the browser's `pointercancel`, not a move or a lift.
 */
private val PointerInputChange.takenOnTheWay: Boolean get() = previousPressed && isConsumed

/**
 * Makes this element hold-able: primary-button, touch and pen presses (not with Alt, Control or Command), the
 * configured keys, Escape (cancels and is consumed so an enclosing popup stays open) and losing focus. Events are
 * observed and never consumed except Escape and activation keys of a running press. After a held or canceled press
 * [HoldState.consumeClick] says the click must be swallowed. A finger that stops a fling presses nothing. A scroll, a
 * parent's gesture or a scrolling host view that takes the pointer cancels the press, and so does disabling the element.
 * Disabled, by [enabled] or by the state's `disabled`, it is announced as disabled.
 *
 * The element is focusable unless [focusable] is `false`, for a button its owner handles the keys for (a spin box's
 * steppers): it then adds no focus target, and the configured keys reach it only while something inside it has focus.
 */
public fun Modifier.holdable(state: HoldHandle, disabled: Boolean = false, focusable: Boolean = true): Modifier = composed {
    val frame = remember { PointerFrame() }
    // A disabled element hears no more of its press, so nothing else would end it and its timers.
    DisposableEffect(state, !disabled) {
        if (disabled) {
            state.core.pointerCancel()
            state.sync()
        }
        onDispose {}
    }
    val off = disabled || state.disabled
    Modifier
        .trackFrame(frame)
        .pointerInput(state, !disabled) {
            if (disabled) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull() ?: continue
                    if (change.takenOnTheWay) {
                        state.core.pointerCancel()
                        state.sync()
                        continue
                    }
                    // A down that something around the element took already, a list stopping its fling, is no press.
                    val input = event.toInput(change, frame, downConsumed = change.isConsumed)
                    when (event.type) {
                        PointerEventType.Press -> state.core.pointerDown(input)
                        PointerEventType.Move -> state.core.pointerMove(input)
                        PointerEventType.Release -> state.core.pointerUp(input)
                    }
                    state.sync()
                    // A scroll that takes the pointer is the browser's `pointercancel`: nothing is held or stepped.
                    if (takenByAncestor(change.id)) {
                        state.core.pointerCancel()
                        state.sync()
                    }
                }
            }
        }
        .onPreviewKeyEvent { event ->
            val input = event.toKeyInput()
            val handled = when {
                disabled -> false
                event.type == KeyEventType.KeyDown && event.key == Key.Escape -> state.core.escape()
                event.type == KeyEventType.KeyDown -> state.core.keyDown(input)
                event.type == KeyEventType.KeyUp -> {
                    state.core.keyUp(input)
                    false
                }
                else -> false
            }
            state.sync()
            handled
        }
        .onFocusChanged {
            if (!it.hasFocus) {
                state.core.focusLost()
                state.sync()
            }
        }
        .semantics { if (off) disabled() }
        .then(if (focusable) Modifier.focusable(!disabled) else Modifier)
}

/**
 * The Compose side of ui-sdk `bindRepeat`: steps once as the element is pressed, then keeps stepping while it is held
 * (a stepper's plus and minus buttons). [isHolding] and [isHeld] are observable. Apply with [repeatable].
 */
@Stable
public class RepeatHandle internal constructor() {
    internal lateinit var core: RepeatState
    private val obs = Observable()

    /** The `disabled` of [rememberRepeat], for [repeatable] to announce. */
    internal var disabled: Boolean by mutableStateOf(false)

    internal fun touch() = obs.touch()

    internal fun sync() = obs.touchIfChanged { listOf(core.isHolding, core.isHeld) }

    /** Whether the element is pressed (`data-holding`). Observable. */
    public val isHolding: Boolean get() = obs.observe { core.isHolding }

    /** Whether the press has lasted past the delay and is repeating (`data-held`). Observable. */
    public val isHeld: Boolean get() = obs.observe { core.isHeld }
}

/**
 * Creates a repeat behavior. A mouse or key press steps as it goes down, a finger or pen when it lifts or once held; after
 * [delay] ms it steps every [repeat] ms while the pointer is over the element. [onStep] returns false to stop repeating;
 * [onEnd] reports how many steps a press made.
 */
@Composable
public fun rememberRepeat(
    delay: Duration = 400.milliseconds,
    repeat: Duration = 60.milliseconds,
    keys: List<String> = listOf(" ", "Enter"),
    disabled: Boolean = false,
    onPress: (HoldDetails) -> Boolean = { true },
    onStep: (HoldCount) -> Boolean = { true },
    onEnd: (RepeatEndDetails) -> Unit = {},
): RepeatHandle {
    val scope = rememberCoroutineScope()
    val latestDisabled by rememberUpdatedState(disabled)
    val latestPress by rememberUpdatedState(onPress)
    val latestStep by rememberUpdatedState(onStep)
    val latestEnd by rememberUpdatedState(onEnd)
    val state = remember(delay, repeat, keys) {
        val created = RepeatHandle()
        created.core = createRepeat(
            ObservedScheduler(CoroutineScheduler(scope), created::touch),
            RepeatOptions(
                delay = delay,
                repeat = repeat,
                keys = keys,
                disabled = { latestDisabled },
                onPress = { latestPress(it).also { created.touch() } },
                onStep = { latestStep(it) },
                onEnd = {
                    latestEnd(it)
                    created.touch()
                },
            ),
        )
        created
    }
    state.disabled = disabled
    DisposableEffect(state) { onDispose { state.core.dispose() } }
    return state
}

/**
 * Makes this element repeat-able: presses and keys per [rememberRepeat], steps wait while the pointer is off the element and
 * resume when it returns, Escape and focus loss end the press. A finger that stops a fling steps nothing, and neither does
 * one that lifts off the element, or that a scroll, a parent's gesture or a scrolling host view takes. Disabling the
 * element ends a press under way. The semantics `onClick` (a screen reader's `click` action) steps once, and not while
 * the element is disabled. Disabled, by [enabled] or by the state's `disabled`, it is announced as disabled.
 *
 * The element is focusable unless [focusable] is `false`, for a button its owner handles the keys for (a spin box's
 * steppers): it then adds no focus target, and the configured keys reach it only while something inside it has focus.
 */
public fun Modifier.repeatable(state: RepeatHandle, disabled: Boolean = false, focusable: Boolean = true): Modifier = composed {
    val frame = remember { PointerFrame() }
    // A disabled element hears no more of its press, so nothing else would end it and its timers.
    DisposableEffect(state, !disabled) {
        if (disabled) {
            state.core.pointerCancel()
            state.sync()
        }
        onDispose {}
    }
    val off = disabled || state.disabled
    Modifier
        .trackFrame(frame)
        .pointerInput(state, !disabled) {
            if (disabled) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull() ?: continue
                    if (change.takenOnTheWay) {
                        state.core.pointerCancel()
                        state.sync()
                        continue
                    }
                    // A down that something around the element took already, a list stopping its fling, is no press.
                    val input = event.toInput(change, frame, downConsumed = change.isConsumed)
                    // A finger or pen has no hover: whether it is still on the button is where it is.
                    val hovers = change.type.toPointerKind() == PointerKind.Mouse
                    if (!hovers) state.core.setPointerOver(!change.isOutOfBounds(size, extendedTouchPadding))
                    when (event.type) {
                        PointerEventType.Press -> state.core.pointerDown(input)
                        PointerEventType.Enter -> if (hovers) state.core.setPointerOver(true)
                        PointerEventType.Exit -> if (hovers) state.core.setPointerOver(false)
                        PointerEventType.Release -> state.core.pointerUp(input)
                    }
                    state.sync()
                    // A scroll that takes the pointer is the browser's `pointercancel`: nothing is held or stepped.
                    if (takenByAncestor(change.id)) {
                        state.core.pointerCancel()
                        state.sync()
                    }
                }
            }
        }
        .onPreviewKeyEvent { event ->
            val handled = when {
                disabled -> false
                event.type == KeyEventType.KeyDown && event.key == Key.Escape -> state.core.escape()
                event.type == KeyEventType.KeyDown -> state.core.keyDown(event.toKeyInput())
                event.type == KeyEventType.KeyUp -> {
                    state.core.keyUp(event.toKeyInput())
                    false
                }
                else -> false
            }
            state.sync()
            handled
        }
        .onFocusChanged {
            if (!it.hasFocus) {
                state.core.focusLost()
                state.sync()
            }
        }
        .semantics {
            if (off) disabled()
            onClick {
                // No click follows a press here, so the one the binding waits to swallow never comes: the first call
                // ends that wait, and this click steps with the second.
                (!disabled && (state.core.click() || state.core.click())).also { state.touch() }
            }
        }
        .then(if (focusable) Modifier.focusable(!disabled) else Modifier)
}
