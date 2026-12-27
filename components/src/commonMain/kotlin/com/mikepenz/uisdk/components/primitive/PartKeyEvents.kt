package com.mikepenz.uisdk.components.primitive

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.mikepenz.uisdk.components.roving.toNav
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey

/** [toNav] with the editing keys a part can declare too. */
internal fun KeyEvent.toPartNav(): NavEvent? {
    if (type != KeyEventType.KeyDown) return null
    val editing = when (key) {
        Key.Backspace -> NavKey.Backspace
        Key.Delete -> NavKey.Delete
        Key.F2 -> NavKey.F2
        else -> return toNav()
    }
    return NavEvent(editing, 0, isShiftPressed, isCtrlPressed, isMetaPressed, isAltPressed)
}
