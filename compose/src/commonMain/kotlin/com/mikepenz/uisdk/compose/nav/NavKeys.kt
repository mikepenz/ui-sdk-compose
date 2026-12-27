package com.mikepenz.uisdk.compose.nav

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey

private val LETTER_KEYS: List<Key> = listOf(
    Key.A, Key.B, Key.C, Key.D, Key.E, Key.F, Key.G, Key.H, Key.I, Key.J, Key.K, Key.L, Key.M,
    Key.N, Key.O, Key.P, Key.Q, Key.R, Key.S, Key.T, Key.U, Key.V, Key.W, Key.X, Key.Y, Key.Z,
)

/**
 * Converts a Compose [KeyEvent] into the platform independent [NavEvent] of the core behaviors.
 *
 * Only key-down events convert (`null` for key-up). Printable characters use `utf16CodePoint`, never the physical key;
 * only when the platform reports none (a chord such as Ctrl+A reports a control code) does the physical key's letter, digit
 * or `*` stand in so shortcuts such as select-all stay recognizable. Ctrl and Meta are reported separately, `primary` is `ctrl || meta`.
 */
internal fun KeyEvent.toNavEvent(): NavEvent? {
    if (type != KeyEventType.KeyDown) return null
    val navKey = when (key) {
        Key.DirectionUp -> NavKey.ArrowUp
        Key.DirectionDown -> NavKey.ArrowDown
        Key.DirectionLeft -> NavKey.ArrowLeft
        Key.DirectionRight -> NavKey.ArrowRight
        Key.MoveHome -> NavKey.Home
        Key.MoveEnd -> NavKey.End
        Key.PageUp -> NavKey.PageUp
        Key.PageDown -> NavKey.PageDown
        Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> NavKey.Enter
        Key.Spacebar -> NavKey.Space
        Key.Escape -> NavKey.Escape
        Key.Tab -> NavKey.Tab
        Key.Backspace -> NavKey.Backspace
        Key.Delete -> NavKey.Delete
        Key.F2 -> NavKey.F2
        else -> null
    }
    val ctrl = isCtrlPressed
    val meta = isMetaPressed
    val alt = isAltPressed
    val shift = isShiftPressed
    if (navKey != null) return NavEvent(navKey, 0, shift, ctrl, meta, alt)
    var codePoint = utf16CodePoint
    if (codePoint in 0..CONTROL_MAX || codePoint == DEL) codePoint = physicalCharacter(key)
    return if (codePoint > 0) {
        NavEvent(NavKey.Character, codePoint, shift, ctrl, meta, alt)
    } else {
        NavEvent(NavKey.Other, 0, shift, ctrl, meta, alt)
    }
}

/** The character a physical key stands for when the platform reports none (chords, synthetic events), or `0`. */
private fun physicalCharacter(key: Key): Int {
    val letter = LETTER_KEYS.indexOf(key)
    return when {
        letter >= 0 -> 'a'.code + letter
        key == Key.NumPadMultiply -> '*'.code
        else -> DIGIT_KEYS.indexOf(key).let { if (it >= 0) '0'.code + it else 0 }
    }
}

private val DIGIT_KEYS: List<Key> = listOf(Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)

private const val CONTROL_MAX = 31
private const val DEL = 127

/**
 * Handles key-down events as [NavEvent]s before the children see them (`onPreviewKeyEvent`); return `true` from
 * [handler] to consume the key. Key-up events are never consumed.
 */
internal fun Modifier.onPreviewNavKey(handler: (NavEvent) -> Boolean): Modifier = onPreviewKeyEvent { e ->
    e.toNavEvent()?.let(handler) ?: false
}

/** Like [onPreviewNavKey] but for events a focused child did not consume (`onKeyEvent`). */
internal fun Modifier.onNavKey(handler: (NavEvent) -> Boolean): Modifier = onKeyEvent { e ->
    e.toNavEvent()?.let(handler) ?: false
}
