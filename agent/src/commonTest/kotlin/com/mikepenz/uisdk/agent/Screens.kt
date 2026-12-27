package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.checkbox.CheckboxGroup
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.menu.MenuSub
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.list.ListOption

/** What the app's callbacks saw. */
class FormHandle {
    var title by mutableStateOf("")
    var priority by mutableStateOf(listOf<String>())
    var country by mutableStateOf(listOf<String>())
    var wifi by mutableStateOf(false)
    var toppings by mutableStateOf(setOf("cheese"))
    var volume by mutableStateOf(30.0)
    var due by mutableStateOf("-")
    var tab by mutableStateOf("general")
    var menu by mutableStateOf("-")
    var saved by mutableStateOf(0)
    var deleted by mutableStateOf(0)
    val log = mutableListOf<String>()
}

val priorities = listOf(
    ListOption("low", "Low"),
    ListOption("medium", "Medium"),
    ListOption("high", "High"),
    ListOption("urgent", "Urgent", disabled = true),
)

val countries = listOf(
    "Argentina", "Australia", "Austria", "Belgium", "Brazil", "Canada", "Chile", "Denmark", "Egypt", "Finland",
    "France", "Germany", "Greece", "India", "Italy", "Japan", "Mexico", "Norway", "Peru", "Poland", "Spain",
).map { ListOption(it.lowercase(), it) }

/** A settings form with one of everything the tests drive. */
@Composable
fun FormScreen(state: FormHandle, via: Via) {
    Column {
        Field {
            Column {
                FieldLabel(text = "Title") { BasicText("Title") }
                Input(Modifier.width(200.dp), value = state.title, onValueChange = { text, details ->
                    state.title = text
                    state.log += "title ${details.source}"
                })
            }
        }
        Field {
            Column {
                FieldLabel(text = "Priority") { BasicText("Priority") }
                Select(
                    items = priorities,
                    value = Controlled(state.priority.firstOrNull()),
                    onValueChange = { keys, details ->
                        state.priority = listOfNotNull(keys)
                        state.log += "priority ${details.reason}"
                    },
                ) {
                    SelectTrigger { SelectValue(placeholder = "Choose") }
                    SelectContent { SelectList { option -> SelectItem(option.value) { SelectItemText() } } }
                }
            }
        }
        Field {
            Column {
                FieldLabel(text = "Country") { BasicText("Country") }
                Combobox(items = countries, value = Controlled(state.country.firstOrNull()), onValueChange = { keys, _ -> state.country = listOfNotNull(keys) }) {
                    ComboboxInput(Modifier.width(200.dp))
                    ComboboxContent {
                        ComboboxList { option -> ComboboxItem(option.value) { ComboboxItemText() } }
                    }
                }
            }
        }
        Field {
            Row {
                FieldLabel(text = "Wi-Fi") { BasicText("Wi-Fi") }
                Switch(Modifier.size(20.dp), checked = state.wifi, onCheckedChange = { on, _ -> state.wifi = on }) { SwitchThumb() }
            }
        }
        CheckboxGroup(value = state.toppings, onValueChange = { next, _ -> state.toppings = next }) {
            Row {
                Checkbox(Modifier.size(20.dp), value = "cheese") {}
                BasicText("Cheese")
                Checkbox(Modifier.size(20.dp), value = "olives") {}
                BasicText("Olives")
                Checkbox(Modifier.size(20.dp), value = "basil", disabled = true) {}
                BasicText("Basil")
            }
        }
        Field {
            Column {
                FieldLabel(text = "Volume") { BasicText("Volume") }
                Slider(value = state.volume, onValueChange = { v, _ -> state.volume = v }) {
                    SliderControl(Modifier.width(200.dp).height(20.dp)) {
                        SliderTrack(Modifier.width(200.dp).height(20.dp)) { SliderThumb(Modifier.size(20.dp), 0) }
                    }
                }
            }
        }
        Field {
            Column {
                FieldLabel(text = "Due") { BasicText("Due") }
                DatePicker(
                    defaultMonth = IsoDate(2026, 11, 1),
                    today = IsoDate(2026, 11, 7),
                    min = IsoDate(2026, 1, 1),
                    onValueChange = { value, _ -> state.due = value?.toString() ?: "-" },
                ) {
                    Row {
                        DatePickerInput { info ->
                            Row { info.segments.forEachIndexed { index, _ -> DateInputSegment(index) { BasicText(it.segment.text) } } }
                        }
                        DatePickerTrigger { BasicText("cal") }
                    }
                    DatePickerContent {
                        Column {
                            Row {
                                CalendarPrevious { BasicText("<") }
                                CalendarHeading { BasicText(it.label) }
                                CalendarNext { BasicText(">") }
                            }
                            CalendarGrid {
                                CalendarWeeks { week ->
                                    CalendarDay(week.date) { BasicText(week.date.day.toString()) }
                                }
                            }
                        }
                    }
                }
            }
        }
        Tabs(value = Controlled(state.tab), onValueChange = { next, _ -> if (next != null) state.tab = next }) {
            TabsList {
                Row {
                    TabsTab("general") { BasicText("General") }
                    TabsTab("advanced") { BasicText("Advanced") }
                }
            }
            TabsPanel("general") { BasicText("General settings") }
            TabsPanel("advanced", keepMounted = true) {
                Button({ state.log += "reset" }, Modifier.named(via, "Reset")) { BasicText("Reset") }
            }
        }
        Menu(onAction = { value, details -> state.menu = "$value ${details.source}" }) {
            MenuTrigger(Modifier.named(via, "Actions")) { BasicText("Actions") }
            MenuContent {
                Column {
                    MenuItem("new", label = "New file") { BasicText("New file") }
                    MenuItem("archive", label = "Archive", disabled = true) { BasicText("Archive") }
                    MenuSub {
                        MenuSubTrigger(label = "Send to") { BasicText("Send to") }
                        MenuSubContent {
                            Column {
                                MenuItem("email", label = "Email") { BasicText("Email") }
                                MenuItem("chat", label = "Chat") { BasicText("Chat") }
                            }
                        }
                    }
                }
            }
        }
        Dialog {
            DialogTrigger(Modifier.named(via, "Edit profile")) { BasicText("Edit profile") }
            DialogContent {
                Column {
                    DialogTitle(text = "Profile") { BasicText("Profile") }
                    DialogDescription(text = "Change your name.") { BasicText("Change your name.") }
                    Field {
                        Column {
                            FieldLabel(text = "Name") { BasicText("Name") }
                            Input(Modifier.width(200.dp), defaultValue = "Ada")
                        }
                    }
                    Row {
                        DialogClose(Modifier.named(via, "Cancel")) { BasicText("Cancel") }
                        DialogClose(Modifier.named(via, "Delete account").agentConfirm("Deletes the account"), value = "delete") {
                            BasicText("Delete account")
                        }
                    }
                }
            }
        }
        Button({ state.saved++ }, Modifier.named(via, "Save")) { BasicText("Save") }
    }
}
