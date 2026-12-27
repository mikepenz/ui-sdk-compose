package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.core.list.ListOption
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class Rows {
    var deleted by mutableStateOf("-")
}

/** A list whose rows carry a menu each, as a task list does. */
@Composable
private fun RowList(rows: Rows) {
    val items = listOf(ListOption("a", "Alpha"), ListOption("b", "Beta"))
    val selection = rememberSelection(items.map { it.value })
    val list = rememberOptionList(items, selection = selection)
    LazyColumn(Modifier.height(300.dp).optionList(list), list.listState) {
        optionListItems(list) { option ->
            Row(Modifier.optionListItem(list, option.value)) {
                BasicText(option.label)
                Menu(onAction = { action, _ -> if (action == "delete") rows.deleted = option.value }) {
                    MenuTrigger(Modifier.semantics { contentDescription = "Actions for ${option.label}" }) { BasicText("...") }
                    MenuContent { Column { MenuItem("delete") { BasicText("Delete") } } }
                }
            }
        }
    }
}

class NestedControlsTest {
    @Test
    fun aMenuInsideAnOptionIsReachable(): TestResult {
        val rows = Rows()
        return agentTest(Via.Semantics, content = { RowList(rows) }) {
            val screen = snapshot()
            assertTrue("+2 controls in options: ui_query" in screen, screen)
            assertTrue("menu \"Actions for Beta\"" in query("{\"kind\":\"menu\"}"), query("{\"kind\":\"menu\"}"))
            // Part of a row's name means the row, not the menu inside it.
            ok(click("Beta"))
            assertTrue("*Beta" in snapshot(), snapshot())
            val opened = ok(step("Actions for Beta", "open"))
            assertTrue("menu \"Actions for Beta\" open" in opened, opened)
            val reply = ok(click("Actions for Beta > Delete"))
            assertEquals("b", rows.deleted, reply)
        }
    }
}
