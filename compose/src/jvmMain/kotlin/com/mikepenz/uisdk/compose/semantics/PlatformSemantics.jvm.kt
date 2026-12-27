package com.mikepenz.uisdk.compose.semantics

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.awtRole
import javax.accessibility.AccessibleRole

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun SemanticsPropertyReceiver.platformRoleMapping(role: UiRole) {
    val awt = when (role) {
        UiRole.Listbox -> AccessibleRole.LIST
        UiRole.Option -> AccessibleRole.LIST_ITEM
        UiRole.Menu -> AccessibleRole.POPUP_MENU
        // A checkable item keeps the role Compose derives, which reports its checked state.
        UiRole.MenuItem -> if (written?.contains(SemanticsProperties.ToggleableState) == true) null else AccessibleRole.MENU_ITEM
        UiRole.Tree -> AccessibleRole.TREE
        UiRole.TabList -> AccessibleRole.PAGE_TAB_LIST
        UiRole.Toolbar -> AccessibleRole.TOOL_BAR
        UiRole.Menubar -> AccessibleRole.MENU_BAR
        UiRole.Combobox -> if (written?.isTextField == true) null else AccessibleRole.COMBO_BOX
        UiRole.Dialog -> AccessibleRole.DIALOG
        UiRole.AlertDialog, UiRole.Alert -> AccessibleRole.ALERT
        UiRole.Spinner -> AccessibleRole.SPIN_BOX
        else -> null
    } ?: return
    // The key is internal to Compose; an AWT role the element set itself stays.
    if (written?.any { it.key.name == "AwtRole" } != true) awtRole = awt
}

internal actual fun SemanticsPropertyReceiver.platformStateParts(info: RoleInfo, strings: ScreenReaderStrings): List<String> = emptyList()

internal actual fun platformRowLevel(level: Int, strings: ScreenReaderStrings): String? = null

internal actual fun platformRowPosition(index: Int, count: Int, strings: ScreenReaderStrings): String? = null
