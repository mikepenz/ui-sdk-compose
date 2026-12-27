package com.mikepenz.uisdk.compose.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.compose.keys.isAppleHost

/**
 * Whether the host is an Apple platform (macOS/iOS), which makes `mod` mean Meta (Command) instead of Ctrl in
 * shortcuts and flips shortcut labels (`⌘B` vs `Ctrl+B`).
 *
 * The local probes no platform by itself, so the default is `false` (Ctrl). `UiSdkRoot` of `:ui-sdk-components` provides the real value; without it,
 * provide it once at the root with [ProvideIsApple] and [isApplePlatform].
 */
public val LocalIsApple: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/** Provides [isApple] to [content] (see [LocalIsApple]). */
@Composable
public fun ProvideIsApple(isApple: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalIsApple provides isApple, content = content)
}

/**
 * Whether a platform name such as `os.name` ("Mac OS X"), `navigator.platform` ("MacIntel", "iPhone") or a user-agent
 * fragment denotes an Apple platform. Matching is case-insensitive.
 */
public fun isApplePlatform(platformName: String): Boolean {
    val p = platformName.lowercase()
    return "mac" in p || "iphone" in p || "ipad" in p || "ipod" in p || "ios" in p || "darwin" in p
}

/** Whether this device runs an Apple platform (iOS, a Mac, or a browser on one of them). */
public fun isApplePlatform(): Boolean = isAppleHost()

/** `true` when this is [LayoutDirection.Rtl]. */
public val LayoutDirection.isRtl: Boolean get() = this == LayoutDirection.Rtl

/** Whether the current composition is laid out right-to-left (reads [LocalLayoutDirection]). */
@Composable
@ReadOnlyComposable
public fun isRtl(): Boolean = LocalLayoutDirection.current.isRtl
