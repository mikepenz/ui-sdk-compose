package com.mikepenz.uisdk.core.platform

/**
 * A key press: the produced [key] (DOM-style `key` value such as `"b"`, `"Enter"`, `"ArrowUp"`, `" "`) and the held
 * modifiers. Build it from a platform key event on the Compose side.
 */
public data class KeyChord(
    val key: String,
    val ctrl: Boolean = false,
    val meta: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
)

/** A parsed shortcut: a normalized [key] (lower-case, aliases resolved) and the modifiers it requires. */
public data class Shortcut(
    val key: String,
    val ctrl: Boolean = false,
    val meta: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
)

private val keyAliases = mapOf(
    "space" to " ", "spacebar" to " ", "esc" to "escape", "return" to "enter", "del" to "delete",
    "up" to "arrowup", "down" to "arrowdown", "left" to "arrowleft", "right" to "arrowright",
    "plus" to "+", "ins" to "insert", "pgup" to "pageup", "pgdn" to "pagedown", "pagedn" to "pagedown",
)

private fun normalizeKey(key: String): String {
    val k = if (key == " ") " " else key.trim().lowercase()
    return keyAliases[k] ?: k
}

/**
 * Parses a shortcut string such as `"mod+shift+z mod+y"` into alternatives (space-separated). Tokens are joined with
 * `+`: `mod` (Meta on Apple, Ctrl elsewhere), `ctrl`/`control`, `meta`/`cmd`/`command`/`super`/`win`, `shift`,
 * `alt`/`option`/`opt`, and the key last (`"mod++"` or `"mod+plus"` for the plus key). Matching is case-insensitive.
 */
public fun parseShortcuts(spec: String, isApple: Boolean): List<Shortcut> =
    spec.split(' ', '\t', '\n').filter { it.isNotEmpty() }.map { parseOne(it, isApple) }

private fun parseOne(token: String, isApple: Boolean): Shortcut {
    val parts = if (token.endsWith("+") && token.length > 1) {
        token.dropLast(1).split('+').filter { it.isNotEmpty() } + "+"
    } else {
        token.split('+')
    }
    var ctrl = false
    var meta = false
    var shift = false
    var alt = false
    for (m in parts.dropLast(1)) {
        when (m.lowercase()) {
            "mod" -> if (isApple) meta = true else ctrl = true
            "ctrl", "control" -> ctrl = true
            "meta", "cmd", "command", "super", "win" -> meta = true
            "shift" -> shift = true
            "alt", "option", "opt" -> alt = true
            else -> throw IllegalArgumentException("Unknown modifier '$m' in shortcut '$token'")
        }
    }
    return Shortcut(normalizeKey(parts.last()), ctrl, meta, shift, alt)
}

/** Whether [chord] triggers [shortcut]: same key (case-insensitive) and exactly the same modifiers. */
public fun Shortcut.matches(chord: KeyChord): Boolean =
    normalizeKey(chord.key) == key && ctrl == chord.ctrl && meta == chord.meta && shift == chord.shift && alt == chord.alt

/**
 * Whether [chord] matches any alternative of [spec] (ui-sdk `matchesShortcut`). Only checks the match: it neither
 * consumes the event nor runs an action. Modifiers must match exactly, so `"mod+z"` does not match Ctrl+Shift+Z.
 */
public fun matchesShortcut(chord: KeyChord, spec: String, isApple: Boolean): Boolean =
    parseShortcuts(spec, isApple).any { it.matches(chord) }

private const val LRM = "\u200E"

private fun displayKey(key: String, isApple: Boolean): String = when (key) {
    " " -> "Space"
    "enter" -> if (isApple) "↵" else "Enter"
    "escape" -> if (isApple) "⎋" else "Esc"
    "backspace" -> if (isApple) "⌫" else "Backspace"
    "delete" -> if (isApple) "⌦" else "Del"
    "tab" -> if (isApple) "⇥" else "Tab"
    "arrowup" -> "↑"
    "arrowdown" -> "↓"
    "arrowleft" -> "←"
    "arrowright" -> "→"
    "pageup" -> "PageUp"
    "pagedown" -> "PageDown"
    else -> if (key.length == 1 || key.isEmpty()) key.uppercase() else key.replaceFirstChar { it.uppercaseChar() }
}

/**
 * Display label for the first alternative of [spec] (ui-sdk `formatShortcut`): `"⌘B"` on Apple, `"Ctrl+B"` elsewhere.
 * Modifier order is Control, Option/Alt, Shift, Command/Meta. With [bidiIsolate] the label is wrapped in two
 * left-to-right marks (U+200E) so it stays LTR in right-to-left text. Blank [spec] yields an empty string.
 */
public fun formatShortcut(spec: String, isApple: Boolean, bidiIsolate: Boolean = true): String {
    val s = parseShortcuts(spec, isApple).firstOrNull() ?: return ""
    val key = displayKey(s.key, isApple)
    val label = if (isApple) {
        buildString {
            if (s.ctrl) append('⌃')
            if (s.alt) append('⌥')
            if (s.shift) append('⇧')
            if (s.meta) append('⌘')
            append(key)
        }
    } else {
        buildList {
            if (s.ctrl) add("Ctrl")
            if (s.alt) add("Alt")
            if (s.shift) add("Shift")
            if (s.meta) add("Meta")
            add(key)
        }.joinToString("+")
    }
    return if (bidiIsolate) LRM + label + LRM else label
}

private fun ariaKey(key: String): String = when (key) {
    " " -> "Space"
    "arrowup" -> "ArrowUp"
    "arrowdown" -> "ArrowDown"
    "arrowleft" -> "ArrowLeft"
    "arrowright" -> "ArrowRight"
    "pageup" -> "PageUp"
    "pagedown" -> "PageDown"
    else -> if (key.length == 1) key.uppercase() else key.replaceFirstChar { it.uppercaseChar() }
}

/**
 * Value for `aria-keyshortcuts` (ui-sdk `ariaKeyshortcuts`): all alternatives, space-separated, e.g. `"mod+b"` is
 * `"Meta+B"` on Apple and `"Control+B"` elsewhere. Modifier order is Control, Alt, Shift, Meta.
 */
public fun ariaKeyshortcuts(spec: String, isApple: Boolean): String =
    parseShortcuts(spec, isApple).joinToString(" ") { s ->
        buildList {
            if (s.ctrl) add("Control")
            if (s.alt) add("Alt")
            if (s.shift) add("Shift")
            if (s.meta) add("Meta")
            add(ariaKey(s.key))
        }.joinToString("+")
    }
