package com.mikepenz.uisdk.compose

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent

/**
 * A key-down event with exactly the given code point (0 for a platform that reports none) and modifiers, for what
 * `performKeyInput` cannot produce. `KeyEvent` can only be built per platform.
 */
internal expect fun testKeyDown(
    key: Key,
    codePoint: Int = 0,
    shift: Boolean = false,
    ctrl: Boolean = false,
    alt: Boolean = false,
    meta: Boolean = false,
): KeyEvent

/** The release of [key], for a sequence with a release missing that `performKeyInput` would not allow. */
internal expect fun testKeyUp(key: Key): KeyEvent
