package com.mikepenz.uisdk.compose.semantics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.unit.dp
import java.awt.GraphicsEnvironment
import java.awt.Window
import javax.accessibility.AccessibleContext
import javax.accessibility.AccessibleRole
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The AWT roles a desktop screen reader is given, read from the `AccessibleContext` tree of a window. */
class DesktopRoleTest {
    private fun walk(context: AccessibleContext, out: MutableMap<String, AccessibleRole>) {
        context.accessibleName?.let { if (it !in out) out[it] = context.accessibleRole }
        for (i in 0 until context.accessibleChildrenCount) {
            context.getAccessibleChild(i)?.accessibleContext?.let { walk(it, out) }
        }
    }

    /** Skipped without a display. The window is off screen and takes no focus. */
    @Test
    fun rolesArriveAtAwt() {
        if (GraphicsEnvironment.isHeadless()) return
        val named = listOf(
            UiRole.Listbox to AccessibleRole.LIST,
            UiRole.Option to AccessibleRole.LIST_ITEM,
            UiRole.Menu to AccessibleRole.POPUP_MENU,
            UiRole.MenuItem to AccessibleRole.MENU_ITEM,
            UiRole.Tree to AccessibleRole.TREE,
            UiRole.TabList to AccessibleRole.PAGE_TAB_LIST,
            UiRole.Tab to AccessibleRole.PAGE_TAB,
            UiRole.Toolbar to AccessibleRole.TOOL_BAR,
            UiRole.Menubar to AccessibleRole.MENU_BAR,
            UiRole.Combobox to AccessibleRole.COMBO_BOX,
            UiRole.AlertDialog to AccessibleRole.ALERT,
            UiRole.Spinner to AccessibleRole.SPIN_BOX,
            UiRole.Button to AccessibleRole.PUSH_BUTTON,
        )
        var window: ComposeWindow? = null
        SwingUtilities.invokeAndWait {
            window = ComposeWindow().apply {
                type = Window.Type.UTILITY
                focusableWindowState = false
                setSize(400, 600)
                setLocation(-4000, -4000)
                setContent {
                    Column {
                        named.forEach { (role, _) ->
                            // A pane title is not an AWT name, so the alert dialog is named like the others.
                            BasicText(role.name, Modifier.size(100.dp, 20.dp).uiRole(role))
                        }
                        BasicText("checkable", Modifier.uiRole(UiRole.MenuItem, checked = true))
                        BasicTextField(rememberTextFieldState("field"), Modifier.size(100.dp, 20.dp).uiRole(UiRole.Combobox, label = "text"))
                    }
                }
                isVisible = true
            }
        }
        try {
            var seen = emptyMap<String, AccessibleRole>()
            var tries = 0
            while (seen.keys.size < named.size + 2 && tries++ < 200) {
                Thread.sleep(25)
                SwingUtilities.invokeAndWait { seen = buildMap { walk(window!!.accessibleContext, this) } }
            }
            named.forEach { (role, awt) -> assertEquals(awt, seen[role.name], "$role in $seen") }
            assertEquals(AccessibleRole.PUSH_BUTTON, seen["checkable"], "a checkable item keeps the derived role")
            assertTrue(seen["text"] != null && seen["text"] != AccessibleRole.COMBO_BOX, "a text field keeps its role: $seen")
        } finally {
            SwingUtilities.invokeAndWait { window?.dispose() }
        }
    }
}
