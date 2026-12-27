package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.drag.DragOptions
import com.mikepenz.uisdk.core.drag.DragSession
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.drag.bindDrag
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.geometry.clampTo
import com.mikepenz.uisdk.core.geometry.formatNumber
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.toChangeSource
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.math.round

/** The two values an area picks, `x` left to right and `y` bottom to top. */
public data class AreaValue(val x: Double, val y: Double)

/** One axis of an area: its range, step and the [label] screen readers hear (an unlabeled axis reads as X or Y). */
public data class AreaAxis(
    val min: Double = 0.0,
    val max: Double = 1.0,
    val step: Double = 0.01,
    val label: String? = null,
)

/** Why an area's value changed (ui-sdk `AreaReason`). */
public enum class AreaReason(override val id: String) : ChangeReason {
    /** A press on the surface moved the value. */
    TrackPress("track-press"),

    /** The pointer moved while pressed. */
    Drag("drag"),

    /** A key on the thumb stepped the value. */
    StepKey("step-key"),

    /** Your code called [AreaState.set]. */
    Imperative("imperative"),
}

/** What the area's thumb exposes as a slider: the x axis values and the text describing both axes. */
public data class AreaThumbSemantics(
    /** The x value. */
    val valueNow: Double,
    /** The x axis minimum. */
    val valueMin: Double,
    /** The x axis maximum. */
    val valueMax: Double,
    /** The text screen readers hear for both axes. */
    val valueText: String,
    /** Whether the area is disabled. */
    val disabled: Boolean,
)

/**
 * The options of [AreaState] (ui-sdk `createArea` options).
 *
 * @param set asks for a new value and returns whether it went through; runs only when the snapped value differs.
 * @param x the x axis, left to right.
 * @param y the y axis, bottom to top, like a chart.
 * @param valueText the text screen readers hear. Defaults to each axis's label and percentage.
 * @param onCommit runs when a press or drag ends, or a key changed the value, with the value it ended on.
 * @param disabled whether it can't change. Turning it on during a drag ends the drag and commits.
 * @param rtl whether the layout runs right to left, mirroring the x axis for the pointer and the keys.
 */
public class AreaOptions(
    public val set: (AreaValue, ChangeDetails<AreaReason>) -> Boolean,
    public val x: () -> AreaAxis = { AreaAxis() },
    public val y: () -> AreaAxis = { AreaAxis() },
    public val valueText: ((AreaValue) -> String)? = null,
    public val onCommit: (AreaValue, ChangeDetails<AreaReason>) -> Unit = { _, _ -> },
    public val disabled: () -> Boolean = { false },
    public val rtl: () -> Boolean = { false },
)

/**
 * Picks two values at once by placing a point on a surface (ui-sdk `createArea`). A press jumps the thumb under the
 * pointer and a drag follows it even past the edges; keys step each axis.
 */
public class AreaState internal constructor(initial: AreaValue, private val options: AreaOptions) {
    /** The current value. */
    public var value: AreaValue = initial
        private set

    private var session: DragSession? = null
    private var lastReason: AreaReason = AreaReason.Imperative
    private var lastDetails: ChangeDetails<AreaReason>? = null

    /** Replaces the value from outside, like a controlled owner. */
    public fun updateValue(next: AreaValue) {
        value = next
    }

    private fun snap(v: Double, axis: AreaAxis): Double {
        val snapped = if (axis.step > 0.0) axis.min + round((v - axis.min) / axis.step) * axis.step else v
        return clampTo(snapped, axis.min, axis.max)
    }

    private fun clean(v: Double): Double = round(v * 1e9) / 1e9

    private fun change(next: AreaValue, reason: AreaReason, source: ChangeSource, force: Boolean = false): Boolean {
        val axisX = options.x()
        val axisY = options.y()
        val snapped = AreaValue(clean(snap(next.x, axisX)), clean(snap(next.y, axisY)))
        if (snapped == value) return false
        if (options.disabled() && !force) return false
        val details = ChangeDetails(reason, source)
        if (!options.set(snapped, details) || details.canceled) return false
        value = snapped
        lastReason = reason
        lastDetails = details
        return true
    }

    /** Sets the value from code (ui-sdk `area.set`): snapped, kept in range, reason `imperative`, works while disabled and doesn't commit. */
    public fun set(next: AreaValue): Boolean = change(next, AreaReason.Imperative, ChangeSource.Programmatic, force = true)

    /** Where the value sits on each axis, from 0 to 1, with y from the bottom (ui-sdk `fractions`). */
    public fun fractions(): AreaValue {
        val ax = options.x()
        val ay = options.y()
        val fx = if (ax.max == ax.min) 0.0 else (value.x - ax.min) / (ax.max - ax.min)
        val fy = if (ay.max == ay.min) 0.0 else (value.y - ay.min) / (ay.max - ay.min)
        return AreaValue(fx.coerceIn(0.0, 1.0), fy.coerceIn(0.0, 1.0))
    }

    /** The text screen readers hear, like "Warmth 30%, Energy 70%". */
    public fun valueText(): String {
        options.valueText?.let { return it(value) }
        val f = fractions()
        val x = "${options.x().label ?: "X"} ${formatNumber(round(f.x * 100))}%"
        val y = "${options.y().label ?: "Y"} ${formatNumber(round(f.y * 100))}%"
        return "$x, $y"
    }

    /** The thumb as one slider: its value, range and text, with [AreaThumbSemantics.disabled] set when it is off. */
    public fun thumbSemantics(): AreaThumbSemantics {
        val ax = options.x()
        return AreaThumbSemantics(value.x, ax.min, ax.max, valueText(), options.disabled())
    }

    private fun commitCurrent(event: ChangeDetails<AreaReason>?) {
        val details = event ?: lastDetails ?: ChangeDetails(lastReason, ChangeSource.Mouse)
        options.onCommit(value, details)
    }

    private fun valueAtPointer(rect: Rect, x: Double, y: Double): AreaValue {
        val ax = options.x()
        val ay = options.y()
        var fx = if (rect.width <= 0.0) 0.0 else (x - rect.left) / rect.width
        if (options.rtl()) fx = 1.0 - fx
        val fy = if (rect.height <= 0.0) 0.0 else 1.0 - (y - rect.top) / rect.height
        fx = fx.coerceIn(0.0, 1.0)
        val clampedY = fy.coerceIn(0.0, 1.0)
        return AreaValue(ax.min + fx * (ax.max - ax.min), ay.min + clampedY * (ay.max - ay.min))
    }

    /**
     * A press on the surface [rect]: jumps the value under the pointer and follows it until the pointer lifts, even past
     * the edges. Returns the [DragSession] to feed the pointer's later events to, or null when disabled or not the primary
     * button. [onCommit][AreaOptions.onCommit] runs when the pointer lifts, even if the press left the value where it was.
     */
    public fun pointerDown(down: PointerInput, rect: Rect): DragSession? {
        if (down.button != 0 || down.defaultPrevented || options.disabled()) return null
        session?.stop()
        val source = down.kind.toChangeSource()
        lastDetails = ChangeDetails(AreaReason.TrackPress, source)
        lastReason = AreaReason.TrackPress
        change(valueAtPointer(rect, down.x, down.y), AreaReason.TrackPress, source)
        val s = bindDrag(
            down,
            DragOptions(
                onMove = { sample ->
                    if (options.disabled()) {
                        session?.stop()
                        session = null
                        commitCurrent(lastDetails)
                    } else {
                        change(valueAtPointer(rect, sample.x, sample.y), AreaReason.Drag, source)
                    }
                },
                onEnd = { _, canceled ->
                    session = null
                    if (!canceled) commitCurrent(lastDetails)
                },
            ),
        )
        session = s
        return s
    }

    /**
     * Steps the value from a key on the thumb: arrows step each axis (Shift: ten steps, Left and Right swap in right to
     * left), Page Up and Page Down move y by a tenth of its range, Home and End take x to its ends. Keys with Alt, Control or
     * Command are left for the app. Returns whether it handled the key.
     */
    public fun keydown(input: KeyInput): Boolean {
        if (options.disabled() || input.hasShortcutModifier) return false
        val ax = options.x()
        val ay = options.y()
        val mult = if (input.shift) 10.0 else 1.0
        val flip = if (options.rtl()) -1.0 else 1.0
        val next = when (input.key) {
            "ArrowRight" -> AreaValue(value.x + ax.step * mult * flip, value.y)
            "ArrowLeft" -> AreaValue(value.x - ax.step * mult * flip, value.y)
            "ArrowUp" -> AreaValue(value.x, value.y + ay.step * mult)
            "ArrowDown" -> AreaValue(value.x, value.y - ay.step * mult)
            "PageUp" -> AreaValue(value.x, value.y + (ay.max - ay.min) / 10)
            "PageDown" -> AreaValue(value.x, value.y - (ay.max - ay.min) / 10)
            "Home" -> AreaValue(ax.min, value.y)
            "End" -> AreaValue(ax.max, value.y)
            else -> return false
        }
        if (change(next, AreaReason.StepKey, ChangeSource.Keyboard)) commitCurrent(lastDetails)
        return true
    }

    /** Stops any drag without committing, for when the component goes away. */
    public fun dispose() {
        session?.stop()
        session = null
    }
}

/** Creates an [AreaState] (ui-sdk `createArea`). */
public fun createArea(initial: AreaValue, options: AreaOptions): AreaState = AreaState(initial, options)
