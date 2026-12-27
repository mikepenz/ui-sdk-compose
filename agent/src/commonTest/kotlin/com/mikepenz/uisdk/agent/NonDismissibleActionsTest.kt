@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.triggermenu.TriggerDefinition
import com.mikepenz.uisdk.components.triggermenu.TriggerItem
import com.mikepenz.uisdk.components.triggermenu.TriggerMenu
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.list.ListOption
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals

private val FRUIT = listOf(ListOption("a", "Apple"))

/** A picker that is not dismissible stays open for an agent's `setOpen(false)`, as the other popups do. */
abstract class NonDismissibleActionsTest(private val via: Via) {
    private val changes = mutableListOf<Boolean>()

    private suspend fun AgentHarness.staysOpen(on: String) {
        ok(runStep(on, "setOpen", "true"))
        refusedStep(runStep(on, "setOpen", "false"), "not possible")
        assertEquals(listOf(true), changes)
    }

    private fun policy(component: String) = AgentPolicy(actions = setOf("$component.setOpen"))

    @Test
    fun aSelect(): TestResult = agentTest(via, policy("select"), content = {
        PopupHost {
            Select(items = FRUIT, dismissible = false, onOpenChange = { open, _ -> changes += open }) {
                SelectTrigger(Modifier.size(120.dp, 30.dp).agentLabel("Fruit")) { BasicText("Fruit") }
                SelectContent { SelectList { o -> SelectItem(o.value) { BasicText(o.label) } } }
            }
        }
    }) { staysOpen("Fruit") }

    @Test
    fun aCombobox(): TestResult = agentTest(via, policy("combobox"), content = {
        PopupHost {
            Combobox(items = FRUIT, dismissible = false, onOpenChange = { open, _ -> changes += open }) {
                ComboboxInput(Modifier.size(120.dp, 30.dp).agentLabel("Fruit"))
                ComboboxContent { ComboboxList { o -> ComboboxItem(o.value) { BasicText(o.label) } } }
            }
        }
    }) { staysOpen("Fruit") }

    @Test
    fun anAutocomplete(): TestResult = agentTest(via, policy("autocomplete"), content = {
        PopupHost {
            Autocomplete(items = FRUIT, dismissible = false, onOpenChange = { open, _ -> changes += open }) {
                AutocompleteInput(Modifier.size(120.dp, 30.dp).agentLabel("Fruit"))
                AutocompleteContent { AutocompleteList { o -> AutocompleteItem(o.value) { BasicText(o.label) } } }
            }
        }
    }) { staysOpen("Fruit") }

    @Test
    fun aDatePicker(): TestResult = agentTest(via, policy("date-picker"), content = {
        PopupHost {
            DatePicker(today = IsoDate(2026, 3, 10), dismissible = false, onOpenChange = { open, _ -> changes += open }) {
                DatePickerTrigger(Modifier.size(30.dp).agentLabel("Due")) { BasicText("Due") }
                DatePickerContent {
                    CalendarGrid { CalendarWeeks { cell -> CalendarDay(cell.date, Modifier.size(20.dp)) { BasicText(it.label) } } }
                }
            }
        }
    }) { staysOpen("Due") }

    @Test
    fun aTriggerMenu(): TestResult = agentTest(via, AgentPolicy(actions = setOf("trigger-menu.setOpen", "trigger-menu.insert")), content = {
        PopupHost {
            TriggerMenu(
                triggers = listOf(TriggerDefinition("@", items = listOf(TriggerItem("alice", "Alice")))),
                textState = rememberTextFieldState(),
                dismissible = false,
                onOpenChange = { open, _ -> changes += open },
            ) {
                TriggerMenuInput(Modifier.size(200.dp, 30.dp).agentLabel("Message"))
                TriggerMenuContent { TriggerMenuList { o -> TriggerMenuItem(o.value) { BasicText(o.label) } } }
            }
        }
    }) {
        ok(runStep("Message", "insert", "@"))
        refusedStep(runStep("Message", "setOpen", "false"), "not possible")
        assertEquals(listOf(true), changes)
    }
}

class SemanticsNonDismissibleActionsTest : NonDismissibleActionsTest(Via.Semantics)

class RegistryNonDismissibleActionsTest : NonDismissibleActionsTest(Via.Registry)
