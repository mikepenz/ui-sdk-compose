@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.components.combobox.MultiCombobox
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.select.MultiSelect
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.AgentPartKey
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.AgentPartSpec
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentOption
import com.mikepenz.uisdk.compose.semantics.agentPart
import com.mikepenz.uisdk.compose.semantics.hiddenAgentOptions
import com.mikepenz.uisdk.core.date.CalendarMode
import com.mikepenz.uisdk.core.date.DateSelection
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenInputItem
import com.mikepenz.uisdk.core.token.TokenInputValue
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val HIDDEN_DAY = IsoDate(2026, 3, 20)
private val FRUIT = listOf(ListOption("d", "Debug"), ListOption("a", "Apple"), ListOption("p", "Pear"))

/** [FRUIT] with the data keeping "Debug" from agents. */
private val HIDING = FRUIT.map { if (it.value == "d") it.copy(agentHidden = true) else it }

private fun mark(hidden: Boolean): Modifier = if (hidden) Modifier.agentHidden() else Modifier

private fun writes(on: String, value: String) = step(on, "set", "\"$value\"")

/** The `set` verb leaves what is hidden from the agent as it is, as the named actions do; no policy has to list it. */
abstract class HiddenOptionsSetTest(private val via: Via) {
    @Test
    fun aCalendarDoesNotPickOrDropAHiddenDay(): TestResult = agentScenes {
        for (mode in CalendarMode.entries) {
            var value by mutableStateOf<DateSelection>(DateSelection.Empty)
            scene(via, content = {
                Calendar(Modifier.agentLabel("Trip"), mode = mode, today = IsoDate(2026, 3, 10), value = value, onValueChange = { v, _ -> value = v }) {
                    CalendarGrid {
                        Column {
                            CalendarWeeks { cell -> CalendarDay(cell.date, mark(cell.date == HIDDEN_DAY).size(20.dp)) { BasicText(it.label) } }
                        }
                    }
                }
            }) {
                val other = IsoDate(2026, 3, 21)
                when (mode) {
                    CalendarMode.Single -> {
                        refusedStep(writes("Trip", "2026-03-20"), "cannot be picked")
                        assertEquals(DateSelection.Empty, value)
                        test.runOnUiThread { value = DateSelection.Single(HIDDEN_DAY) }
                        test.waitForIdle()
                        refusedStep(writes("Trip", ""), "not possible")
                        assertEquals(DateSelection.Single(HIDDEN_DAY), value)
                        ok(writes("Trip", "2026-03-21"))
                        assertEquals(DateSelection.Single(other), value)
                    }
                    CalendarMode.Multiple -> {
                        refusedStep(writes("Trip", "2026-03-20"), "cannot be picked")
                        test.runOnUiThread { value = DateSelection.Multiple(listOf(HIDDEN_DAY)) }
                        test.waitForIdle()
                        ok(writes("Trip", "2026-03-21"))
                        assertEquals(DateSelection.Multiple(listOf(HIDDEN_DAY, other)), value)
                        ok(writes("Trip", ""))
                        assertEquals(DateSelection.Multiple(listOf(HIDDEN_DAY)), value)
                    }
                    CalendarMode.Range -> {
                        refusedStep(writes("Trip", "2026-03-18..2026-03-20"), "cannot be picked")
                        assertEquals(DateSelection.Empty, value)
                    }
                }
            }
        }
    }

    @Test
    fun aDatePickerDoesNotPickAHiddenDay(): TestResult {
        var value: DateSelection = DateSelection.Empty
        return agentTest(via, content = {
            PopupHost {
                DatePicker(today = IsoDate(2026, 3, 10), onValueChange = { v, _ -> value = v?.let(DateSelection::Single) ?: DateSelection.Empty }) {
                    DatePickerTrigger(Modifier.size(30.dp).agentLabel("Due")) { BasicText("Due") }
                    DatePickerContent {
                        CalendarGrid {
                            CalendarWeeks { cell -> CalendarDay(cell.date, mark(cell.date == HIDDEN_DAY).size(20.dp)) { BasicText(it.label) } }
                        }
                    }
                }
            }
        }) {
            ok(step("Due", "click"))
            refusedStep(writes("Due", "2026-03-20"), "cannot be picked")
            assertEquals(DateSelection.Empty, value)
        }
    }

    @Test
    fun aTokenInputKeepsAHiddenToken(): TestResult {
        val tokens = listOf(TokenInputItem.Chip(Token("mention", "u1", "Ada")), TokenInputItem.Chip(Token("mention", "s1", "System")))
        var value by mutableStateOf<TokenInputValue>(tokens)
        return agentTest(via, content = {
            TokenInput(Modifier.agentLabel("Message"), value = value, onValueChange = { next, _ -> value = next }) {
                TokenInputEditor(
                    Modifier.width(200.dp),
                    renderText = { BasicText(it.text) },
                    renderToken = { info -> TokenInputToken(mark(info.token.label == "System")) { BasicText("@${info.token.label}") } },
                )
            }
        }) {
            refusedStep(writes("Message", "hello"), "not possible")
            assertEquals(listOf("Ada", "System"), value.filterIsInstance<TokenInputItem.Chip>().map { it.token.label })
        }
    }

    /** A part of the app's own with a value to set, and no named action to go with it. */
    @Test
    fun aSetterOfYourOwnIsToldWhatIsHidden(): TestResult {
        var told: Set<Any>? = null
        return agentTest(via, content = {
            Column(
                Modifier.semantics { this[AgentPartKey] = AgentPartSpec(AgentPartRole.Region, "board") }
                    .agentPart(set = { _ ->
                        told = hiddenAgentOptions()
                        null
                    })
                    .agentLabel("Board"),
            ) {
                Box(Modifier.size(20.dp).agentLabel("Shown").agentOption("shown"))
                Box(Modifier.size(20.dp).agentHidden().agentOption("secret plan"))
            }
        }) {
            ok(writes("Board", "anything"))
            assertEquals(setOf<Any>("secret plan"), told)
            assertEquals(emptySet(), hiddenAgentOptions())
        }
    }

    @Test
    fun aClosedPickerKeepsAChosenOptionThatIsHiddenAndIsClosedAgain(): TestResult = agentScenes {
        for (free in listOf(false, true)) {
            var value by mutableStateOf(setOf("d", "a"))
            var open = false
            scene(via, content = {
                PopupHost {
                    if (free) {
                        MultiCombobox(
                            items = HIDING,
                            value = value,
                            onValueChange = { v, _ -> value = v },
                            onOpenChange = { o, _ -> open = o },
                        ) {
                            ComboboxInput(Modifier.size(120.dp, 30.dp).agentLabel("Fruit"))
                            ComboboxContent { ComboboxList { o -> ComboboxItem(o.value) { BasicText(o.label) } } }
                        }
                    } else {
                        MultiSelect(
                            items = HIDING,
                            value = value,
                            onValueChange = { v, _ -> value = v },
                            onOpenChange = { o, _ -> open = o },
                        ) {
                            SelectTrigger(Modifier.size(120.dp, 30.dp).agentLabel("Fruit")) { BasicText("Fruit") }
                            SelectContent { SelectList { o -> SelectItem(o.value) { BasicText(o.label) } } }
                        }
                    }
                }
            }) {
                fun chosen(list: List<String>) {
                    test.runOnUiThread { value = list.toSet() }
                    test.waitForIdle()
                }

                // What was asked for is chosen already, so nothing is pressed before the others are looked at.
                ok(writes("Fruit", "Apple"))
                assertEquals(setOf("d", "a"), value)
                assertFalse(open)

                chosen(listOf("d", "p"))
                ok(writes("Fruit", "Apple"))
                assertEquals(setOf("d", "a"), value)
                assertFalse(open)

                chosen(listOf("d", "a", "p"))
                ok(writes("Fruit", "Apple"))
                assertEquals(setOf("d", "a"), value)
                assertFalse(open)

                val reply = act(writes("Fruit", "Debug"))
                assertTrue(reply.isError, reply.text)
                assertEquals(setOf("d", "a"), value)
                assertFalse(open)
            }
        }
    }

    /** Without a clear button the chosen options are pressed off one by one. */
    @Test
    fun emptyingAClosedSelectKeepsAChosenOptionThatIsHidden(): TestResult {
        var value by mutableStateOf(setOf("d", "a", "p"))
        var open = false
        return agentTest(via, content = {
            PopupHost {
                MultiSelect(
                    items = HIDING,
                    value = value,
                    onValueChange = { v, _ -> value = v },
                    onOpenChange = { o, _ -> open = o },
                ) {
                    SelectTrigger(Modifier.size(120.dp, 30.dp).agentLabel("Fruit")) { BasicText("Fruit") }
                    SelectContent { SelectList { o -> SelectItem(o.value) { BasicText(o.label) } } }
                }
            }
        }) {
            ok(writes("Fruit", ""))
            assertEquals(setOf("d"), value)
            assertFalse(open)
        }
    }
}

class SemanticsHiddenOptionsSetTest : HiddenOptionsSetTest(Via.Semantics)

class RegistryHiddenOptionsSetTest : HiddenOptionsSetTest(Via.Registry)
