package com.mikepenz.uisdk.components.tooltip

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.overlay.ChangeLog
import com.mikepenz.uisdk.components.overlay.OverlayPage
import com.mikepenz.uisdk.components.overlay.UiDescriptionKey
import com.mikepenz.uisdk.components.overlay.exists
import com.mikepenz.uisdk.components.toggle.Toggle
import com.mikepenz.uisdk.compose.popup.PopupSemantics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class TooltipTest {
    @Composable
    private fun One(
        log: ChangeLog = ChangeLog(),
        type: TooltipType = TooltipType.Description,
        toggleable: Boolean = false,
        closeOnPress: Boolean = true,
        disabled: Boolean = false,
    ) {
        OverlayPage {
            Tooltip(
                onOpenChange = log::record, type = type, text = "Save file", toggleable = toggleable, closeOnPress = closeOnPress,
                disabled = disabled, shortcut = "mod+s",
            ) {
                TooltipTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                TooltipContent(Modifier.testTag("content")) {
                    Box(Modifier.size(60.dp, 20.dp))
                    TooltipShortcut { Box(Modifier.testTag("shortcut-text").size(5.dp)) }
                }
            }
        }
    }

    @Test
    fun hoverOpensAfterTheDelayAndClosesAtOnceWhenTheMouseLeaves() = runComposeUiTest {
        val log = ChangeLog()
        mainClock.autoAdvance = false
        setContent { One(log) }
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(500)
        assertFalse(exists("content"), "not before the 600 ms delay")
        mainClock.advanceTimeBy(200)
        mainClock.autoAdvance = true
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("trigger").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(-200f, -200f)) }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals(listOf("true:trigger-hover", "false:trigger-hover"), log.entries)
    }

    @Test
    fun leavingBeforeTheDelayCancelsTheOpen() = runComposeUiTest {
        val log = ChangeLog()
        mainClock.autoAdvance = false
        setContent { One(log) }
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(300)
        onNodeWithTag("trigger").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(-200f, -200f)) }
        mainClock.advanceTimeBy(1000)
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(exists("content"))
        assertTrue(log.entries.isEmpty())
    }

    @Test
    fun keyboardFocusOpensAtOnceAndFocusOutCloses() = runComposeUiTest {
        val log = ChangeLog()
        setContent { One(log) }
        slot("tooltip-trigger").focus()
        waitForIdle()
        assertTrue(exists("content"))
        assertEquals("true:trigger-focus", log.entries.last())
        onNodeWithTag("other").focus()
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:focus-out", log.entries.last())
    }

    @Test
    fun escapeClosesAndFocusStaysOnTheTrigger() = runComposeUiTest {
        val log = ChangeLog()
        setContent { One(log) }
        slot("tooltip-trigger").focus()
        waitForIdle()
        onNodeWithTag("trigger").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:escape-key", log.entries.last())
        slot("tooltip-trigger").assertIsFocused()
    }

    @Test
    fun pressingTheTriggerClosesItByDefault() = runComposeUiTest {
        val log = ChangeLog()
        setContent { One(log) }
        slot("tooltip-trigger").focus()
        waitForIdle()
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        waitForIdle()
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"), log.entries.toString())
        assertEquals("false:trigger-press", log.entries.last())
    }

    @Test
    fun closeOnPressFalseKeepsItOpen() = runComposeUiTest {
        setContent { One(closeOnPress = false) }
        slot("tooltip-trigger").focus()
        waitForIdle()
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"))
    }

    @Test
    fun toggleablePressOpensAndCloses() = runComposeUiTest {
        val log = ChangeLog()
        setContent { One(log, toggleable = true) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals(listOf("true:trigger-press", "false:trigger-press"), log.entries)
    }

    @Test
    fun disabledNeverOpensOnHoverOrFocus() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { One(disabled = true) }
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1000)
        slot("tooltip-trigger").focus()
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun roleAndAccessibleNaming() = runComposeUiTest {
        setContent { One(type = TooltipType.Label) }
        assertEquals("Save file", slot("tooltip-trigger").prop(SemanticsProperties.ContentDescription)?.single())
        slot("tooltip-trigger").focus()
        waitForIdle()
        assertEquals("tooltip", slot("tooltip-content").prop(PopupSemantics.Role))
    }

    @Test
    fun descriptionTypeExposesUiDescription() = runComposeUiTest {
        setContent { One(type = TooltipType.Description) }
        assertEquals("Save file", slot("tooltip-trigger").prop(UiDescriptionKey))
    }

    @Test
    fun withoutATypeItNamesATriggerWithoutTextAndDescribesAnyOther() = runComposeUiTest {
        var label by mutableStateOf(false)
        setContent {
            OverlayPage {
                Column {
                    Tooltip(text = "Save file") {
                        TooltipTrigger(Modifier.testTag("icon")) { Box(Modifier.size(80.dp, 30.dp)) }
                    }
                    Tooltip(text = "Saves to disk") {
                        TooltipTrigger(Modifier.testTag("text")) { Box(Modifier.padding(4.dp)) { BasicText("Save") } }
                    }
                    Tooltip(text = "Removes it") {
                        TooltipTrigger(Modifier.testTag("changing")) {
                            if (label) BasicText("Delete") else Box(Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
        fun name(tag: String) = onNodeWithTag(tag).prop(SemanticsProperties.ContentDescription)?.single()
        fun description(tag: String) = onNodeWithTag(tag).prop(UiDescriptionKey)
        assertEquals("Save file" to null, name("icon") to description("icon"))
        assertEquals(null to "Saves to disk", name("text") to description("text"))
        assertEquals("Removes it" to null, name("changing") to description("changing"))
        label = true
        waitForIdle()
        assertEquals(null to "Removes it", name("changing") to description("changing"))
    }

    @Test
    fun aDescriptionReachesScreenReadersWithoutReplacingTheName() = runComposeUiTest {
        setContent {
            OverlayPage {
                Column {
                    Tooltip(text = "Saves to disk") { TooltipTrigger(Modifier.testTag("own")) { BasicText("Save") } }
                    Tooltip(text = "Removes it") {
                        TooltipTrigger(Modifier.testTag("wrapped"), focusable = false) {
                            Box(Modifier.testTag("button").clickable {}) { BasicText("Delete") }
                        }
                    }
                    Tooltip(text = "Makes it bold", toggleable = true) {
                        TooltipTrigger(Modifier.testTag("toggle")) { BasicText("Bold") }
                    }
                    Tooltip(text = "Close") { TooltipTrigger(Modifier.testTag("icon")) { Box(Modifier.size(20.dp)) } }
                    // A trigger inside a button: the button merges its content and keeps its name too.
                    Box(Modifier.testTag("around").clickable {}) {
                        Tooltip(text = "Only once") {
                            TooltipTrigger(Modifier.testTag("within"), focusable = false) { BasicText("Send") }
                        }
                    }
                }
            }
        }
        // No platform reads uiDescription. What they read is an element of its own inside the trigger, which keeps its name.
        val described = listOf("own" to "Saves to disk", "wrapped" to "Removes it", "toggle" to "Makes it bold", "within" to "Only once")
        for ((trigger, text) in described) {
            onNode(hasContentDescription(text) and hasParent(hasTestTag(trigger)), useUnmergedTree = true).assertExists()
            assertEquals(null, onNodeWithTag(trigger, useUnmergedTree = true).prop(SemanticsProperties.ContentDescription))
        }
        // What merges its content, as a button does, does not take the description for its own.
        assertEquals(null, onNodeWithTag("around").prop(SemanticsProperties.ContentDescription))
        assertEquals("Send", onNodeWithTag("around").prop(SemanticsProperties.Text)?.single()?.text)
        assertEquals("Delete", onNodeWithTag("button").prop(SemanticsProperties.Text)?.single()?.text)
        assertEquals(null, onNodeWithTag("button").prop(SemanticsProperties.ContentDescription))
        assertEquals("Bold", onNodeWithTag("toggle").prop(SemanticsProperties.Text)?.single()?.text)
        assertEquals(null, onNodeWithTag("toggle").prop(SemanticsProperties.ContentDescription))
        // A label is the name, once.
        onAllNodes(hasContentDescription("Close"), useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun aLabelNamesTheControlItWraps() = runComposeUiTest {
        setContent {
            OverlayPage {
                Column {
                    Tooltip(text = "Close") {
                        TooltipTrigger(Modifier.testTag("wrapper"), focusable = false) {
                            Button({}, Modifier.testTag("button")) { Box(Modifier.size(20.dp)) }
                        }
                    }
                    Tooltip(text = "Bold") {
                        TooltipTrigger(focusable = false) { Toggle(Modifier.testTag("toggle")) { Box(Modifier.size(20.dp)) } }
                    }
                    // Only the first control in there takes the name, not what it opens.
                    Tooltip(text = "More") {
                        TooltipTrigger(focusable = false) {
                            Dialog(defaultOpen = true) {
                                DialogTrigger(Modifier.testTag("more")) { Box(Modifier.size(20.dp)) }
                                DialogContent { Button({}, Modifier.testTag("inside")) { Box(Modifier.size(20.dp)) } }
                            }
                        }
                    }
                    Tooltip(text = "Theirs") {
                        TooltipTrigger(focusable = false) {
                            Button({}, Modifier.testTag("own").semantics { contentDescription = "Mine" }) { Box(Modifier.size(20.dp)) }
                        }
                    }
                    Tooltip(text = "Saves to disk") {
                        TooltipTrigger(focusable = false) { Button({}, Modifier.testTag("texted")) { BasicText("Save") } }
                    }
                    Tooltip(text = "Raw") {
                        TooltipTrigger(Modifier.testTag("raw-wrapper"), focusable = false) {
                            Box(Modifier.testTag("raw").clickable {}.size(20.dp))
                        }
                    }
                }
            }
        }
        // Unmerged: with the dialog open, the page has no merged semantics on iOS and web.
        fun name(tag: String) = onNodeWithTag(tag, useUnmergedTree = true).prop(SemanticsProperties.ContentDescription)
        assertEquals(listOf("Close"), name("button"))
        assertEquals(listOf("Bold"), name("toggle"))
        assertEquals(listOf("More"), name("more"))
        assertEquals(null, name("inside"))
        assertEquals(listOf("Mine"), name("own"))
        assertEquals(null, name("texted"))
        // The name is said once: the wrapper gives it up to the control, and keeps it over an element of the app's own.
        assertEquals(null, name("wrapper"))
        assertEquals(listOf("Raw"), name("raw-wrapper"))
        onAllNodes(hasContentDescription("Close"), useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun aLabelFollowsTheControlThatTakesAnothersPlace() = runComposeUiTest {
        var playing by mutableStateOf(false)
        setContent {
            OverlayPage {
                Tooltip(text = "Playback") {
                    TooltipTrigger(Modifier.testTag("wrapper"), focusable = false) {
                        if (playing) {
                            Button({}, Modifier.testTag("pause")) { Box(Modifier.size(20.dp)) }
                        } else {
                            Button({}, Modifier.testTag("play")) { Box(Modifier.size(20.dp)) }
                        }
                    }
                }
            }
        }
        fun name(tag: String) = onNodeWithTag(tag).prop(SemanticsProperties.ContentDescription)
        assertEquals(listOf("Playback"), name("play"))
        playing = true
        waitForIdle()
        assertEquals(listOf("Playback"), name("pause"))
        assertEquals(null, name("wrapper"))
    }

    @Test
    fun shortcutHintIsRendered() = runComposeUiTest {
        setContent { One() }
        slot("tooltip-trigger").focus()
        waitForIdle()
        slot("tooltip-shortcut").assertExists()
    }

    @Test
    fun anOpenTooltipSkipsTheDelayOfTheNextOne() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            OverlayPage {
                Column {
                    Tooltip(text = "A") {
                        TooltipTrigger(Modifier.testTag("a")) { Box(Modifier.size(80.dp, 30.dp)) }
                        TooltipContent(Modifier.testTag("a-content")) { Box(Modifier.size(20.dp)) }
                    }
                    Tooltip(text = "B") {
                        TooltipTrigger(Modifier.testTag("b")) { Box(Modifier.size(80.dp, 30.dp)) }
                        TooltipContent(Modifier.testTag("b-content")) { Box(Modifier.size(20.dp).focusable()) }
                    }
                }
            }
        }
        onNodeWithTag("a").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(700)
        assertTrue(exists("a-content"))
        onNodeWithTag("a").performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(-200f, -200f)) }
        mainClock.advanceTimeBy(16)
        onNodeWithTag("b").performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(50)
        assertTrue(exists("b-content"), "opens without waiting the full delay right after the sibling closed")
        mainClock.autoAdvance = true
    }
}
