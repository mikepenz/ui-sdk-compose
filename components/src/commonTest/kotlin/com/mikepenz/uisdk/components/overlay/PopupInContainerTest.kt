package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.toggle.ToggleGroup
import com.mikepenz.uisdk.components.toolbar.Toolbar
import com.mikepenz.uisdk.compose.layer.PopupHost
import kotlin.test.Test

/** A toolbar around a popup's trigger does not reach into the popup's content. */
@OptIn(ExperimentalTestApi::class)
class PopupInContainerTest {
    @Test
    fun togglesInAPopupAreNotItemsOfTheToolbarAroundItsTrigger() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Toolbar {
                    ToolbarItem { modifier, _ -> Box(modifier.size(30.dp)) }
                    Popover {
                        PopoverTrigger(Modifier.testTag("trigger")) { Box(Modifier.size(30.dp)) }
                        PopoverContent {
                            ToggleGroup {
                                Toggle("a", Modifier.testTag("a")) { Box(Modifier.size(30.dp)) }
                                Toggle("b", Modifier.testTag("b")) { Box(Modifier.size(30.dp)) }
                            }
                        }
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("a").assertIsFocused()
        onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        onNodeWithTag("b").assertIsFocused()
    }
}
