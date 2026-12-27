package com.mikepenz.uisdk.compose.selection

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.focus.rememberGridFocus
import com.mikepenz.uisdk.core.focus.GridCell
import com.mikepenz.uisdk.core.selection.CellRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class CellRangeTest {
    private val changes = mutableListOf<CellRange?>()
    private val said = mutableListOf<String>()
    private lateinit var binding: CellRangeHandle

    private fun androidx.compose.ui.test.ComposeUiTest.scene() = setContent {
        val grid = rememberGridFocus(rows = 3, cols = 3)
        binding = rememberCellRange(grid, onValueChange = { range, _ -> changes += range }, announce = { said += it })
        Column(Modifier.cellRangeGroup(binding)) {
            for (r in 0 until 3) {
                key(r) {
                    Row {
                        for (c in 0 until 3) Box(Modifier.testTag("$r$c").size(40.dp).cellRangeItem(binding, GridCell(r, c)))
                    }
                }
            }
        }
    }

    private fun bounds() = binding.bounds?.let { "${it.top}${it.left}-${it.bottom}${it.right}" }

    @Test
    fun shiftArrowsGrowTheBlockAndAPlainArrowDropsIt() = runComposeUiTest {
        scene()
        onNodeWithTag("00").requestFocus()
        onNodeWithTag("00").performKeyInput {
            withKeyDown(Key.ShiftLeft) {
                pressKey(Key.DirectionRight)
                pressKey(Key.DirectionDown)
            }
        }
        runOnIdle {
            assertEquals("00-11", bounds())
            assertEquals(true, said.isNotEmpty())
        }
        onNodeWithTag("11").assertIsSelected()
        onNodeWithTag("00").assertIsFocused()
        onNodeWithTag("00").performKeyInput { pressKey(Key.DirectionRight) }
        runOnIdle { assertNull(binding.range) }
        onNodeWithTag("01").assertIsFocused()
    }

    @Test
    fun aMouseDragAndAShiftClickSelectBlocks() = runComposeUiTest {
        scene()
        onNodeWithTag("00").performMouseInput {
            press()
            moveBy(Offset(80f, 40f))
            release()
        }
        runOnIdle { assertEquals("00-12", bounds()) }
        onNodeWithTag("00").performMouseInput { click() }
        runOnIdle { assertNull(binding.range) }
        onNodeWithTag("22").performKeyInput { keyDown(Key.ShiftLeft) }
        onNodeWithTag("22").performMouseInput { click() }
        // The press dropped focus, and Android forgets a modifier only on a key up with focus inside: later tests inherit Shift.
        onNodeWithTag("00").requestFocus()
        onNodeWithTag("00").performKeyInput { keyUp(Key.ShiftLeft) }
        runOnIdle {
            assertEquals("00-22", bounds())
            assertEquals(CellRange(GridCell(0, 0), GridCell(2, 2)), changes.last())
        }
    }
}
