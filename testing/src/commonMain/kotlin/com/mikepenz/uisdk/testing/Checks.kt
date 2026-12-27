package com.mikepenz.uisdk.testing

import androidx.compose.ui.input.key.Key
import com.mikepenz.uisdk.compose.semantics.UiRole

// What several patterns share: names, one Tab stop, arrows over a list of items, disabled items.

/** The arrows that move forward and back along a list of items. */
internal data class Arrows(val next: Key, val previous: Key)

/** Reads the orientation from where the items are; a single item counts as [vertical]. */
internal fun arrowsFor(items: List<UiNode>, vertical: Boolean = true): Arrows {
    if (items.size < 2) return if (vertical) Arrows(Key.DirectionDown, Key.DirectionUp) else horizontalArrows(items.firstOrNull())
    val dx = items.maxOf { it.center.x } - items.minOf { it.center.x }
    val dy = items.maxOf { it.center.y } - items.minOf { it.center.y }
    return if (dy >= dx) Arrows(Key.DirectionDown, Key.DirectionUp) else horizontalArrows(items.first())
}

/** Right is forward, unless the element reads right to left. */
internal fun horizontalArrows(node: UiNode?): Arrows =
    if (node?.rtl == true) Arrows(Key.DirectionLeft, Key.DirectionRight) else Arrows(Key.DirectionRight, Key.DirectionLeft)

internal fun PatternCheck.requireName(node: UiNode, what: String) {
    if (node.name() == null) {
        problem(node, "has no name; give the $what a contentDescription (or text) that says what it is")
    }
}

/**
 * The elements `uiRole` calls a [role]; where none of them says so, those [otherwise] takes. A declared role is exact,
 * the platform semantics of a hand-written widget are a guess.
 */
internal fun List<UiNode>.ofRole(role: UiRole, otherwise: (UiNode) -> Boolean): List<UiNode> =
    filter { it.uiRole == role }.ifEmpty { filter(otherwise) }

/** Everything in the elements under the root that say they are a [role], else everything under the root. */
internal fun PatternCheck.within(role: UiRole): List<UiNode> {
    val all = scope()
    return all.filter { it.uiRole == role }.flatMap { it.subtree() }.ifEmpty { all }
}

/**
 * The elements under the root that match [filter]; none is a problem that ends the check. The message says how the check
 * finds its widgets, since a hand-written one without these semantics is invisible to it.
 */
internal fun PatternCheck.widgets(missing: String, filter: (UiNode) -> Boolean): List<UiNode> {
    val found = scope().filter(filter)
    if (found.isEmpty()) {
        stop(
            null,
            "the root has no element with $missing. Widgets are found by their semantics: use the ui-sdk component, " +
                "Modifier.uiRole(...) or the platform role",
        )
    }
    return found
}

/**
 * A composite's items, read again after every key. [current] is the item the keys act on: the one with focus, or the
 * highlighted one where focus stays elsewhere.
 */
internal class Composite(
    val check: PatternCheck,
    val noun: String,
    val items: () -> List<UiNode>,
    val current: () -> UiNode? = {
        val focused = check.focused()
        // The innermost item holding focus, since a tree's items may hold their children.
        items().lastOrNull { item -> focused?.isWithin(item.id) == true }
    },
)

/** The items from [start] one way up to the first enabled one; disabled items may be passed or stopped at. */
private fun scan(items: List<UiNode>, start: Int, step: Int): Pair<List<UiNode>, Boolean> {
    val passed = mutableListOf<UiNode>()
    var index = start
    while (index in items.indices) {
        passed.add(items[index])
        if (!items[index].disabled) return passed to true
        index += step
    }
    return passed to false
}

/** Presses [key] and checks the current item became one of [allowed]. */
private fun PatternCheck.expectMove(composite: Composite, key: Key, allowed: List<UiNode>, expected: String) {
    val from = composite.current()
    pressKeepingFocus(key)
    val to = composite.current()
    if (to != null && allowed.any { it.id == to.id }) return
    val outcome = when {
        to == null -> "no ${composite.noun} is current"
        to.id == from?.id -> "nothing moved"
        else -> "it went to ${to.describe()}"
    }
    val target = allowed.firstOrNull()?.describe() ?: "none"
    problem(from ?: allowed.firstOrNull(), "${keyName(key)} should move to $expected, $target, but $outcome")
    // Every later key would start from outside the items.
    if (to == null) stop()
}

/** One step forward or back. Past the end it may wrap or stay. */
internal fun PatternCheck.step(composite: Composite, key: Key, forward: Boolean) {
    val items = composite.items()
    val from = composite.current()
    val index = items.indexOfFirst { it.id == from?.id }
    if (index < 0) {
        expectMove(composite, key, scan(items, 0, 1).first, "the first ${composite.noun}")
        return
    }
    val step = if (forward) 1 else -1
    val (ahead, reached) = scan(items, index + step, step)
    val allowed = if (reached) {
        ahead
    } else {
        listOf(items[index]) + ahead + scan(items, if (forward) 0 else items.lastIndex, step).first
    }
    val expected = if (!reached) "nowhere or around" else "the ${if (forward) "next" else "previous"} ${composite.noun}"
    expectMove(composite, key, allowed, expected)
}

internal fun PatternCheck.home(composite: Composite) {
    expectMove(composite, Key.MoveHome, scan(composite.items(), 0, 1).first, "the first ${composite.noun}")
}

internal fun PatternCheck.end(composite: Composite) {
    val items = composite.items()
    expectMove(composite, Key.MoveEnd, scan(items, items.lastIndex, -1).first, "the last ${composite.noun}")
}

/** Home, forward, back, End and past the end, then back. Without [homeEnd] it walks to the end instead. */
internal fun PatternCheck.navigate(composite: Composite, arrows: Arrows, homeEnd: Boolean = true) {
    if (composite.items().size < 2) return
    if (homeEnd) home(composite)
    step(composite, arrows.next, forward = true)
    step(composite, arrows.previous, forward = false)
    if (homeEnd) {
        end(composite)
    } else {
        for (guard in composite.items().indices) {
            val items = composite.items()
            val index = items.indexOfFirst { it.id == composite.current()?.id }
            if (!scan(items, index + 1, 1).second) break
            step(composite, arrows.next, forward = true)
        }
    }
    step(composite, arrows.next, forward = true)
    step(composite, arrows.previous, forward = false)
}

/** Moves back to the item with [target] using the arrows, which also restores a selection that follows focus. */
internal fun PatternCheck.returnTo(composite: Composite, target: Int?, arrows: Arrows) {
    if (target == null) return
    for (guard in 0 until composite.items().size * 2) {
        val items = composite.items()
        val current = composite.current() ?: return
        if (current.id == target) return
        val to = items.indexOfFirst { it.id == target }
        val from = items.indexOfFirst { it.id == current.id }
        if (to < 0 || from < 0) return
        press(if (to > from) arrows.next else arrows.previous)
    }
}

/**
 * Focuses the composite's Tab stop (the [preferred] item first) and checks that Tab visits only that one of its items.
 * Returns the id of the item that took focus.
 */
internal fun PatternCheck.oneTabStop(composite: Composite, preferred: (UiNode) -> Boolean = { false }): Int {
    val items = composite.items()
    val entry = items.sortedByDescending(preferred).firstOrNull { !it.disabled && requestFocus(it.id) }
        ?: items.firstOrNull { requestFocus(it.id) }
        ?: stop(items.firstOrNull(), "no ${composite.noun} takes focus")
    val visited = tabCycle()
    val tree = tree()
    val stops = composite.items().filter { item -> visited.any { tree.node(it)?.isWithin(item.id) == true } }
    if (stops.size > 1) {
        problem(
            stops[1],
            "is a second Tab stop next to ${stops[0].describe()}; the ${composite.noun}s share one Tab stop and arrows move between them",
        )
    }
    requestFocus(entry.id)
    return entry.id
}

/** A disabled element must not react: a click, and Space and Enter where it takes focus, change nothing. */
internal fun PatternCheck.staysWhenDisabled(id: Int, what: String) {
    fun state(): List<String> = scope().map { it.stateLine() }
    val before = state()
    if (click(id) && state() != before) {
        problem(node(id), "is disabled but a click still changed the $what")
        return
    }
    if (requestFocus(id)) {
        for (key in listOf(Key.Spacebar, Key.Enter)) {
            press(key)
            if (state() != before) {
                problem(node(id), "is disabled but ${keyName(key)} still changed the $what")
                return
            }
        }
    }
}
