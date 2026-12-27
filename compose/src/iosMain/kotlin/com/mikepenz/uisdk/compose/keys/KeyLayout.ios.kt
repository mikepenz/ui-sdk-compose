package com.mikepenz.uisdk.compose.keys

import androidx.compose.ui.input.key.KeyEvent

internal actual fun isAppleHost(): Boolean = true

internal actual fun KeyEvent.altComposes(): Boolean = false

// Compose passes on the key's position and the composed character, not UIKey.charactersIgnoringModifiers.
internal actual fun KeyEvent.layoutKey(): String? = null

internal actual fun trackKeyLayout() {}
