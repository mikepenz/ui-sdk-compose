package com.mikepenz.uisdk.testing

import androidx.compose.ui.input.key.Key
import com.mikepenz.uisdk.compose.semantics.UiRole

// Dialog, alert dialog and combobox.

/** A dialog element: it says so, has Compose's `dialog()` (a modal popup, a dialog window), or is a titled pane. */
private fun UiNode.looksLikeDialog(): Boolean = saysItIsADialog() || isDialog || (popupRole == null && paneTitle != null)

private fun UiNode.saysItIsADialog(): Boolean =
    uiRole == UiRole.Dialog || uiRole == UiRole.AlertDialog || popupRole == "dialog" || popupRole == "alertdialog"

private fun UiNode.opensDialog(): Boolean = hasPopup == "dialog" || hasPopup == "alertdialog"

internal fun PatternCheck.dialog() {
    modalDialog(alert = false)
}

internal fun PatternCheck.alertDialog() {
    modalDialog(alert = true)
}

private fun PatternCheck.modalDialog(alert: Boolean) {
    val word = if (alert) "alert dialog" else "dialog"

    /** The dialog at or around the root; a dialog window's root holds the pane inside. */
    fun find(): UiNode? {
        val root = rootIn(tree()) ?: return null
        val all = root.subtree()
        return all.firstOrNull { it.saysItIsADialog() }
            ?: all.firstOrNull { it.looksLikeDialog() }
            ?: root.ancestors().firstOrNull { it.looksLikeDialog() }
    }
    val dialog = find() ?: stop(
        root(),
        "has no open $word: open it first, and give it uiRole(UiRole.Dialog, label = ...), a paneTitle, which is how it is found",
    )
    var id = dialog.id
    fun node() = require(id, word)

    val saysDialog = dialog.selfAndAncestors().any { it.isDialog }
    val title = dialog.subtree().firstNotNullOfOrNull { it.paneTitle }
    if (title == null) problem(dialog, "has no paneTitle, so a screen reader cannot say what opened")
    if (dialog.popupModal != true && !saysDialog) {
        problem(dialog, "does not say it is modal (PopupSemantics.Modal or Compose's dialog()); the $word pattern is a modal one")
    }
    if (alert) {
        if (dialog.popupRole != "alertdialog" && dialog.uiRole != UiRole.AlertDialog) {
            problem(dialog, "does not say it is an alert dialog (uiRole(UiRole.AlertDialog) or PopupSemantics.Role \"alertdialog\")")
        }
        if (dialog.description == null) problem(dialog, "has no description (uiDescription or PopupSemantics.Description) with its message")
    }
    if (!hasFocus(id)) stop(node(), "is open, but focus is not in it; opening a $word moves focus into it")

    // Tab and Shift+Tab move through what takes focus inside and never leave.
    val stops = node().subtree().drop(1).count { it.focusable && !it.disabled }
    for (shift in listOf(false, true)) {
        val from = focused()?.id
        var moved = false
        var left = false
        for (i in 0..stops) {
            press(Key.Tab, shift)
            if (!hasFocus(id)) {
                problem(node(), "is modal, but ${keyName(Key.Tab, shift)} moved focus out of it; Tab wraps inside")
                left = true
                break
            }
            if (focused()?.id != from) moved = true
        }
        if (!left && !moved && stops > 1) problem(node(), "${keyName(Key.Tab, shift)} does not move through its $stops controls")
        if (left) {
            val back = node().subtree().firstOrNull { it.focusable && !it.disabled } ?: break
            requestFocus(back.id)
        }
    }

    if (!hasFocus(id)) return
    val label = node().describe()
    press(Key.Escape)
    if (node(id) != null) stop(node(id), "Escape should close it")
    val tree = tree()
    val focused = tree.focused ?: stop(
        null,
        "$label: after Escape closed it, nothing has focus; focus goes back to what opened it, so open it from a focused trigger",
    )
    val triggers = tree.all.filter { it.opensDialog() }
    if (triggers.isNotEmpty() && triggers.none { focused.isWithin(it.id) }) {
        problem(triggers.first(), "should get focus back when Escape closes the $word, but ${focused.describe()} has it")
        return
    }
    // Open it again from its trigger, so the test finds it as it was. With nothing saying it opens a dialog, this is also
    // what shows that focus went back to the opener.
    val trigger = focused.id
    press(Key.Enter)
    val again = find()
    if (again == null) {
        if (triggers.isEmpty()) {
            notVerified(
                focused.describe(),
                "focus return",
                "it has focus after the $word closed, but Enter does not open it again; open the $word from a button before the check",
            )
        } else {
            problem(node(trigger), "Enter should open the $word")
        }
    } else {
        id = again.id
        if (!hasFocus(id)) problem(again, "opened with Enter, but focus stayed outside it")
    }
}

internal fun PatternCheck.combobox() {
    val boxes = scope().ofRole(UiRole.Combobox) { it.editableText != null }
    if (boxes.isEmpty()) widgets("editable text (a text field) or uiRole(UiRole.Combobox)") { false }
    var id = boxes.first().id
    fun box() = require(id, "combobox")
    requireName(box(), "combobox")
    if (box().popupExpanded == null) {
        problem(box(), "does not say whether its list is open (semantics { popupExpanded = open })")
    }
    if (box().disabled) {
        if (click(id) && box().popupExpanded == true) problem(box(), "is disabled but a click opened its list")
        if (requestFocus(id)) {
            press(Key.DirectionDown)
            if (box().popupExpanded == true) problem(box(), "is disabled but ArrowDown opened its list")
        }
        return
    }
    if (!requestFocus(id)) stop(box(), "cannot take focus")
    val visited = tabCycle()
    val tree = tree()
    if (visited.none { tree.node(it)?.isWithin(id) == true }) problem(box(), "takes focus, but Tab never reaches it")
    requestFocus(id)

    fun options() = tree().all.options()
    fun expanded() = box().popupExpanded ?: options().isNotEmpty()

    fun stays(key: Key) {
        if (!hasFocus(id)) stop(box(), "${keyName(key)} moved focus away; it stays in the input while the list is used")
    }

    fun escape() {
        press(Key.Escape)
        if (expanded()) stop(box(), "Escape should close its list")
        if (!hasFocus(id)) problem(box(), "should keep focus when Escape closes its list")
    }

    val wasOpen = expanded()
    if (wasOpen) escape()
    press(Key.DirectionDown)
    stays(Key.DirectionDown)
    if (!expanded()) stop(box(), "ArrowDown should open its list")
    if (options().isEmpty()) {
        problem(box(), "is open, but no option says whether it is selected (uiRole(UiRole.Option) with selected)")
    } else {
        activeOption(::box, ::options, ::stays)
    }
    escape()
    if (wasOpen) press(Key.DirectionDown)
}

/** ArrowDown and ArrowUp move the highlight while focus stays in the input, and each move is announced. */
private fun PatternCheck.activeOption(box: () -> UiNode, options: () -> List<UiNode>, stays: (Key) -> Unit) {
    fun active(): String? = box().activeDescendant

    fun announced(name: String) {
        if (test.announcements().none { name in it }) {
            problem(
                box(),
                "highlights \"$name\" without announcing it; a screen reader does not follow a highlight by itself " +
                    "(announce through LocalAnnouncer, with an AnnouncerHost around the content)",
            )
        }
    }

    if (active() == null) {
        press(Key.DirectionDown)
        stays(Key.DirectionDown)
    }
    val first = active() ?: stop(box(), "ArrowDown should highlight an option and name it (semantics { activeDescendant = ... })")
    if (options().count { !it.disabled } < 2) {
        announced(first)
        return
    }
    press(Key.DirectionDown)
    stays(Key.DirectionDown)
    val second = active()
    if (second == null || second == first) {
        problem(box(), "ArrowDown should move the highlight from \"$first\"")
        return
    }
    announced(second)
    press(Key.DirectionUp)
    stays(Key.DirectionUp)
    if (active() != first) {
        problem(box(), "ArrowUp should move the highlight back to \"$first\", but it is on \"${active()}\"")
    } else {
        announced(first)
    }
}
