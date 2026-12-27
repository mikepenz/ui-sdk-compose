package com.mikepenz.uisdk.sample

import com.mikepenz.uisdk.compose.platform.isApplePlatform

actual fun defaultIsApple(): Boolean = isApplePlatform(System.getProperty("os.name").orEmpty())
