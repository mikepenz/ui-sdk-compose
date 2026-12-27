package com.mikepenz.uisdk.sample.android

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable

/** The release build: no agent code, just [content]. */
@Composable
internal fun ComponentActivity.WithAgent(content: @Composable () -> Unit) {
    content()
}
