package com.mikepenz.uisdk.testing

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import com.mikepenz.uisdk.compose.semantics.UiRole

// Disclosure and accordion: buttons that say whether they are expanded, and show and hide a panel.

/**
 * Whether the element says it is expanded, or null when it says neither: by its expand or collapse action, the SDK's
 * `aria-expanded`, or a state text of "Expanded" or "Collapsed".
 */
internal fun UiNode.expanded(): Boolean? = when {
    collapseAction != null -> true
    expandAction != null -> false
    popupExpanded != null -> popupExpanded
    stateText.equals("expanded", ignoreCase = true) -> true
    stateText.equals("collapsed", ignoreCase = true) -> false
    else -> null
}

internal fun PatternCheck.disclosure() {
    expanders(accordion = false)
}

internal fun PatternCheck.accordion() {
    expanders(accordion = true)
}

private fun PatternCheck.expanders(accordion: Boolean) {
    // A tree item and a combobox expand too, and have patterns of their own.
    val triggers = widgets("an expanded or collapsed state (expand/collapse actions)") {
        it.expanded() != null && it.uiRole != UiRole.TreeItem && it.uiRole != UiRole.Combobox
    }.map { it.id }
    val what = if (accordion) "header button" else "button"
    var cycle: List<Int>? = null
    for (id in triggers) {
        val trigger = require(id, what)
        requireName(trigger, what)
        if (trigger.role != Role.Button) problem(trigger, "shows and hides content, so it has Role.Button")
        if (accordion && trigger.selfAndAncestors().none { it.heading }) {
            problem(trigger, "sits in no heading; wrap each header button in an element with heading() semantics")
        }
        if (trigger.disabled) {
            val before = trigger.expanded()
            if (click(id) && node(id)?.expanded() != before) problem(node(id), "is disabled but a click still toggled it")
            continue
        }
        if (!requestFocus(id)) {
            problem(require(id, what), "cannot take focus, so a keyboard cannot reach it")
            continue
        }
        val visited = cycle ?: tabCycle().also { cycle = it }
        val tree = tree()
        if (visited.none { tree.node(it)?.isWithin(id) == true }) problem(require(id, what), "takes focus, but Tab never reaches it")
        for (key in listOf(Key.Enter, Key.Spacebar)) {
            toggle(id, triggers, keyName(key)) {
                requestFocus(id)
                pressKeepingFocus(key)
            }
        }
        toggle(id, triggers, "a click") { click(id) }
        val action = require(id, what).let { it.collapseAction ?: it.expandAction }
        if (action != null) {
            toggle(id, triggers, "its expand or collapse action") {
                val now = require(id, what).let { it.collapseAction ?: it.expandAction }
                if (now != null) {
                    val _ = act { now() }
                }
            }
        }
    }
}

/**
 * Checks that [input] on [id] flips its state and shows or hides content, then puts every trigger back: with the same
 * input, and Enter for the others an accordion moved.
 */
private fun PatternCheck.toggle(id: Int, triggers: List<Int>, name: String, input: () -> Unit) {
    fun states() = tree().let { tree -> triggers.map { tree.node(it)?.expanded() } }

    /** Everything under the root but the trigger itself. */
    fun content(): Set<Int> = scope().filterNot { it.isWithin(id) }.map { it.id }.toSet()

    val before = states()
    val was = require(id, "button").expanded()
    val contentBefore = content()
    input()
    val now = require(id, "button").expanded()
    if (now == was) {
        problem(require(id, "button"), "$name should toggle it, but it stayed ${if (was == true) "expanded" else "collapsed"}")
        return
    }
    val contentNow = content()
    if (now == true && (contentNow - contentBefore).isEmpty()) {
        problem(require(id, "button"), "says expanded after $name, but nothing appeared under the root")
    }
    if (now == false && (contentBefore - contentNow).isEmpty()) {
        problem(require(id, "button"), "says collapsed after $name, but nothing went away under the root")
    }
    if (!require(id, "button").disabled) input()
    for ((index, other) in triggers.withIndex()) {
        val current = node(other) ?: continue
        if (current.expanded() != before[index] && !current.disabled && requestFocus(other)) pressKeepingFocus(Key.Enter)
    }
    if (states() != before) problem(require(id, "button"), "$name again should put the panels back as they were")
}
