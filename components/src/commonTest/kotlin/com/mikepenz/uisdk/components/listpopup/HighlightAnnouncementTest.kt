package com.mikepenz.uisdk.components.listpopup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.triggermenu.TriggerDefinition
import com.mikepenz.uisdk.components.triggermenu.TriggerItem
import com.mikepenz.uisdk.components.triggermenu.TriggerMenu
import com.mikepenz.uisdk.compose.layer.PersistentLayer
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Focus stays off the options of a picker, so the highlighted one is announced; no `AnnouncerHost` is needed. */
@OptIn(ExperimentalTestApi::class)
class HighlightAnnouncementTest {
    private val fruit = listOf(ListOption("apple", "Apple"), ListOption("banana", "Banana"), ListOption("cherry", "Cherry"))

    private fun ComposeUiTest.said(prefix: String): String =
        slot("$prefix-highlight-announcement").prop(SemanticsProperties.ContentDescription)!!.single()

    private fun ComposeUiTest.show(content: @Composable () -> Unit) {
        setContent { PopupHost(Modifier.fillMaxSize()) { Column { content() } } }
    }

    @Test
    fun aSelectAnnouncesAsTheArrowsMoveAndStopsWhenClosed() = runComposeUiTest {
        show {
            Select(items = fruit, defaultValue = "banana") {
                SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { BasicText("Fruit") }
                SelectContent { Column { SelectList { o -> SelectItem(o.value) { BasicText(o.label) } } } }
            }
        }
        assertEquals("", said("select"))
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals("Banana", said("select"))
        press(Key.DirectionDown)
        assertEquals("Cherry", said("select"))
        press(Key.DirectionUp)
        assertEquals("Banana", said("select"))
        press(Key.Escape)
        assertEquals("", said("select"))
    }

    @Test
    fun aComboboxAnnouncesFromItsInput() = runComposeUiTest {
        show {
            Combobox(items = fruit) {
                ComboboxInput(Modifier.testTag("input").size(200.dp, 30.dp))
                ComboboxContent { Column { ComboboxList { o -> ComboboxItem(o.value) { ComboboxItemText() } } } }
            }
        }
        slot("combobox-input").focus()
        waitForIdle()
        press(Key.DirectionDown)
        assertEquals("Apple", said("combobox"))
        press(Key.DirectionDown)
        assertEquals("Banana", said("combobox"))
        onNodeWithTag("input").performTextInput("che")
        waitForIdle()
        assertEquals("", said("combobox"))
        press(Key.DirectionDown)
        assertEquals("Cherry", said("combobox"))
        press(Key.Escape)
        assertEquals("", said("combobox"))
    }

    @Test
    fun anAutocompleteAnnouncesFromItsInput() = runComposeUiTest {
        show {
            Autocomplete(items = fruit) {
                AutocompleteInput(Modifier.size(200.dp, 30.dp))
                AutocompleteContent { Column { AutocompleteList { o -> AutocompleteItem(o.value) { BasicText(o.label) } } } }
            }
        }
        slot("autocomplete-input").focus()
        waitForIdle()
        press(Key.DirectionDown)
        assertEquals("Apple", said("autocomplete"))
        press(Key.DirectionDown)
        assertEquals("Banana", said("autocomplete"))
    }

    @Test
    fun aTriggerMenuAnnouncesFromTheEditor() = runComposeUiTest {
        val people = listOf(TriggerItem("alice", "Alice"), TriggerItem("bob", "Bob"))
        show {
            TriggerMenu(triggers = listOf(TriggerDefinition("@", items = people)), textState = rememberTextFieldState()) {
                TriggerMenuInput(Modifier.testTag("input").size(260.dp, 30.dp))
                TriggerMenuContent { TriggerMenuList { o -> TriggerMenuItem(o.value) { TriggerMenuItemText() } } }
            }
        }
        onNodeWithTag("input").performTextInput("@")
        waitForIdle()
        press(Key.DirectionDown)
        assertEquals("Bob", said("trigger-menu"))
        press(Key.DirectionUp)
        assertEquals("Alice", said("trigger-menu"))
        press(Key.Escape)
        assertEquals("", said("trigger-menu"))
    }

    @Test
    fun aCommandSaysNothingUntilItsInputHasFocus() = runComposeUiTest {
        show {
            Command(items = listOf(CommandAction("copy", "Copy"), CommandAction("paste", "Paste"))) {
                Column {
                    CommandInput(Modifier.size(200.dp, 30.dp))
                    CommandList { o -> CommandItem(o.value, Modifier.size(100.dp, 24.dp)) { BasicText(o.label) } }
                }
            }
        }
        waitForIdle()
        assertEquals("", said("command"))
        slot("command-input").focus()
        waitForIdle()
        assertEquals("Copy", said("command"))
        press(Key.DirectionDown)
        assertEquals("Paste", said("command"))
    }

    @Test
    fun aPersistentLayerComposedLaterDoesNotCoverTheAnnouncement() = runComposeUiTest {
        var shown by mutableStateOf(false)
        show {
            Select(items = fruit, defaultValue = "banana") {
                SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { BasicText("Fruit") }
                SelectContent { Column { SelectList { o -> SelectItem(o.value) { BasicText(o.label) } } } }
            }
            // A toast at the top start corner, on the pixels the regions are on.
            if (shown) PersistentLayer { Box(Modifier.testTag("toast").size(60.dp)) }
        }
        shown = true
        waitForIdle()
        fun SemanticsNode.names(): List<String> = listOfNotNull(
            config.getOrNull(SemanticsProperties.TestTag),
            config.getOrNull(UiSlotKey),
        ) + children.flatMap { it.names() }
        // Android drops a node that what comes later covers: the toast has to come first.
        val order = onRoot(useUnmergedTree = true).fetchSemanticsNode().names()
        assertTrue(order.indexOf("toast") < order.indexOf("select-highlight-announcement"), "$order")
    }
}
