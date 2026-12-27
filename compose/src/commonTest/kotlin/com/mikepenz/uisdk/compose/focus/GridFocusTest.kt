package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.core.focus.GridCell
import com.mikepenz.uisdk.core.focus.GridMove
import com.mikepenz.uisdk.core.focus.GridMoveReason
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class GridFocusTest {
    private fun tag(r: Int, c: Int) = "r${r}c$c"

    @androidx.compose.runtime.Composable
    private fun Grid(controller: GridFocusHandle, rows: Int, cols: Int) {
        Column(Modifier.gridFocusGroup(controller)) {
            for (r in 0 until rows) {
                Row {
                    for (c in 0 until cols) Box(Modifier.testTag(tag(r, c)).size(20.dp).gridFocusItem(controller, GridCell(r, c)))
                }
            }
        }
    }

    @Test
    fun keysThatCannotMoveReportTheEdge() = runComposeUiTest {
        val edges = mutableListOf<String>()
        lateinit var grid: GridFocusHandle
        setContent {
            grid = rememberGridFocus(
                3,
                3,
                disabled = { it == GridCell(0, 2) },
                onEdge = { from, key -> edges += "${from.row},${from.col} ${key.name}" },
            )
            Grid(grid, 3, 3)
        }
        onNodeWithTag("r0c0").requestFocus()
        press(Key.DirectionUp)
        press(Key.DirectionLeft)
        press(Key.PageUp)
        press(Key.MoveHome)
        press(Key.DirectionRight)
        // Only a disabled cell lies further right.
        press(Key.DirectionRight)
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        press(Key.PageDown)
        assertEquals(
            listOf("0,0 ArrowUp", "0,0 ArrowLeft", "0,0 PageUp", "0,1 ArrowRight", "2,1 ArrowDown", "2,1 PageDown"),
            edges,
        )
        onNodeWithTag("r2c1").assertIsFocused()
    }

    @Test
    fun theEdgeCanMoveTheFocusItself() = runComposeUiTest {
        lateinit var grid: GridFocusHandle
        setContent {
            // Wraps to the other end of the row.
            grid = rememberGridFocus(1, 3, onEdge = { from, _ -> grid.focus(GridCell(from.row, 2 - from.col)) })
            Grid(grid, 1, 3)
        }
        onNodeWithTag("r0c0").requestFocus()
        press(Key.DirectionLeft)
        waitForIdle()
        onNodeWithTag("r0c2").assertIsFocused()
        press(Key.DirectionRight)
        waitForIdle()
        onNodeWithTag("r0c0").assertIsFocused()
    }

    @Test
    fun arrowsMoveByRowAndColumn() = runComposeUiTest {
        setContent { Grid(rememberGridFocus(3, 3), 3, 3) }
        onNodeWithTag("r0c0").requestFocus().assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("r0c1").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("r1c1").assertIsFocused()
        press(Key.DirectionLeft)
        onNodeWithTag("r1c0").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("r0c0").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("r0c0").assertIsFocused()
    }

    @Test
    fun homeEndAndControlHomeEnd() = runComposeUiTest {
        setContent { Grid(rememberGridFocus(3, 4), 3, 4) }
        onNodeWithTag("r0c0").requestFocus()
        press(Key.DirectionDown)
        press(Key.MoveEnd)
        onNodeWithTag("r1c3").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("r1c0").assertIsFocused()
        press(Key.MoveEnd, ctrl = true)
        onNodeWithTag("r2c3").assertIsFocused()
        press(Key.MoveHome, ctrl = true)
        onNodeWithTag("r0c0").assertIsFocused()
    }

    @Test
    fun pageKeysMoveByPageSize() = runComposeUiTest {
        setContent { Grid(rememberGridFocus(6, 1, pageSize = 2), 6, 1) }
        onNodeWithTag("r0c0").requestFocus()
        press(Key.PageDown)
        onNodeWithTag("r2c0").assertIsFocused()
        press(Key.PageDown)
        press(Key.PageDown)
        onNodeWithTag("r5c0").assertIsFocused()
        press(Key.PageUp)
        onNodeWithTag("r3c0").assertIsFocused()
    }

    @Test
    fun disabledCellsAreSkippedAndExposedAsDisabled() = runComposeUiTest {
        setContent { Grid(rememberGridFocus(1, 3, disabled = { it.col == 1 }), 1, 3) }
        onNodeWithTag("r0c1").assertIsNotEnabled()
        onNodeWithTag("r0c0").requestFocus()
        press(Key.DirectionRight)
        onNodeWithTag("r0c2").assertIsFocused()
    }

    @Test
    fun gridIsOneTabStopAndRemembersTheActiveCell() = runComposeUiTest {
        setContent {
            val g = rememberGridFocus(2, 2)
            Column {
                Grid(g, 2, 2)
                Box(Modifier.testTag("after").size(20.dp).focusable())
            }
        }
        onNodeWithTag("r0c0").requestFocus()
        press(Key.DirectionDown)
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("r1c0").assertIsFocused()
    }

    @Test
    fun clickingACellActivatesItAndReportsTheMove() = runComposeUiTest {
        val moves = mutableListOf<GridMove>()
        setContent { Grid(rememberGridFocus(3, 3, onMove = { moves += it }), 3, 3) }
        onNodeWithTag("r2c1").performMouseInput { click() }
        onNodeWithTag("r2c1").assertIsFocused()
        assertEquals(GridCell(2, 1), moves.last().cell)
        assertEquals(GridMoveReason.ItemPress, moves.last().reason)
        press(Key.DirectionUp, shift = true)
        assertEquals(GridMoveReason.ListNavigation, moves.last().reason)
        assertEquals(true, moves.last().shift)
        assertEquals(GridCell(1, 1), moves.last().cell)
    }

    @Test
    fun virtualizedRowsAreRevealedBeforeFocus() = runComposeUiTest {
        val rows = 80
        setContent {
            val list = rememberLazyListState()
            val g = rememberGridFocus(rows, 2, reveal = { list.scrollToItem(it.row) })
            LazyColumn(Modifier.height(100.dp).gridFocusGroup(g), state = list) {
                items((0 until rows).toList(), key = { it }) { r ->
                    Row(Modifier.fillMaxWidth().height(20.dp)) {
                        for (c in 0 until 2) Box(Modifier.testTag(tag(r, c)).size(20.dp).gridFocusItem(g, GridCell(r, c)))
                    }
                }
            }
        }
        onNodeWithTag("r0c0").requestFocus()
        press(Key.MoveEnd, ctrl = true)
        onNodeWithTag("r79c1").assertIsFocused()
        press(Key.MoveHome, ctrl = true)
        onNodeWithTag("r0c0").assertIsFocused()
        press(Key.PageDown)
        onNodeWithTag("r10c0").assertIsFocused()
    }

    @Test
    fun focusingADisabledOrOutOfRangeCellIsRefused() = runComposeUiTest {
        lateinit var g: GridFocusHandle
        setContent {
            g = rememberGridFocus(2, 2, disabled = { it == GridCell(1, 1) })
            Grid(g, 2, 2)
        }
        runOnIdle {
            assertEquals(false, g.focus(GridCell(1, 1)))
            assertEquals(false, g.focus(GridCell(5, 5)))
            assertEquals(true, g.focus(GridCell(0, 1)))
        }
        waitForIdle()
        onNodeWithTag("r0c1").assertIsFocused()
    }
}
