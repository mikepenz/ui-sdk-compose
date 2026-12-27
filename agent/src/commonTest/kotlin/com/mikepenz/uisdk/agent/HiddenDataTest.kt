@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.combobox.ComboboxReason
import com.mikepenz.uisdk.components.combobox.MultiCombobox
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.select.MultiSelect
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.tree.MultiTree
import com.mikepenz.uisdk.components.triggermenu.TriggerArgument
import com.mikepenz.uisdk.components.triggermenu.TriggerDefinition
import com.mikepenz.uisdk.components.triggermenu.TriggerItem
import com.mikepenz.uisdk.components.triggermenu.TriggerMenu
import com.mikepenz.uisdk.components.waterfall.Waterfall
import com.mikepenz.uisdk.components.waterfall.WaterfallItem
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.AgentItem
import com.mikepenz.uisdk.compose.semantics.AgentPartKey
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.AgentPartSpec
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.DateMatcher
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What no reply may say. */
private const val SECRET = "Zeta"

private val PLANS = listOf(ListOption("z", SECRET, agentHidden = true), ListOption("a", "Apple"), ListOption("p", "Pear"))
private val GROUPED = listOf(
    ListGroup("Vault", listOf(ListOption("z", SECRET)), agentHidden = true),
    ListGroup("Fruit", listOf(ListOption("a", "Apple"), ListOption("p", "Pear"))),
)

private val TODAY = IsoDate(2026, 3, 10)

/** In a month that is not shown. */
private val FAR_DAY = IsoDate(2026, 7, 20)
private val HIDE_FAR = DateMatcher.Dates(setOf(FAR_DAY))

/** A titled container, where the texts inside a component are listed by `ui_query` too. */
@Composable
private fun Panel(content: @Composable () -> Unit) {
    Column(Modifier.semantics { this[AgentPartKey] = AgentPartSpec(AgentPartRole.Region, "panel") }.agentLabel("Panel")) { content() }
}

private suspend fun AgentHarness.tellsNot(vararg what: String) {
    val replies = listOf(
        snapshot(),
        query("""{"kind":"option"}"""),
        query("""{"kind":"text"}"""),
    ) + what.map { query("""{"text":"$it"}""") }
    for (word in what) replies.forEach { assertFalse(word in it, it) }
}

private suspend fun AgentHarness.refused(step: String, vararg unsaid: String) {
    val reply = act(step)
    assertTrue(reply.isError, reply.text)
    for (word in unsaid) assertFalse(word in reply.text, reply.text)
}

/** A mark in the data holds while nothing that would carry a modifier's mark is composed. */
abstract class HiddenDataTest(private val via: Via) {
    private var chosen: Set<String> = emptySet()

    private fun policy(vararg actions: String) = AgentPolicy(actions = actions.toSet())

    @Test
    fun aClosedSelectNeitherTellsNorTakesAHiddenOption(): TestResult = agentScenes {
        for (items in listOf(PLANS, GROUPED)) {
            chosen = setOf("z")
            scene(via, policy("select.setValue", "select.clear"), content = {
                Panel {
                    Select(items = items, defaultValue = "z", onValueChange = { v, _ -> chosen = setOfNotNull(v) }) {
                        SelectTrigger(Modifier.size(120.dp, 30.dp).agentLabel("Fruit")) { SelectValue() }
                        SelectContent { SelectList { o -> SelectItem(o.value) { BasicText(o.label) } } }
                    }
                }
            }) {
                tellsNot(SECRET, "Vault")
                refused(runStep("Fruit", "clear"))
                assertEquals(setOf("z"), chosen)
                ok(step("Fruit", "set", str("")))
                assertEquals(setOf("z"), chosen)
                ok(runStep("Fruit", "setValue", "a"))
                assertEquals(setOf("a"), chosen)
                refused(runStep("Fruit", "setValue", SECRET))
                refused(runStep("Fruit", "setValue", "z"))
                refused(step("Fruit", "set", str("z")))
                assertEquals(setOf("a"), chosen)
                tellsNot(SECRET, "Vault")
            }
        }
    }

    /** Open, the data's mark is on the option's element: neither the list nor a press gets it. */
    @Test
    fun anOpenSelectNeitherTellsNorTakesAHiddenOption(): TestResult = agentTest(via, content = {
        Panel {
            Select(items = GROUPED, defaultValue = "z", defaultOpen = true, onValueChange = { v, _ -> chosen = setOfNotNull(v) }) {
                SelectTrigger(Modifier.size(120.dp, 30.dp).agentLabel("Fruit")) { SelectValue() }
                SelectContent { SelectList { o -> SelectItem(o.value) { BasicText(o.label) } } }
            }
        }
    }) {
        tellsNot(SECRET, "Vault")
        refused(step(SECRET, "click"))
    }

    @Test
    fun aMultipleSelectKeepsItsHiddenChoice(): TestResult = agentTest(via, policy("select.setValue", "select.clear"), content = {
        MultiSelect(items = PLANS, defaultValue = setOf("z", "a"), onValueChange = { v, _ -> chosen = v }) {
            SelectTrigger(Modifier.size(120.dp, 30.dp).agentLabel("Fruit")) { SelectValue() }
            SelectContent { SelectList { o -> SelectItem(o.value) { BasicText(o.label) } } }
        }
    }) {
        tellsNot(SECRET)
        ok(runStep("Fruit", "setValue", "p"))
        assertEquals(setOf("p", "z"), chosen.toSet())
        ok(runStep("Fruit", "clear"))
        assertEquals(setOf("z"), chosen)
        ok(set("Fruit", "[\"Apple\"]"))
        assertEquals(setOf("a", "z"), chosen.toSet())
        tellsNot(SECRET)
    }

    @Test
    fun aClosedComboboxNeitherTellsNorTakesAHiddenOption(): TestResult = agentScenes {
        for (multiple in listOf(false, true)) {
            val start = if (multiple) setOf("z", "a") else setOf("z")
            chosen = start
            scene(via, policy("combobox.setValue", "combobox.clear"), content = {
                Panel {
                    val change: (Set<String>, ChangeDetails<ComboboxReason>) -> Unit = { v, _ -> chosen = v }
                    if (multiple) {
                        MultiCombobox(
                            items = PLANS,
                            defaultValue = start,
                            onValueChange = change,
                        ) {
                            Row {
                                if (multiple) {
                                    ComboboxValue()
                                    ComboboxChips { start.forEach { key -> ComboboxChip(key) { BasicText(it.label) } } }
                                }
                                ComboboxInput(Modifier.size(120.dp, 30.dp).agentLabel("Fruit"))
                            }
                            ComboboxContent { ComboboxList { o -> ComboboxItem(o.value) { BasicText(o.label) } } }
                        }
                    } else {
                        Combobox(
                            items = PLANS,
                            defaultValue = start.firstOrNull(),
                            onValueChange = { key, details -> change(setOfNotNull(key), details) },
                        ) {
                            Row {
                                if (multiple) {
                                    ComboboxValue()
                                    ComboboxChips { start.forEach { key -> ComboboxChip(key) { BasicText(it.label) } } }
                                }
                                ComboboxInput(Modifier.size(120.dp, 30.dp).agentLabel("Fruit"))
                            }
                            ComboboxContent { ComboboxList { o -> ComboboxItem(o.value) { BasicText(o.label) } } }
                        }
                    }
                }
            }) {
                tellsNot(SECRET)
                refused(runStep("Fruit", "setValue", "z"))
                refused(step("Fruit", "set", str(SECRET)))
                assertEquals(start, chosen)
                if (!multiple) {
                    refused(runStep("Fruit", "clear"), SECRET)
                    assertEquals(start, chosen)
                }
                tellsNot(SECRET)
            }
        }
    }

    @Test
    fun aClosedAutocompleteDoesNotTellTheHiddenOptionItsFieldNames(): TestResult = agentTest(via, content = {
        Autocomplete(items = PLANS, defaultValue = SECRET) {
            AutocompleteInput(Modifier.size(120.dp, 30.dp).agentLabel("Fruit"))
            AutocompleteContent { AutocompleteList { o -> AutocompleteItem(o.value) { BasicText(o.label) } } }
        }
    }) {
        tellsNot(SECRET)
    }

    /** The page of a hidden command, which a person opened. */
    @Test
    fun thePageOfAHiddenCommandIsHiddenToo(): TestResult {
        val commands = listOf(CommandAction("z", SECRET, agentHidden = true, items = listOf(CommandAction("deep", "Under"))))
        return agentTest(via, content = {
            Command(items = commands, defaultPages = listOf("z")) {
                CommandInput(Modifier.size(200.dp, 30.dp).agentLabel("Search"))
                CommandList { o -> CommandItem(o.value) { BasicText(o.label) } }
            }
        }) {
            tellsNot("Under")
        }
    }

    @Test
    fun aTriggerMenuNeitherTellsNorInsertsAHiddenItem(): TestResult = agentScenes {
        val typed = androidx.compose.foundation.text.input.TextFieldState()
        val triggers = listOf(
            TriggerDefinition(
                "@",
                items = listOf(
                    TriggerItem("alice", "Alice"),
                    TriggerItem("zeta", SECRET, agentHidden = true),
                    TriggerItem("bob", "Bob", arguments = listOf(TriggerArgument("role", items = listOf("admin", SECRET), agentHiddenItems = setOf(SECRET)))),
                ),
            ),
        )
        scene(via, policy("trigger-menu.choose", "trigger-menu.insert"), content = {
            TriggerMenu(triggers = triggers, textState = typed) {
                TriggerMenuInput(Modifier.size(200.dp, 30.dp).agentLabel("Message"))
                // The hidden items are not composed, as with a lazy list that has them scrolled away.
                TriggerMenuContent {
                    TriggerMenuList { o -> if (o.label != SECRET) TriggerMenuItem(o.value) { BasicText(o.label, Modifier.named(via, o.label)) } }
                }
            }
        }) {
            ok(runStep("Message", "insert", "@"))
            tellsNot(SECRET)
            refused(runStep("Message", "choose", "zeta"))
            refused(runStep("Message", "choose", SECRET))
            assertEquals("@", typed.text.toString())
            ok(runStep("Message", "choose", "bob"))
            tellsNot(SECRET)
            refused(runStep("Message", "choose", SECRET))
        }
    }

    @Test
    fun aClosedBranchOfATreeKeepsItsHiddenRows(): TestResult {
        val items = listOf(
            TreeItemData("docs", "Docs", listOf(TreeItemData("z", SECRET, listOf(TreeItemData("deep", "Under Zeta")), agentHidden = true))),
            TreeItemData("readme", "Readme"),
        )
        var checked: List<String> = emptyList()
        var expanded: List<String> = emptyList()
        return agentTest(via, policy("tree.setValue", "tree.setChecked", "tree.expandAll", "tree.expand"), content = {
            MultiTree(
                items,
                Modifier.agentLabel("Files"),
                defaultValue = setOf("z"),
                onValueChange = { v, _ -> chosen = v },
                checkable = true,
                defaultChecked = setOf("deep"),
                onCheckedChange = { v, _ -> checked = v.toList() },
                onExpandedChange = { v, _ -> expanded = v.toList() },
            ) {
                TreeItems { row ->
                    this@MultiTree.TreeItem(row.value) {
                        TreeItemLabel(Modifier.size(100.dp, 20.dp).named(via, row.label)) { TreeItemCheckbox { }; BasicText(row.label) }
                    }
                }
            }
        }) {
            tellsNot(SECRET)
            ok(runStep("Files", "setValue", "readme"))
            assertEquals(setOf("readme", "z"), chosen.toSet())
            ok(runStep("Files", "setChecked", "readme"))
            assertEquals(setOf("readme", "deep"), checked.toSet())
            ok(runStep("Files", "expandAll"))
            assertEquals(listOf("docs"), expanded)
            tellsNot(SECRET, "Under")
            refused(runStep("Files", "expand", "z"))
            refused(runStep("Files", "setValue", "z"))
        }
    }

    @Test
    fun aClosedBranchOfAWaterfallStaysAsItIs(): TestResult {
        val items = listOf(
            WaterfallItem(
                "req",
                "Request",
                0.0,
                10.0,
                listOf(WaterfallItem("z", SECRET, 1.0, 2.0, listOf(WaterfallItem("deep", "Under Zeta", 1.0, 1.0)), agentHidden = true)),
            ),
        )
        var expanded: List<String> = emptyList()
        return agentTest(via, policy("waterfall.expandAll", "waterfall.expand", "waterfall.setValue"), content = {
            Waterfall(items, Modifier.agentLabel("Timing"), onExpandedChange = { v, _ -> expanded = v.toList() }) {
                WaterfallRows(rowModifier = { Modifier.size(100.dp, 20.dp).named(via, it.item.label) }) { row ->
                    WaterfallRowHeader { BasicText(row.label) }
                }
            }
        }) {
            ok(runStep("Timing", "expandAll"))
            assertEquals(listOf("req"), expanded)
            tellsNot(SECRET, "Under")
            refused(runStep("Timing", "expand", "z"))
            refused(runStep("Timing", "setValue", "z"))
        }
    }

    @Test
    fun aCalendarNeitherTellsNorTakesAHiddenDayOfAMonthItDoesNotShow(): TestResult = agentScenes {
        val other = IsoDate(2026, 7, 21)
        for (mode in CalendarMode.entries) {
            val start = when (mode) {
                CalendarMode.Single -> DateSelection.Single(FAR_DAY)
                CalendarMode.Multiple -> DateSelection.Multiple(listOf(FAR_DAY, other))
                CalendarMode.Range -> DateSelection.Span(DateRange(FAR_DAY, other))
            }
            var value by mutableStateOf<DateSelection>(start)
            scene(via, policy("calendar.setValue"), content = {
                Calendar(Modifier.agentLabel("Trip"), mode = mode, today = TODAY, value = value, onValueChange = { v, _ -> value = v }, agentHidden = HIDE_FAR) {
                    CalendarGrid { Column { CalendarWeeks { cell -> CalendarDay(cell.date, Modifier.size(20.dp)) { BasicText(it.label) } } } }
                }
            }) {
                tellsNot("2026-07-20")
                when (mode) {
                    CalendarMode.Single -> {
                        refused(step("Trip", "set", str("")))
                        refused(runStep("Trip", "setValue"))
                        assertEquals<DateSelection>(start, value)
                        ok(step("Trip", "set", str("2026-03-11")))
                        refused(step("Trip", "set", str("2026-07-20")))
                        refused(runStep("Trip", "setValue", "2026-07-20"))
                        assertEquals<DateSelection>(DateSelection.Single(IsoDate(2026, 3, 11)), value)
                    }
                    CalendarMode.Multiple -> {
                        ok(step("Trip", "set", str("")))
                        assertEquals<DateSelection>(DateSelection.Multiple(listOf(FAR_DAY)), value)
                        ok(runStep("Trip", "setValue", "2026-03-11"))
                        assertEquals<DateSelection>(DateSelection.Multiple(listOf(IsoDate(2026, 3, 11), FAR_DAY)), value)
                    }
                    CalendarMode.Range -> {
                        refused(step("Trip", "set", str("")))
                        assertEquals<DateSelection>(start, value)
                    }
                }
                tellsNot("2026-07-20")
            }
        }
    }

    /** A hidden day that is shown is hidden like one whose element is marked. */
    @Test
    fun aShownDayHiddenByDataIsNotListed(): TestResult = agentTest(via, content = {
        Calendar(Modifier.agentLabel("Trip"), today = TODAY, agentHidden = DateMatcher.Dates(setOf(TODAY))) {
            CalendarGrid {
                Column { CalendarWeeks { cell -> CalendarDay(cell.date, Modifier.size(20.dp).named(via, "day ${cell.date}")) { BasicText(it.label) } } }
            }
        }
    }) {
        tellsNot("2026-03-10", "March 10")
        assertTrue("11" in query("""{"kind":"option"}"""), query("""{"kind":"option"}"""))
    }

    /** Never opened: no day of its popup was ever composed. */
    @Test
    fun aDatePickerThatWasNeverOpenedNeitherTellsNorTakesAHiddenDay(): TestResult = agentScenes {
        for (part in listOf("trigger", "segments", "text")) {
            var value by mutableStateOf<DateSelection>(DateSelection.Single(FAR_DAY))
            scene(via, policy("date-picker.setValue", "date-picker.clear"), content = {
                Panel {
                    PopupHost {
                        DatePicker(today = TODAY, value = Controlled((value as? DateSelection.Single)?.date), onValueChange = { v, _ -> value = v?.let(DateSelection::Single) ?: DateSelection.Empty }, agentHidden = HIDE_FAR) {
                            when (part) {
                                "trigger" -> DatePickerTrigger(Modifier.size(30.dp).agentLabel("Due")) { BasicText("pick") }
                                "segments" -> DatePickerInput(modifier = Modifier.agentLabel("Due")) { info ->
                                    info.segments.indices.forEach { i -> DateInputSegment(i) { Box(Modifier.size(24.dp, 20.dp)) { BasicText(it.segment.text) } } }
                                }
                                else -> DatePickerTextInput(modifier = Modifier.size(100.dp, 30.dp).agentLabel("Due"))
                            }
                            DatePickerContent {
                                CalendarGrid { CalendarWeeks { cell -> CalendarDay(cell.date, Modifier.size(20.dp)) { BasicText(it.label) } } }
                            }
                        }
                    }
                }
            }) {
                tellsNot("2026-07-20", "07/20/2026", "July")
                val due = ref("date-picker")
                refused(runStep(due, "clear"))
                refused(step(due, "set", str("")))
                assertEquals<DateSelection>(DateSelection.Single(FAR_DAY), value)
                ok(runStep(due, "setValue", "2026-03-11"))
                refused(runStep(due, "setValue", "2026-07-20"))
                refused(step(due, "set", str("2026-07-20")))
                assertEquals<DateSelection>(DateSelection.Single(IsoDate(2026, 3, 11)), value)
            }
        }
    }

    /** A component of the app's own says what is hidden with [AgentItem.hidden], by public API only. */
    @Test
    fun aComponentOfYourOwnHidesAnItemInItsData(): TestResult = agentTest(via, content = {
        Panel {
            Column(
                Modifier
                    .semantics { this[AgentPartKey] = AgentPartSpec(AgentPartRole.Group, "picker") }
                    .agentLabel("Plan")
                    .agentPart(items = { listOf(AgentItem("z", SECRET, selected = true, hidden = true), AgentItem("a", "Apple")) }),
            ) {
                Box(Modifier.semantics { this[AgentPartKey] = AgentPartSpec(AgentPartRole.Part, "picker") }) { BasicText("Now: $SECRET") }
            }
        }
    }) {
        tellsNot(SECRET)
        refused(step("Plan", "set", str("z")))
        refused(step("Plan", "set", str(SECRET)))
        assertTrue("Apple" in snapshot(), snapshot())
    }
}

class SemanticsHiddenDataTest : HiddenDataTest(Via.Semantics)

class RegistryHiddenDataTest : HiddenDataTest(Via.Registry)
