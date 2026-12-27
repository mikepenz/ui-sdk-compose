package com.mikepenz.uisdk.compose

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType

@OptIn(InternalComposeUiApi::class)
internal actual fun testKeyDown(key: Key, codePoint: Int, shift: Boolean, ctrl: Boolean, alt: Boolean, meta: Boolean): KeyEvent =
    KeyEvent(
        key = key,
        type = KeyEventType.KeyDown,
        codePoint = codePoint,
        isCtrlPressed = ctrl,
        isMetaPressed = meta,
        isAltPressed = alt,
        isShiftPressed = shift,
    )

@OptIn(InternalComposeUiApi::class)
internal actual fun testKeyUp(key: Key): KeyEvent = KeyEvent(key = key, type = KeyEventType.KeyUp)
