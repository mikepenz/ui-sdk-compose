package com.mikepenz.uisdk.testing

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import com.mikepenz.uisdk.compose.semantics.UiRole

// Menu and menubar.

/** An item of a menu or menubar: something that acts, not a container of others. */
private fun UiNode.isMenuItem(): Boolean =
    (role == Role.Button || role == Role.Checkbox || role == Role.RadioButton || clickable || toggle != null) &&
        children.none { child -> child.subtree().any { it.focusable || it.clickable } }

private fun UiNode.opensMenu(): Boolean = hasPopup == "menu"

/** Says it is a menu. */
private fun UiNode.isMenu(): Boolean = uiRole == UiRole.Menu || popupRole == "menu"

/** A collection that says nothing else about itself, which a hand-written menu may be. */
private fun UiNode.mayBeMenu(): Boolean = isMenu() || (uiRole == null && collectionInfo != null)

/** The open menu at or under [from]: an element that says it is a menu, else the outermost collection. */
private fun menuIn(from: UiNode): UiNode? {
    val all = from.subtree()
    return all.firstOrNull { it.uiRole == UiRole.Menu } ?: all.firstOrNull { it.isMenu() } ?: all.firstOrNull { it.mayBeMenu() }
}

/** The open menus of every window. */
private fun openMenus(tree: UiTree): List<UiNode> = tree.all.filter { it.mayBeMenu() }

internal fun PatternCheck.menu() {
    fun container(): UiNode? {
        val tree = tree()
        val root = rootIn(tree)
        return root?.let { menuIn(it) ?: it.selfAndAncestors().firstOrNull { node -> node.mayBeMenu() } }
    }
    val menu = container() ?: stop(
        root(),
        "has no open menu: open it first, and give it uiRole(UiRole.Menu, count = ...), which is how it is found",
    )
    var menuId = menu.id
    fun items() = node(menuId)?.subtree()?.drop(1)?.ofRole(UiRole.MenuItem) { it.isMenuItem() }.orEmpty()
    if (items().isEmpty()) stop(menu, "owns no menu item (uiRole(UiRole.MenuItem) with a press)")
    for (item in items()) requireName(item, "menu item")
    val composite = Composite(this, "menu item", ::items)
    if (!hasFocus(menuId)) stop(require(menuId, "menu"), "is open, but focus is not in it; opening a menu moves focus into it")
    val arrows = Arrows(Key.DirectionDown, Key.DirectionUp)
    navigate(composite, arrows)

    for (item in items().filter { it.disabled }) {
        if (click(item.id) && node(menuId) == null) stop(null, "${item.describe()}: is disabled but a click closed the menu")
    }

    /** Escape closes, and focus goes back to the trigger. Returns what has focus then, or null when that is the wrong element. */
    fun escape(): Int? {
        val label = require(menuId, "menu").describe()
        press(Key.Escape)
        if (node(menuId) != null) stop(node(menuId), "Escape should close it")
        val tree = tree()
        val focused = tree.focused ?: stop(null, "$label: after Escape closed it, nothing has focus; focus goes back to what opened it")
        // A modal menu hides its trigger while open, so it is looked for now.
        val triggers = tree.all.filter { it.opensMenu() }
        if (triggers.isNotEmpty() && triggers.none { focused.isWithin(it.id) }) {
            problem(triggers.first(), "should get focus back when Escape closes its menu, but ${focused.describe()} has it")
            return null
        }
        return focused.id
    }

    /** Opens it again from what has focus after it closed, which must be what opened it. */
    fun reopen(trigger: Int): Boolean {
        val opener = require(trigger, "the element focus went back to")
        press(Key.Enter)
        var again = container()
        // A context menu's area is no button: it opens by its expand action.
        if (again == null && opener.role != Role.Button) {
            node(trigger)?.expandAction?.let { expand ->
                val _ = act { expand() }
                again = container()
            }
        }
        val opened = again
        if (opened == null) {
            problem(opener, "has focus after the menu closed, but Enter does not open it again; focus goes back to what opened it")
            return false
        }
        menuId = opened.id
        if (!hasFocus(menuId)) problem(opened, "opened with Enter, but focus stayed outside it")
        return true
    }

    val trigger = escape() ?: return
    if (!reopen(trigger)) return
    val item = items().firstOrNull { !it.disabled && !it.opensMenu() && it.toggle == null && it.selected == null } ?: return
    returnTo(composite, item.id, arrows)
    if (composite.current()?.id != item.id) return
    val before = tree().all.map { it.stateLine() }
    press(Key.Enter)
    if (node(menuId) != null) {
        if (tree().all.map { it.stateLine() } == before) problem(node(item.id), "Enter should activate it, but nothing happened")
        return
    }
    if (!hasFocus(trigger)) {
        problem(node(trigger), "should get focus back when an item closes the menu")
    } else {
        reopen(trigger)
    }
}

internal fun PatternCheck.menubar() {
    fun items() = within(UiRole.Menubar).filter { it.isMenuItem() }
    if (items().isEmpty()) stop(root(), "the root has no menubar item (a button that opens a menu)")
    for (item in items()) requireName(item, "menubar item")
    val bar = Composite(this, "menubar item", ::items)
    for (item in bar.items().filter { it.disabled }) {
        val before = openMenus(tree()).size
        if (click(item.id) && openMenus(tree()).size > before) problem(node(item.id), "is disabled but a click opened its menu")
    }
    if (bar.items().all { it.disabled }) return
    val stop = oneTabStop(bar)
    if (bar.items().size < 2) return
    val start = bar.current()?.id ?: stop
    val arrows = arrowsFor(bar.items(), vertical = false)
    navigate(bar, arrows)
    val opener = bar.items().firstOrNull { it.opensMenu() && !it.disabled }
    if (opener != null) {
        returnTo(bar, opener.id, arrows)
        if (bar.current()?.id == opener.id) opensAndCloses(opener.id)
    }
    returnTo(bar, start, arrows)
}

/** Enter opens the item's menu with focus inside; Escape closes it with focus back on the item. */
private fun PatternCheck.opensAndCloses(item: Int) {
    val before = openMenus(tree()).map { it.id }.toSet()
    press(Key.Enter)
    val menu = openMenus(tree()).firstOrNull { it.id !in before }
    if (menu == null) {
        problem(node(item), "Enter should open its menu")
        return
    }
    if (node(item)?.popupExpanded == false) problem(node(item), "has its menu open but says it is collapsed")
    if (!hasFocus(menu.id)) problem(menu, "opened, but focus stayed outside it; it moves into the menu")
    press(Key.Escape)
    if (node(menu.id) != null) {
        stop(node(menu.id), "Escape should close it")
    }
    if (!hasFocus(item)) problem(node(item), "should get focus back when Escape closes its menu")
}
