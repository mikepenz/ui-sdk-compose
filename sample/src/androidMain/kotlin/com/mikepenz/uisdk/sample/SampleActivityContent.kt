package com.mikepenz.uisdk.sample

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.sample.design.Ds
import com.mikepenz.uisdk.sample.design.DsTheme

/**
 * Shows the sample in this activity. [around] wraps the whole app: the debug build of `:sample:androidApp` connects an agent
 * there (docs/AGENT-BRIDGE.md). This module has no agent code.
 */
fun ComponentActivity.showSample(around: @Composable (content: @Composable () -> Unit) -> Unit = { it() }) {
    enableEdgeToEdge()
    setContent {
        around {
            DsTheme(false) {
                Box(Modifier.fillMaxSize().background(Ds.colors.background).safeDrawingPadding()) { SampleApp() }
            }
        }
    }
}
