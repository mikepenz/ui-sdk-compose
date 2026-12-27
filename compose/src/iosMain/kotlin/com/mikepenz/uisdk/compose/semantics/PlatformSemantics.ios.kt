package com.mikepenz.uisdk.compose.semantics

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState

/** The roles that are one item among siblings. */
private val COUNTED = setOf(UiRole.Option, UiRole.MenuItem, UiRole.Radio, UiRole.Tab, UiRole.TreeItem)

/** Compose maps no role beyond a few traits on iOS; state text says the rest, see [platformStateParts]. */
internal actual fun SemanticsPropertyReceiver.platformRoleMapping(role: UiRole): Unit = Unit

internal actual fun SemanticsPropertyReceiver.platformStateParts(info: RoleInfo, strings: ScreenReaderStrings): List<String> {
    val parts = mutableListOf<String>()
    // A checkbox and a menu item have no trait. Without this a mixed checkbox says nothing of its state.
    if (info.role == UiRole.Checkbox || info.role == UiRole.MenuItem) {
        when (written?.getOrNull(SemanticsProperties.ToggleableState)) {
            ToggleableState.On -> parts += strings.checked
            ToggleableState.Off -> parts += strings.notChecked
            ToggleableState.Indeterminate -> parts += strings.mixed
            null -> Unit
        }
    }
    val index = info.index
    val count = info.count
    if (info.role in COUNTED && index != null && count != null && index in 0 until count) {
        parts += strings.position(index + 1, count)
    }
    return parts
}

internal actual fun platformRowLevel(level: Int, strings: ScreenReaderStrings): String? = if (level > 1) strings.level(level) else null

internal actual fun platformRowPosition(index: Int, count: Int, strings: ScreenReaderStrings): String? =
    if (index in 0 until count) strings.position(index + 1, count) else null
