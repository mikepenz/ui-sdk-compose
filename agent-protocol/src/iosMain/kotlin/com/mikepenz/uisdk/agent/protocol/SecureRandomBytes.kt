@file:OptIn(ExperimentalForeignApi::class)

package com.mikepenz.uisdk.agent.protocol

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.posix.arc4random_buf

internal actual fun secureRandomBytes(count: Int): ByteArray {
    val bytes = ByteArray(count)
    // Darwin's arc4random is seeded by the kernel and cannot fail.
    if (count > 0) bytes.usePinned { arc4random_buf(it.addressOf(0), count.convert()) }
    return bytes
}
