package com.mikepenz.uisdk.components.popover

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.overlay.OverlayApi
import com.mikepenz.uisdk.components.overlay.overlayTrigger
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.createController
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PopoverAnchorTest {
    @Test
    fun closesWhenItsTriggerStopsRendering() = runComposeUiTest {
        var shown by mutableStateOf(true)
        val calls = mutableListOf<Pair<Boolean, PopupReason>>()
        setContent {
            PopupHost {
                Popover(onOpenChange = { open, details -> calls += open to details.reason }) {
                    if (shown) PopoverTrigger { Box(Modifier.size(20.dp)) }
                    PopoverContent { Box(Modifier.size(20.dp).testTag("content")) }
                }
            }
        }
        slot("popover-trigger").performMouseInput { click() }
        waitForIdle()
        shown = false
        waitForIdle()
        onNodeWithTag("content").assertDoesNotExist()
        assertEquals(false to PopupReason.AnchorHidden, calls.last())
    }

    @Test
    fun anOutsideTriggerTogglesAndGetsFocusBack() = runComposeUiTest {
        val controller = createController<OverlayApi>()
        val payloads = mutableListOf<Any?>()
        setContent {
            PopupHost {
                Column {
                    Box(Modifier.overlayTrigger(controller, payload = "row").testTag("outside").size(20.dp))
                    Popover(controller = controller) {
                        PopoverContent { state ->
                            payloads += state.payload
                            // Something to focus: a tap does not focus the trigger on Android and iOS, so focus must go in to come back.
                            Box(Modifier.size(20.dp).testTag("content").focusable())
                        }
                    }
                }
            }
        }
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("content").assertExists()
        assertEquals("row", payloads.last())
        onNodeWithTag("content").assertIsFocused()
        onNodeWithTag("content").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithTag("content").assertDoesNotExist()
        onNodeWithTag("outside").assertIsFocused()
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("content").assertDoesNotExist()
    }
}
