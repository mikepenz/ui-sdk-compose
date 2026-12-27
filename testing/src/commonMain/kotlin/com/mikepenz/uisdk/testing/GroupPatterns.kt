package com.mikepenz.uisdk.testing

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import com.mikepenz.uisdk.compose.semantics.UiRole

// The patterns whose items share one Tab stop: radio group, tabs and toolbar.

internal fun PatternCheck.radioGroup() {
    widgets("Role.RadioButton") { it.role == Role.RadioButton }
    val radios = Composite(this, "radio", { scope().filter { it.role == Role.RadioButton } })
    for (radio in radios.items()) {
        requireName(radio, "radio")
        if (radio.selected == null) problem(radio, "does not say whether it is selected")
    }
    fun checked() = radios.items().filter { it.selected == true }
    if (checked().size > 1) problem(checked()[1], "is a second selected radio; a radio group has one at most")
    val initial = checked().firstOrNull()?.id
    for (radio in radios.items().filter { it.disabled }) {
        val before = checked().map { it.id }
        if (click(radio.id) && checked().map { it.id } != before) problem(node(radio.id), "is disabled but a click selected it")
    }
    // A group that is disabled as a whole may leave the Tab order.
    if (radios.items().all { it.disabled }) return
    val stop = oneTabStop(radios) { it.selected == true }
    if (initial != null && stop != initial && radios.items().any { it.id == initial && !it.disabled }) {
        problem(require(stop, "radio"), "takes Tab, but the selected radio should")
    }
    if (radios.items().count { !it.disabled } < 2) return
    requestFocus(stop)
    val start = radios.current()?.id
    val across = horizontalArrows(radios.items().first())
    fun move(key: Key, forward: Boolean) {
        step(radios, key, forward)
        val current = radios.current() ?: return
        if (!current.disabled && current.selected != true) {
            problem(current, "${keyName(key)} moved here but did not select it; in a radio group the arrows select")
        }
    }
    move(Key.DirectionDown, forward = true)
    move(Key.DirectionUp, forward = false)
    move(across.next, forward = true)
    move(across.previous, forward = false)
    returnTo(radios, start, Arrows(Key.DirectionDown, Key.DirectionUp))
    val other = radios.items().firstOrNull { !it.disabled && it.selected != true }
    if (other != null && click(other.id)) {
        if (node(other.id)?.selected != true) problem(node(other.id), "a click should select it")
        if (initial != null) click(initial)
    }
}

internal fun PatternCheck.tabs() {
    widgets("Role.Tab") { it.role == Role.Tab }
    val tabs = Composite(this, "tab", { scope().filter { it.role == Role.Tab } })
    for (tab in tabs.items()) {
        requireName(tab, "tab")
        if (tab.selected == null) problem(tab, "does not say whether it is selected")
    }
    tabListName(tabs.items())
    fun selected() = tabs.items().filter { it.selected == true }
    if (selected().isEmpty()) problem(tabs.items().first(), "no tab is selected; one tab is always the active one")
    if (selected().size > 1) problem(selected()[1], "is a second selected tab; one tab is active")
    val initial = selected().firstOrNull()?.id
    for (tab in tabs.items().filter { it.disabled }) {
        val before = selected().map { it.id }
        if (click(tab.id) && selected().map { it.id } != before) problem(node(tab.id), "is disabled but a click selected it")
    }
    if (tabs.items().all { it.disabled }) return
    val stop = oneTabStop(tabs) { it.selected == true }
    if (initial != null && stop != initial) problem(require(stop, "tab"), "takes Tab, but the selected tab should")
    if (tabs.items().count { !it.disabled } < 2) return
    requestFocus(stop)
    val start = tabs.current()?.id
    val arrows = arrowsFor(tabs.items(), vertical = false)
    navigate(tabs, arrows)
    // Automatic tabs select on focus; manual ones on Enter and on Space.
    for (key in listOf(Key.Enter, Key.Spacebar)) {
        returnTo(tabs, start, arrows)
        step(tabs, arrows.next, forward = true)
        val tab = tabs.current() ?: break
        if (tab.disabled || tab.selected == true) continue
        pressKeepingFocus(key)
        if (node(tab.id)?.selected != true) problem(node(tab.id), "${keyName(key)} should activate the focused tab")
    }
    returnTo(tabs, start, arrows)
    if (start != null && node(start)?.selected != true) pressKeepingFocus(Key.Enter)
    val other = tabs.items().firstOrNull { !it.disabled && it.selected != true }
    if (other != null && click(other.id)) {
        if (node(other.id)?.selected != true) problem(node(other.id), "a click should select it")
        if (initial != null) click(initial)
    }
}

/** The list is the closest element around all tabs that says it is a group of choices, else the closest around them all. */
private fun PatternCheck.tabListName(tabs: List<UiNode>) {
    val around = tabs.first().ancestors().filter { candidate -> tabs.all { it.isWithin(candidate.id) } }.toList()
    val list = around.firstOrNull { it.uiRole == UiRole.TabList }
        ?: around.firstOrNull { it.selectableGroup }
        ?: around.firstOrNull()
        ?: return
    if (list.contentDescription == null && list.paneTitle == null) {
        problem(list, "the tab list has no name; give it a contentDescription that says what the tabs switch")
    }
}

internal fun PatternCheck.toolbar() {
    fun items() = within(UiRole.Toolbar).filter { node -> node.focusable && node.children.none { child -> child.subtree().any { it.focusable } } }
    if (items().isEmpty()) stop(null, "the root has no element that takes focus, so there is no toolbar control to check")
    val controls = Composite(this, "control", ::items)
    for (control in controls.items()) requireName(control, "control")
    val stop = oneTabStop(controls)
    for (control in controls.items().filter { it.disabled && (it.toggle != null || it.selected != null) }) {
        staysWhenDisabled(control.id, "control's state")
    }
    // In a text field the arrows move the caret, so the toolbar's own keys cannot be told apart from the outside.
    if (controls.items().size < 2 || controls.items().any { it.editableText != null }) return
    requestFocus(stop)
    val start = controls.current()?.id
    val arrows = arrowsFor(controls.items(), vertical = false)
    navigate(controls, arrows)
    returnTo(controls, start, arrows)
}
