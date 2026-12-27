package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.compose.layer.PersistentLayer
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.popup.dialogPreset
import kotlin.test.Test

private val LocalName = compositionLocalOf { "none" }
private val LocalTheme = staticCompositionLocalOf { "none" }

/** Composition locals provided below the host, around a popup's call site, are visible in its content. */
@OptIn(ExperimentalTestApi::class)
class PopupLocalsTest {
    private var name by mutableStateOf("first")
    private var theme by mutableStateOf("light")

    @Test
    fun contentSeesTheLocalsOfItsCallSiteAndFollowsThem() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalName provides name, LocalTheme provides theme) {
                    val popup = rememberPopup(dialogPreset, defaultOpen = true)
                    PopupContent(popup) { BasicText("${LocalName.current} ${LocalTheme.current}") }
                }
            }
        }
        onAllNodesWithText("first light").assertCountEquals(1)
        name = "second"
        waitForIdle()
        onAllNodesWithText("second light").assertCountEquals(1)
        theme = "dark"
        waitForIdle()
        onAllNodesWithText("second dark").assertCountEquals(1)
    }

    @Test
    fun explicitProvidersStillWin() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalName provides "call site") {
                    val popup = rememberPopup(dialogPreset, defaultOpen = true)
                    PopupContent(popup, providers = arrayOf(LocalName provides "explicit")) { BasicText(LocalName.current) }
                }
            }
        }
        onAllNodesWithText("explicit").assertCountEquals(1)
    }

    @Test
    fun persistentLayerContentSeesThemToo() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalName provides name) {
                    PersistentLayer { BasicText(LocalName.current) }
                }
            }
        }
        onAllNodesWithText("first").assertCountEquals(1)
        name = "second"
        waitForIdle()
        onAllNodesWithText("second").assertCountEquals(1)
    }
}
