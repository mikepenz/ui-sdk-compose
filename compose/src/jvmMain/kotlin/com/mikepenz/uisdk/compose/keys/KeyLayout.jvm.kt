package com.mikepenz.uisdk.compose.keys

import androidx.compose.ui.input.key.KeyEvent
import com.mikepenz.uisdk.compose.platform.isApplePlatform

internal actual fun isAppleHost(): Boolean = isApplePlatform(System.getProperty("os.name").orEmpty())

internal actual fun KeyEvent.altComposes(): Boolean = false

// AWT's key codes follow the layout already, for letters and digits.
internal actual fun KeyEvent.layoutKey(): String? = null

internal actual fun trackKeyLayout() {}
