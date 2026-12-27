package com.mikepenz.uisdk.components.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.combobox.ComboboxApi
import com.mikepenz.uisdk.components.combobox.rememberComboboxController
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.command.CommandApi
import com.mikepenz.uisdk.components.command.rememberCommandController
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.select.SelectApi
import com.mikepenz.uisdk.components.select.rememberSelectController
import com.mikepenz.uisdk.components.stepper.Stepper
import com.mikepenz.uisdk.components.stepper.StepperApi
import com.mikepenz.uisdk.components.stepper.rememberStepperController
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** `Controlled(null)`: the choice is reported, and the caller, who keeps nothing, stays empty. */
@OptIn(ExperimentalTestApi::class)
class ControlledEmptyTest {
    private val fruit = listOf(ListOption("apple", "Apple"), ListOption("cherry", "Cherry"))
    private val reported = mutableListOf<String?>()

    private fun ComposeUiTest.click(tag: String) {
        onNodeWithTag(tag).performMouseInput { click() }
        waitForIdle()
    }

    @Test
    fun aSelectStaysEmpty() = runComposeUiTest {
        lateinit var api: Controller<SelectApi<String>>
        setContent {
            api = rememberSelectController()
            PopupHost(Modifier.fillMaxSize()) {
                Select(fruit, value = Controlled(null), onValueChange = { key, _ -> reported += key }, controller = api) {
                    SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) {}
                    SelectContent { SelectList { o -> SelectItem(o.value, Modifier.testTag(o.value).size(100.dp, 24.dp)) {} } }
                }
            }
        }
        click("trigger")
        click("cherry")
        assertEquals(listOf<String?>("cherry"), reported)
        assertEquals(emptySet(), api.target?.value)
    }

    @Test
    fun aComboboxStaysEmpty() = runComposeUiTest {
        lateinit var api: Controller<ComboboxApi<String>>
        setContent {
            api = rememberComboboxController()
            PopupHost(Modifier.fillMaxSize()) {
                Combobox(fruit, value = Controlled(null), onValueChange = { key, _ -> reported += key }, controller = api) {
                    Column {
                        ComboboxInput(Modifier.size(140.dp, 30.dp))
                        ComboboxTrigger(Modifier.testTag("trigger").size(20.dp)) {}
                    }
                    ComboboxContent { ComboboxList { o -> ComboboxItem(o.value, Modifier.testTag(o.value).size(100.dp, 24.dp)) {} } }
                }
            }
        }
        click("trigger")
        click("cherry")
        assertEquals(listOf<String?>("cherry"), reported)
        assertEquals(emptySet(), api.target?.value)
    }

    @Test
    fun tabsSelectNoneByThemselves() = runComposeUiTest {
        setContent {
            Tabs<String>(value = Controlled(null), onValueChange = { key, _ -> reported += key }) {
                TabsList { listOf("a", "b").forEach { v -> TabsTab(v, Modifier.testTag(v).size(40.dp)) { BasicText(v) } } }
            }
        }
        waitForIdle()
        onNodeWithTag("a").assertIsNotSelected()
        click("b")
        assertEquals(listOf<String?>("b"), reported)
        onNodeWithTag("b").assertIsNotSelected()
    }

    @Test
    fun aStepperStaysOnTheFirstStep() = runComposeUiTest {
        lateinit var api: Controller<StepperApi>
        setContent {
            api = rememberStepperController()
            Stepper(value = Controlled(null), onValueChange = { key, _ -> reported += key }, linear = false, controller = api) {
                listOf("a", "b").forEach { v -> StepperItem(v) { StepperTrigger(Modifier.testTag(v).size(40.dp)) { BasicText(v) } } }
            }
        }
        click("b")
        assertEquals(listOf<String?>("b"), reported)
        assertEquals("a", api.target?.value)
    }

    @Test
    fun aCommandHighlightStaysOff() = runComposeUiTest {
        lateinit var api: Controller<CommandApi>
        setContent {
            api = rememberCommandController()
            Command(listOf(CommandAction("open", "Open"), CommandAction("save", "Save")), value = Controlled(null), controller = api) {
                CommandInput(Modifier.testTag("input").size(160.dp, 28.dp))
                CommandList { o -> CommandItem(o.value, Modifier.size(160.dp, 24.dp)) {} }
            }
        }
        onNodeWithTag("input").requestFocus()
        onNodeWithTag("input").assertIsFocused()
        onNodeWithTag("input").performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        assertNull(api.target?.value)
    }
}
