@file:OptIn(ExperimentalWasmJsInterop::class)

package com.mikepenz.uisdk.sample

import com.mikepenz.uisdk.compose.platform.isApplePlatform

private fun userAgent(): String = js("navigator.userAgent")

actual fun defaultIsApple(): Boolean = isApplePlatform(userAgent())
