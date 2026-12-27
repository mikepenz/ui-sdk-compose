package com.mikepenz.uisdk.sample

import androidx.compose.runtime.Composable

/** A build without `-PsampleAgent` has no agent code: just [content]. */
@Composable
internal fun DesktopAgent(@Suppress("UNUSED_PARAMETER") args: Array<String>, content: @Composable () -> Unit) {
    content()
}
