package com.mikepenz.uisdk.components.button

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.stateText
import com.mikepenz.uisdk.components.field.FieldSet
import com.mikepenz.uisdk.compose.platform.AnnouncerHost
import com.mikepenz.uisdk.compose.platform.POLITE_REGION_TAG
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalTestApi::class)
class ButtonTest {
    @Test
    fun enterAndSpacePressWithKeyboardSource() = runComposeUiTest {
        val presses = mutableListOf<ChangeSource>()
        setContent { Button(onClick = { presses += it.source }) { Box(Modifier.size(20.dp)) } }
        slot("button").focus()
        slot("button").performKeyInput { pressKey(Key.Enter) }
        slot("button").performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(listOf(ChangeSource.Keyboard, ChangeSource.Keyboard), presses)
    }

    @Test
    fun mouseClickReportsMouseSource() = runComposeUiTest {
        val presses = mutableListOf<ChangeSource>()
        setContent { Button(onClick = { presses += it.source }) { Box(Modifier.size(20.dp)) } }
        slot("button").performMouseInput { click() }
        assertEquals(listOf(ChangeSource.Mouse), presses)
    }

    @Test
    fun exposesButtonRole() = runComposeUiTest {
        setContent { Button(onClick = {}) { Box(Modifier.size(20.dp)) } }
        assertEquals(Role.Button, slot("button").prop(SemanticsProperties.Role))
    }

    @Test
    fun disabledBlocksPressAndFocus() = runComposeUiTest {
        var count = 0
        setContent { Button(onClick = { count++ }, disabled = true) { Box(Modifier.size(20.dp)) } }
        slot("button").performClick()
        assertFalse(slot("button").fetchSemanticsNode().config.contains(androidx.compose.ui.semantics.SemanticsActions.RequestFocus))
        assertEquals(0, count)
        assertFalse(slot("button").hasFocus())
        assertNotNull(slot("button").prop(SemanticsProperties.Disabled))
    }

    @Test
    fun focusableWhenDisabledKeepsFocusButIgnoresPresses() = runComposeUiTest {
        var count = 0
        setContent { Button(onClick = { count++ }, disabled = true, focusableWhenDisabled = true) { Box(Modifier.size(20.dp)) } }
        slot("button").focus()
        assertTrue(slot("button").hasFocus())
        slot("button").performKeyInput { pressKey(Key.Enter) }
        assertEquals(0, count)
    }

    @Test
    fun staysPendingUntilTheHandlerReturnsAndIgnoresPresses() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        var count = 0
        val seen = mutableListOf<ButtonState>()
        setContent {
            Button(onClick = {
                count++
                gate.await()
            }) { state ->
                seen += state
                Box(Modifier.size(20.dp))
            }
        }
        slot("button").performMouseInput { click() }
        waitForIdle()
        assertTrue(seen.last().pending)
        assertEquals("Busy", slot("button").stateText())
        slot("button").performMouseInput { click() }
        assertEquals(1, count)
        gate.complete(Unit)
        waitForIdle()
        assertFalse(seen.last().pending)
        assertNull(seen.last().error)
    }

    @Test
    fun exposesTheErrorOfAFailedHandlerUntilTheNextPress() = runComposeUiTest {
        val seen = mutableListOf<ButtonState>()
        var fail = true
        setContent {
            Button(onClick = { if (fail) error("boom") }) { state ->
                seen += state
                Box(Modifier.size(20.dp))
            }
        }
        slot("button").performMouseInput { click() }
        waitForIdle()
        assertEquals("boom", seen.last().error?.message)
        fail = false
        slot("button").performMouseInput { click() }
        waitForIdle()
        assertNull(seen.last().error)
    }

    @Test
    fun announcesPendingAfterTheDelay() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        setContent {
            AnnouncerHost {
                Button(onClick = { gate.await() }, pendingAnnouncement = "Saving…", pendingAnnouncementDelay = 1000.milliseconds) {
                    Box(Modifier.size(20.dp))
                }
            }
        }
        slot("button").performMouseInput { click() }
        mainClock.advanceTimeBy(500)
        waitForIdle()
        assertTrue(onAllNodesWithTagText(POLITE_REGION_TAG).isEmpty() || onAllNodesWithTagText(POLITE_REGION_TAG).none { it == "Saving…" })
        mainClock.advanceTimeBy(700)
        waitForIdle()
        assertTrue(onAllNodesWithTagText(POLITE_REGION_TAG).any { it == "Saving…" })
        gate.complete(Unit)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.onAllNodesWithTagText(tag: String): List<String> =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().flatMap {
            it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        }

    @Test
    fun aDisabledFieldSetDisablesTheButton() = runComposeUiTest {
        var presses = 0
        setContent { FieldSet(disabled = true) { Button(onClick = { presses++ }) { Box(Modifier.size(20.dp)) } } }
        slot("button").performMouseInput { click() }
        waitForIdle()
        assertEquals(0, presses)
        assertTrue(slot("button").fetchSemanticsNode().config.contains(SemanticsProperties.Disabled))
    }
}
