package com.mikepenz.uisdk.components.meter

import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.common.ReplacedParts
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class MeterPartsTest {
    private val parts = ReplacedParts()

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent {
            Meter(40.0, parts.modifier("meter"), render = parts.render("meter")) {
                MeterLabel(parts.modifier("meter-label"), text = "Disk", render = parts.render("meter-label")) { BasicText("Disk") }
                MeterValue(parts.modifier("meter-value"), render = parts.render("meter-value")) { BasicText(it.text) }
                MeterTrack(parts.modifier("meter-track"), render = parts.render("meter-track")) {
                    MeterIndicator(parts.modifier("meter-indicator"), render = parts.render("meter-indicator")) { BasicText("|") }
                }
            }
        }
        with(parts) { assertReplaceable("meter", "meter-label", "meter-value", "meter-track", "meter-indicator") }
    }
}
