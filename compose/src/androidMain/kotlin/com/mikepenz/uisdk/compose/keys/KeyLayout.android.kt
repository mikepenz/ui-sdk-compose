package com.mikepenz.uisdk.compose.keys

import androidx.compose.ui.input.key.KeyEvent
import android.view.KeyEvent as AndroidKeyEvent

private const val MODIFIERS = AndroidKeyEvent.META_ALT_MASK or AndroidKeyEvent.META_CTRL_MASK or
    AndroidKeyEvent.META_META_MASK or AndroidKeyEvent.META_SHIFT_MASK or AndroidKeyEvent.META_CAPS_LOCK_ON

internal actual fun isAppleHost(): Boolean = false

// The right Alt is AltGr: what it types is what was meant.
internal actual fun KeyEvent.altComposes(): Boolean = nativeKeyEvent.metaState and AndroidKeyEvent.META_ALT_RIGHT_ON == 0

internal actual fun KeyEvent.layoutKey(): String? {
    val cp = nativeKeyEvent.getUnicodeChar(nativeKeyEvent.metaState and MODIFIERS.inv())
    // Another script (Cyrillic, Greek) is left to the key code, as for Ctrl chords.
    return if (cp in 0x21..0x7E) cp.toChar().lowercaseChar().toString() else null
}

internal actual fun trackKeyLayout() {}
