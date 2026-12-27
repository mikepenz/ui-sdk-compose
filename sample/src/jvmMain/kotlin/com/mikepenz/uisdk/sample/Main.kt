package com.mikepenz.uisdk.sample

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

/** The desktop sample. Only a build with `-PsampleAgent` can be driven by an agent (docs/AGENT-BRIDGE.md). */
fun main(args: Array<String>) {
    application {
        Window(onCloseRequest = ::exitApplication, title = "ui-sdk-compose sample") {
            DesktopAgent(args) { SampleApp() }
        }
    }
}
