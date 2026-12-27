package com.mikepenz.uisdk.components.dialog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.overlay.ChangeLog
import com.mikepenz.uisdk.components.overlay.OverlayApi
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.overlay.OverlayPage
import com.mikepenz.uisdk.components.overlay.UiDescriptionKey
import com.mikepenz.uisdk.components.overlay.exists
import com.mikepenz.uisdk.components.overlay.rememberOverlayController
import com.mikepenz.uisdk.compose.layer.InertKey
import com.mikepenz.uisdk.compose.popup.PopupSemantics
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DialogTest {
    @Composable
    private fun Sample(
        log: ChangeLog = ChangeLog(),
        modal: OverlayModal = OverlayModal.True,
        dismissible: Boolean = true,
        closeOnOutsidePress: Boolean = true,
        attempts: MutableList<String>? = null,
        controller: Controller<OverlayApi>? = null,
        onBaseClick: () -> Unit = {},
    ) {
        OverlayPage {
            Dialog(
                onOpenChange = log::record, modal = modal, dismissible = dismissible, closeOnOutsidePress = closeOnOutsidePress,
                onDismissAttempt = { attempts?.add(it.reason.id) }, controller = controller,
            ) {
                DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                DialogBackdrop(Modifier.testTag("backdrop")) { }
                DialogContent(Modifier.testTag("content")) {
                    Column {
                        DialogTitle(text = "Edit profile") { Box(Modifier.size(10.dp)) }
                        DialogDescription(text = "Make changes") { Box(Modifier.size(10.dp)) }
                        Box(Modifier.testTag("input").size(30.dp).focusable())
                        Box(Modifier.testTag("input2").size(30.dp).focusable())
                        DialogClose(Modifier.testTag("close"), value = "saved") { Box(Modifier.size(30.dp)) }
                    }
                }
            }
            Box(Modifier.offset(600.dp, 0.dp).size(60.dp).testTag("base").clickable { onBaseClick() })
        }
    }

    @Test
    fun triggerOpensFocusesFirstFocusableAndEscapeRestoresFocus() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("input").assertIsFocused()
        onNodeWithTag("input").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(exists("content"))
        onNodeWithTag("trigger").assertIsFocused()
        assertEquals(listOf("true:trigger-press", "false:escape-key"), log.entries)
    }

    @Test
    fun aBackdropPressOnAModalDialogHandsFocusBack() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Sample(log) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("backdrop", useUnmergedTree = true).performMouseInput { click(Offset(5f, 5f)) }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals("false:outside-press", log.entries.last())
        onNodeWithTag("trigger").assertIsFocused()
    }

    @Test
    fun aModalDialogWithNothingFocusableTakesFocusFromTheOpener() = runComposeUiTest {
        val log = ChangeLog()
        setContent {
            OverlayPage {
                Dialog(onOpenChange = log::record) {
                    DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    DialogContent(Modifier.testTag("content")) { Box(Modifier.size(100.dp)) }
                }
            }
        }
        runOnIdle { val _ = onNodeWithTag("trigger", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.RequestFocus].action!!.invoke() }
        onRoot().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("trigger", useUnmergedTree = true).assertIsNotFocused()
        onRoot().performKeyInput { pressKey(Key.Enter) }
        onRoot().performKeyInput { pressKey(Key.Spacebar) }
        onRoot().performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        assertEquals(listOf("true:trigger-press"), log.entries)
        onRoot().performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(exists("content"))
        onNodeWithTag("trigger", useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun tabStaysOnTheOnlyFocusableOfAModalDialog() = runComposeUiTest {
        setContent {
            OverlayPage {
                Dialog {
                    DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    DialogContent { DialogClose(Modifier.testTag("close")) { Box(Modifier.size(30.dp)) } }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        repeat(3) {
            onRoot().performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            onNodeWithTag("close").assertIsFocused()
        }
    }

    @Test
    fun contentThatArrivesLaterIsReachedAndKeepsFocus() = runComposeUiTest {
        var loaded by mutableStateOf(false)
        setContent {
            OverlayPage {
                Dialog {
                    DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    DialogContent {
                        Column {
                            Box(Modifier.size(100.dp))
                            if (loaded) {
                                Box(Modifier.testTag("first").size(30.dp).focusable())
                                Box(Modifier.testTag("second").size(30.dp).focusable())
                            }
                        }
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        loaded = true
        waitForIdle()
        listOf("first", "second", "first", "second").forEach { next ->
            onRoot().performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            onNodeWithTag(next).assertIsFocused()
        }
    }

    @Test
    fun modalDialogIsInertOutsideAndTabNeverLeaves() = runComposeUiTest {
        setContent { Sample() }
        onNodeWithTag("trigger", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        onNode(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(InertKey)).assertExists()
        assertEquals(true, slot("dialog-content").prop(PopupSemantics.Modal))
        repeat(6) {
            onNodeWithTag("input").performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            val focused = listOf("input", "input2", "close").any {
                onNodeWithTag(it).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true
            }
            assertTrue(focused, "focus must stay inside after Tab #$it")
            onNodeWithTag("other", useUnmergedTree = true).assertIsNotFocused()
        }
    }

    @Test
    fun outsidePressOnTheBackdropClosesAndNeverReachesThePage() = runComposeUiTest {
        val log = ChangeLog()
        var base = 0
        setContent { Sample(log, onBaseClick = { base++ }) }
        onNodeWithTag("trigger", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("base", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
        assertEquals(0, base)
        assertEquals("false:outside-press", log.entries.last())
    }

    @Test
    fun closeOnOutsidePressFalseKeepsItOpen() = runComposeUiTest {
        setContent { Sample(closeOnOutsidePress = false) }
        onNodeWithTag("trigger", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("outside", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"))
    }

    @Test
    fun notDismissibleRefusesEscapeAndOutsidePressAndReportsAttempts() = runComposeUiTest {
        val attempts = mutableListOf<String>()
        setContent { Sample(dismissible = false, attempts = attempts) }
        onNodeWithTag("trigger", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithTag("outside", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"))
        assertEquals(listOf("escape-key", "outside-press"), attempts)
        onNodeWithTag("close").performMouseInput { click() }
        waitForIdle()
        assertFalse(exists("content"))
    }

    @Test
    fun titleDescriptionAndRoleAreWired() = runComposeUiTest {
        setContent { Sample() }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        val content = slot("dialog-content")
        assertEquals("Edit profile", content.prop(SemanticsProperties.PaneTitle))
        assertEquals("Make changes", content.prop(UiDescriptionKey))
        assertEquals("dialog", content.prop(PopupSemantics.Role))
        listOf("dialog-trigger", "dialog-backdrop", "dialog-title", "dialog-description", "dialog-close").forEach {
            onNode(hasSlot(it), useUnmergedTree = true).assertExists()
        }
    }

    @Test
    fun closeValueReachesTheControllerPromise() = runComposeUiTest {
        var api: Controller<OverlayApi>? = null
        val log = ChangeLog()
        setContent {
            val controller = rememberOverlayController()
            api = controller
            Sample(log, controller = controller)
        }
        waitForIdle()
        var deferred: kotlinx.coroutines.Deferred<com.mikepenz.uisdk.core.popup.PopupResult>? = null
        runOnIdle { deferred = api!!.call { it.open(payload = "p") }!! }
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("close").performMouseInput { click() }
        waitForIdle()
        val result = deferred!!.await()
        assertEquals(PopupReason.ClosePress to "saved", result.reason to result.returnValue)
        assertEquals("false:close-press", log.entries.last())
    }

    @Test
    fun onOpenChangeHearsTheReturnValueOfWhatClosedIt() = runComposeUiTest {
        val heard = mutableListOf<Pair<Boolean, Any?>>()
        setContent {
            OverlayPage {
                Dialog(onOpenChange = { open, details -> heard += open to details.returnValue }) {
                    DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    DialogContent(Modifier.testTag("content")) {
                        Column {
                            DialogClose(Modifier.testTag("save"), value = "save") { Box(Modifier.size(40.dp)) }
                            DialogClose(Modifier.testTag("run"), value = "ran", onAction = {}) { Box(Modifier.size(40.dp)) }
                        }
                    }
                }
            }
        }
        for (close in listOf("save", "run")) {
            onNodeWithTag("trigger").performMouseInput { click() }
            waitForIdle()
            onNodeWithTag(close).performMouseInput { click() }
            waitForIdle()
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("content").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf<Pair<Boolean, Any?>>(true to null, false to "save", true to null, false to "ran", true to null, false to null), heard)
    }

    @Test
    fun pendingActionKeepsItOpenThenClosesWithActionReason() = runComposeUiTest {
        val log = ChangeLog()
        val gate = CompletableDeferred<Unit>()
        var pendingSeen = false
        setContent {
            OverlayPage {
                Dialog(onOpenChange = log::record) {
                    DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    DialogContent {
                        DialogClose(Modifier.testTag("save"), onAction = { gate.await() }) { state ->
                            if (state.pending) pendingSeen = true
                            Box(Modifier.size(40.dp))
                        }
                    }
                }
            }
        }
        onNodeWithTag("trigger", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("save").performMouseInput { click() }
        waitForIdle()
        assertTrue(pendingSeen)
        assertEquals("Busy", slot("dialog-close").prop(SemanticsProperties.StateDescription))
        onNodeWithTag("outside", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("true:trigger-press"), log.entries, "dismissals are refused while an action runs")
        gate.complete(Unit)
        waitForIdle()
        assertEquals("false:action", log.entries.last())
    }

    @Test
    fun failingActionKeepsItOpenAndExposesTheError() = runComposeUiTest {
        var error: Throwable? = null
        setContent {
            OverlayPage {
                Dialog {
                    DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    DialogContent(Modifier.testTag("content")) {
                        DialogClose(Modifier.testTag("save"), onAction = { error("boom") }) { state ->
                            error = state.error
                            Box(Modifier.size(40.dp))
                        }
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("save").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("content"))
        assertEquals("boom", error?.message)
    }

    @Test
    fun nestedDialogEscapeClosesOnlyTheInnermostAndParentCloseClosesChildren() = runComposeUiTest {
        val outer = ChangeLog()
        val inner = ChangeLog()
        var nestedOpenSeen = false
        setContent {
            OverlayPage {
                Dialog(onOpenChange = outer::record) { state ->
                    DialogTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                    DialogContent(Modifier.testTag("content")) { content ->
                        if (content.nestedOpen) nestedOpenSeen = true
                        Column {
                            Box(Modifier.testTag("outer-input").size(30.dp).focusable())
                            Dialog(onOpenChange = inner::record) {
                                DialogTrigger(Modifier.testTag("inner-trigger")) { Box(Modifier.size(80.dp, 30.dp)) }
                                DialogContent(Modifier.testTag("inner-content")) {
                                    Box(Modifier.testTag("inner-input").size(30.dp).focusable())
                                }
                            }
                        }
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("inner-trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("inner-content"))
        assertTrue(nestedOpenSeen)
        onNodeWithTag("inner-input").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(exists("inner-content"))
        assertTrue(exists("content"))
        assertEquals("false:escape-key", inner.entries.last())
        onNodeWithTag("inner-trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(exists("inner-content"))
    }

    @Test
    fun controlledOpen() = runComposeUiTest {
        var open by mutableStateOf(true)
        setContent {
            OverlayPage {
                Dialog(open = open, onOpenChange = { o, _ -> open = o }) {
                    DialogContent(Modifier.testTag("content")) { Box(Modifier.size(40.dp).focusable().testTag("in")) }
                }
            }
        }
        waitForIdle()
        assertTrue(exists("content"))
        onNodeWithTag("in").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(open)
        assertFalse(exists("content"))
    }
}
