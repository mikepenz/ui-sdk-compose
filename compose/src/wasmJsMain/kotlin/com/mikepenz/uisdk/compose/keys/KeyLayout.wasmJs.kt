@file:OptIn(ExperimentalWasmJsInterop::class)

package com.mikepenz.uisdk.compose.keys

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import com.mikepenz.uisdk.compose.platform.isApplePlatform

private fun platformName(): String = js("navigator.platform || navigator.userAgent")

internal actual fun isAppleHost(): Boolean = isApplePlatform(platformName())

internal actual fun KeyEvent.altComposes(): Boolean = false

/**
 * The DOM's `keyCode` of the last press of each physical key. It follows the layout, unlike `code`, which Compose's [Key]
 * is made from. Compose reads a focused field's keys a frame later, so it is kept rather than read from the current event.
 */
private fun listen(): JsAny = js(
    """{
      const codes = new Map();
      window.addEventListener('keydown', (e) => { if (e.code) codes.set(e.code, e.keyCode); }, true);
      return codes;
    }""",
)

private fun keyCodeOf(codes: JsAny, code: String): Int = js("codes.get(code) || 0")

private val keyCodes: JsAny by lazy { listen() }

private val domCodes: Map<Key, String> by lazy {
    val letters = listOf(
        Key.A, Key.B, Key.C, Key.D, Key.E, Key.F, Key.G, Key.H, Key.I, Key.J, Key.K, Key.L, Key.M,
        Key.N, Key.O, Key.P, Key.Q, Key.R, Key.S, Key.T, Key.U, Key.V, Key.W, Key.X, Key.Y, Key.Z,
    )
    val digits = listOf(Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)
    buildMap {
        letters.forEachIndexed { i, k -> put(k, "Key" + ('A' + i)) }
        digits.forEachIndexed { i, k -> put(k, "Digit$i") }
    }
}

// 229 is an input method's, which says nothing.
private const val COMPOSITION = 229

internal actual fun KeyEvent.layoutKey(): String? {
    val code = domCodes[key] ?: return null
    return when (val keyCode = keyCodeOf(keyCodes, code)) {
        0, COMPOSITION -> null
        in '0'.code..'9'.code, in 'A'.code..'Z'.code -> keyCode.toChar().lowercaseChar().toString()
        else -> ""
    }
}

internal actual fun trackKeyLayout() {
    keyCodes
}
