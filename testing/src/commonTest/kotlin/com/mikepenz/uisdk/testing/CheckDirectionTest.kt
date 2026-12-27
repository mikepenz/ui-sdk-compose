package com.mikepenz.uisdk.testing

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.components.tabs.Tabs
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class CheckDirectionTest {
    @Test
    fun shippedTabsFollowTheReadingDirection() = runComposeUiTest {
        checkDirection {
            Page {
                Tabs<String>(defaultValue = "b") {
                    TabsList {
                        Row { listOf("a", "b", "c").forEach { value -> TabsTab(value) { Named(value) } } }
                    }
                }
            }
        }
    }

    @Test
    fun aShippedSliderFollowsTheReadingDirection() = runComposeUiTest {
        checkDirection {
            Page {
                Slider(defaultValue = 40.0) {
                    SliderControl(Modifier.width(200.dp).height(20.dp)) {
                        SliderTrack(Modifier.width(200.dp).height(20.dp)) { SliderThumb(Modifier.size(20.dp), 0) }
                    }
                }
            }
        }
    }

    @Test
    fun arrowsThatIgnoreTheDirectionAreReported() = runComposeUiTest {
        val message = failureOf {
            checkDirection {
                var value by remember { mutableStateOf(5) }
                Box(
                    Modifier
                        .semantics {
                            contentDescription = "Zoom"
                            stateDescription = "$value"
                        }.onPreviewKeyEvent { event ->
                            val step = when (event.key) {
                                Key.DirectionRight -> 1
                                Key.DirectionLeft -> -1
                                else -> 0
                            }
                            if (step != 0 && event.type == KeyEventType.KeyDown) value += step
                            step != 0
                        }.focusable()
                        .size(20.dp),
                )
            }
        }
        assertReports(message, "ArrowLeft right to left leaves", "state=4", "ArrowRight left to right leaves", "state=6")
    }

    @Test
    fun aWidgetWithoutArrowsHasNoDirectionToCheck() = runComposeUiTest {
        val message = failureOf { checkDirection { Box(Modifier.focusable().size(20.dp)) } }
        assertReports(message, "ArrowRight changes nothing left to right")
    }
}
