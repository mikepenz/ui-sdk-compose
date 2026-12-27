package com.mikepenz.uisdk.compose.semantics

import androidx.compose.ui.semantics.SemanticsPropertyReceiver

/** The web gets the ARIA Compose derives; the SDK does not patch the DOM. */
internal actual fun SemanticsPropertyReceiver.platformRoleMapping(role: UiRole): Unit = Unit

internal actual fun SemanticsPropertyReceiver.platformStateParts(info: RoleInfo, strings: ScreenReaderStrings): List<String> = emptyList()

internal actual fun platformRowLevel(level: Int, strings: ScreenReaderStrings): String? = null

internal actual fun platformRowPosition(index: Int, count: Int, strings: ScreenReaderStrings): String? = null
