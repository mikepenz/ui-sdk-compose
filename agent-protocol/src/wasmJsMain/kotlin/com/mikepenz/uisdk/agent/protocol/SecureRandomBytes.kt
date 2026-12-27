@file:OptIn(ExperimentalWasmJsInterop::class)

package com.mikepenz.uisdk.agent.protocol

internal actual fun secureRandomBytes(count: Int): ByteArray = ByteArray(count) { randomByte().toByte() }

/** `getRandomValues`, unlike the rest of Web Crypto, also works on pages that are not a secure context. */
private fun randomByte(): Int = js("crypto.getRandomValues(new Uint8Array(1))[0]")
