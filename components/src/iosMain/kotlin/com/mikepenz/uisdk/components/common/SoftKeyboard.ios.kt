package com.mikepenz.uisdk.components.common

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.text.input.PlatformImeOptions
import platform.UIKit.UITextContentTypeOneTimeCode

internal actual val platformSoftKeyboard: Boolean = true

// Without it a number password keyboard is taken for a password field, which gets no code suggestion.
@OptIn(ExperimentalComposeUiApi::class)
internal actual val oneTimeCodeImeOptions: PlatformImeOptions? = PlatformImeOptions {
    textContentType(UITextContentTypeOneTimeCode)
    isSecureTextEntry(false)
}
