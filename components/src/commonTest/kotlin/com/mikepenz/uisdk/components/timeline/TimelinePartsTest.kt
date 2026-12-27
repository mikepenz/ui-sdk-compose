package com.mikepenz.uisdk.components.timeline

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class TimelinePartsTest {
    private val parts = ReplacedParts()
    private var held: TimelineApi? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) {
            assertReplaceable(
                "timeline", "timeline-item", "timeline-marker", "timeline-connector", "timeline-time", "timeline-title",
                "timeline-description",
            )
        }
    }

    @Test
    fun ownPartsAreTheSameTimeline() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        runOnIdle { held?.focus("a") }
        onNode(hasSlot("timeline-item") and isFocused() and hasAnyDescendant(hasText("first"))).assertExists()
        press(Key.DirectionDown)
        onNode(hasSlot("timeline-item") and isFocused() and hasAnyDescendant(hasText("second"))).assertExists()
    }

    @Test
    fun thePartsOfAnEventKnowWhereItIs() = runComposeUiTest {
        setContent { Own() }
        onNodeWithText("0 of 2").assertExists()
        onNodeWithText("1 of 2, last").assertExists()
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        Timeline(parts.modifier("timeline"), render = parts.render("timeline") { modifier, _, content -> Column(modifier) { content() } }) {
            held = api
            for ((value, text) in listOf("a" to "first", "b" to "second")) {
                TimelineItem(parts.modifier("timeline-item"), value = value, render = parts.render("timeline-item")) {
                    Column {
                        TimelineMarker(parts.modifier("timeline-marker"), render = parts.render("timeline-marker")) {
                            Box(Modifier.size(4.dp))
                        }
                        TimelineConnector(parts.modifier("timeline-connector"), render = parts.render("timeline-connector")) {
                            Box(Modifier.size(4.dp))
                        }
                        TimelineTime(parts.modifier("timeline-time"), render = parts.render("timeline-time")) { BasicText("today") }
                        TimelineTitle(parts.modifier("timeline-title"), render = parts.render("timeline-title")) { BasicText(text) }
                        TimelineDescription(parts.modifier("timeline-description"), render = parts.render("timeline-description")) {
                            BasicText("${it.index} of ${it.count}" + if (it.last) ", last" else "")
                        }
                    }
                }
            }
        }
    }
}
