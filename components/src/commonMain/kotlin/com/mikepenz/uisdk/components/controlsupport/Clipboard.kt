package com.mikepenz.uisdk.components.controlsupport

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString

/** Synchronous plain-text access to the system clipboard (the common-code `ClipboardManager`). */
internal class ClipboardAccess(val read: () -> String?, val write: (String) -> Unit)

@Suppress("DEPRECATION")
@Composable
internal fun rememberClipboardAccess(): ClipboardAccess {
    val manager = LocalClipboardManager.current
    return remember(manager) {
        ClipboardAccess(
            read = { manager.getText()?.text },
            write = { manager.setText(AnnotatedString(it)) },
        )
    }
}
