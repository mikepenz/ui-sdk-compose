package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.popup.PopupPreset
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.hoverCardPreset
import com.mikepenz.uisdk.core.popup.menuPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import com.mikepenz.uisdk.core.popup.tooltipPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Final focus on every way a popup can go from open to closed: controlled sync, imperative, Close part, Escape. */
@OptIn(ExperimentalTestApi::class)
class PopupFocusRestoreTest {
    private fun ComposeUiTest.exists(tag: String): Boolean =
        onAllNodes(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.TestTag, tag)).fetchSemanticsNodes().isNotEmpty()

    /**
     * A host with a `page` focusable (stands in for a root `Modifier.shortcut`), optionally a trigger, and a popup whose content
     * holds `input` and a `close` button. [controlled] drives open from [state], closing from the host's own callback.
     */
    @Composable
    private fun Scene(
        preset: PopupPreset,
        state: MutableState<Boolean>,
        controlled: Boolean,
        withTrigger: Boolean,
        finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
        onHandle: (PopupHandle) -> Unit = {},
    ) {
        PopupHost(Modifier.fillMaxSize()) {
            val popup = if (controlled) {
                rememberPopup(preset, open = state.value, onOpenChange = { v, _ -> state.value = v })
            } else {
                rememberPopup(preset)
            }
            onHandle(popup)
            Box(Modifier.testTag("page").size(20.dp).focusable())
            if (withTrigger) Box(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).testTag("trigger").popupTrigger(popup))
            Box(Modifier.testTag("outside").offset(500.dp, 400.dp).size(60.dp))
            PopupContent(popup, finalFocus = finalFocus) {
                Box(Modifier.testTag("content").size(160.dp, 80.dp)) {
                    Box(Modifier.testTag("input").size(30.dp).focusable())
                    Box(Modifier.offset(40.dp).testTag("close").size(30.dp).clickable { popup.closePress() }.focusable())
                }
            }
        }
    }

    private class PresetCase(val preset: PopupPreset, val state: MutableState<Boolean>, val setScene: (@Composable () -> Unit) -> Unit) {
        operator fun component1(): PopupPreset = preset
        operator fun component2(): MutableState<Boolean> = state
        operator fun component3(): (@Composable () -> Unit) -> Unit = setScene
    }

    private fun forEachCase(presets: List<PopupPreset>, block: ComposeUiTest.(PresetCase) -> Unit) =
        runScenes(presets) { preset, setScene -> block(PresetCase(preset, mutableStateOf(false), setScene)) }

    /**
     * Runs [block] for each of [cases], each against a fresh composition, inside one UI test: the test has to return the
     * result of `runComposeUiTest` for wasmJs to wait for it, so a loop around it would check nothing there.
     */
    private fun <T> runScenes(cases: List<T>, block: ComposeUiTest.(T, (@Composable () -> Unit) -> Unit) -> Unit) = runComposeUiTest {
        var scene by mutableStateOf<Pair<Int, @Composable () -> Unit>?>(null)
        setContent { scene?.let { (generation, content) -> key(generation) { content() } } }
        cases.forEachIndexed { index, case ->
            scene = null
            waitForIdle()
            block(case) { content -> scene = index to content }
        }
    }

    private val restoring = listOf(popoverPreset, dialogPreset, menuPreset)

    // ---- controlled: the host flips `open` itself ----------------------------------------------------------------

    @Test
    fun controlledPopupClosedByTheHostFlippingOpenRestoresFocusToTheTrigger() = forEachCase(restoring) { (preset, state, setScene) ->
        setScene { Scene(preset, state, controlled = true, withTrigger = true) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(state.value)
        onNodeWithTag("input").assertIsFocused()
        state.value = false
        waitForIdle()
        assertFalse(exists("content"))
        onNodeWithTag("trigger").assertIsFocused()
    }

    @Test
    fun controlledPopupOpenedAndClosedByTheHostWithoutATriggerReturnsToTheElementFocusedBeforeOpening() =
        forEachCase(restoring) { (preset, state, setScene) ->
            setScene { Scene(preset, state, controlled = true, withTrigger = false) }
            onNodeWithTag("page").requestFocus()
            waitForIdle()
            state.value = true
            waitForIdle()
            assertTrue(exists("content"))
            onNodeWithTag("input").assertIsFocused()
            state.value = false
            waitForIdle()
            assertFalse(exists("content"))
            onNodeWithTag("page").assertIsFocused()
        }

    @Test
    fun controlledPopupWithATriggerOpenedByTheHostReturnsToTheElementFocusedBeforeOpening() = runComposeUiTest {
        val state = mutableStateOf(false)
        setContent { Scene(dialogPreset, state, controlled = true, withTrigger = true) }
        onNodeWithTag("page").requestFocus()
        waitForIdle()
        state.value = true // like a global shortcut, not a press on the trigger
        waitForIdle()
        onNodeWithTag("input").assertIsFocused()
        state.value = false
        waitForIdle()
        onNodeWithTag("page").assertIsFocused()
    }

    @Test
    fun controlledPopupClosedFromAButtonInsideItsContentThroughTheHostCallbackRestoresFocus() = runComposeUiTest {
        val state = mutableStateOf(false)
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val popup = rememberPopup(dialogPreset, open = state.value, onOpenChange = { v, _ -> state.value = v })
                Box(Modifier.testTag("page").size(20.dp).focusable())
                PopupContent(popup) {
                    // Not a Close part: the host's own handler flips its state.
                    Box(Modifier.testTag("content").size(100.dp)) {
                        Box(Modifier.testTag("done").size(30.dp).clickable { state.value = false }.focusable())
                    }
                }
            }
        }
        onNodeWithTag("page").requestFocus()
        waitForIdle()
        state.value = true
        waitForIdle()
        onNodeWithTag("done").requestFocus()
        onNodeWithTag("done").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
        onNodeWithTag("page").assertIsFocused()
    }

    @Test
    fun controlledPopupClosedByTheHostAfterAnEarlierOutsidePressStillRestoresFocus() = runComposeUiTest {
        val state = mutableStateOf(false)
        setContent { Scene(popoverPreset, state, controlled = true, withTrigger = true) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("outside").performMouseInput { click() } // closes with outside-press: focus stays where it went
        waitForIdle()
        assertFalse(state.value)
        state.value = true // the host reopens it itself; lastReason would still read outside-press
        waitForIdle()
        onNodeWithTag("input").assertIsFocused()
        state.value = false
        waitForIdle()
        onNodeWithTag("trigger").assertIsFocused()
    }

    @Test
    fun outsidePressAndFocusOutOnAControlledPopupStillLeaveFocusAlone() = runComposeUiTest {
        val state = mutableStateOf(false)
        setContent { Scene(popoverPreset, state, controlled = true, withTrigger = true) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
        onNodeWithTag("trigger").assertIsNotFocused()
    }

    // ---- uncontrolled: every close path -------------------------------------------------------------------------

    private class ClosePath(val preset: PopupPreset, val withTrigger: Boolean, val name: String, val close: ComposeUiTest.(PopupHandle) -> Unit)

    private fun ComposeUiTest.closeAndAssert(case: ClosePath, state: MutableState<Boolean>, setScene: (@Composable () -> Unit) -> Unit) {
        lateinit var handle: PopupHandle
        setScene { Scene(case.preset, state, controlled = false, withTrigger = case.withTrigger, onHandle = { handle = it }) }
        onNodeWithTag("page").requestFocus()
        waitForIdle()
        if (case.withTrigger) onNodeWithTag("trigger").performMouseInput { click() } else handle.setOpen(true)
        waitForIdle()
        onNodeWithTag("input").assertIsFocused()
        case.close(this, handle)
        waitForIdle()
        assertFalse(exists("content"), "closed")
        onNodeWithTag(if (case.withTrigger) "trigger" else "page").assertIsFocused()
    }

    private val closePaths: Map<String, ComposeUiTest.(PopupHandle) -> Unit> = mapOf(
        "escape" to { _ -> onNodeWithTag("input").performKeyInput { pressKey(Key.Escape) } },
        "close part" to { _ ->
            onNodeWithTag("close").requestFocus()
            onNodeWithTag("close").performMouseInput { click() }
        },
        "controller.close" to { h -> h.close() },
        "setOpen(false)" to { h -> h.setOpen(false) },
        "toggle" to { h -> h.toggle() },
        "closePress" to { h -> h.closePress() },
    )

    @Test
    fun everyClosePathRestoresFocusForEveryRestoringPreset() = runScenes(
        restoring.flatMap { preset ->
            listOf(true, false).flatMap { withTrigger -> closePaths.map { (name, path) -> ClosePath(preset, withTrigger, name, path) } }
        },
    ) { case, setScene ->
        try {
            closeAndAssert(case, mutableStateOf(false), setScene)
        } catch (e: Throwable) {
            throw AssertionError("close path '${case.name}', preset modal=${case.preset.modal}, trigger=${case.withTrigger}: ${e.message}", e)
        }
    }

    @Test
    fun tooltipAndHoverCardPresetsNeverMoveFocusOnClose() = forEachCase(listOf(tooltipPreset, hoverCardPreset)) { (preset, state, setScene) ->
        lateinit var handle: PopupHandle
        setScene { Scene(preset, state, controlled = false, withTrigger = true, onHandle = { handle = it }) }
        onNodeWithTag("page").requestFocus()
        waitForIdle()
        handle.setOpen(true)
        waitForIdle()
        handle.setOpen(false)
        waitForIdle()
        onNodeWithTag("page").assertIsFocused()
    }

    // ---- final focus options ------------------------------------------------------------------------------------

    @Test
    fun explicitFinalFocusStillWinsOverTheTriggerAndThePreviousElement() = runComposeUiTest {
        val target = FocusRequester()
        val state = mutableStateOf(false)
        setContent {
            Box(Modifier.fillMaxSize()) {
                Scene(dialogPreset, state, controlled = true, withTrigger = true, finalFocus = PopupFinalFocus.Element(target))
                Box(Modifier.offset(300.dp, 300.dp).testTag("target").size(20.dp).focusRequester(target).focusable())
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        state.value = false
        waitForIdle()
        onNodeWithTag("target").assertIsFocused()
    }

    @Test
    fun finalFocusNoneLeavesFocusUnrestoredEvenWhenTheHostClosesIt() = runComposeUiTest {
        val state = mutableStateOf(false)
        setContent { Scene(dialogPreset, state, controlled = true, withTrigger = true, finalFocus = PopupFinalFocus.None) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        state.value = false
        waitForIdle()
        onNodeWithTag("trigger").assertIsNotFocused()
        onNodeWithTag("page").assertIsNotFocused()
    }

    @Test
    fun previouslyFocusedFinalFocusReturnsToTheElementFocusedBeforeOpeningEvenWhenATriggerOpenedIt() = runComposeUiTest {
        lateinit var handle: PopupHandle
        setContent {
            Scene(
                dialogPreset, mutableStateOf(false), controlled = false, withTrigger = true,
                finalFocus = PopupFinalFocus.PreviouslyFocused, onHandle = { handle = it },
            )
        }
        onNodeWithTag("page").requestFocus()
        waitForIdle()
        handle.setOpen(true, trigger = "trigger")
        waitForIdle()
        onNodeWithTag("input").assertIsFocused()
        handle.close()
        waitForIdle()
        onNodeWithTag("page").assertIsFocused()
    }

    @Test
    fun defaultFinalFocusPrefersTheTriggerThatOpenedItOverThePreviousElement() = runComposeUiTest {
        lateinit var handle: PopupHandle
        setContent { Scene(dialogPreset, mutableStateOf(false), controlled = false, withTrigger = true, onHandle = { handle = it }) }
        onNodeWithTag("page").requestFocus()
        waitForIdle()
        handle.setOpen(true, trigger = "trigger")
        waitForIdle()
        handle.close()
        waitForIdle()
        onNodeWithTag("trigger").assertIsFocused()
    }

    @Test
    fun aTriggerFromAnEarlierOpeningDoesNotCountWhenCodeOpensItLater() = runComposeUiTest {
        lateinit var handle: PopupHandle
        setContent { Scene(dialogPreset, mutableStateOf(false), controlled = false, withTrigger = true, onHandle = { handle = it }) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        handle.close()
        waitForIdle()
        onNodeWithTag("page").requestFocus()
        waitForIdle()
        handle.setOpen(true) // like a command palette's global shortcut
        waitForIdle()
        handle.close()
        waitForIdle()
        onNodeWithTag("page").assertIsFocused()
    }

    @Test
    fun aKeyHandlerOnThePageKeepsReceivingKeysAfterTheHostClosesAControlledPopup() = runComposeUiTest {
        val state = mutableStateOf(false)
        var keys = 0
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val popup = rememberPopup(dialogPreset, open = state.value, onOpenChange = { v, _ -> state.value = v })
                Box(Modifier.testTag("page").size(20.dp).onKeyEvent { if (it.type == KeyEventType.KeyDown) keys++; true }.focusable())
                PopupContent(popup) { Box(Modifier.testTag("content").size(100.dp).focusable()) }
            }
        }
        onNodeWithTag("page").requestFocus()
        state.value = true
        waitForIdle()
        state.value = false
        waitForIdle()
        onNodeWithTag("page").performKeyInput { pressKey(Key.K) }
        assertEquals(1, keys, "the page's own key handler is focused again")
    }

    @Test
    fun reportedReasonsOfTheCloseArePreserved() = runComposeUiTest {
        val log = ChangeLog()
        val state = mutableStateOf(false)
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val popup = rememberPopup(popoverPreset, open = state.value, onOpenChange = { v, d -> log.record(v, d); state.value = v })
                Box(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).testTag("trigger").popupTrigger(popup))
                PopupContent(popup) { Box(Modifier.testTag("content").size(50.dp).focusable()) }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        state.value = false
        waitForIdle()
        assertEquals(listOf("true:${PopupReason.TriggerPress.id}"), log.entries)
    }
}
