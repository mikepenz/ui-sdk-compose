package com.mikepenz.uisdk.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import com.mikepenz.uisdk.sample.design.Ds
import com.mikepenz.uisdk.sample.design.DsTheme
import platform.UIKit.UIViewController

/**
 * The sample for the Swift host in `sample/iosApp`. Only a framework built with `-PsampleAgent` can be driven by an agent,
 * given an [agentToken] (and optionally another [agentPort]), see docs/AGENT-BRIDGE.md.
 */
// region agent-ios
fun MainViewController(agentToken: String?, agentPort: String?): UIViewController = ComposeUIViewController {
    IosAgent(agentToken, agentPort) {
        DsTheme(false) {
            Box(Modifier.fillMaxSize().background(Ds.colors.background).safeDrawingPadding()) { SampleApp() }
        }
    }
}
// endregion agent-ios
