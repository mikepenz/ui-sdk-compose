package com.mikepenz.uisdk.sample

import androidx.compose.runtime.Composable

/** A framework without `-PsampleAgent` has no agent code: the token is ignored. */
@Composable
internal fun IosAgent(
    @Suppress("UNUSED_PARAMETER") token: String?,
    @Suppress("UNUSED_PARAMETER") port: String?,
    content: @Composable () -> Unit,
) {
    content()
}
