package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.Accordion
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.components.dateinput.DateInput
import com.mikepenz.uisdk.components.numberinput.NumberInput
import com.mikepenz.uisdk.components.pagination.Pagination
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.rating.Rating
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControl
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.timeinput.TimeInput
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.token.TokenInputValue
import com.mikepenz.uisdk.core.token.toLabel
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class Values {
    var plan by mutableStateOf("free")
    var range by mutableStateOf<String?>("day")
    var amount by mutableStateOf<Double?>(5.0)
    var time by mutableStateOf<String?>(null)
    var date by mutableStateOf<IsoDate?>(null)
    var color by mutableStateOf("#ff0000")
    var score by mutableStateOf<Double?>(null)
    var page by mutableStateOf(1)
    var open by mutableStateOf(listOf<String>())
    var tokens by mutableStateOf<TokenInputValue>(emptyList())
    var fruit by mutableStateOf("")
    var expanded by mutableStateOf(listOf<String>())
}

private val files = listOf(
    TreeItemData("src", "src", children = listOf(TreeItemData("main", "main.kt"))),
    TreeItemData("license", "LICENSE"),
)

@Composable
internal fun ControlsScreen(v: Values) {
    Column {
        RadioGroup(value = Controlled(v.plan), onValueChange = { next, _ -> if (next != null) v.plan = next }) {
            Row {
                Radio("free") { BasicText("Free") }
                Radio("pro") { BasicText("Pro") }
            }
        }
        SegmentedControl(value = Controlled(v.range), onValueChange = { next, _ -> v.range = next }) {
            Row {
                SegmentedControlItem("day") { BasicText("Day") }
                SegmentedControlItem("week") { BasicText("Week") }
            }
        }
        NumberInput(value = Controlled(v.amount), min = 0.0, max = 10.0, onValueChange = { next, _ -> v.amount = next }) {
            NumberInputGroup {
                Row {
                    NumberInputDecrement { BasicText("-") }
                    NumberInputControl(Modifier.width(80.dp))
                    NumberInputIncrement { BasicText("+") }
                }
            }
        }
        TimeInput(value = Controlled(v.time), onValueChange = { next, _ -> v.time = next }) { info ->
            Row { info.segments.forEachIndexed { index, _ -> TimeInputSegment(index) { BasicText(it.segment.text) } } }
        }
        DateInput(value = Controlled(v.date), onValueChange = { next, _ -> v.date = next }) { info ->
            Row { info.segments.forEachIndexed { index, _ -> DateInputSegment(index) { BasicText(it.segment.text) } } }
        }
        ColorPicker(value = v.color, label = "Fill", onValueChange = { next, _ -> v.color = next }) {
            ColorPickerInput(Modifier.width(90.dp), label = "Hex")
        }
        Rating(value = Controlled(v.score), onValueChange = { next, _ -> v.score = next }) { info ->
            Row { for (index in 0 until info.max) RatingItem(index, Modifier.size(16.dp)) { BasicText("*") } }
        }
        Pagination(page = v.page, pageCount = 40, onPageChange = { next, _ -> v.page = next }) { BasicText("page ${v.page}") }
        Accordion<String>(value = Controlled(v.open.firstOrNull()), onValueChange = { next, _ -> v.open = listOfNotNull(next) }) {
            AccordionItem("shipping") {
                AccordionHeader { AccordionTrigger { BasicText("Shipping") } }
                AccordionPanel { BasicText("Ships tomorrow") }
            }
        }
        TokenInput(value = v.tokens, onValueChange = { next, _ -> v.tokens = next }) {
            TokenInputEditor(
                Modifier.width(200.dp),
                renderText = { run -> BasicText(run.text) },
                renderToken = { BasicText("@${it.token.label}") },
            )
        }
        Autocomplete(
            items = listOf(ListOption("Apple", "Apple"), ListOption("Apricot", "Apricot")),
            value = v.fruit,
            onValueChange = { text, _ -> v.fruit = text },
        ) {
            AutocompleteInput(Modifier.width(200.dp))
            AutocompleteContent { AutocompleteList { option -> AutocompleteItem(option.value) { AutocompleteItemText() } } }
        }
        Tree(files, expanded = v.expanded.toSet(), onExpandedChange = { next, _ -> v.expanded = next.toList() }) {
            TreeItems { state -> TreeItemLabel { BasicText(state.label) } }
        }
    }
}

/** Every kind of value an agent can set, on both sources. */
abstract class ControlsTest(private val via: Via) {
    private val values = Values()

    private fun controls(block: suspend AgentHarness.() -> Unit) = agentTest(via, content = { ControlsScreen(values) }, block = block)

    private suspend fun AgentHarness.line(kind: String): String =
        snapshot().lines().first { it.trim().substringAfter(' ').startsWith(kind) }.trim()

    private suspend fun AgentHarness.refOf(kind: String): String = line(kind).substringBefore(' ')

    @Test
    fun aSectionListsWhatItsPanelHolds() = agentTest(
        via,
        content = {
            Accordion<String> {
                AccordionItem("delivery") {
                    AccordionHeader { AccordionTrigger(Modifier.named(via, "Delivery")) { BasicText("Delivery") } }
                    AccordionPanel {
                        Switch(Modifier.size(20.dp).agentLabel("Express")) { SwitchThumb() }
                    }
                }
            }
        },
    ) {
        ok(click("Delivery"))
        val section = snapshot("{\"within\":\"Delivery\"}")
        assertTrue("switch \"Express\"" in section, section)
        val found = query("{\"within\":\"Delivery\",\"kind\":\"switch\"}")
        assertTrue("Express" in found, found)
    }

    @Test
    fun choiceGroups() = controls {
        ok(set(refOf("radio-group"), str("Pro")))
        assertEquals("pro", values.plan)
        ok(set(refOf("segmented"), str("Week")))
        assertEquals("week", values.range)
    }

    @Test
    fun numbersAndTimes() = controls {
        ok(set(refOf("number"), "7"))
        assertEquals(7.0, values.amount)
        ok(set(refOf("time"), str("14:30")))
        assertEquals("14:30", values.time)
        assertTrue("=14:30" in line("time"), snapshot())
        ok(set(refOf("date"), str("2026-03-09")))
        assertEquals(IsoDate.parse("2026-03-09")!!, values.date)
        assertTrue("=2026-03-09" in line("date"), snapshot())
        assertTrue(act(set(refOf("date"), str("9 March"))).isError)
    }

    @Test
    fun colorRatingAndPage() = controls {
        ok(set(refOf("color"), str("#00ff00")))
        assertEquals("#00ff00", values.color)
        ok(set(refOf("rating"), "4"))
        assertEquals(4.0, values.score)
        assertTrue("=\"4 of 5\"" in line("rating"), snapshot())
        ok(set(refOf("pagination"), "23"))
        assertEquals(23, values.page)
        ok(set(refOf("pagination"), str("next")))
        assertEquals(24, values.page)
        assertTrue(act(set(refOf("pagination"), "41")).isError)
    }

    @Test
    fun sectionsAndTrees() = controls {
        val opened = ok(step(refOf("section"), "open"))
        assertTrue("open" in opened, opened)
        assertEquals(listOf("shipping"), values.open)
        ok(step(refOf("section"), "close"))
        assertEquals(emptyList(), values.open)
        ok(step("src", "open"))
        assertEquals(listOf("src"), values.expanded)
        assertTrue("main.kt" in line("tree"), snapshot())
    }

    @Test
    fun freeText() = controls {
        ok(set(refOf("tokens"), str("hello [@Ada](mention:u1)")))
        assertEquals("hello Ada", toLabel(values.tokens))
        ok(set(refOf("autocomplete"), str("Apr")))
        assertEquals("Apr", values.fruit)
        ok(click("Apricot"))
        assertEquals("Apricot", values.fruit)
    }
}

class SemanticsControlsTest : ControlsTest(Via.Semantics)

class RegistryControlsTest : ControlsTest(Via.Registry)
