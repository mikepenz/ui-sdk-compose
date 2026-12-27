package com.mikepenz.uisdk.components.hovercard

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.overlay.ChangeLog
import com.mikepenz.uisdk.components.overlay.OverlayPage
import com.mikepenz.uisdk.components.overlay.exists
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class HoverCardTest {
    @Composable
    private fun Sample(log: ChangeLog = ChangeLog(), disabled: Boolean = false, onClick: () -> Unit = {}) {
        OverlayPage {
            HoverCard(onOpenChange = log::record, disabled = disabled) {
                HoverCardTrigger(Modifier.testTag("trigger"), onClick = onClick) { Box(Modifier.size(80.dp, 30.dp)) }
                HoverCardContent(Modifier.testTag("content")) { Box(Modifier.size(100.dp, 60.dp).focusable().testTag("card-input")) }
            }
        }
    }

    private val away = Offset(-300f, -300f)

    @Test
    fun hoverOpensAfter600AndStaysWhileThePointerIsOnTheCard() = runComposeUiTest {
        val log = ChangeLog()
        mainClock.autoAdvance = false
        setContent { Sample(log) }
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(500)
        assertFalse(exists("content"))
        mainClock.advanceTimeBy(150)
        assertTrue(exists("content"))
        onNodeWithTag("trigger").performMouseInput { moveTo(away) }
        mainClock.advanceTimeBy(100)
        onNodeWithTag("content").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1000)
        assertTrue(exists("content"), "the pointer on the card keeps it open")
        onNodeWithTag("content").performMouseInput { moveTo(away) }
        mainClock.advanceTimeBy(200)
        assertTrue(exists("content"), "closes only after the 300 ms close delay")
        mainClock.advanceTimeBy(200)
        assertFalse(exists("content"))
        mainClock.autoAdvance = true
        assertEquals(listOf("true:trigger-hover", "false:trigger-hover"), log.entries)
    }

    @Test
    fun keyboardFocusOpensAfterTheDelayWithoutMovingFocus() = runComposeUiTest {
        val log = ChangeLog()
        mainClock.autoAdvance = false
        setContent { Sample(log) }
        slot("hover-card-trigger").focus()
        mainClock.advanceTimeBy(300)
        assertFalse(exists("content"))
        mainClock.advanceTimeBy(400)
        assertTrue(exists("content"))
        slot("hover-card-trigger").assertIsFocused()
        mainClock.autoAdvance = true
        assertEquals("true:trigger-focus", log.entries.last())
    }

    @Test
    fun escapeClosesAndReturnsFocusToTheLink() = runComposeUiTest {
        val log = ChangeLog()
        mainClock.autoAdvance = false
        setContent { Sample(log) }
        slot("hover-card-trigger").focus()
        mainClock.advanceTimeBy(700)
        onNodeWithTag("trigger").performKeyInput { pressKey(Key.Escape) }
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:escape-key", log.entries.last())
        slot("hover-card-trigger").assertIsFocused()
    }

    @Test
    fun aClickThatFocusesTheLinkDoesNotOpenTheCardAndFollowsTheLink() = runComposeUiTest {
        var clicks = 0
        mainClock.autoAdvance = false
        setContent { Sample(onClick = { clicks++ }) }
        onNodeWithTag("trigger").performMouseInput { click() }
        mainClock.advanceTimeBy(100)
        onNodeWithTag("trigger").performMouseInput { moveTo(away) }
        mainClock.advanceTimeBy(2000)
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals(1, clicks)
    }

    @Test
    fun enterOnTheFocusedLinkFollowsIt() = runComposeUiTest {
        var clicks = 0
        setContent { Sample(onClick = { clicks++ }) }
        slot("hover-card-trigger").focus()
        onNodeWithTag("trigger").performKeyInput { pressKey(Key.Enter) }
        assertEquals(1, clicks)
    }

    @Test
    fun touchNeverOpensIt() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { Sample() }
        onNodeWithTag("trigger").performTouchInput { down(center) }
        mainClock.advanceTimeBy(2000)
        onNodeWithTag("trigger").performTouchInput { up() }
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun disabledLeavesAPlainLink() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { Sample(disabled = true) }
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(2000)
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun tabMovesFromTheLinkIntoTheCard() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { Sample() }
        slot("hover-card-trigger").focus()
        mainClock.advanceTimeBy(700)
        mainClock.autoAdvance = true
        onNodeWithTag("trigger").performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        assertTrue(exists("content"), "moving focus into the card keeps it open")
        onNodeWithTag("card-input").assertIsFocused()
    }

    @Test
    fun shiftTabFromTheCardReturnsToTheLink() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { Sample() }
        slot("hover-card-trigger").focus()
        mainClock.advanceTimeBy(700)
        mainClock.autoAdvance = true
        onNodeWithTag("trigger").performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        onNodeWithTag("card-input").assertIsFocused()
        onNodeWithTag("card-input").performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.Tab)
            keyUp(Key.ShiftLeft)
        }
        waitForIdle()
        slot("hover-card-trigger").assertIsFocused()
    }
}
