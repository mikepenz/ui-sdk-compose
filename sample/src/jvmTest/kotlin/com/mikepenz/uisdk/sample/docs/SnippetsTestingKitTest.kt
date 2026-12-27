package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.compose.platform.AnnouncerHost
import com.mikepenz.uisdk.compose.platform.LocalAnnouncer
import com.mikepenz.uisdk.testing.UiPattern
import com.mikepenz.uisdk.testing.announcements
import com.mikepenz.uisdk.testing.checkDirection
import com.mikepenz.uisdk.testing.checkPattern
import com.mikepenz.uisdk.testing.onSlot
import kotlin.test.Test
import kotlin.test.assertEquals

/** The snippets of the testing kit sections; each region is its own test. */
@OptIn(ExperimentalTestApi::class)
class SnippetsTestingKitTest {
    // region testing-kit-pattern
    @Test
    fun settingsTabsFollowTheTabsPattern() = runComposeUiTest {
        setContent {
            AppRoot {
                Tabs<String>(Modifier.testTag("settings"), defaultValue = "account") {
                    TabsList(Modifier.semantics { contentDescription = "Settings" }) {
                        Row {
                            TabsTab("account") { BasicText("Account") }
                            TabsTab("team") { BasicText("Team") }
                        }
                    }
                    TabsPanel("account") { BasicText("Account settings") }
                    TabsPanel("team") { BasicText("Team settings") }
                }
            }
        }
        checkPattern(onNodeWithTag("settings"), UiPattern.Tabs)
    }
    // endregion testing-kit-pattern

    // region testing-kit-popup
    @Test
    fun theProfileDialogFollowsTheDialogPattern() = runComposeUiTest {
        setContent {
            AppRoot {
                Dialog {
                    DialogTrigger { BasicText("Edit profile") }
                    DialogContent {
                        Column {
                            DialogTitle(text = "Edit profile")
                            DialogClose { BasicText("Done") }
                        }
                    }
                }
            }
        }
        onSlot("dialog-trigger").requestFocus()
        onSlot("dialog-trigger").performKeyInput { pressKey(Key.Enter) } // open it first
        checkPattern(onSlot("dialog-content"), UiPattern.Dialog)
    }
    // endregion testing-kit-popup

    // region testing-kit-direction
    @Test
    fun theVolumeSliderFollowsTheReadingDirection() = runComposeUiTest {
        checkDirection {
            // checkDirection calls setContent itself and remounts this for each direction.
            AppRoot {
                Slider(defaultValue = 40.0) {
                    SliderControl(Modifier.width(200.dp).height(20.dp)) {
                        SliderTrack(Modifier.width(200.dp).height(20.dp)) { SliderThumb(Modifier.size(20.dp), 0) }
                    }
                }
            }
        }
    }
    // endregion testing-kit-direction

    // region testing-kit-announcements
    @Test
    fun savingIsAnnounced() = runComposeUiTest {
        setContent {
            AnnouncerHost {
                val announcer = LocalAnnouncer.current
                Switch(Modifier.size(44.dp, 24.dp), onCheckedChange = { _, _ -> announcer?.announce("Saved") }) {}
            }
        }
        onSlot("switch").requestFocus()
        onSlot("switch").performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(listOf("Saved"), announcements())
    }
    // endregion testing-kit-announcements
}
