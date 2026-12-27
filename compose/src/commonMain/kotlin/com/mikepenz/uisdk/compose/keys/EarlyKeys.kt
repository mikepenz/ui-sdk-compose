package com.mikepenz.uisdk.compose.keys

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextRange

/**
 * Keeps what is typed while a text field is not there yet: between the key that opens a search popup and the moment its
 * field has focus, keys would be lost. Create it with [rememberEarlyKeys], call [arm] when you open the popup, pass the
 * key events that reach you meanwhile to [offer] (a root or trigger `onPreviewKeyEvent`) and put
 * [earlyKeysTarget] on the field.
 *
 * It swallows what it keeps, so it always ends: when the target takes focus or leaves the composition, on Escape or Tab,
 * on Enter, when the window loses focus and when it leaves the composition itself. On the web an armed [EarlyKeys] also
 * reads the keys from the page, so that they arrive while nothing in the canvas has focus.
 *
 * Only what one key press types is kept: input method (IME) composition needs the real field.
 */
@Stable
public class EarlyKeys internal constructor(private val text: TextFieldState) {
    internal var onEnter: () -> Unit = {}
    private var armed = false
    private var targetFocused = false
    private var stopCapture: (() -> Unit)? = null

    /** Keys whose key-down was kept, so that their key-up is not left to act on something else. */
    private val kept = HashSet<Key>()

    /** Starts keeping keys. Does nothing while the target has focus. */
    public fun arm() {
        if (armed || targetFocused) return
        armed = true
        stopCapture = captureEarlyKeys(::press)
    }

    /** Stops keeping keys; what was typed stays in the text. */
    public fun disarm() {
        armed = false
        stopCapture?.invoke()
        stopCapture = null
    }

    /**
     * Gives [event] to the capture; `true` when it was kept (consume it). While armed, typed characters are written to
     * the text at its selection, Backspace deletes and Enter runs `onEnter` and ends the capture. Escape and Tab end it
     * too but are not kept, so that the popup still closes and focus still moves; shortcuts with Ctrl or Meta, arrows and
     * other keys pass as well.
     */
    public fun offer(event: KeyEvent): Boolean {
        if (event.type == KeyEventType.KeyUp) return kept.remove(event.key)
        if (event.type != KeyEventType.KeyDown) return false
        // A new press: the release of the last one of this key went elsewhere, to the field by now.
        kept.remove(event.key)
        if (!armed) return false
        val name = when (event.key) {
            Key.Escape -> "Escape"
            Key.Tab -> "Tab"
            Key.Backspace -> "Backspace"
            Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> "Enter"
            else -> {
                val code = event.typedCodePoint
                if (code < 0x20 || code in 0x7F..0x9F) return false
                characters(code)
            }
        }
        val handled = press(name, event.isCtrlPressed, event.isMetaPressed, event.isAltPressed)
        if (handled) kept.add(event.key)
        return handled
    }

    /** One key, named as the DOM names it: a single typed character, or `Enter`, `Backspace`, `Escape`, `Tab`... */
    internal fun press(name: String, ctrl: Boolean, meta: Boolean, alt: Boolean): Boolean {
        if (!armed) return false
        if (name == "Escape" || name == "Tab") {
            disarm()
            return false
        }
        // Ctrl with Alt is how AltGr arrives, which types.
        if (meta || (ctrl && !alt)) return false
        return when {
            name == "Enter" -> {
                disarm()
                onEnter()
                true
            }
            name == "Backspace" -> {
                delete()
                true
            }
            name.isOneCharacter() -> {
                insert(name)
                true
            }
            else -> false
        }
    }

    internal fun targetChanged(focused: Boolean) {
        targetFocused = focused
        if (focused) disarm()
    }

    private fun insert(typed: String) = text.edit {
        val start = selection.min
        replace(start, selection.max, typed)
        selection = TextRange(start + typed.length)
    }

    private fun delete() = text.edit {
        var start = selection.min
        val end = selection.max
        if (start == end) {
            if (start == 0) return@edit
            start--
            if (start > 0 && asCharSequence()[start].isLowSurrogate() && asCharSequence()[start - 1].isHighSurrogate()) start--
        }
        replace(start, end, "")
        selection = TextRange(start)
    }

    private fun characters(code: Int): String = if (code < 0x10000) {
        code.toChar().toString()
    } else {
        val v = code - 0x10000
        charArrayOf((0xD800 + (v shr 10)).toChar(), (0xDC00 + (v and 0x3FF)).toChar()).concatToString()
    }

    private fun String.isOneCharacter(): Boolean = length == 1 || (length == 2 && this[0].isHighSurrogate())
}

/**
 * Creates an [EarlyKeys] that types into [text]. [onEnter] runs when Enter is pressed before the field has focus (choose
 * the first result, say); what was typed is in [text] by then.
 */
@Composable
public fun rememberEarlyKeys(text: TextFieldState, onEnter: () -> Unit): EarlyKeys {
    val enter by rememberUpdatedState(onEnter)
    val keys = remember(text) { EarlyKeys(text) }
    keys.onEnter = { enter() }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(keys, windowFocused) { if (!windowFocused) keys.disarm() }
    DisposableEffect(keys) { onDispose { keys.disarm() } }
    return keys
}

/**
 * Marks the field [keys] types for: once it, or something inside it, has focus the capture ends, and also when it leaves
 * the composition (the popup closed again).
 */
public fun Modifier.earlyKeysTarget(keys: EarlyKeys): Modifier = composed {
    DisposableEffect(keys) {
        onDispose {
            keys.targetChanged(false)
            keys.disarm()
        }
    }
    Modifier.onFocusChanged { keys.targetChanged(it.hasFocus) }
}

/**
 * Where keys can arrive while nothing in Compose has focus (the web), hands each key-down to [press] before Compose sees
 * it; a key [press] takes goes no further. Returns how to stop, or `null` where Compose hears every key.
 */
internal expect fun captureEarlyKeys(press: (name: String, ctrl: Boolean, meta: Boolean, alt: Boolean) -> Boolean): (() -> Unit)?
