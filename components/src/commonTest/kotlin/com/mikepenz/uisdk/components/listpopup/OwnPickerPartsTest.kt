package com.mikepenz.uisdk.components.listpopup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.autocomplete.AutocompleteReason
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.combobox.ComboboxReason
import com.mikepenz.uisdk.components.combobox.MultiCombobox
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandActionDetails
import com.mikepenz.uisdk.components.command.CommandReason
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.mainRoot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.select.SelectReason
import com.mikepenz.uisdk.components.select.SelectScope
import com.mikepenz.uisdk.components.triggermenu.TriggerDefinition
import com.mikepenz.uisdk.components.triggermenu.TriggerItem
import com.mikepenz.uisdk.components.triggermenu.TriggerMenu
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentSecret
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.popup.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals

/** A part of the app written on the scope of the select: its own element, the library's wiring. */
@Composable
private fun SelectScope<String>.PriorityTrigger() = SelectTrigger(
    render = { wiring, _, content -> Box(wiring.testTag("priority").size(120.dp, 30.dp)) { content() } },
) { state -> BasicText("${api.value.singleOrNull() ?: "none"} ${if (state.open) "open" else "closed"}") }

@OptIn(ExperimentalTestApi::class)
class OwnPickerPartsTest {
    private val fruit = listOf(ListOption("apple", "Apple"), ListOption("cherry", "Cherry"))

    @Test
    fun ownPartsOfASelectJoinTheSameInstance() = runComposeUiTest {
        val values = mutableListOf<Pair<Set<String>, SelectReason>>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Select(items = fruit, onValueChange = { v, d -> values += setOfNotNull(v) to d.reason }) {
                    Column {
                        SelectLabel(render = ownElement("label")) { BasicText("Fruit") }
                        PriorityTrigger()
                    }
                    SelectContent(render = ownElement("surface")) {
                        SelectList(render = ownElement("list")) { option ->
                            SelectItem(
                                option.value,
                                Modifier.testTag("${option.value}-library"),
                                render = { wiring, state, content ->
                                    Box(wiring.testTag(option.value).size(100.dp, 24.dp)) {
                                        content()
                                        if (state.selected) BasicText("selected", Modifier.testTag("mark"))
                                    }
                                },
                            ) {
                                SelectItemText(render = ownElement("${option.value}-text"))
                                SelectItemIndicator(render = ownElement("indicator")) { BasicText("v") }
                            }
                        }
                    }
                }
            }
        }
        onNodeWithTag("priority").assertTextEquals("none closed")
        assertEquals("select-trigger", onNodeWithTag("priority").prop(UiSlotKey))
        onNodeWithTag("priority").performMouseInput { click() }
        waitForIdle()
        assertEquals("select-list", onNodeWithTag("list").prop(UiSlotKey))
        onNodeWithTag("surface", useUnmergedTree = true).assertExists()
        assertEquals("select-item", onNodeWithTag("cherry").prop(UiSlotKey))
        onNodeWithTag("cherry").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(setOf("cherry") to SelectReason.ItemPress), values)
        onNodeWithTag("priority").assertTextEquals("cherry closed")
        // The pointer out of the way, or the popup opening under it highlights the row it is on.
        mainRoot().performMouseInput { moveTo(Offset(1f, 1f)) }
        press(Key.DirectionDown)
        waitForIdle()
        assertEquals(true, onNodeWithTag("cherry").isSelectedNode())
        onNodeWithTag("indicator", useUnmergedTree = true).assertExists()
        press(Key.DirectionUp)
        press(Key.Enter)
        assertEquals(setOf("apple") to SelectReason.ItemPress, values.last())
        assertEquals(true, onNodeWithTag("priority").hasFocus())
    }

    @Test
    fun marksOfASelectStayWhenAnElementDropsTheWiring() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Select(items = fruit, defaultOpen = true) {
                    SelectTrigger(Modifier.agentSecret(), render = strayElement("stray-trigger")) {}
                    SelectContent(Modifier.agentConfirm("Buys it"), render = { _, _, content -> Box { content() } }) {
                        SelectList { SelectItem(it.value, Modifier.agentSecret(), render = strayElement("stray-${it.value}")) {} }
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("stray-trigger", useUnmergedTree = true).assert(withheld)
        onNodeWithTag("stray-apple", useUnmergedTree = true).assert(withheld)
        onNodeWithTag("stray-apple", useUnmergedTree = true).assert(gated)
    }

    @Test
    fun ownPartsOfAComboboxFilterChooseCreateAndRemove() = runComposeUiTest {
        val values = mutableListOf<Pair<Set<String>, ComboboxReason>>()
        val created = mutableListOf<String>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                MultiCombobox(items = fruit, onValueChange = { v, d -> values += v to d.reason }) {
                    ComboboxChips(render = { wiring, _, content -> Row(wiring.testTag("chips")) { content() } }) {
                        api.value.forEach { value ->
                            ComboboxChip(value, render = ownElement("chip-$value")) {
                                ComboboxChipRemove(value, render = ownElement("remove-$value")) { BasicText("x") }
                            }
                        }
                        ComboboxInput(Modifier.size(100.dp, 24.dp), render = ownField("input"))
                    }
                    ComboboxContent {
                        Column {
                            ComboboxList {
                                ComboboxItem(it.value, Modifier.size(100.dp, 24.dp), render = ownElement(it.value)) { BasicText("o") }
                            }
                            ComboboxCreate("new", onCreate = { created += it }, render = ownElement("create")) { BasicText("add ${it.query}") }
                        }
                    }
                }
            }
        }
        onNodeWithTag("input").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input").performTextInput("che")
        waitForIdle()
        assertEquals(false, hasTag("apple"))
        assertEquals("combobox-create", onNodeWithTag("create").prop(UiSlotKey))
        onNodeWithTag("cherry").performMouseInput { click() }
        waitForIdle()
        assertEquals(setOf("cherry") to ComboboxReason.ItemPress, values.last())
        assertEquals("combobox-chip", onNodeWithTag("chip-cherry").prop(UiSlotKey))
        onNodeWithTag("remove-cherry").performMouseInput { click() }
        waitForIdle()
        assertEquals(emptySet(), values.last().first)
        onNodeWithTag("input").performTextInput("fig")
        waitForIdle()
        onNodeWithTag("create").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("fig"), created)
    }

    @Test
    fun ownInputAndItemsOfAnAutocomplete() = runComposeUiTest {
        val values = mutableListOf<Pair<String, AutocompleteReason>>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Autocomplete(items = fruit, onValueChange = { v, d -> values += v to d.reason }) {
                    AutocompleteInput(Modifier.size(100.dp, 24.dp), render = ownField("input"))
                    AutocompleteContent {
                        AutocompleteList {
                            AutocompleteItem(it.value, Modifier.size(100.dp, 24.dp), render = ownElement(it.value)) { BasicText("o") }
                        }
                        AutocompleteEmpty(render = ownElement("empty")) { BasicText("none") }
                    }
                }
            }
        }
        onNodeWithTag("input").performMouseInput { click() }
        onNodeWithTag("input").performTextInput("App")
        waitForIdle()
        assertEquals("App" to AutocompleteReason.InputChange, values.last())
        onNodeWithTag("apple").performMouseInput { click() }
        waitForIdle()
        assertEquals("Apple" to AutocompleteReason.ItemPress, values.last())
        assertEquals("Apple", onNodeWithTag("input").editableText())
        assertEquals("autocomplete-input", onNodeWithTag("input").prop(UiSlotKey))
    }

    @Test
    fun anOwnInputMovesIntoTheSheetHeaderAndBack() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Combobox(items = fruit, presentation = Presentation.Sheet) {
                    ComboboxInput(Modifier.size(200.dp, 30.dp), render = ownField("input"))
                    ComboboxContent {
                        ComboboxList { ComboboxItem(it.value, Modifier.size(200.dp, 30.dp), render = ownElement(it.value)) { BasicText("o") } }
                    }
                }
            }
        }
        onNodeWithTag("input").performMouseInput { click() }
        waitForIdle()
        // The one input left in the tree is the one in the sheet, drawn by the same element.
        assertEquals("combobox-sheet-input", onNodeWithTag("input").prop(UiSlotKey))
        assertEquals(true, onNodeWithTag("input").hasFocus())
        onNodeWithTag("input").performTextInput("che")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        waitForIdle()
        assertEquals("combobox-input", onNodeWithTag("input").prop(UiSlotKey))
        assertEquals("Cherry", onNodeWithTag("input").editableText())
        assertEquals(true, onNodeWithTag("input").hasFocus())
    }

    @Test
    fun ownRootInputAndItemsOfACommand() = runComposeUiTest {
        val actions = mutableListOf<Pair<String, CommandReason>>()
        setContent {
            Command(
                items = listOf(
                    com.mikepenz.uisdk.components.command.CommandAction("open", "Open", shortcut = "mod+o"),
                    com.mikepenz.uisdk.components.command.CommandAction("close", "Close"),
                ),
                onAction = { v, d: CommandActionDetails -> actions += v to d.reason },
                render = { wiring, _, content -> Column(wiring.testTag("root")) { content() } },
            ) {
                CommandInput(Modifier.size(100.dp, 24.dp), render = ownField("input"))
                CommandList(render = ownElement("list")) { option ->
                    CommandItem(option.value, Modifier.size(100.dp, 24.dp), render = ownElement(option.value)) {
                        CommandShortcut(render = ownElement("shortcut"))
                    }
                }
            }
        }
        assertEquals("command", onNodeWithTag("root").prop(UiSlotKey))
        onNodeWithTag("input").performMouseInput { click() }
        onNodeWithTag("input").performTextInput("clo")
        press(Key.Enter)
        assertEquals("close" to CommandReason.ItemPress, actions.last())
        onNodeWithTag("close").performMouseInput { click() }
        waitForIdle()
        assertEquals(2, actions.size)
    }

    @Test
    fun ownEditorAndItemsOfATriggerMenu() = runComposeUiTest {
        val selects = mutableListOf<String>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val state = rememberTextFieldState()
                TriggerMenu(
                    triggers = listOf(TriggerDefinition("@", items = listOf(TriggerItem("alice", "Alice")))),
                    textState = state,
                    onSelect = { v, _ -> selects += v },
                ) {
                    TriggerMenuInput(Modifier.size(200.dp, 24.dp), render = ownField("input"))
                    TriggerMenuContent {
                        TriggerMenuList {
                            TriggerMenuItem(it.value, Modifier.size(100.dp, 24.dp), render = ownElement(it.value)) { TriggerMenuItemText() }
                        }
                    }
                }
            }
        }
        onNodeWithTag("input").performMouseInput { click() }
        onNodeWithTag("input").performTextInput("@al")
        waitForIdle()
        onNodeWithTag("alice").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("alice"), selects)
        assertEquals("@Alice ", onNodeWithTag("input").editableText())
    }
}
