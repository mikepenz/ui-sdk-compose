package com.mikepenz.uisdk.compose.nav

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeysDown

/** Presses [key] on the focused element while holding the given modifier keys. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.press(
    key: Key,
    shift: Boolean = false,
    ctrl: Boolean = false,
    meta: Boolean = false,
    alt: Boolean = false,
) {
    val mods = buildList {
        if (shift) add(Key.ShiftLeft)
        if (ctrl) add(Key.CtrlLeft)
        if (meta) add(Key.MetaLeft)
        if (alt) add(Key.AltLeft)
    }
    // Not onRoot(): on Android a text field's cursor and selection handles are popups with roots of their own.
    onAllNodes(isRoot()).onFirst().performKeyInput { withKeysDown(mods) { pressKey(key) } }
    waitForIdle()
}

/** Presses each of [keys] in turn on the focused element. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.pressAll(keys: List<Key>) {
    keys.forEach { press(it) }
}
