package com.mikepenz.uisdk.compose.keys

import androidx.compose.ui.input.key.KeyEvent

/** Whether Alt (Option) composes other characters on this host, as on Apple keyboards: Option+A types `å`. A test sets it. */
internal var optionComposes: Boolean = isAppleHost()

/** Whether the app runs on macOS, iOS or a browser on one of them. */
internal expect fun isAppleHost(): Boolean

/** Whether the Alt held for this event composes on a host that is not Apple's (the left Alt of an Android key map). */
internal expect fun KeyEvent.altComposes(): Boolean

/**
 * What the user's keyboard layout types on this key without modifiers, lower case: `""` when it is no letter or digit and
 * the platform cannot name it, `null` when the platform does not say, which leaves the [androidx.compose.ui.input.key.Key].
 */
internal expect fun KeyEvent.layoutKey(): String?

/** Starts watching what the layout types, where [layoutKey] has to hear the key before Compose does (the web). */
internal expect fun trackKeyLayout()
