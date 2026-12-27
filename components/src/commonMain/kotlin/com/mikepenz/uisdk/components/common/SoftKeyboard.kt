package com.mikepenz.uisdk.components.common

import androidx.compose.ui.text.input.PlatformImeOptions

/** Whether typing needs a text field for the input method to talk to: `true` on Android and iOS. */
internal expect val platformSoftKeyboard: Boolean

/** What asks the platform's keyboard to offer a one-time code; `null` where autofill needs no keyboard option. */
internal expect val oneTimeCodeImeOptions: PlatformImeOptions?
