package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.popup.ChangeLog
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.popup.PopupPreset
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PersistentLayerTest {
    private var presses = 0

    private fun run(preset: PopupPreset, above: Boolean, block: androidx.compose.ui.test.ComposeUiTest.(ChangeLog) -> Unit) = runComposeUiTest {
        val log = ChangeLog()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize()) {
                    val popup = rememberPopup(preset, onOpenChange = log::record)
                    Box(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).testTag("trigger").popupTrigger(popup))
                    PopupContent(popup, backdrop = { Box(Modifier.fillMaxSize()) }) { Box(Modifier.testTag("content").size(100.dp)) }
                    if (above) {
                        PersistentLayer(alignment = Alignment.BottomStart) {
                            Box(Modifier.testTag("widget").size(40.dp).clickable { presses++ })
                        }
                    } else {
                        Box(Modifier.offset(0.dp, 400.dp).persistentLayer().testTag("widget").size(40.dp).clickable { presses++ })
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        block(log)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.pressWidget() {
        onNodeWithTag("widget").performMouseInput { click() }
        waitForIdle()
    }

    @Test
    fun aPressOnAPersistentElementDoesNotDismiss() = run(popoverPreset, above = false) { log ->
        pressWidget()
        assertEquals(1, presses)
        assertEquals(listOf("true:trigger-press"), log.entries)
    }

    @Test
    fun focusMovingIntoAPersistentElementIsNotFocusOut() = run(popoverPreset, above = false) { log ->
        onNodeWithTag("widget").requestFocus()
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        assertEquals(listOf("true:trigger-press"), log.entries)
    }

    @Test
    fun aTextFieldAboveAModalPopupCanBeFocused() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize()) {
                    val popup = rememberPopup(dialogPreset)
                    Box(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).testTag("trigger").popupTrigger(popup))
                    PopupContent(popup) { BasicTextField(rememberTextFieldState(), Modifier.testTag("inside").size(100.dp)) }
                    PersistentLayer(alignment = Alignment.BottomStart) {
                        BasicTextField(rememberTextFieldState(), Modifier.testTag("widget").size(100.dp, 40.dp))
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("inside").assertIsFocused()
        onNodeWithTag("widget").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("widget").assertIsFocused()
        onNodeWithTag("inside").assertExists()
        onNodeWithTag("inside").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("inside").assertIsFocused()
    }

    @Test
    fun aPersistentLayerStaysUsableAboveAModalPopup() = run(dialogPreset, above = true) { log ->
        pressWidget()
        assertEquals(1, presses)
        assertEquals(listOf("true:trigger-press"), log.entries)
        onNodeWithTag("content").assertExists()
    }
}
