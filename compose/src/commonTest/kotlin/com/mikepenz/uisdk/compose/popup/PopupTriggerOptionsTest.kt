package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.popup.tooltipPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** `popupTrigger(openOnArrowKeys)` and `popupTrigger(observePress)`. */
@OptIn(ExperimentalTestApi::class)
class PopupTriggerOptionsTest {
    private val log = ChangeLog()
    private val events = mutableListOf<Any?>()
    private val sources = mutableListOf<ChangeSource>()

    private fun ComposeUiTest.shown(): Boolean = onAllNodesWithTag("content").fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.key(tag: String, key: Key) {
        onNodeWithTag(tag).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    /** A text field that is its popup's observed trigger, the shape of an input with suggestions. */
    private fun ComposeUiTest.field(state: TextFieldState = TextFieldState(), enabled: Boolean = true) = setContent {
        PopupHost(Modifier.fillMaxSize()) {
            val popup = rememberPopup(
                popoverPreset,
                onOpenChange = { open, details ->
                    log.record(open, details)
                    events += details.event
                    sources += details.source
                },
            )
            BasicTextField(
                state,
                Modifier.offset(100.dp, 100.dp).size(120.dp, 30.dp).testTag("field")
                    .popupTrigger(popup, disabled = !enabled, openOnArrowKeys = true, observePress = true),
            )
            Box(Modifier.testTag("outside").offset(500.dp, 400.dp).size(60.dp))
            PopupContent(popup, initialFocus = PopupInitialFocus.None) { Box(Modifier.testTag("content").size(100.dp, 50.dp)) }
        }
    }

    @Test
    fun aClickOpensAndTheFieldKeepsItsFocusAndText() = runComposeUiTest {
        val state = TextFieldState()
        field(state)
        onNodeWithTag("field").performMouseInput { click() }
        waitForIdle()
        assertTrue(shown())
        onNodeWithTag("field").assertIsFocused().performTextInput("ab")
        waitForIdle()
        assertEquals("ab", state.text.toString())
        // A second click leaves it open.
        onNodeWithTag("field").performMouseInput { click() }
        waitForIdle()
        assertTrue(shown())
        assertEquals(listOf("true:trigger-press"), log.entries)
        assertEquals(listOf(ChangeSource.Mouse), sources)
    }

    @Test
    fun aTapOpensButALongPressAndADragDoNot() = runComposeUiTest {
        field()
        onNodeWithTag("field").performTouchInput { longClick(center, 1_000) }
        onNodeWithTag("field").performTouchInput {
            down(center)
            moveBy(Offset(60f, 0f))
            up()
        }
        waitForIdle()
        assertEquals(emptyList(), log.entries)
        onNodeWithTag("field").performTouchInput { click() }
        waitForIdle()
        assertEquals(listOf("true:trigger-press"), log.entries)
        assertEquals(listOf(ChangeSource.Touch), sources)
    }

    @Test
    fun anObservedTriggerHasNoClickActionOrRole() = runComposeUiTest {
        setContent {
            PopupHost {
                val popup = rememberPopup(popoverPreset)
                Box(Modifier.size(80.dp, 30.dp).testTag("trigger").popupTrigger(popup, observePress = true))
            }
        }
        val config = onNodeWithTag("trigger").fetchSemanticsNode().config
        assertFalse(SemanticsActions.OnClick in config)
        assertFalse(SemanticsProperties.Role in config)
        assertFalse(SemanticsProperties.Focused in config)
        assertTrue(SemanticsActions.Expand in config)
    }

    @Test
    fun onlyThePrimaryButtonOpens() = runComposeUiTest {
        setContent {
            PopupHost {
                val popup = rememberPopup(popoverPreset, onOpenChange = log::record)
                Box(Modifier.size(80.dp, 30.dp).testTag("trigger").popupTrigger(popup, observePress = true))
            }
        }
        onNodeWithTag("trigger").performMouseInput {
            click(center, MouseButton.Secondary)
            click(center, MouseButton.Tertiary)
        }
        waitForIdle()
        assertEquals(emptyList(), log.entries)
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("true:trigger-press"), log.entries)
    }

    @Test
    fun aDisabledTriggerOpensNothing() = runComposeUiTest {
        field(enabled = false)
        onNodeWithTag("field").performMouseInput { click() }
        onNodeWithTag("field").requestFocus()
        key("field", Key.DirectionDown)
        assertEquals(emptyList(), log.entries)
    }

    @Test
    fun arrowKeysOpenWithTheEventAndAreLeftAloneWithModifiersOrWhileOpen() = runComposeUiTest {
        field()
        onNodeWithTag("field").requestFocus()
        for (modifier in listOf(Key.ShiftLeft, Key.CtrlLeft, Key.MetaLeft)) {
            onNodeWithTag("field").performKeyInput { withKeyDown(modifier) { pressKey(Key.DirectionDown) } }
        }
        waitForIdle()
        assertEquals(emptyList(), log.entries)
        key("field", Key.DirectionDown)
        assertTrue(shown())
        key("field", Key.DirectionDown)
        key("field", Key.DirectionUp)
        assertEquals(listOf("true:trigger-press"), log.entries)
        key("field", Key.Escape)
        assertFalse(shown())
        key("field", Key.DirectionUp)
        assertTrue(shown())
        assertEquals(listOf("true:trigger-press", "false:escape-key", "true:trigger-press"), log.entries)
        assertEquals(listOf(Key.DirectionDown, Key.DirectionUp), listOf(events.first(), events.last()).map { (it as KeyEvent).key })
        assertEquals(ChangeSource.Keyboard, sources.first())
    }

    @Test
    fun arrowKeysDoNothingUnlessAskedFor() = runComposeUiTest {
        setContent { PopupScene(popoverPreset, log) }
        onNodeWithTag("trigger").requestFocus()
        key("trigger", Key.DirectionDown)
        key("trigger", Key.DirectionUp)
        assertEquals(emptyList(), log.entries)
    }

    @Test
    fun anArrowKeyOpensAPressTriggerThatKeepsItsClick() = runComposeUiTest {
        setContent {
            PopupHost {
                val popup = rememberPopup(popoverPreset, onOpenChange = log::record)
                Box(Modifier.size(80.dp, 30.dp).testTag("trigger").popupTrigger(popup, openOnArrowKeys = true))
                PopupContent(popup) { Box(Modifier.testTag("content").size(30.dp).focusable()) }
            }
        }
        onNodeWithTag("trigger").requestFocus()
        key("trigger", Key.DirectionDown)
        assertEquals(listOf("true:trigger-press"), log.entries)
        assertTrue(SemanticsActions.OnClick in onNodeWithTag("trigger").fetchSemanticsNode().config)
    }

    @Test
    fun aRefusedArrowKeyIsNotConsumed() = runComposeUiTest {
        val heard = mutableListOf<Key>()
        setContent {
            PopupHost {
                val popup = rememberPopup(popoverPreset, onOpenChange = { _, details -> details.cancel() })
                Box(
                    Modifier.onKeyEvent {
                        heard += it.key
                        false
                    }.popupTrigger(popup, openOnArrowKeys = true, observePress = true),
                ) {
                    Box(Modifier.size(80.dp, 30.dp).testTag("child").focusable())
                }
            }
        }
        onNodeWithTag("child", useUnmergedTree = true).requestFocus()
        waitForIdle()
        onNodeWithTag("child", useUnmergedTree = true).performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        assertTrue(Key.DirectionDown in heard)
    }

    @Test
    fun aTapOnAnotherObservedTriggerMovesThePopup() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val popup = rememberPopup(popoverPreset, onOpenChange = log::record)
                Box(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).testTag("a").popupTrigger(popup, "a", "A", observePress = true))
                Box(Modifier.offset(100.dp, 300.dp).size(80.dp, 30.dp).testTag("b").popupTrigger(popup, "b", "B", observePress = true))
                PopupContent(popup) { BasicText(popup.payload.toString(), Modifier.testTag("content")) }
            }
        }
        onNodeWithTag("a").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("b").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("content").assert(hasText("B"))
    }

    @Test
    fun aTooltipOpensFromAnObservedTapAndTakesTheLatestPayload() = runComposeUiTest {
        var payload by mutableStateOf("first")
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val popup = rememberPopup(tooltipPreset, onOpenChange = log::record)
                Box(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).testTag("trigger").popupTrigger(popup, payload = payload, observePress = true))
                PopupContent(popup) { BasicText(popup.payload.toString(), Modifier.testTag("content")) }
            }
        }
        waitForIdle()
        payload = "second"
        waitForIdle()
        onNodeWithTag("trigger").performTouchInput { click() }
        waitForIdle()
        onNodeWithTag("content").assert(hasText("second"))
    }

    @Test
    fun hoverHandsOverTheLatestPayload() = runComposeUiTest {
        var payload by mutableStateOf("first")
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val popup = rememberPopup(tooltipPreset, delay = 0.milliseconds, closeDelay = 0.milliseconds)
                Box(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).testTag("trigger").popupTrigger(popup, payload = payload))
                PopupContent(popup) { BasicText(popup.payload.toString(), Modifier.testTag("content")) }
            }
        }
        // The pointer handler starts with the first event, so one comes before the change.
        onNodeWithTag("trigger").performMouseInput {
            moveTo(center)
            moveTo(Offset(center.x, height + 300f))
        }
        waitForIdle()
        payload = "second"
        waitForIdle()
        onNodeWithTag("trigger").performMouseInput { moveTo(center) }
        waitForIdle()
        onNodeWithTag("content").assert(hasText("second"))
    }

    @Test
    fun aFingerThatStopsAFlingOpensNothing() = runComposeUiTest {
        val list = LazyListState()
        mainClock.autoAdvance = false
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val popup = rememberPopup(popoverPreset, onOpenChange = log::record)
                LazyColumn(Modifier.size(150.dp, 200.dp).testTag("list"), state = list) {
                    items(500) { index ->
                        Box(Modifier.size(150.dp, 60.dp).popupTrigger(popup, "row$index", observePress = true))
                    }
                }
            }
        }
        fun scrolled() = list.firstVisibleItemIndex * 60 + list.firstVisibleItemScrollOffset
        onNodeWithTag("list").performTouchInput { swipeWithVelocity(Offset(75f, 180f), Offset(75f, 40f), 2000f) }
        mainClock.advanceTimeBy(100)
        val before = scrolled()
        mainClock.advanceTimeBy(50)
        assertTrue(scrolled() > before, "still flinging")
        onNodeWithTag("list").performTouchInput { down(center) }
        mainClock.advanceTimeBy(32)
        onNodeWithTag("list").performTouchInput { up() }
        mainClock.advanceTimeBy(1_000)
        assertEquals(emptyList(), log.entries)
        // With the list at rest the same tap opens.
        onNodeWithTag("list").performTouchInput { click() }
        mainClock.advanceTimeBy(100)
        assertEquals(listOf("true:trigger-press"), log.entries)
    }
}
