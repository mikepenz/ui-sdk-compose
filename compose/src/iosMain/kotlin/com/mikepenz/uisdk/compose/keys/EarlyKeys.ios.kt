package com.mikepenz.uisdk.compose.keys

// Compose hears every key here.
internal actual fun captureEarlyKeys(press: (name: String, ctrl: Boolean, meta: Boolean, alt: Boolean) -> Boolean): (() -> Unit)? = null
