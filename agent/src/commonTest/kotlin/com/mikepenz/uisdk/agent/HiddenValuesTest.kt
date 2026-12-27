@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.common.UiSize
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.resizable.Resizable
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.AgentPartKey
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.AgentPartSpec
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentOption
import com.mikepenz.uisdk.compose.semantics.agentValue
import com.mikepenz.uisdk.compose.semantics.hiddenAgentOptions
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.DateRange
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenInputItem
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val HIDDEN_DAY = IsoDate(2026, 3, 20)
private val TODAY = IsoDate(2026, 3, 10)
private val FRUIT = listOf(ListOption("d", "Debug"), ListOption("a", "Apple"), ListOption("p", "Pear"))

/** [FRUIT] with the data keeping "Debug" from agents. */
private val HIDING = FRUIT.map { if (it.value == "d") it.copy(agentHidden = true) else it }

private fun mark(hidden: Boolean): Modifier = if (hidden) Modifier.agentHidden() else Modifier

private fun writes(on: String, value: String) = step(on, "set", "\"$value\"")

/** A value that is made of options does not tell the hidden ones: not on a screen, in a query or in a reply. */
abstract class HiddenValuesTest(private val via: Via) {
    private suspend fun AgentHarness.tellsNot(what: String) {
        assertFalse(what in snapshot(), snapshot())
        val found = query("""{"text":"$what"}""")
        assertFalse(what in found, found)
    }

    @Test
    fun aCalendarLeavesAHiddenDayOutOfItsValue(): TestResult = agentScenes {
        val later = IsoDate(2026, 3, 21)
        val cases = listOf(
            Triple(CalendarMode.Single, DateSelection.Single(HIDDEN_DAY), null),
            Triple(CalendarMode.Multiple, DateSelection.Multiple(listOf(HIDDEN_DAY, later)), "=2026-03-21"),
            Triple(CalendarMode.Range, DateSelection.Span(DateRange(HIDDEN_DAY, later)), null),
        )
        for ((mode, value, told) in cases) {
            scene(via, content = {
                Calendar(Modifier.agentLabel("Trip"), mode = mode, today = TODAY, defaultValue = value) {
                    CalendarGrid {
                        Column {
                            CalendarWeeks { cell -> CalendarDay(cell.date, mark(cell.date == HIDDEN_DAY).size(20.dp)) { BasicText(it.label) } }
                        }
                    }
                }
            }) {
                tellsNot("2026-03-20")
                val screen = snapshot()
                if (told == null) assertFalse("=" in screen, screen) else assertTrue(told in screen, screen)
            }
        }
    }

    /** The day kept beside the new one is what the grid refuses with it, so the refusal names what was asked for only. */
    @Test
    fun aRefusedSetOfACalendarDoesNotNameAHiddenDay(): TestResult = agentTest(via, content = {
        Calendar(
            Modifier.agentLabel("Trip"),
            mode = CalendarMode.Multiple,
            today = TODAY,
            defaultValue = DateSelection.Multiple(listOf(HIDDEN_DAY)),
            max = IsoDate(2026, 3, 24),
        ) {
            CalendarGrid {
                Column {
                    CalendarWeeks { cell -> CalendarDay(cell.date, mark(cell.date == HIDDEN_DAY).size(20.dp)) { BasicText(it.label) } }
                }
            }
        }
    }) {
        val reply = act(writes("Trip", "2026-03-25"))
        assertTrue(reply.isError, reply.text)
        assertTrue("cannot be picked" in reply.text, reply.text)
        assertFalse("2026-03-20" in reply.text, reply.text)
    }

    @Test
    fun aDatePickerLeavesAHiddenDayOutOfItsValueWhileItIsShown(): TestResult = agentScenes {
        for (typed in listOf(false, true)) {
            scene(via, content = {
                PopupHost {
                    DatePicker(today = TODAY, defaultValue = HIDDEN_DAY, defaultOpen = true) {
                        Row {
                            if (typed) {
                                DatePickerTextInput(modifier = Modifier.size(100.dp, 30.dp))
                            } else {
                                DatePickerTrigger(Modifier.size(30.dp)) { BasicText("pick") }
                            }
                        }
                        DatePickerContent {
                            CalendarGrid {
                                CalendarWeeks { cell -> CalendarDay(cell.date, mark(cell.date == HIDDEN_DAY).size(20.dp)) { BasicText(it.label) } }
                            }
                        }
                    }
                }
            }) {
                tellsNot("2026-03-20")
                tellsNot("03/20/2026")
            }
        }
    }

    @Test
    fun aTokenInputLeavesAHiddenTokenOutOfItsValue(): TestResult = agentTest(via, content = {
        val tokens = listOf(TokenInputItem.Chip(Token("mention", "u1", "Ada")), TokenInputItem.Chip(Token("mention", "s1", "System")))
        TokenInput(Modifier.agentLabel("Message"), defaultValue = tokens) {
            TokenInputEditor(
                Modifier.width(200.dp),
                renderText = { BasicText(it.text) },
                renderToken = { info -> TokenInputToken(mark(info.token.label == "System")) { BasicText("@${info.token.label}") } },
            )
        }
    }) {
        tellsNot("System")
        assertTrue("=Ada " in snapshot(), snapshot())
    }

    /** The shown sizes can still be set: the value does not say that there is a panel more. */
    @Test
    fun aResizableGroupLeavesAHiddenPanelOutOfItsValue(): TestResult {
        var layout = listOf<Double>()
        return agentTest(via, AgentPolicy(actions = setOf("resizable.setLayout")), content = {
            Resizable(Modifier.size(300.dp, 100.dp).agentLabel("Editor"), onLayoutChange = { next, _ -> layout = next }) {
                ResizablePanel(id = "files", defaultSize = UiSize.Fraction(0.3)) {}
                ResizableHandle(Modifier.width(4.dp).fillMaxHeight())
                ResizablePanel(id = "code", defaultSize = UiSize.Fraction(0.4)) {}
                ResizableHandle(Modifier.width(4.dp).fillMaxHeight())
                ResizablePanel(id = "secrets", modifier = Modifier.agentHidden(), defaultSize = UiSize.Fraction(0.3)) {}
            }
        }) {
            tellsNot("secrets")
            assertTrue("=\"files 30%, code 40%\"" in snapshot(), snapshot())
            ok(runStep("Editor", "setLayout", "20", "50"))
            assertEquals(listOf(20.0, 50.0, 30.0), layout)
        }
    }

    @Test
    fun aTextFieldDoesNotTellTheHiddenOptionItShows(): TestResult = agentScenes {
        for (free in listOf(false, true)) {
            scene(via, content = {
                PopupHost {
                    if (free) {
                        Autocomplete(items = HIDING, defaultValue = "Debug", defaultOpen = true) {
                            AutocompleteInput(Modifier.size(120.dp, 30.dp).agentLabel("Fruit"))
                            AutocompleteContent {
                                AutocompleteList { o -> AutocompleteItem(o.value) { BasicText(o.label) } }
                            }
                        }
                    } else {
                        Combobox(items = HIDING, defaultValue = "d", defaultOpen = true) {
                            ComboboxInput(Modifier.size(120.dp, 30.dp).agentLabel("Fruit"))
                            ComboboxContent { ComboboxList { o -> ComboboxItem(o.value) { BasicText(o.label) } } }
                        }
                    }
                }
            }) {
                tellsNot("Debug")
            }
        }
    }

    /** `set` types into an autocomplete and says what the field has when the app keeps it as it was. */
    @Test
    fun aSetThatDidNotTakeDoesNotTellTheHiddenOptionTheFieldShows(): TestResult = agentTest(via, content = {
        PopupHost {
            Autocomplete(items = HIDING, value = "Debug", onValueChange = { _, details -> details.cancel() }, defaultOpen = true) {
                AutocompleteInput(Modifier.size(120.dp, 30.dp).agentLabel("Fruit"))
                AutocompleteContent { AutocompleteList { o -> AutocompleteItem(o.value) { BasicText(o.label) } } }
            }
        }
    }) {
        val reply = act(writes("Fruit", "Kiwi"))
        assertTrue(reply.isError, reply.text)
        assertFalse("Debug" in reply.text, reply.text)
    }

    /** The select has no other name than what its trigger says, which is the chosen option. */
    @Test
    fun aSelectIsNotCalledAfterItsHiddenChoice(): TestResult = agentTest(via, content = {
        PopupHost {
            Select(items = HIDING, defaultValue = "d", defaultOpen = true) {
                SelectTrigger(Modifier.size(120.dp, 30.dp)) { SelectValue() }
                SelectContent { SelectList { o -> SelectItem(o.value) { BasicText(o.label) } } }
            }
        }
    }) {
        tellsNot("Debug")
    }

    @Test
    fun aValueOfYourOwnIsReadWithWhatIsHidden(): TestResult = agentTest(via, content = {
        val cards = listOf("Plan", "Payroll")
        Column(
            Modifier.semantics { this[AgentPartKey] = AgentPartSpec(AgentPartRole.Region, "board") }
                .agentValue { cards.filterNot { it in hiddenAgentOptions() }.joinToString() }
                .agentLabel("Board"),
        ) {
            cards.forEach { Box(mark(it == "Payroll").size(20.dp).agentLabel("Card").agentOption(it)) }
        }
    }) {
        tellsNot("Payroll")
        assertTrue("=Plan" in snapshot(), snapshot())
        assertEquals(emptySet(), hiddenAgentOptions())
    }
}

class SemanticsHiddenValuesTest : HiddenValuesTest(Via.Semantics)

class RegistryHiddenValuesTest : HiddenValuesTest(Via.Registry)
