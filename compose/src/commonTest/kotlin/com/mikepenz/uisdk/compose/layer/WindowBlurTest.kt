package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.PopupHandle
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Losing window focus closes a popup if it, else its host, else its preset says so, and not when the window has not had focus yet. */
@OptIn(ExperimentalTestApi::class)
class WindowBlurTest {
    private class Window : WindowInfo {
        override var isWindowFocused: Boolean by mutableStateOf(false)
    }

    @Test
    fun losingWindowFocusKeepsPopupsOpenByDefault() = blur(stays = true)

    @Test
    fun onlyLosingWindowFocusClosesWhenAskedTo() = blur(host = true, stays = false)

    @Test
    fun thePresetDecidesUnderAHostThatDoesNotSay() = blur(preset = true, stays = false)

    @Test
    fun theHostOverridesThePreset() = blur(preset = true, host = false, stays = true)

    @Test
    fun thePopupOverridesTheHost() = blur(host = true, popup = false, stays = true)

    private fun blur(stays: Boolean, preset: Boolean = false, host: Boolean? = null, popup: Boolean? = null) = runComposeUiTest {
        val window = Window()
        lateinit var handle: PopupHandle
        setContent {
            CompositionLocalProvider(LocalWindowInfo provides window) {
                PopupHost(Modifier.size(400.dp), closeOnWindowBlur = host) {
                    val options = popoverPreset.copy(closesOnWindowBlur = preset)
                    val created = rememberPopup(options, defaultOpen = true, closeOnWindowBlur = popup)
                    handle = created
                    Box(Modifier.size(80.dp, 30.dp).popupTrigger(created))
                    PopupContent(created) { Box(Modifier.size(120.dp, 60.dp)) }
                }
            }
        }
        waitForIdle()
        assertTrue(handle.open, "a window that is still opening did not blur")
        window.isWindowFocused = true
        waitForIdle()
        assertTrue(handle.open)
        window.isWindowFocused = false
        waitForIdle()
        assertEquals(stays, handle.open)
    }
}
