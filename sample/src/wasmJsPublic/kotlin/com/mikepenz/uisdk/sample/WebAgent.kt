package com.mikepenz.uisdk.sample

import androidx.compose.runtime.Composable

/** The public demo: no agent code at all. A developer build (`-PsampleAgent`) has another of this in `wasmJsAgent`. */
@Composable
internal fun WebAgent(content: @Composable () -> Unit) {
    content()
}
