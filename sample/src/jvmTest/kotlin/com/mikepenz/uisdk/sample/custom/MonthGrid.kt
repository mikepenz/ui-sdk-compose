package com.mikepenz.uisdk.sample.custom

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.primitive.PartFocus
import com.mikepenz.uisdk.components.primitive.PartKeys
import com.mikepenz.uisdk.components.primitive.PartPress
import com.mikepenz.uisdk.components.primitive.PrimitiveBuilder
import com.mikepenz.uisdk.components.primitive.UiPrimitive
import com.mikepenz.uisdk.components.primitive.uiPart
import com.mikepenz.uisdk.components.primitive.uiPartDeclared
import com.mikepenz.uisdk.compose.focus.gridFocusGroup
import com.mikepenz.uisdk.compose.focus.gridFocusItem
import com.mikepenz.uisdk.compose.focus.rememberGridFocus
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.focus.GridCell
import com.mikepenz.uisdk.core.focus.NavKey
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

// A consumer's own calendar: the grid behavior gives the days one Tab stop and the arrows, and its `onEdge` turns the
// month where a move would leave it.

object MonthGridParts {
    private val builder = PrimitiveBuilder("month-grid")
    val root = builder.part(role = UiRole.Group, labelRequired = true)
    val heading = builder.part("heading", agent = AgentPartRole.Label)

    /** The two header buttons, each a Tab stop. */
    val turn = builder.part(
        "turn", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press, repeated = true, labelRequired = true,
    )
    val grid = builder.part(
        "grid",
        keys = PartKeys.Handled(
            setOf(
                NavKey.ArrowUp, NavKey.ArrowDown, NavKey.ArrowLeft, NavKey.ArrowRight,
                NavKey.PageUp, NavKey.PageDown, NavKey.Home, NavKey.End,
            ),
        ),
    )
    val day = builder.part(
        "day", role = UiRole.Button, focus = PartFocus.Roving, press = PartPress.Press, repeated = true, labelRequired = true,
    )
    val definition = builder.build()
}

private const val COLUMNS = 7

/** The column of the first day, in a week that starts on Monday. */
private val YearMonth.firstColumn: Int get() = atDay(1).dayOfWeek.value - 1

private val YearMonth.title: String get() = "${month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} $year"

private fun YearMonth.cell(day: Int): GridCell = (firstColumn + day - 1).let { GridCell(it / COLUMNS, it % COLUMNS) }

private fun YearMonth.day(cell: GridCell): Int? =
    (cell.row * COLUMNS + cell.col - firstColumn + 1).takeIf { it in 1..lengthOfMonth() }

@Composable
fun MonthGrid(label: String, start: YearMonth, modifier: Modifier = Modifier, onSelect: (String) -> Unit = {}) {
    UiPrimitive(MonthGridParts.definition) {
        var month by remember { mutableStateOf(start) }
        var selected by remember { mutableStateOf(start.atDay(11)) }
        // The day to focus once the month turned to is composed.
        var arriving by remember { mutableStateOf<Int?>(null) }
        val presses = remember { mutableMapOf<String, Int>() }
        val rows = (month.firstColumn + month.lengthOfMonth() + COLUMNS - 1) / COLUMNS

        val grid = rememberGridFocus(
            rows = rows,
            cols = COLUMNS,
            disabled = { month.day(it) == null },
            initial = month.cell(selected.dayOfMonth),
            onEdge = { from, key ->
                val back = key == NavKey.ArrowLeft || key == NavKey.ArrowUp || key == NavKey.PageUp
                val day = month.day(from) ?: 1
                month = month.plusMonths(if (back) -1 else 1)
                arriving = when (key) {
                    NavKey.ArrowLeft -> month.lengthOfMonth()
                    NavKey.ArrowRight -> 1
                    NavKey.ArrowUp -> month.lengthOfMonth() - COLUMNS + day.coerceAtMost(COLUMNS)
                    NavKey.ArrowDown -> (day % COLUMNS).coerceAtLeast(1)
                    else -> day.coerceAtMost(month.lengthOfMonth())
                }
            },
        )
        LaunchedEffect(month, arriving) {
            arriving?.let {
                val _ = grid.focus(month.cell(it))
                arriving = null
            }
        }

        Column(modifier.uiPart(MonthGridParts.root, label = label)) {
            Row {
                for ((by, name) in listOf(-1L to "Previous month", 1L to "Next month")) {
                    Box(
                        Modifier.uiPart(
                            MonthGridParts.turn,
                            key = by,
                            label = name,
                            onPress = { month = month.plusMonths(by) },
                        ).size(24.dp),
                    )
                }
                Box(Modifier.uiPart(MonthGridParts.heading)) { BasicText(month.title) }
            }
            Column(Modifier.gridFocusGroup(grid).uiPartDeclared(MonthGridParts.grid)) {
                for (row in 0 until rows) {
                    Row {
                        for (column in 0 until COLUMNS) {
                            val cell = GridCell(row, column)
                            val day = month.day(cell)
                            if (day == null) {
                                Box(Modifier.size(24.dp))
                                continue
                            }
                            // Read now: the lambdas below may run while the next month is being composed.
                            val at = month.atDay(day)
                            val date = "$day ${month.title}"
                            key(date) {
                                Box(
                                    Modifier
                                        .press(focusable = false) {
                                            presses[date] = (presses[date] ?: 0) + 1
                                            selected = at
                                            onSelect(date)
                                        }
                                        .gridFocusItem(grid, cell)
                                        .uiRole(UiRole.Button)
                                        .semantics { this.selected = selected == at }
                                        .uiPartDeclared(MonthGridParts.day, key = date, label = date, pressCount = { presses[date] ?: 0 })
                                        .size(24.dp),
                                ) { BasicText("$day") }
                            }
                        }
                    }
                }
            }
        }
    }
}
