package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.button.ButtonType
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.form.Form
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.rating.Rating
import com.mikepenz.uisdk.components.timeinput.TimeInput
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.date.IsoDate
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the bridge does reports `ChangeSource.Agent`, whatever source the component itself would name. */
abstract class ChangeSourceTest(private val via: Via) {
    private val seen = mutableListOf<Pair<String, ChangeSource>>()

    @Test
    fun everyCallbackSaysAgent() = agentTest(
        via,
        content = {
            Column {
                Input(Modifier.width(100.dp).agentLabel("Name"), onValueChange = { _, d -> seen += "input" to d.source })
                Form {
                    Input(Modifier.width(100.dp).agentLabel("Kept"), onValueChange = { _, d -> seen += "reset ${d.reason}" to d.source })
                    Button({}, Modifier.named(via, "Reset"), type = ButtonType.Reset) { BasicText("Reset") }
                }
                Button({ seen += "button" to it.source }, Modifier.agentLabel("Go")) { BasicText("Go") }
                NumberInput(onValueChange = { _, d -> seen += "number" to d.source }) {
                    NumberInputControl(Modifier.width(80.dp).agentLabel("Count"))
                }
                TimeInput(Modifier.agentLabel("At"), onValueChange = { _, d -> seen += "time" to d.source }) { info ->
                    info.segments.forEachIndexed { index, _ -> TimeInputSegment(index) { BasicText(it.segment.text) } }
                }
                DatePicker(
                    today = IsoDate(2026, 11, 7),
                    onValueChange = { _, d -> seen += "date" to d.source },
                ) { DatePickerTrigger(Modifier.agentLabel("Day")) { BasicText("cal") } }
                ColorPicker(Modifier.agentLabel("Ink"), onValueChange = { _, d -> seen += "color" to d.source }) {}
                Rating(Modifier.agentLabel("Stars"), onValueChange = { _, d -> seen += "rating" to d.source }) {}
                TokenInput(Modifier.agentLabel("Note"), onValueChange = { _, d -> seen += "tokens" to d.source }) {
                    TokenInputEditor(Modifier.width(100.dp), renderText = { BasicText(it.text) }, renderToken = {})
                }
                Command(
                    items = listOf(CommandAction("run", "Run it")),
                    onAction = { _, d -> seen += "command" to d.source },
                ) {
                    CommandList { action -> CommandItem(action.value) { CommandItemText() } }
                }
            }
        },
    ) {
        ok(
            set("Name", str("Milk")),
            set("Kept", str("x")),
            click("Reset"),
            click("Go"),
            set("Count", "7"),
            set("At", str("14:30")),
            set("Day", str("2026-12-01")),
            set("Ink", str("#00ff00")),
            set("Stars", "4"),
            set("Note", str("hi")),
            click("Run it"),
        )
        val expected = listOf("input", "reset InputChange", "reset Reset", "button", "number", "time", "date", "color", "rating", "tokens", "command")
        assertEquals(expected, seen.map { it.first }.distinct())
        assertEquals(emptyList(), seen.filter { it.second != ChangeSource.Agent })
    }

    /** The same for the controls the form and control screens cover, through their state. */
    @Test
    fun formCallbacksSayAgent(): TestResult {
        val state = FormHandle()
        return agentTest(via, content = { FormScreen(state, via) }) {
            ok(set("Title", str("Milk")), set("Priority", str("Low")), click("Actions > New file"))
            assertEquals(listOf("title Agent", "priority ItemPress"), state.log)
            assertEquals("new Agent", state.menu)
        }
    }
}

class SemanticsChangeSourceTest : ChangeSourceTest(Via.Semantics)

class RegistryChangeSourceTest : ChangeSourceTest(Via.Registry)
