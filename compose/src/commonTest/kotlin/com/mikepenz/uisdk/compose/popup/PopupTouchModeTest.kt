package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.list.optionListKeyboard
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Touch input mode, as on a phone, where `clickable` alone cannot take focus. It is forced so the Android and iOS runs do
 * not depend on the host's current mode; desktop's `clickable` takes focus in either mode.
 */
private object TouchMode : InputModeManager {
    override val inputMode: InputMode get() = InputMode.Touch

    @ExperimentalComposeUiApi
    override fun requestInputMode(inputMode: InputMode): Boolean = false
}

@OptIn(ExperimentalTestApi::class)
class PopupTouchModeTest {
    private fun ComposeUiTest.shown(tag: String): Boolean = onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.press(tag: String) {
        onNodeWithTag(tag).performMouseInput { click() }
        waitForIdle()
    }

    private fun ComposeUiTest.escape(tag: String) {
        onNodeWithTag(tag).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
    }

    @Composable
    private fun Nested(log: ChangeLog) {
        CompositionLocalProvider(LocalInputModeManager provides TouchMode) {
            PopupHost(Modifier.fillMaxSize()) {
                val a = rememberPopup(popoverPreset, onOpenChange = log::record)
                Box(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).testTag("triggerA").popupTrigger(a))
                PopupContent(a) {
                    val b = rememberPopup(popoverPreset)
                    Box(Modifier.testTag("contentA").size(200.dp, 100.dp)) {
                        Box(Modifier.size(60.dp, 30.dp).testTag("triggerB").popupTrigger(b))
                    }
                    PopupContent(b, sideOffset = 60.dp) { Box(Modifier.size(20.dp).testTag("inputB").focusable()) }
                }
            }
        }
    }

    @Test
    fun escapeReturnsFocusToTheTriggerAndClosesOnlyTheTopmost() = runComposeUiTest {
        val log = ChangeLog()
        setContent { Nested(log) }
        press("triggerA")
        press("triggerB")
        onNodeWithTag("inputB").assertIsFocused()
        escape("inputB")
        assertFalse(shown("inputB"))
        assertTrue(shown("contentA"), "the parent stays open")
        onNodeWithTag("triggerB").assertIsFocused()
        escape("triggerB")
        assertFalse(shown("contentA"))
        onNodeWithTag("triggerA").assertIsFocused()
    }

    @Test
    fun aTouchOpenWithNothingFocusableFocusesThePopupItself() = runComposeUiTest {
        var popup: PopupHandle? = null
        setContent {
            CompositionLocalProvider(LocalInputModeManager provides TouchMode) {
                PopupHost(Modifier.fillMaxSize()) {
                    val a = rememberPopup(popoverPreset.copy(name = "custom")).also { popup = it }
                    Box(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).testTag("trigger").popupTrigger(a))
                    PopupContent(a, Modifier.testTag("popup")) { Box(Modifier.size(200.dp, 100.dp)) }
                }
            }
        }
        onNodeWithTag("trigger").performTouchInput { click() }
        waitForIdle()
        assertTrue(popup!!.contentHasFocus)
    }

    @Test
    fun escapeIsLeftToAComposingTextField() = runComposeUiTest {
        var composing = true
        var popup: PopupHandle? = null
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val a = rememberPopup(popoverPreset).also { popup = it }
                val list = rememberOptionList(items = emptyList<ListEntry<String>>())
                Box(Modifier.size(80.dp, 30.dp).testTag("trigger").popupTrigger(a))
                PopupContent(a) { Box(Modifier.size(60.dp).testTag("field").optionListKeyboard(list) { composing }.focusable()) }
            }
        }
        press("trigger")
        escape("field")
        assertTrue(popup!!.open)
        composing = false
        escape("field")
        assertFalse(popup.open)
    }
}
