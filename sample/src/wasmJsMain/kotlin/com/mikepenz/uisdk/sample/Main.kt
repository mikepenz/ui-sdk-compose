package com.mikepenz.uisdk.sample

import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlin.js.ExperimentalWasmJsInterop

@OptIn(ExperimentalWasmJsInterop::class)
private fun query(): String = js("location.search")

/** Browser entry point: draws the sample into the `#app` element of `index.html`. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(viewportContainerId = "app") {
        LoadFallbackFonts()
        WebAgent { SampleApp(remember { TasksViewModel().apply { openLink(query()) } }) }
    }
}
