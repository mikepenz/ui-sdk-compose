package com.mikepenz.uisdk.components.tooltip

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.overlay.ChangeLog
import com.mikepenz.uisdk.components.overlay.OverlayPage
import com.mikepenz.uisdk.components.overlay.exists
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `openOnLongPress`: the opt-in way to show a tooltip on a touch screen. */
@OptIn(ExperimentalTestApi::class)
class TooltipLongPressTest {
    private val log = ChangeLog()
    private var clicks = 0

    @Composable
    private fun One(longPress: Boolean = true, disabled: Boolean = false) {
        OverlayPage {
            Tooltip(onOpenChange = log::record, openOnLongPress = longPress, disabled = disabled) {
                TooltipTrigger(Modifier.testTag("trigger"), focusable = false) {
                    Box(Modifier.size(80.dp, 30.dp).clickable { clicks++ })
                }
                TooltipContent(Modifier.testTag("content")) { Box(Modifier.size(60.dp, 20.dp)) }
            }
        }
    }

    private fun ComposeUiTest.longPress() {
        onNodeWithTag("trigger").performTouchInput { down(center) }
        mainClock.advanceTimeBy(1_000)
        onNodeWithTag("trigger").performTouchInput { up() }
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
    }

    @Test
    fun aLongPressOpensItAndTheReleaseIsNoClick() = runComposeUiTest {
        setContent { One() }
        longPress()
        assertTrue(exists("content"), "stays open after the finger lifts")
        assertEquals(0, clicks)
        assertEquals(listOf("true:trigger-press"), log.entries)
        onNodeWithTag("outside", useUnmergedTree = true).performTouchInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun aTapStillClicksAndShowsNothing() = runComposeUiTest {
        setContent { One() }
        onNodeWithTag("trigger").performTouchInput { click() }
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals(1, clicks)
    }

    @Test
    fun aFingerThatScrollsAwayOpensNothing() = runComposeUiTest {
        setContent { One() }
        onNodeWithTag("trigger").performTouchInput {
            down(center)
            moveTo(center + Offset(0f, 200f))
            advanceEventTime(1_000)
            up()
        }
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun withoutTheOptInOrWhenDisabledTouchNeverOpensIt() = runComposeUiTest {
        setContent { One(longPress = false) }
        longPress()
        assertFalse(exists("content"))
    }

    @Test
    fun disabledStaysClosed() = runComposeUiTest {
        setContent { One(disabled = true) }
        longPress()
        assertFalse(exists("content"))
    }
}
