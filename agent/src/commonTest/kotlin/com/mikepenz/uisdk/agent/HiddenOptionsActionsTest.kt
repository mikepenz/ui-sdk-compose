@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.MultiAccordion
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.checkbox.CheckboxGroup
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.fileinput.FileEntry
import com.mikepenz.uisdk.components.fileinput.FileInput
import com.mikepenz.uisdk.components.resizable.Resizable
import com.mikepenz.uisdk.components.select.MultiSelect
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.select.SelectReason
import com.mikepenz.uisdk.components.slider.RangeSlider
import com.mikepenz.uisdk.components.toggle.MultiToggleGroup
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.components.tree.MultiTree
import com.mikepenz.uisdk.components.waterfall.Waterfall
import com.mikepenz.uisdk.components.waterfall.WaterfallItem
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenInputItem
import com.mikepenz.uisdk.core.token.TokenInputValue
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals

private fun allow(vararg actions: String) = AgentPolicy(actions = actions.toSet())

/**
 * An option that is hidden from the agent is left as it is by the actions that name no options or replace them: the
 * component cannot see the mark, so the bridge tells the running action.
 */
abstract class HiddenOptionsActionsTest(private val via: Via) {
    /** Hidden on `true`. */
    private fun mark(hidden: Boolean): Modifier = if (hidden) Modifier.agentHidden() else Modifier

    @Test
    fun anAccordionKeepsAHiddenItemAsItIs(): TestResult {
        var open by mutableStateOf(listOf<String>())
        return agentTest(via, allow("accordion.openAll", "accordion.closeAll", "accordion.setValue"), content = {
            MultiAccordion(Modifier.agentLabel("Questions"), value = open.toSet(), onValueChange = { next, _ -> open = next.toList() }) {
                listOf("shipping", "admin").forEach { v ->
                    AccordionItem(v) { AccordionTrigger(mark(v == "admin").size(100.dp, 20.dp).named(via, v)) { BasicText(v) } }
                }
            }
        }) {
            ok(runStep("Questions", "openAll"))
            assertEquals(listOf("shipping"), open)
            ok(runStep("Questions", "setValue"))
            assertEquals(emptyList(), open)

            test.runOnUiThread { open = listOf("shipping", "admin") }

            test.waitForIdle()
            ok(runStep("Questions", "closeAll"))
            assertEquals(listOf("admin"), open)
            ok(runStep("Questions", "setValue", "shipping"))
            assertEquals(listOf("shipping", "admin"), open)
        }
    }

    @Test
    fun aCheckboxGroupKeepsAHiddenBoxAsItIs(): TestResult {
        var value by mutableStateOf(setOf<String>())
        return agentTest(via, allow("checkbox-group.setAll", "checkbox-group.setValue"), content = {
            CheckboxGroup(Modifier.agentLabel("Toppings"), value = value, onValueChange = { next, _ -> value = next }) {
                Column {
                    listOf("basil", "debug").forEach { v ->
                        Checkbox(mark(v == "debug").size(100.dp, 20.dp).named(via, v), value = v) { BasicText(v) }
                    }
                }
            }
        }) {
            ok(runStep("Toppings", "setAll", "true"))
            assertEquals(setOf("basil"), value)
            test.runOnUiThread { value = setOf("basil", "debug") }
            test.waitForIdle()
            ok(runStep("Toppings", "setAll", "false"))
            assertEquals(setOf("debug"), value)
            ok(runStep("Toppings", "setValue", "basil"))
            assertEquals(setOf("basil", "debug"), value)
            ok(runStep("Toppings", "setValue"))
            assertEquals(setOf("debug"), value)
        }
    }

    @Test
    fun aToggleGroupKeepsAHiddenToggleAsItIs(): TestResult {
        var value by mutableStateOf(setOf("debug"))
        return agentTest(via, allow("toggle-group.setValue"), content = {
            MultiToggleGroup<String>(Modifier.agentLabel("Format"), value = value, onValueChange = { next, _ -> value = next }) {
                listOf("bold", "debug").forEach { v -> Toggle(v, mark(v == "debug").size(100.dp, 20.dp).named(via, v)) { BasicText(v) } }
            }
        }) {
            ok(runStep("Format", "setValue", "bold"))
            assertEquals(setOf("bold", "debug"), value)
            ok(runStep("Format", "setValue"))
            assertEquals(setOf("debug"), value)
        }
    }

    @Test
    fun anOpenSelectKeepsAHiddenOptionAsItIs(): TestResult {
        var multi by mutableStateOf(setOf("d"))
        var single by mutableStateOf(setOf("d"))
        return agentTest(via, allow("select.setValue", "select.clear", "select.setOpen"), content = {
            Column {
                listOf("Many", "One").forEach { name ->
                    val many = name == "Many"
                    val change: (Set<String>, ChangeDetails<SelectReason>) -> Unit = { next, _ -> if (many) multi = next else single = next }
                    if (many) {
                        MultiSelect(
                            items = listOf(ListOption("a", "Apple"), ListOption("d", "Debug", agentHidden = true)),
                            value = if (many) multi else single,
                            onValueChange = change,
                        ) {
                            SelectTrigger(Modifier.size(120.dp, 30.dp).agentLabel(name)) { BasicText(name) }
                            SelectContent {
                                SelectList { o ->
                                    SelectItem(o.value, Modifier.size(100.dp, 20.dp)) { BasicText(o.label, Modifier.named(via, o.label)) }
                                }
                            }
                        }
                    } else {
                        Select(
                            items = listOf(ListOption("a", "Apple"), ListOption("d", "Debug", agentHidden = true)),
                            value = Controlled((if (many) multi else single).firstOrNull()),
                            onValueChange = { key, details -> change(setOfNotNull(key), details) },
                        ) {
                            SelectTrigger(Modifier.size(120.dp, 30.dp).agentLabel(name)) { BasicText(name) }
                            SelectContent {
                                SelectList { o ->
                                    SelectItem(o.value, Modifier.size(100.dp, 20.dp)) { BasicText(o.label, Modifier.named(via, o.label)) }
                                }
                            }
                        }
                    }
                }
            }
        }) {
            ok(runStep("Many", "setOpen", "true"))
            ok(runStep("Many", "setValue", "Apple"))
            assertEquals(setOf("a", "d"), multi)
            ok(runStep("Many", "clear"))
            assertEquals(setOf("d"), multi)
            ok(runStep("Many", "setOpen", "false"))
            ok(runStep("One", "setOpen", "true"))
            refusedStep(runStep("One", "clear"), "not possible")
            assertEquals(setOf("d"), single)
        }
    }

    @Test
    fun aTreeKeepsAHiddenRowAndAHiddenCheckboxAsTheyAre(): TestResult {
        var expanded by mutableStateOf(listOf<String>())
        var selected by mutableStateOf(listOf("debug"))
        var checked by mutableStateOf(listOf<String>())
        val items = listOf(
            TreeItemData("src", "Sources", children = listOf(TreeItemData("main", "Main"))),
            TreeItemData("internal", "Internal", children = listOf(TreeItemData("key", "Key"))),
            TreeItemData("debug", "Debug"),
            TreeItemData("locked", "Locked"),
        )
        return agentTest(
            via,
            allow("tree.expandAll", "tree.collapseAll", "tree.setValue", "tree.setChecked", "tree.setExpanded"),
            content = {
                MultiTree(
                    items,
                    Modifier.agentLabel("Files"),
                    checkable = true,
                    expanded = expanded.toSet(),
                    onExpandedChange = { next, _ -> expanded = next.toList() },
                    value = selected.toSet(),
                    onValueChange = { next, _ -> selected = next.toList() },
                    checked = checked.toSet(),
                    onCheckedChange = { next, _ -> checked = next.toList() },
                ) {
                    rows.forEach { row ->
                        val id = row.item.value
                        TreeItem(id, mark(id == "internal" || id == "debug")) {
                            Column {
                                if (id == "locked") TreeItemCheckbox(Modifier.agentHidden().size(10.dp)) {}
                                TreeItemLabel(Modifier.size(100.dp, 20.dp).named(via, row.item.label)) { BasicText(row.item.label) }
                            }
                        }
                    }
                }
            },
        ) {
            ok(runStep("Files", "expandAll"))
            assertEquals(listOf("src"), expanded)
            ok(runStep("Files", "setValue", "Sources"))
            assertEquals(setOf("src", "debug"), selected.toSet())
            refusedStep(runStep("Files", "setChecked", "Locked"), "disabled")
            ok(runStep("Files", "setChecked", "Sources"))
            assertEquals(false, "locked" in checked, "$checked")

            test.runOnUiThread { expanded = listOf("src", "internal") }

            test.waitForIdle()
            ok(runStep("Files", "collapseAll"))
            assertEquals(listOf("internal"), expanded)
            ok(runStep("Files", "setExpanded", "Sources"))
            assertEquals(setOf("src", "internal"), expanded.toSet())
        }
    }

    @Test
    fun aWaterfallKeepsAHiddenRowAsItIs(): TestResult {
        var expanded by mutableStateOf(listOf<String>())
        val items = listOf(
            WaterfallItem("web", "web", 0.0, 1.0, children = listOf(WaterfallItem("dns", "dns", 0.0, 1.0))),
            WaterfallItem("ops", "ops", 0.0, 1.0, children = listOf(WaterfallItem("key", "key", 0.0, 1.0))),
        )
        return agentTest(via, allow("waterfall.expandAll", "waterfall.collapseAll"), content = {
            Waterfall(items, Modifier.agentLabel("Timing"), expanded = expanded.toSet(), onExpandedChange = { next, _ -> expanded = next.toList() }) {
                WaterfallRows(rowModifier = { mark(it.item.value == "ops").size(100.dp, 20.dp).named(via, it.item.label) }) { row ->
                    WaterfallRowHeader { BasicText(row.label) }
                }
            }
        }) {
            ok(runStep("Timing", "expandAll"))
            assertEquals(listOf("web"), expanded)
            test.runOnUiThread { expanded = listOf("web", "ops") }
            test.waitForIdle()
            ok(runStep("Timing", "collapseAll"))
            assertEquals(listOf("ops"), expanded)
        }
    }

    @Test
    fun aFileInputKeepsAHiddenFile(): TestResult {
        var files = listOf(FileEntry("report.pdf", 10), FileEntry("audit.log", 20))
        val initial = files
        return agentTest(via, allow("file-input.clear"), content = {
            FileInput(Modifier.agentLabel("Attachments"), defaultValue = initial, multiple = true, onValueChange = { next, _ -> files = next }) {
                FileInputList { list ->
                    list.forEachIndexed { i, f ->
                        FileInputItem(f, i, mark(f.name == "audit.log").size(100.dp, 20.dp)) { BasicText(f.name) }
                    }
                }
            }
        }) {
            ok(runStep("Attachments", "clear"))
            assertEquals(listOf("audit.log"), files.map { it.name })
        }
    }

    @Test
    fun aTokenInputKeepsAHiddenToken(): TestResult {
        val ada = TokenInputItem.Chip(Token("mention", "u1", "Ada"))
        val system = TokenInputItem.Chip(Token("mention", "s1", "System"))
        var value by mutableStateOf<TokenInputValue>(listOf(ada, system))
        return agentTest(via, allow("token-input.clear", "token-input.setValue"), content = {
            TokenInput(Modifier.agentLabel("Message"), value = value, onValueChange = { next, _ -> value = next }) {
                TokenInputEditor(
                    Modifier.width(200.dp),
                    renderText = { BasicText(it.text) },
                    renderToken = { info -> TokenInputToken(mark(info.token.label == "System")) { BasicText("@${info.token.label}") } },
                )
            }
        }) {
            refusedStep(runStep("Message", "setValue", "hello"), "not possible")
            assertEquals(listOf<TokenInputItem>(ada, system), value)
            ok(runStep("Message", "clear"))
            assertEquals(listOf("System"), value.filterIsInstance<TokenInputItem.Chip>().map { it.token.label })
        }
    }

    @Test
    fun aCalendarDoesNotPickAHiddenDay(): TestResult {
        var value by mutableStateOf<DateSelection>(DateSelection.Empty)
        val hidden = IsoDate(2026, 3, 20)
        return agentTest(via, allow("calendar.setValue"), content = {
            Calendar(Modifier.agentLabel("Departure"), today = IsoDate(2026, 3, 10), value = value, onValueChange = { next, _ -> value = next }) {
                CalendarGrid {
                    Column {
                        CalendarWeeks { cell -> CalendarDay(cell.date, mark(cell.date == hidden).size(20.dp)) { BasicText(it.label) } }
                    }
                }
            }
        }) {
            refusedStep(runStep("Departure", "setValue", "2026-03-20"), "disabled")
            assertEquals(DateSelection.Empty, value)
            ok(runStep("Departure", "setValue", "2026-03-21"))
            assertEquals(DateSelection.Single(IsoDate(2026, 3, 21)), value)
        }
    }

    @Test
    fun aSliderWithAHiddenThumbIsNotSet(): TestResult {
        val changes = mutableListOf<List<Double>>()
        return agentTest(via, allow("slider.setValue"), content = {
            RangeSlider(Modifier.size(200.dp, 20.dp).agentLabel("Volume"), defaultValue = listOf(20.0, 80.0), onValueChange = { next, _ -> changes += next }) {
                SliderControl(Modifier.size(200.dp, 20.dp)) {
                    SliderThumb(Modifier.size(10.dp), 0)
                    SliderThumb(Modifier.agentHidden().size(10.dp), 1)
                }
            }
        }) {
            refusedStep(runStep("Volume", "setValue", "10", "90"), "not possible")
            assertEquals(emptyList(), changes)
        }
    }

    @Test
    fun aHiddenPanelKeepsItsSize(): TestResult {
        var layout = listOf<Double>()
        return agentTest(via, allow("resizable.setLayout", "resizable.collapse"), content = {
            Resizable(Modifier.size(300.dp, 100.dp).agentLabel("Editor"), onLayoutChange = { next, _ -> layout = next }) {
                ResizablePanel(id = "files", defaultSize = UiSize.Fraction(0.3)) {}
                ResizableHandle(Modifier.width(4.dp).fillMaxHeight())
                ResizablePanel(id = "code", defaultSize = UiSize.Fraction(0.4)) {}
                ResizableHandle(Modifier.width(4.dp).fillMaxHeight())
                ResizablePanel(id = "debug", modifier = Modifier.agentHidden(), defaultSize = UiSize.Fraction(0.3), collapsible = true) {}
            }
        }) {
            refusedStep(runStep("Editor", "collapse", "debug"), "not possible")
            refusedStep(runStep("Editor", "setLayout", "30", "50", "20"), "not possible")
            assertEquals(emptyList(), layout)
            ok(runStep("Editor", "setLayout", "20", "50", "30"))
            assertEquals(listOf(20.0, 50.0, 30.0), layout)
        }
    }
}

class SemanticsHiddenOptionsActionsTest : HiddenOptionsActionsTest(Via.Semantics)

class RegistryHiddenOptionsActionsTest : HiddenOptionsActionsTest(Via.Registry)
