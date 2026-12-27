package com.mikepenz.uisdk.compose.semantics

import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.accessibilityClassName

/**
 * TalkBack names these from the class name. A spinner is given its own too: Compose derives `NumberPicker` from its
 * role and then replaces that with `ProgressBar` once the node has a value in a range.
 */
internal actual fun SemanticsPropertyReceiver.platformRoleMapping(role: UiRole) {
    val name = when (role) {
        UiRole.TabList -> "android.widget.TabWidget"
        UiRole.Combobox -> if (written?.isTextField == true) null else "android.widget.Spinner"
        UiRole.Listbox, UiRole.Menu, UiRole.Tree -> "android.widget.ListView"
        UiRole.Spinner -> if (written?.isTextField == true) null else "android.widget.NumberPicker"
        else -> null
    } ?: return
    if (written?.contains(SemanticsPropertiesAndroid.AccessibilityClassName) != true) accessibilityClassName = name
}

internal actual fun SemanticsPropertyReceiver.platformStateParts(info: RoleInfo, strings: ScreenReaderStrings): List<String> = emptyList()

internal actual fun platformRowLevel(level: Int, strings: ScreenReaderStrings): String? = null

internal actual fun platformRowPosition(index: Int, count: Int, strings: ScreenReaderStrings): String? = null
