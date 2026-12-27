package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.popup.PopupPreset
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlin.test.Test

/** [PopupInitialFocus.Auto] leaves focus alone when the content already focused something itself. */
@OptIn(ExperimentalTestApi::class)
class PopupOwnFocusTest {
    private fun contentKeepsItsOwnFocus(preset: PopupPreset, delayFrames: Int = 0) = runComposeUiTest {
        setContent {
            PopupScene(preset, popupContent = { popup ->
                PopupContent(popup) {
                    Box(Modifier.size(120.dp, 60.dp)) {
                        val own = remember { FocusRequester() }
                        LaunchedEffect(Unit) {
                            repeat(delayFrames) { androidx.compose.runtime.withFrameNanos { } }
                            own.requestFocus()
                        }
                        Box(Modifier.testTag("input").size(30.dp).focusable())
                        Box(Modifier.testTag("input2").size(30.dp).focusRequester(own).focusable())
                    }
                }
            })
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input2").assertIsFocused()
    }

    @Test
    fun popoverKeepsTheFocusItsContentTook() = contentKeepsItsOwnFocus(popoverPreset)

    @Test
    fun dialogKeepsTheFocusItsContentTook() = contentKeepsItsOwnFocus(dialogPreset)

    @Test
    fun dialogKeepsFocusTakenAFrameLater() = contentKeepsItsOwnFocus(dialogPreset, delayFrames = 1)
}
