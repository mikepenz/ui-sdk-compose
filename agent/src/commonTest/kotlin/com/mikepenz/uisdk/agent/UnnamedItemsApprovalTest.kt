@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.calendar.Calendar
import com.mikepenz.uisdk.components.colorpicker.ColorPicker
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.fileinput.FileEntry
import com.mikepenz.uisdk.components.fileinput.FileInput
import com.mikepenz.uisdk.components.pagination.Pagination
import com.mikepenz.uisdk.components.rating.Rating
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.components.waterfall.Waterfall
import com.mikepenz.uisdk.components.waterfall.WaterfallItem
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.date.IsoDate
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenInputItem
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test

private val ASKS = Modifier.agentConfirm("Needs a yes")

/**
 * An action that can change options it does not name asks for the approval each of them asks for: without a policy that
 * gives it, the step is refused.
 */
abstract class UnnamedItemsApprovalTest(private val via: Via) {
    private suspend fun AgentHarness.asks(on: String, action: String, vararg values: String) =
        refusedStep(runStep(on, action, *values), "Needs a yes")

    private fun policy(vararg actions: String) = AgentPolicy(actions = actions.toSet())

    @Test
    fun expandingEveryRow(): TestResult = agentTest(via, policy("waterfall.expandAll"), content = {
        val items = listOf(WaterfallItem("web", "web", 0.0, 1.0, children = listOf(WaterfallItem("dns", "dns", 0.0, 1.0))))
        Waterfall(items, Modifier.agentLabel("Timing")) {
            WaterfallRows(rowModifier = { ASKS.size(100.dp, 20.dp).named(via, it.item.label) }) { row ->
                WaterfallRowHeader { BasicText(row.label) }
            }
        }
    }) { asks("Timing", "expandAll") }

    @Test
    fun clearingFiles(): TestResult = agentTest(via, policy("file-input.clear"), content = {
        FileInput(Modifier.agentLabel("Attachments"), defaultValue = listOf(FileEntry("contract.pdf", 10))) {
            FileInputList { files ->
                files.forEachIndexed { i, f -> FileInputItem(f, i, ASKS.size(100.dp, 20.dp)) { BasicText(f.name) } }
            }
        }
    }) { asks("Attachments", "clear") }

    @Test
    fun clearingTokens(): TestResult = agentTest(via, policy("token-input.clear"), content = {
        TokenInput(Modifier.agentLabel("Message"), defaultValue = listOf(TokenInputItem.Chip(Token("mention", "u1", "Ada")))) {
            TokenInputEditor(
                Modifier.width(200.dp),
                renderText = { BasicText(it.text) },
                renderToken = { info -> TokenInputToken(ASKS) { BasicText("@${info.token.label}") } },
            )
        }
    }) { asks("Message", "clear") }

    @Test
    fun replacingTokens(): TestResult = agentTest(via, policy("token-input.setValue"), content = {
        TokenInput(Modifier.agentLabel("Message"), defaultValue = listOf(TokenInputItem.Chip(Token("mention", "u1", "Ada")))) {
            TokenInputEditor(
                Modifier.width(200.dp),
                renderText = { BasicText(it.text) },
                renderToken = { info -> TokenInputToken(ASKS) { BasicText("@${info.token.label}") } },
            )
        }
    }) { asks("Message", "setValue", "hello") }

    @Test
    fun pickingADay(): TestResult = agentTest(via, policy("calendar.setValue"), content = {
        Calendar(Modifier.agentLabel("Departure"), today = IsoDate(2026, 3, 10)) {
            CalendarGrid {
                Column {
                    CalendarWeeks { cell ->
                        val mark = if (cell.date == IsoDate(2026, 3, 20)) ASKS else Modifier
                        CalendarDay(cell.date, mark.size(20.dp)) { BasicText(it.label) }
                    }
                }
            }
        }
    }) { asks("Departure", "setValue", "2026-03-20") }

    @Test
    fun goingToAPageByItsNumber(): TestResult = agentTest(via, policy("pagination.setPage"), content = {
        Pagination(Modifier.agentLabel("Results"), pageCount = 3) {
            PaginationList {
                PaginationItem { PaginationLink(3, ASKS.size(20.dp)) { BasicText("3") } }
            }
        }
    }) { asks("Results", "setPage", "3") }

    @Test
    fun rating(): TestResult = agentTest(via, policy("rating.setValue"), content = {
        Rating(Modifier.agentLabel("Stars")) {
            RatingItem(4, ASKS.size(20.dp)) { BasicText("5") }
        }
    }) { asks("Stars", "setValue", "5") }

    @Test
    fun choosingAColor(): TestResult = agentTest(via, policy("color-picker.setValue"), content = {
        ColorPicker(Modifier.agentLabel("Brand")) {
            ColorPickerSwatches { ColorPickerSwatchItem("#ff0000", ASKS.size(20.dp)) { BasicText("red") } }
        }
    }) { asks("Brand", "setValue", "#ff0000") }

    @Test
    fun pickingADayOfAPicker(): TestResult = agentTest(via, policy("date-picker.setOpen", "date-picker.setValue"), content = {
        PopupHost {
            DatePicker(today = IsoDate(2026, 3, 10)) {
                DatePickerTrigger(Modifier.size(30.dp).agentLabel("Due")) { BasicText("Due") }
                DatePickerContent {
                    CalendarGrid {
                        CalendarWeeks { cell ->
                            val mark = if (cell.date == IsoDate(2026, 3, 20)) ASKS else Modifier
                            CalendarDay(cell.date, mark.size(20.dp)) { BasicText(it.label) }
                        }
                    }
                }
            }
        }
    }) {
        ok(runStep("Due", "setOpen", "true"))
        asks("Due", "setValue", "2026-03-20")
    }
}

class SemanticsUnnamedItemsApprovalTest : UnnamedItemsApprovalTest(Via.Semantics)

class RegistryUnnamedItemsApprovalTest : UnnamedItemsApprovalTest(Via.Registry)
