package com.mikepenz.uisdk.compose

import android.os.SystemClock
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.nativeKeyCode
import android.view.KeyEvent as AndroidKeyEvent

internal actual fun testKeyDown(key: Key, codePoint: Int, shift: Boolean, ctrl: Boolean, alt: Boolean, meta: Boolean): KeyEvent {
    var state = 0
    if (shift) state = state or AndroidKeyEvent.META_SHIFT_ON or AndroidKeyEvent.META_SHIFT_LEFT_ON
    if (ctrl) state = state or AndroidKeyEvent.META_CTRL_ON or AndroidKeyEvent.META_CTRL_LEFT_ON
    if (alt) state = state or AndroidKeyEvent.META_ALT_ON or AndroidKeyEvent.META_ALT_LEFT_ON
    if (meta) state = state or AndroidKeyEvent.META_META_ON or AndroidKeyEvent.META_META_LEFT_ON
    val now = SystemClock.uptimeMillis()
    val event = object : AndroidKeyEvent(now, now, AndroidKeyEvent.ACTION_DOWN, key.nativeKeyCode, 0, state) {
        // The key map of the virtual keyboard would otherwise supply one.
        override fun getUnicodeChar(): Int = codePoint
    }
    return KeyEvent(event)
}

internal actual fun testKeyUp(key: Key): KeyEvent = KeyEvent(AndroidKeyEvent(AndroidKeyEvent.ACTION_UP, key.nativeKeyCode))
