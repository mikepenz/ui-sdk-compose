@file:OptIn(ExperimentalWasmJsInterop::class)

package com.mikepenz.uisdk.compose.keys

import androidx.compose.ui.input.key.Key
import com.mikepenz.uisdk.compose.testKeyDown
import kotlin.test.Test
import kotlin.test.assertEquals

private fun press(code: String, key: String, keyCode: Int): Unit =
    js("window.dispatchEvent(new KeyboardEvent('keydown', { code, key, keyCode }))")

/** The browser's `code` is the key's position; what the layout types there is its `keyCode`. */
class KeyLayoutDomTest {
    private fun optionPress(key: Key, char: Char): String =
        testKeyDown(key, codePoint = char.code, shift = false, ctrl = false, alt = true, meta = false).toKeyChord().key

    @Test
    fun anOptionChordIsNamedAfterTheLayout() {
        val before = optionComposes
        optionComposes = true
        try {
            trackKeyLayout()
            // German: the key in the US Y position types z.
            press("KeyY", "Ω", 90)
            assertEquals("z", optionPress(Key.Y, 'Ω'))
            // French: the key in the US M position types a comma, which is no letter to name.
            press("KeyM", "∞", 188)
            assertEquals("∞", optionPress(Key.M, '∞'))
        } finally {
            optionComposes = before
        }
    }

    private fun shiftPress(key: Key, char: Char): String =
        testKeyDown(key, codePoint = char.code, shift = true).toKeyChord(unshiftedKey = true).key

    @Test
    fun aShiftChordIsNamedAfterTheDomKeyCode() {
        trackKeyLayout()
        // German: Shift+7 types a slash.
        press("Digit7", "/", 55)
        assertEquals("7", shiftPress(Key.Seven, '/'))
        // Dvorak: the key in the US Q position types a quote, which is no letter or digit to name.
        press("KeyQ", "\"", 222)
        assertEquals("\"", shiftPress(Key.Q, '"'))
    }
}
