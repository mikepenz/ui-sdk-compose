package com.mikepenz.uisdk.components.progress

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.slot
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class ProgressPartsTest {
    private val parts = ReplacedParts()

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent {
            Progress(40.0, parts.modifier("progress"), render = parts.render("progress")) {
                ProgressLabel(parts.modifier("progress-label"), text = "Upload", render = parts.render("progress-label")) {
                    BasicText("Upload")
                }
                ProgressValue(parts.modifier("progress-value"), render = parts.render("progress-value")) { BasicText(it.text) }
                ProgressTrack(parts.modifier("progress-track"), render = parts.render("progress-track")) {
                    ProgressIndicator(parts.modifier("progress-indicator"), render = parts.render("progress-indicator")) {
                        BasicText("|")
                    }
                }
            }
        }
        with(parts) { assertReplaceable("progress", "progress-label", "progress-value", "progress-track", "progress-indicator") }
    }

    @Test
    fun anOwnIndicatorHasTheWidthOfTheValue() = runComposeUiTest {
        parts.own = true
        setContent {
            Progress(25.0) {
                ProgressTrack(Modifier.width(200.dp)) {
                    ProgressIndicator(render = parts.render("progress-indicator")) { Box(Modifier.height(4.dp)) }
                }
            }
        }
        slot("progress-indicator").assertWidthIsEqualTo(50.dp)
    }
}
