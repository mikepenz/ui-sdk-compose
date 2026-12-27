package com.mikepenz.uisdk.compose.keys

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import com.mikepenz.uisdk.core.platform.KeyChord

private val namedKeys: Map<Key, String> = mapOf(
    Key.Enter to "Enter",
    Key.NumPadEnter to "Enter",
    Key.DirectionCenter to "Enter",
    Key.Escape to "Escape",
    Key.Tab to "Tab",
    Key.Backspace to "Backspace",
    Key.Delete to "Delete",
    Key.Insert to "Insert",
    Key.DirectionUp to "ArrowUp",
    Key.DirectionDown to "ArrowDown",
    Key.DirectionLeft to "ArrowLeft",
    Key.DirectionRight to "ArrowRight",
    Key.PageUp to "PageUp",
    Key.PageDown to "PageDown",
    Key.MoveHome to "Home",
    Key.MoveEnd to "End",
    Key.Spacebar to " ",
    Key.F1 to "F1", Key.F2 to "F2", Key.F3 to "F3", Key.F4 to "F4", Key.F5 to "F5", Key.F6 to "F6",
    Key.F7 to "F7", Key.F8 to "F8", Key.F9 to "F9", Key.F10 to "F10", Key.F11 to "F11", Key.F12 to "F12",
)

private val letterKeys: Map<Key, String> = mapOf(
    Key.A to "a", Key.B to "b", Key.C to "c", Key.D to "d", Key.E to "e", Key.F to "f", Key.G to "g",
    Key.H to "h", Key.I to "i", Key.J to "j", Key.K to "k", Key.L to "l", Key.M to "m", Key.N to "n",
    Key.O to "o", Key.P to "p", Key.Q to "q", Key.R to "r", Key.S to "s", Key.T to "t", Key.U to "u",
    Key.V to "v", Key.W to "w", Key.X to "x", Key.Y to "y", Key.Z to "z",
    Key.Zero to "0", Key.One to "1", Key.Two to "2", Key.Three to "3", Key.Four to "4",
    Key.Five to "5", Key.Six to "6", Key.Seven to "7", Key.Eight to "8", Key.Nine to "9",
    Key.NumPad0 to "0", Key.NumPad1 to "1", Key.NumPad2 to "2", Key.NumPad3 to "3", Key.NumPad4 to "4",
    Key.NumPad5 to "5", Key.NumPad6 to "6", Key.NumPad7 to "7", Key.NumPad8 to "8", Key.NumPad9 to "9",
)

private val modifierKeys: Set<Key> = setOf(
    Key.ShiftLeft, Key.ShiftRight, Key.CtrlLeft, Key.CtrlRight,
    Key.AltLeft, Key.AltRight, Key.MetaLeft, Key.MetaRight,
)

private val pressKeys: Set<Key> = setOf(Key.Enter, Key.NumPadEnter, Key.DirectionCenter, Key.Spacebar)

private fun codePointToString(cp: Int): String = if (cp < 0x10000) {
    cp.toChar().toString()
} else {
    val v = cp - 0x10000
    charArrayOf((0xD800 + (v shr 10)).toChar(), (0xDC00 + (v and 0x3FF)).toChar()).concatToString()
}

/**
 * Converts a Compose [KeyEvent] into the core [KeyChord] used by `matchesShortcut` (the DOM-style `key` value plus
 * the held modifiers).
 *
 * Named keys (Enter, Escape, arrows, Home/End, Space, F1-F12...) use their DOM names. Otherwise the produced printable
 * character wins, so keyboard layouts are respected; when a modifier turns the character into a control code
 * (Ctrl+B), the letter/digit of the [Key] is used instead. Unknown keys yield an empty `key`.
 *
 * Where Alt composes characters (Option on macOS, iOS and browsers on them; the left Alt of an Android key map), an Alt
 * chord names the key instead: Option+A is `a`, not `å`, so `"alt+a"` matches and a recorded chord reads as one. Elsewhere
 * Alt composes nothing and AltGr types what it types, so the character stays. The name follows the layout for letters and
 * digits on a desktop JVM, Android and the web (a German `z` is `z`); **on iOS it is the key's position on a US keyboard**,
 * since Compose does not report what the layout types without Option. A key the layout puts no letter or digit on keeps
 * the composed character (Option+, stays `≤`), except on Android, which names it. On a desktop JVM on macOS the dead-key
 * combinations (Option+E, I, N, U on a US keyboard) arrive as dead keys and name no letter.
 *
 * With [unshiftedKey] a chord with Shift names the key without what Shift composed, so Shift+1 is `1`, not `!`, and
 * Shift+A is `a`, not `A`; `shift` stays `true`, and chords without Shift are the same as without it. Android and the web
 * take the letter or digit from the layout. A desktop JVM and iOS report only the typed character: a typed letter is
 * lower-cased, and the digit keys are named by their digit (French Shift+`&` types `1` and is `1`). Punctuation is named
 * without Shift on Android only (`,`); elsewhere Shift+`,` stays what it types (`<` on a US keyboard).
 */
public fun KeyEvent.toKeyChord(unshiftedKey: Boolean = false): KeyChord = KeyChord(
    key = namedKeys[key] ?: characterKey(unshiftedKey),
    ctrl = isCtrlPressed,
    meta = isMetaPressed,
    shift = isShiftPressed,
    alt = isAltPressed,
)

private fun KeyEvent.characterKey(unshiftedKey: Boolean): String {
    val cp = utf16CodePoint
    // 0xFFFF is AWT's "no character".
    val typed = if (cp >= 0x20 && cp !in 0x7F..0x9F && cp != 0xFFFF) codePointToString(cp) else null
    if (isAltPressed && (optionComposes || altComposes())) {
        val layout = layoutKey()
        if (!layout.isNullOrEmpty()) return layout
        if (typed != null && typed.singleOrNull()?.let { it.code < 0x80 && it.isLetterOrDigit() } == true) return typed
        if (layout == null) letterKeys[key]?.let { return it }
    }
    if (unshiftedKey && isShiftPressed) unshiftedCharacter(typed)?.let { return it }
    return typed ?: letterKeys[key].orEmpty()
}

/** The key's letter or digit without Shift, `null` where the platform cannot tell. */
private fun KeyEvent.unshiftedCharacter(typed: String?): String? {
    val layout = layoutKey()
    if (!layout.isNullOrEmpty()) return layout
    typed?.singleOrNull()?.takeIf { it.isLetterOrDigit() }?.let { return it.lowercaseChar().toString() }
    // Only digits are taken from the Key: a punctuation key can report a letter's (French `?` is `Key.M` on macOS).
    return if (layout == null) letterKeys[key]?.takeIf { it.single().isDigit() } else null
}

/** Whether Alt made this press type a character other than its key's (Option+A, `å`), which a field would insert. */
internal fun KeyEvent.composedByAlt(chord: KeyChord): Boolean {
    if (!chord.alt || chord.ctrl || chord.meta) return false
    val cp = utf16CodePoint
    return cp > 0x20 && cp !in 0x7F..0x9F && cp != 0xFFFF && !codePointToString(cp).equals(chord.key, ignoreCase = true)
}

/**
 * Whether the platform "primary" shortcut modifier is held: Meta (Command) when [isApple], Ctrl otherwise
 * (ui-sdk's `mod`).
 */
public fun KeyEvent.isPrimaryModifier(isApple: Boolean): Boolean = if (isApple) isMetaPressed else isCtrlPressed

/** `true` when this event is a key going down (including auto-repeat). */
public val KeyEvent.isKeyDown: Boolean get() = type == KeyEventType.KeyDown

/** `true` when this event is a key being released. */
public val KeyEvent.isKeyUp: Boolean get() = type == KeyEventType.KeyUp

/**
 * `true` when the key is a bare modifier (Shift, Ctrl, Alt, Meta). Such presses never change the input modality
 * (they do not turn the focus ring on).
 */
public val KeyEvent.isModifierKey: Boolean get() = key in modifierKeys

/**
 * US-layout characters of the printable keys as `(unshifted, shifted)` pairs. Only a fallback for key events that carry
 * no code point (see [typedCodePoint]); a layout-aware `utf16CodePoint` always wins.
 */
private val typedFallback: Map<Key, Pair<Char, Char>> = buildMap {
    val letters = listOf(
        Key.A, Key.B, Key.C, Key.D, Key.E, Key.F, Key.G, Key.H, Key.I, Key.J, Key.K, Key.L, Key.M,
        Key.N, Key.O, Key.P, Key.Q, Key.R, Key.S, Key.T, Key.U, Key.V, Key.W, Key.X, Key.Y, Key.Z,
    )
    letters.forEachIndexed { i, k -> put(k, ('a' + i) to ('A' + i)) }
    val digits = listOf(Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)
    val numpad = listOf(
        Key.NumPad0, Key.NumPad1, Key.NumPad2, Key.NumPad3, Key.NumPad4,
        Key.NumPad5, Key.NumPad6, Key.NumPad7, Key.NumPad8, Key.NumPad9,
    )
    val shiftedDigits = ")!@#$%^&*("
    for (d in 0..9) {
        put(digits[d], ('0' + d) to shiftedDigits[d])
        put(numpad[d], ('0' + d) to ('0' + d))
    }
    put(Key.Spacebar, ' ' to ' ')
    put(Key.Grave, '`' to '~')
    put(Key.Minus, '-' to '_')
    put(Key.Equals, '=' to '+')
    put(Key.LeftBracket, '[' to '{')
    put(Key.RightBracket, ']' to '}')
    put(Key.Backslash, '\\' to '|')
    put(Key.Semicolon, ';' to ':')
    put(Key.Apostrophe, '\'' to '"')
    put(Key.Comma, ',' to '<')
    put(Key.Period, '.' to '>')
    put(Key.Slash, '/' to '?')
}

/**
 * The Unicode code point the key press typed, `0` when it typed none.
 *
 * The code point the platform reported (`utf16CodePoint`, layout aware) wins. Some platforms and synthetic events
 * (e.g. the Compose test keyboard's `pressKey(Key.A)`) report `0` for printable keys; for those the character is
 * derived from the [Key] as a documented US-layout fallback: letters `a`-`z` (upper case while Shift is held), digits
 * `0`-`9` (the shifted symbol `)!@#$%^&*(` while Shift is held; numpad digits stay digits), Space, and the punctuation
 * keys `` ` - = [ ] \ ; ' , . / `` (with their shifted counterparts). Space is always normalized to `32`.
 *
 * The fallback never applies to non-printable keys (arrows, Enter, Escape, function keys, modifiers...), nor while
 * Ctrl, Meta or Alt is held (a shortcut, not typing). Other layouts get their characters only through the platform's
 * code point.
 */
public val KeyEvent.typedCodePoint: Int
    get() {
        val reported = utf16CodePoint
        if (reported != 0) return reported
        if (key == Key.Spacebar) return ' '.code
        if (isCtrlPressed || isMetaPressed || isAltPressed) return 0
        val pair = typedFallback[key] ?: return 0
        return (if (isShiftPressed) pair.second else pair.first).code
    }

/** `true` for keys that activate the focused element, as for foundation's `clickable`: Enter, numpad Enter, D-pad center and Space. */
public val KeyEvent.isPressKey: Boolean get() = key in pressKeys
