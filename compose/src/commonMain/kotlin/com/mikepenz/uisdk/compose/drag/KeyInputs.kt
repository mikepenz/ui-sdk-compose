package com.mikepenz.uisdk.compose.drag

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEvent
import com.mikepenz.uisdk.compose.keys.toKeyChord
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.geometry.Rect as CoreRect

/** Reduces a Compose key event to the DOM-style [KeyInput] the core behaviors read. */
internal fun KeyEvent.toKeyInput(): KeyInput {
    val chord = toKeyChord()
    return KeyInput(key = chord.key, shift = chord.shift, alt = chord.alt, ctrl = chord.ctrl, meta = chord.meta)
}

internal fun Rect.toCore(): CoreRect = CoreRect(left.toDouble(), top.toDouble(), right.toDouble(), bottom.toDouble())

internal fun CoreRect.toUi(): Rect = Rect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
