package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.popup.dialogPreset
import kotlin.test.Test

/** A popup without a trigger hands focus back to the element that had it, however deep it sits and however it closed. */
@OptIn(ExperimentalTestApi::class)
class PopupReturnFocusTest {
    private var show by mutableStateOf(false)

    /** A styled button of a design system: tracks its interaction state, buried in two focus groups. */
    @Composable
    private fun NestedOpener(tag: String = "open", onClick: () -> Unit) {
        Column(Modifier.focusGroup()) {
            Box(Modifier.testTag("sibling").size(20.dp).focusable())
            Box(Modifier.focusGroup()) {
                val interaction = rememberInteractionState()
                Box(Modifier.testTag(tag).size(30.dp).interactionTracking(interaction, focusable = false).clickable { onClick() })
            }
        }
    }

    @Composable
    private fun Field(popup: PopupHandle) {
        PopupContent(popup) { Box(Modifier.testTag("field").size(30.dp).focusable()) }
    }

    /**
     * These tests are a keyboard user's. Android starts in touch input mode, where the app's own `clickable` takes no focus,
     * and injected keys do not leave it as a hardware keyboard does.
     */
    private fun ComposeUiTest.keyboardContent(content: @Composable () -> Unit) {
        lateinit var input: InputModeManager
        setContent {
            input = LocalInputModeManager.current
            content()
        }
        runOnIdle { val _ = input.requestInputMode(InputMode.Keyboard) }
        waitForIdle()
    }

    private fun ComposeUiTest.openFrom(tag: String = "open") {
        onNodeWithTag(tag).performSemanticsAction(SemanticsActions.RequestFocus)
        onNodeWithTag(tag).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithTag("field").assertIsFocused()
    }

    private fun ComposeUiTest.escape() {
        onRoot().performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
    }

    @Test
    fun dialogWithoutTriggerReturnsToANestedButton() = runComposeUiTest {
        keyboardContent {
            PopupHost(Modifier.fillMaxSize()) {
                val popup = rememberPopup(dialogPreset)
                NestedOpener { popup.setOpen(true) }
                Field(popup)
            }
        }
        openFrom()
        escape()
        onNodeWithTag("open").assertIsFocused()
    }

    @Test
    fun returnsWhenTheOwnerLeavesInsteadOfClosing() = runComposeUiTest {
        keyboardContent {
            PopupHost(Modifier.fillMaxSize()) {
                NestedOpener { show = true }
                if (show) Field(rememberPopup(dialogPreset, open = true, onOpenChange = { o, _ -> show = o }))
            }
        }
        openFrom()
        escape()
        onNodeWithTag("open").assertIsFocused()
    }

    @Test
    fun returnsWhenTheOwnerIsRemovedByTheApp() = runComposeUiTest {
        keyboardContent {
            PopupHost(Modifier.fillMaxSize()) {
                val interaction = rememberInteractionState()
                Box(Modifier.testTag("open").size(30.dp).interactionTracking(interaction, focusable = false).clickable { show = true })
                if (show) Field(rememberPopup(dialogPreset, defaultOpen = true))
            }
        }
        openFrom()
        show = false
        waitForIdle()
        onNodeWithTag("open").assertIsFocused()
    }

    @Test
    fun returnsToTheSavedPageElementWhenTheOwnerLeaves() = runComposeUiTest {
        keyboardContent {
            PopupHost(Modifier.fillMaxSize()) {
                // No tracking modifier: a plain clickable directly on the page.
                Box(Modifier.testTag("open").size(30.dp).clickable { show = true })
                if (show) Field(rememberPopup(dialogPreset, defaultOpen = true, onOpenChange = { o, _ -> show = o }))
            }
        }
        openFrom()
        escape()
        onNodeWithTag("open").assertIsFocused()
    }

    @Test
    fun returnsToAButtonInsideAnotherPopup() = runComposeUiTest {
        keyboardContent {
            PopupHost(Modifier.fillMaxSize()) {
                val outer = rememberPopup(dialogPreset)
                val inner = rememberPopup(dialogPreset)
                Box(Modifier.testTag("page").size(30.dp).clickable { outer.setOpen(true) })
                PopupContent(outer) { NestedOpener { inner.setOpen(true) } }
                Field(inner)
            }
        }
        onNodeWithTag("page").performSemanticsAction(SemanticsActions.RequestFocus)
        onNodeWithTag("page").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        openFrom()
        escape()
        onNodeWithTag("open").assertIsFocused()
    }

    @Test
    fun aMarkedClickableIsReturnedToExactly() = runComposeUiTest {
        keyboardContent {
            PopupHost(Modifier.fillMaxSize()) {
                val popup = rememberPopup(dialogPreset)
                Box(Modifier.focusGroup()) {
                    Column {
                        // Two buttons of the same call site, the second one opens.
                        listOf("first", "open").forEach { tag ->
                            Box(Modifier.testTag(tag).size(30.dp).popupReturnTarget().clickable { popup.setOpen(true) })
                        }
                    }
                }
                Field(popup)
            }
        }
        openFrom()
        escape()
        onNodeWithTag("open").assertIsFocused()
    }

    @Test
    fun tabbingBetweenMarkedElementsRemembersTheLastOne() = runComposeUiTest {
        keyboardContent {
            PopupHost(Modifier.fillMaxSize()) {
                val popup = rememberPopup(dialogPreset)
                Box(Modifier.focusGroup()) {
                    Column {
                        listOf("first", "open").forEach { tag ->
                            Box(Modifier.testTag(tag).size(30.dp).popupReturnTarget().clickable { popup.setOpen(true) })
                        }
                    }
                }
                Field(popup)
            }
        }
        onNodeWithTag("first").performSemanticsAction(SemanticsActions.RequestFocus)
        onRoot().performKeyInput { pressKey(Key.Tab) }
        onNodeWithTag("open").assertIsFocused()
        onNodeWithTag("open").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithTag("field").assertIsFocused()
        escape()
        onNodeWithTag("open").assertIsFocused()
    }
}
