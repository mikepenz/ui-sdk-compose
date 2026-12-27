package com.mikepenz.uisdk.components.contract

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.overlay.OverlayPage
import com.mikepenz.uisdk.components.popover.Popover
import kotlin.test.Test
import kotlin.test.assertNotNull

@OptIn(ExperimentalTestApi::class)
class OpenFocusTest {
    private var event: Any? = null

    @Composable
    private fun Sample(defaultOpen: Boolean = false, openOnHover: Boolean = false) {
        OverlayPage {
            Popover(defaultOpen = defaultOpen, openOnHover = openOnHover, onOpenChange = { _, details -> event = details.event }) {
                PopoverTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                PopoverContent(Modifier.testTag("content")) { Box(Modifier.testTag("input").size(30.dp).focusable()) }
            }
        }
    }

    private fun ComposeUiTest.settle() {
        mainClock.advanceTimeBy(100)
        waitForIdle()
    }

    @Test
    fun mouseOpenFocusesTheFirstControlAndCarriesTheEvent() = runComposeUiTest {
        setContent { Sample() }
        onNodeWithTag("trigger").performMouseInput { click() }
        settle()
        onNodeWithTag("input").assertIsFocused()
        assertNotNull(event)
    }

    @Test
    fun touchOpenFocusesTheContentNotAControl() = runComposeUiTest {
        setContent { Sample() }
        onNodeWithTag("trigger").performTouchInput { click() }
        settle()
        onNodeWithTag("input").assertIsNotFocused()
        onNodeWithTag("content").assertIsFocused()
    }

    @Test
    fun aPopoverRenderedOpenTakesNoFocus() = runComposeUiTest {
        setContent { Sample(defaultOpen = true) }
        settle()
        onNodeWithTag("input").assertIsNotFocused()
    }

    @Test
    fun aPopoverOpenedByHoverTakesNoFocus() = runComposeUiTest {
        setContent { Sample(openOnHover = true) }
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        onNodeWithTag("input").assertExists().assertIsNotFocused()
    }
}
