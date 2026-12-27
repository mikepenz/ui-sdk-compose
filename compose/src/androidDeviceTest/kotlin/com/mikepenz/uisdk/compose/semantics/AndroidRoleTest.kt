package com.mikepenz.uisdk.compose.semantics

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.test.Test
import kotlin.test.assertEquals

/** The class names TalkBack is given, read from the `AccessibilityNodeInfo` tree of the window. */
@OptIn(ExperimentalTestApi::class)
class AndroidRoleTest {
    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation

    private fun classNames(): Map<String, String> {
        val _ = automation.clearCache()
        val out = mutableMapOf<String, String>()
        fun walk(node: AccessibilityNodeInfo) {
            val name = (node.contentDescription ?: node.text)?.toString()
            if (name != null && name !in out) out[name] = node.className.toString()
            for (i in 0 until node.childCount) node.getChild(i)?.let(::walk)
        }
        automation.rootInActiveWindow?.let(::walk)
        return out
    }

    /** The field itself: Compose gives its label to a child node of its own. */
    private fun fieldClassName(): String? {
        fun find(node: AccessibilityNodeInfo): AccessibilityNodeInfo? =
            if (node.isEditable) node else (0 until node.childCount).firstNotNullOfOrNull { i -> node.getChild(i)?.let(::find) }
        return automation.rootInActiveWindow?.let(::find)?.className?.toString()
    }

    @Test
    fun classNamesArriveAtTheNodeTree() = runComposeUiTest {
        val named = listOf(
            UiRole.TabList to "android.widget.TabWidget",
            UiRole.Combobox to "android.widget.Spinner",
            UiRole.Listbox to "android.widget.ListView",
            UiRole.Menu to "android.widget.ListView",
            UiRole.Tree to "android.widget.ListView",
            UiRole.Spinner to "android.widget.NumberPicker",
        )
        setContent {
            Column {
                named.forEach { (role, _) ->
                    BasicText(role.name, Modifier.size(100.dp, 20.dp).uiRole(role, label = role.name, valueNow = 1f))
                }
                BasicTextField(rememberTextFieldState(), Modifier.size(100.dp, 20.dp).uiRole(UiRole.Combobox, label = "text"))
            }
        }
        waitForIdle()
        // The tree of a new window is not there at once.
        waitUntil("the node tree", timeoutMillis = 10_000) { classNames().keys.containsAll(named.map { it.first.name } + "text") }
        val seen = classNames()
        named.forEach { (role, className) -> assertEquals(className, seen[role.name], "$role in $seen") }
        assertEquals("android.widget.EditText", fieldClassName(), "a text field keeps its class name")
    }
}
