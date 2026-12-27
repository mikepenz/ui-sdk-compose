package com.mikepenz.uisdk.testing

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import com.mikepenz.uisdk.compose.semantics.UiRole
import kotlin.math.abs

// The patterns built from single controls: checkbox, switch and slider. Each checks every control under the root and puts
// its value back with the same input that changed it.

internal fun PatternCheck.checkboxes() {
    toggles(Role.Checkbox, "checkbox", states = 3)
}

internal fun PatternCheck.switches() {
    toggles(Role.Switch, "switch", states = 2)
}

/** Space and a click toggle, Enter does not, and a disabled one does neither. */
private fun PatternCheck.toggles(role: Role, noun: String, states: Int) {
    val controls = widgets("Role.$role") { it.role == role }.map { it.id }
    var cycle: List<Int>? = null
    for (id in controls) {
        val control = require(id, noun)
        requireName(control, noun)
        if (control.toggle == null) {
            problem(control, "has no toggle state; say whether it is on (uiRole with checked, or toggleableState)")
            continue
        }
        if (states == 2 && control.toggle == ToggleableState.Indeterminate) problem(control, "is a $noun in a mixed state; it is on or off")
        if (control.disabled) {
            staysWhenDisabled(id, "$noun's state")
            continue
        }
        fun state(): ToggleableState? = require(id, noun).toggle

        /** Repeats the input until the state is back; a mixed state is left to the app. */
        fun restore(to: ToggleableState?, name: String, again: () -> Unit) {
            for (i in 1 until states) {
                if (state() == to) return
                again()
            }
            if (state() != to && to != ToggleableState.Indeterminate) {
                problem(require(id, noun), "$name again should bring back ${word(to)}, but it is ${word(state())}")
            }
        }

        if (requestFocus(id)) {
            val visited = cycle ?: tabCycle().also { cycle = it }
            val tree = tree()
            if (visited.none { tree.node(it)?.isWithin(id) == true }) problem(require(id, noun), "takes focus, but Tab never reaches it")
            requestFocus(id)
            var before = state()
            pressKeepingFocus(Key.Spacebar)
            if (state() == before) {
                problem(require(id, noun), "Space should toggle it, but it stayed ${word(before)}")
            } else {
                restore(before, "Space") { pressKeepingFocus(Key.Spacebar) }
            }
            requestFocus(id)
            before = state()
            pressKeepingFocus(Key.Enter)
            if (state() != before) {
                problem(require(id, noun), "Enter changed it from ${word(before)} to ${word(state())}; only Space toggles a $noun")
                restore(before, "Space") { pressKeepingFocus(Key.Spacebar) }
            }
        } else {
            problem(require(id, noun), "cannot take focus, so a keyboard cannot reach it")
        }
        val before = state()
        if (click(id)) {
            if (state() == before) {
                problem(require(id, noun), "a click should toggle it, but it stayed ${word(before)}")
            } else {
                restore(before, "a click") { click(id) }
            }
        }
    }
}

private fun word(state: ToggleableState?): String = when (state) {
    ToggleableState.On -> "on"
    ToggleableState.Off -> "off"
    ToggleableState.Indeterminate -> "mixed"
    null -> "without a state"
}

/** Arrows, Page keys, Home, End and `SetProgress` on every element with a range that a user can set. */
internal fun PatternCheck.sliders() {
    val ranged = widgets("a ProgressBarRangeInfo (uiRole(UiRole.Slider) with valueNow)") {
        it.range != null && it.range != ProgressBarRangeInfo.Indeterminate
    }
    val settable = ranged.filter { node -> node.setProgressAction != null || node.subtree().any { it.focusable } }
    // Where some say they are a slider or spin button, the other ranges are something else, like a progress bar.
    val sliders = settable.filter { it.uiRole == UiRole.Slider || it.uiRole == UiRole.Spinner }.ifEmpty { settable }
    if (sliders.isEmpty()) stop(ranged.first(), "has a range but takes no focus and has no SetProgress, so a user cannot set it")
    var cycle: List<Int>? = null
    for (id in sliders.map { it.id }) {
        val slider = require(id, "slider")
        requireName(slider, "slider")
        if (slider.stateText == null && slider.text == null) {
            problem(slider, "has no text reading; write stateDescription so a screen reader says the value as the app shows it")
        }
        if (slider.disabled) {
            disabledSlider(id)
            continue
        }
        if (!requestFocus(id)) {
            problem(slider, "cannot take focus, so a keyboard cannot reach it")
            continue
        }
        val visited = cycle ?: tabCycle().also { cycle = it }
        val tree = tree()
        if (visited.none { tree.node(it)?.isWithin(id) == true }) problem(require(id, "slider"), "takes focus, but Tab never reaches it")
        requestFocus(id)
        sliderKeys(id)
    }
}

private fun PatternCheck.sliderKeys(id: Int) {
    fun node() = require(id, "slider")
    fun info(): ProgressBarRangeInfo = node().range ?: stop(node(), "lost its range")
    fun value() = info().current
    val span = info().range.endInclusive - info().range.start
    val epsilon = (abs(span) * 1e-4f).coerceAtLeast(1e-6f)
    fun same(a: Float, b: Float) = abs(a - b) <= epsilon
    fun key(key: Key): Float {
        pressKeepingFocus(key)
        return value()
    }

    val start = value()
    val across = horizontalArrows(node())

    // Home and End land on the last reachable values, which a step grid or a neighboring thumb can put short of the bounds.
    val end = key(Key.MoveEnd)
    val home = key(Key.MoveHome)
    val jumps = end > home + epsilon
    if (!jumps) {
        problem(node(), "Home and End should move it to its two ends, but Home gives $home and End gives $end")
    } else {
        if (end < start - epsilon) problem(node(), "End lowered the value, from $start to $end")
        if (home > start + epsilon) problem(node(), "Home raised the value, from $start to $home")
        for (forward in listOf(Key.DirectionUp, across.next)) {
            key(Key.MoveEnd)
            val after = key(forward)
            if (!same(after, end) && !same(after, home)) {
                problem(node(), "End should reach the last value, but ${keyName(forward)} still moved it from $end to $after")
            }
        }
        for (back in listOf(Key.DirectionDown, across.previous)) {
            key(Key.MoveHome)
            val after = key(back)
            if (!same(after, home) && !same(after, end)) {
                problem(node(), "Home should reach the first value, but ${keyName(back)} still moved it from $home to $after")
            }
        }
        key(Key.MoveHome)
    }

    /** Presses [up] and [down] from a value that has room for the first of the two. */
    fun pair(up: Key, down: Key) {
        val from = value()
        val atTop = if (jumps) same(from, end) else from >= info().range.endInclusive - epsilon
        val (first, second) = if (atTop) down to up else up to down
        val there = key(first)
        if (first == up && there <= from + epsilon) problem(node(), "${keyName(up)} should raise the value from $from, but it is $there")
        if (first == down && there >= from - epsilon) problem(node(), "${keyName(down)} should lower the value from $from, but it is $there")
        val back = key(second)
        if (second == up && back <= there + epsilon) problem(node(), "${keyName(up)} should raise the value from $there, but it is $back")
        if (second == down && back >= there - epsilon) problem(node(), "${keyName(down)} should lower the value from $there, but it is $back")
    }
    pair(Key.DirectionUp, Key.DirectionDown)
    pair(across.next, across.previous)
    pair(Key.PageUp, Key.PageDown)

    val set = node().setProgressAction
    if (set == null) {
        problem(node(), "has no SetProgress action, so an assistive technology cannot set it (semantics { setProgress { } })")
    } else if (jumps) {
        for (target in listOf(end, home)) {
            val action = require(id, "slider").setProgressAction ?: break
            val accepted = act { action(target) }
            if (!accepted || !same(value(), target)) {
                problem(node(), "SetProgress($target) should set the value, but it is ${value()}")
            }
        }
    }

    // Back to where it was.
    node().setProgressAction?.let { action ->
        val _ = act { action(start) }
    }
    if (!same(value(), start)) {
        key(Key.MoveHome)
        var steps = 0
        while (value() < start - epsilon && steps++ < MAX_RESTORE_STEPS) {
            val before = value()
            if (same(key(Key.DirectionUp), before)) break
        }
    }
}

private fun PatternCheck.disabledSlider(id: Int) {
    fun state() = require(id, "slider").range?.current
    val before = state()
    val set = require(id, "slider").setProgressAction
    if (set != null) {
        val range = require(id, "slider").range!!.range
        val _ = act { set(if (before == range.endInclusive) range.start else range.endInclusive) }
        if (state() != before) problem(require(id, "slider"), "is disabled but SetProgress still changed the value")
    }
    if (requestFocus(id)) {
        for (key in listOf(Key.DirectionUp, Key.DirectionDown, Key.MoveEnd, Key.MoveHome)) {
            press(key)
            if (state() != before) {
                problem(require(id, "slider"), "is disabled but ${keyName(key)} still changed the value")
                return
            }
        }
    }
}

private const val MAX_RESTORE_STEPS = 200
