package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.PointerKind
import com.mikepenz.uisdk.core.gesture.ScheduledTask
import com.mikepenz.uisdk.core.gesture.Scheduler
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** What pressed: a pointer kind or the keyboard, plus [Click] for a bare click with no press behind it (repeat only). */
public enum class HoldInput { Mouse, Touch, Pen, Keyboard, Click }

private fun PointerKind.toHoldInput(): HoldInput = when (this) {
    PointerKind.Mouse -> HoldInput.Mouse
    PointerKind.Touch -> HoldInput.Touch
    PointerKind.Pen -> HoldInput.Pen
}

/** What `onPress` receives: the [input] that pressed. */
public data class HoldDetails(val input: HoldInput)

/** What `onHold` and `onStep` receive: the [input] and which run of the press this is, from 1. */
public data class HoldCount(val input: HoldInput, val count: Int)

/** What [HoldOptions.onEnd] receives: whether the press was [held] past the delay and whether it was [canceled] without a release. */
public data class HoldEndDetails(val input: HoldInput, val held: Boolean, val canceled: Boolean)

/** What [RepeatOptions.onEnd] receives: how many times the press stepped. */
public data class RepeatEndDetails(val input: HoldInput, val count: Int)

/**
 * The options of [HoldState] (ui-sdk `bindHold` options).
 *
 * @param delay how long a press lasts before it's held, in milliseconds.
 * @param repeat runs `onHold` again this often while held. Without it `onHold` runs once.
 * @param tolerance how far a pointer can move before the press is held before it is canceled, in pixels.
 * @param keys the keys that press it while it has focus; an empty list leaves keys alone.
 * @param disabled whether a press can't start, and a held one stops repeating.
 * @param onPress runs as a press starts; return false to ignore it.
 * @param onHold runs once the press is held, then every [repeat] ms; return false to stop repeating.
 * @param onEnd runs once when the press ends, released or canceled.
 */
public class HoldOptions(
    public val delay: Duration = 500.milliseconds,
    public val repeat: Duration? = null,
    public val tolerance: Double = 10.0,
    public val keys: List<String> = listOf(" ", "Enter"),
    public val disabled: () -> Boolean = { false },
    public val onPress: (HoldDetails) -> Boolean = { true },
    public val onHold: (HoldCount) -> Boolean = { true },
    public val onEnd: (HoldEndDetails) -> Unit = {},
)

/**
 * Runs an action once a press has been held (ui-sdk `bindHold`). Feed it the element's pointer and key events;
 * [isHolding], [isHeld] and [delayMillis] are `data-holding`, `data-held` and `--hold-delay`. After the press,
 * [consumeClick] says whether the click that follows must be swallowed (a press that was held or canceled doesn't click).
 */
public class HoldState internal constructor(private val options: HoldOptions, private val scheduler: Scheduler) {
    /** `data-holding`: whether the element is pressed. */
    public var isHolding: Boolean = false
        private set

    /** `data-held`: whether the press has lasted past the delay. */
    public var isHeld: Boolean = false
        private set

    /** `--hold-delay`: the delay in milliseconds. */
    public val delay: Duration get() = options.delay

    private var input = HoldInput.Mouse
    private var origin = Point.Zero
    private var pointerId = 0
    private var count = 0
    private var holdTask: ScheduledTask? = null
    private var repeatTask: ScheduledTask? = null
    private var suppressClick = false
    private var keyPressed: String? = null

    /** Whether the click after the last press must be swallowed. True at most once. */
    public fun consumeClick(): Boolean = suppressClick.also { suppressClick = false }

    private fun begin(kind: HoldInput, at: Point, id: Int): Boolean {
        if (isHolding || options.disabled()) return false
        if (!options.onPress(HoldDetails(kind))) return false
        input = kind
        origin = at
        pointerId = id
        isHolding = true
        isHeld = false
        count = 0
        suppressClick = false
        holdTask = scheduler.schedule(options.delay.inWholeMilliseconds) { becomeHeld() }
        return true
    }

    private fun becomeHeld() {
        holdTask = null
        if (!isHolding) return
        isHeld = true
        run()
    }

    private fun run() {
        if (options.disabled()) {
            repeatTask = null
            return
        }
        count += 1
        val goOn = options.onHold(HoldCount(input, count))
        val every = options.repeat?.inWholeMilliseconds
        if (goOn && every != null && isHolding) {
            repeatTask = scheduler.schedule(every) { run() }
        }
    }

    private fun end(canceled: Boolean) {
        if (!isHolding) return
        holdTask?.cancel()
        repeatTask?.cancel()
        holdTask = null
        repeatTask = null
        val held = isHeld
        isHolding = false
        isHeld = false
        keyPressed = null
        suppressClick = held || canceled
        options.onEnd(HoldEndDetails(input, held, canceled))
    }

    /**
     * A pointer pressed the element. Presses are ignored for another mouse button, a second finger, a key held with Alt,
     * Control or Command, and an event an earlier handler prevented. Returns whether the press started.
     */
    public fun pointerDown(event: PointerInput): Boolean {
        if (event.button != 0 || event.alt || event.ctrl || event.meta || event.defaultPrevented) return false
        if (isHolding) return false
        return begin(event.kind.toHoldInput(), event.point, event.pointerId)
    }

    /** The pointer moved. Moving more than `tolerance` before the press is held cancels it. */
    public fun pointerMove(event: PointerInput) {
        if (!isHolding || isHeld || event.pointerId != pointerId || keyPressed != null) return
        if (event.point.distanceTo(origin) > options.tolerance) end(canceled = true)
    }

    /** The pointer lifted. */
    public fun pointerUp(event: PointerInput) {
        if (isHolding && event.pointerId == pointerId && keyPressed == null) end(canceled = false)
    }

    /** The browser took the pointer, like when a finger starts to scroll: cancels the press. */
    public fun pointerCancel() {
        if (isHolding) end(canceled = true)
    }

    /** Escape: cancels a press and returns true so the key goes no further (a popup around stays open). */
    public fun escape(): Boolean {
        if (!isHolding) return false
        end(canceled = true)
        return true
    }

    /** Focus left the element or the window: cancels the press. */
    public fun focusLost() {
        if (isHolding) end(canceled = true)
    }

    /** A key went down while the element has focus. Returns whether it started a press. */
    public fun keyDown(event: KeyInput): Boolean {
        if (event.key !in options.keys || event.hasShortcutModifier || event.repeat) return false
        if (isHolding) return false
        if (!begin(HoldInput.Keyboard, Point.Zero, -1)) return false
        keyPressed = event.key
        return true
    }

    /** A key came up. A short press clicks the element as a pointer's does. */
    public fun keyUp(event: KeyInput) {
        if (isHolding && keyPressed == event.key) end(canceled = false)
    }

    /** Removes the binding: a press under way ends without calling `onEnd`. */
    public fun dispose() {
        holdTask?.cancel()
        repeatTask?.cancel()
        isHolding = false
        isHeld = false
    }
}

/** Creates a [HoldState] (ui-sdk `bindHold`). */
public fun createHold(scheduler: Scheduler, options: HoldOptions): HoldState = HoldState(options, scheduler)

/**
 * The options of [RepeatState] (ui-sdk `bindRepeat` options).
 *
 * @param delay how long a press lasts before it starts repeating, in milliseconds.
 * @param repeat how often it steps again while held, in milliseconds.
 * @param keys the keys that press it while it has focus; empty leaves keys to the browser, which clicks once per key press.
 * @param disabled whether a press can't start, and a held one stops repeating.
 * @param onPress runs as a press starts; return false to ignore it.
 * @param onStep runs once for each press, then every [repeat] ms while held; return false to stop repeating.
 * @param onEnd runs once when a press ends, released or canceled, and after a click's step.
 */
public class RepeatOptions(
    public val delay: Duration = 400.milliseconds,
    public val repeat: Duration = 60.milliseconds,
    public val keys: List<String> = listOf(" ", "Enter"),
    public val disabled: () -> Boolean = { false },
    public val onPress: (HoldDetails) -> Boolean = { true },
    public val onStep: (HoldCount) -> Boolean = { true },
    public val onEnd: (RepeatEndDetails) -> Unit = {},
)

/**
 * Steps once as the element is pressed, then keeps stepping while it's held (ui-sdk `bindRepeat`). A mouse or a key
 * steps as it goes down; a finger or a pen steps when it lifts, or once it's held, so a scroll that starts on the button
 * never steps. While held, steps wait whenever the pointer is off the button ([setPointerOver]).
 */
public class RepeatState internal constructor(private val options: RepeatOptions, private val scheduler: Scheduler) {
    /** `data-holding`: whether the element is pressed. */
    public var isHolding: Boolean = false
        private set

    /** `data-held`: whether the press has lasted past the delay and is repeating. */
    public var isHeld: Boolean = false
        private set

    private var input = HoldInput.Mouse
    private var count = 0
    private var pointerId = 0
    private var over = true
    private var stopped = false
    private var keyPressed: String? = null
    private var delayTask: ScheduledTask? = null
    private var repeatTask: ScheduledTask? = null
    private var pressConsumedClick = false

    private fun begin(kind: HoldInput, id: Int): Boolean {
        if (isHolding || options.disabled()) return false
        if (!options.onPress(HoldDetails(kind))) return false
        input = kind
        pointerId = id
        isHolding = true
        isHeld = false
        count = 0
        over = true
        stopped = false
        pressConsumedClick = true
        if (kind == HoldInput.Mouse || kind == HoldInput.Keyboard) step()
        delayTask = scheduler.schedule(options.delay.inWholeMilliseconds) { startRepeating() }
        return true
    }

    private fun step() {
        if (options.disabled()) {
            stopped = true
            return
        }
        count += 1
        if (!options.onStep(HoldCount(input, count))) stopped = true
    }

    private fun startRepeating() {
        delayTask = null
        if (!isHolding) return
        isHeld = true
        if (over && !stopped) step()
        tick()
    }

    private fun tick() {
        if (!isHolding || stopped) return
        repeatTask = scheduler.schedule(options.repeat.inWholeMilliseconds) {
            repeatTask = null
            if (isHolding && !stopped) {
                if (over) step()
                tick()
            }
        }
    }

    private fun end(canceled: Boolean) {
        if (!isHolding) return
        delayTask?.cancel()
        repeatTask?.cancel()
        delayTask = null
        repeatTask = null
        val steppedByLift = !canceled && !isHeld && over && (input == HoldInput.Touch || input == HoldInput.Pen)
        if (steppedByLift) step()
        isHolding = false
        isHeld = false
        keyPressed = null
        if (canceled) pressConsumedClick = false
        options.onEnd(RepeatEndDetails(input, count))
    }

    /** A pointer pressed the element. Returns whether the press started. */
    public fun pointerDown(event: PointerInput): Boolean {
        if (event.button != 0 || event.alt || event.ctrl || event.meta || event.defaultPrevented || isHolding) return false
        return begin(event.kind.toHoldInput(), event.pointerId)
    }

    /** Whether the pointer is over the button: while held, repeats wait whenever it is off and go on when it comes back. */
    public fun setPointerOver(value: Boolean) {
        over = value
    }

    /** The pointer lifted. A finger or pen steps now unless the press was held or lifted off the button. */
    public fun pointerUp(event: PointerInput) {
        if (isHolding && event.pointerId == pointerId && keyPressed == null) end(canceled = false)
    }

    /** The browser took the pointer, like a scroll that starts on the button: ends without stepping. */
    public fun pointerCancel() {
        if (isHolding) end(canceled = true)
    }

    /** Escape: ends the press without a lift step and returns true so the key goes no further. */
    public fun escape(): Boolean {
        if (!isHolding) return false
        end(canceled = true)
        return true
    }

    /** Focus left the element or the window: ends the press. */
    public fun focusLost() {
        if (isHolding) end(canceled = true)
    }

    /** A key went down on the focused element. Returns whether it started a press. */
    public fun keyDown(event: KeyInput): Boolean {
        if (event.key !in options.keys || event.hasShortcutModifier || event.repeat || isHolding) return false
        if (!begin(HoldInput.Keyboard, -1)) return false
        keyPressed = event.key
        return true
    }

    /** A key came up. */
    public fun keyUp(event: KeyInput) {
        if (isHolding && keyPressed == event.key) end(canceled = false)
    }

    /**
     * A click arrived. The click after a press that already stepped is ignored (returns false); a bare click with no
     * press behind it, like a screen reader's, steps once with input [HoldInput.Click] and ends.
     */
    public fun click(): Boolean {
        if (pressConsumedClick) {
            pressConsumedClick = false
            return false
        }
        if (isHolding || options.disabled()) return false
        input = HoldInput.Click
        count = 0
        step()
        options.onEnd(RepeatEndDetails(HoldInput.Click, count))
        return true
    }

    /** Removes the binding: a press under way ends without calling `onEnd`. */
    public fun dispose() {
        delayTask?.cancel()
        repeatTask?.cancel()
        isHolding = false
        isHeld = false
    }
}

/** Creates a [RepeatState] (ui-sdk `bindRepeat`). */
public fun createRepeat(scheduler: Scheduler, options: RepeatOptions): RepeatState = RepeatState(options, scheduler)
