package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.core.focus.GridCell
import com.mikepenz.uisdk.core.focus.rovingTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Callers must not have to memoize what they pass to the focus bindings: fresh lists, sets and lambdas allocated on every
 * recomposition are not changes and must not make the composition invalidate itself forever.
 */
@OptIn(ExperimentalTestApi::class)
class FreshInputsTest {
    @Composable
    private fun RovingItem(c: RovingFocusHandle<String>, key: String) {
        Box(Modifier.testTag(key).size(20.dp).rovingFocusItem(c, key))
    }

    @Test
    fun rovingFocusWithFreshListSetAndLambdasSettles() = runComposeUiTest {
        var compositions = 0
        lateinit var c: RovingFocusHandle<String>
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val disabledKeys = setOf("b")
            val unfocusable = setOf("d")
            c = rememberRovingFocus(
                keys = listOf("a", "b", "c", "d"),
                disabled = { it in disabledKeys },
                focusable = { it !in unfocusable },
                preferred = "a",
                move = { e, ctx -> if (ctx.items.isEmpty()) null else rovingTarget(ctx.items, ctx.from, e) },
                onMove = { },
                reveal = { },
            )
            Column(Modifier.rovingFocusGroup(c)) {
                listOf("a", "b", "c", "d").forEach { Box(Modifier.testTag(it).size(20.dp).rovingFocusItem(c, it)) }
            }
        }
        waitForIdle()
        assertTrue(compositions < 6, "recomposed $compositions times with identical inputs")
        runOnIdle {
            assertEquals("a", c.tabStop)
            assertTrue(c.isDisabled("b"))
        }
        onNodeWithTag("a").requestFocus().assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("b").assertIsFocused().assertIsNotEnabled()
        press(Key.DirectionDown)
        onNodeWithTag("c").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("c").assertIsFocused()
        assertTrue(compositions < 40, "recomposed $compositions times")
    }

    /** `Set<Cell>` of a type from another module is unstable for the compiler, so capturing lambdas are new on every pass. */
    @Test
    fun rovingFocusOverKeysOfAnUnstableTypeWithCapturingLambdasSettles() = runComposeUiTest {
        var compositions = 0
        lateinit var c: RovingFocusHandle<GridCell>
        val cells = (0 until 4).map { GridCell(0, it) }
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val disabledCells = setOf(GridCell(0, 1))
            val unfocusable = setOf(GridCell(0, 3))
            c = rememberRovingFocus(
                keys = cells.toList(),
                orientation = com.mikepenz.uisdk.core.focus.RovingOrientation.Horizontal,
                disabled = { it in disabledCells },
                focusable = { it !in unfocusable },
                preferred = GridCell(0, 0),
                move = { e, ctx -> if (ctx.items.isEmpty()) null else rovingTarget(ctx.items, ctx.from, e, com.mikepenz.uisdk.core.focus.RovingOrientation.Horizontal) },
            )
            Row(Modifier.rovingFocusGroup(c)) {
                cells.forEach { Box(Modifier.testTag("c${it.col}").size(20.dp).rovingFocusItem(c, it)) }
            }
        }
        waitForIdle()
        assertTrue(compositions < 6, "recomposed $compositions times with identical inputs")
        onNodeWithTag("c0").requestFocus().assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("c1").assertIsFocused().assertIsNotEnabled()
        press(Key.DirectionRight)
        onNodeWithTag("c2").assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("c2").assertIsFocused()
        assertTrue(compositions < 40, "recomposed $compositions times")
    }

    @Test
    fun rovingFocusKeepsTheLatestLambdasForKeyboardMoves() = runComposeUiTest {
        var compositions = 0
        var moved = ""
        var tick by mutableStateOf(0)
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val label = "t$tick"
            val c = rememberRovingFocus(listOf("a", "b", "c"), onMove = { moved = "$label:${it.key}" })
            Column(Modifier.rovingFocusGroup(c)) { listOf("a", "b", "c").forEach { RovingItem(c, it) } }
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        runOnIdle { assertEquals("t0:b", moved) }
        tick = 1
        waitForIdle()
        press(Key.DirectionDown)
        runOnIdle { assertEquals("t1:c", moved) }
    }

    @Test
    fun aGenuinelyChangedDisabledSetReachesItemsInSkippedChildren() = runComposeUiTest {
        var compositions = 0
        var disabledNow by mutableStateOf(setOf("b"))
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val snapshot = disabledNow
            val c = rememberRovingFocus(listOf("a", "b", "c"), disabled = { it in snapshot })
            Column(Modifier.rovingFocusGroup(c)) { listOf("a", "b", "c").forEach { RovingItem(c, it) } }
        }
        waitForIdle()
        onNodeWithTag("b").assertIsNotEnabled()
        onNodeWithTag("c").assertIsEnabled()
        disabledNow = setOf("c")
        waitForIdle()
        onNodeWithTag("b").assertIsEnabled()
        onNodeWithTag("c").assertIsNotEnabled()
        assertTrue(compositions < 20, "recomposed $compositions times")
    }

    @Test
    fun aGenuinelyChangedFocusablePredicateMovesTheTabStop() = runComposeUiTest {
        var compositions = 0
        var hidden by mutableStateOf(setOf<String>())
        lateinit var c: RovingFocusHandle<String>
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val gone = hidden
            c = rememberRovingFocus(listOf("a", "b", "c"), focusable = { it !in gone })
            Column(Modifier.rovingFocusGroup(c)) { listOf("a", "b", "c").forEach { RovingItem(c, it) } }
        }
        waitForIdle()
        runOnIdle { assertEquals("a", c.tabStop) }
        hidden = setOf("a")
        waitForIdle()
        runOnIdle { assertEquals("b", c.tabStop) }
        assertTrue(compositions < 20, "recomposed $compositions times")
    }

    @Composable
    private fun GridCellItem(c: GridFocusHandle, cell: GridCell) {
        Box(Modifier.testTag("r${cell.row}c${cell.col}").size(20.dp).gridFocusItem(c, cell))
    }

    @Test
    fun gridFocusWithFreshSetAndLambdasSettles() = runComposeUiTest {
        var compositions = 0
        lateinit var c: GridFocusHandle
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val disabledCells = setOf(GridCell(0, 1))
            c = rememberGridFocus(3, 3, disabled = { it in disabledCells }, onMove = { }, reveal = { })
            Column(Modifier.gridFocusGroup(c)) {
                for (r in 0 until 3) Row { for (col in 0 until 3) Box(Modifier.testTag("r${r}c$col").size(20.dp).gridFocusItem(c, GridCell(r, col))) }
            }
        }
        waitForIdle()
        assertTrue(compositions < 6, "recomposed $compositions times with identical inputs")
        onNodeWithTag("r0c0").requestFocus().assertIsFocused()
        press(Key.DirectionRight)
        onNodeWithTag("r0c2").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("r1c2").assertIsFocused()
        assertTrue(compositions < 40, "recomposed $compositions times")
    }

    @Test
    fun aGenuinelyChangedGridDisabledSetReachesItemsInSkippedChildren() = runComposeUiTest {
        var compositions = 0
        var off by mutableStateOf(setOf(GridCell(0, 1)))
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val snapshot = off
            val c = rememberGridFocus(2, 2, disabled = { it in snapshot })
            Column(Modifier.gridFocusGroup(c)) {
                for (r in 0 until 2) Row { for (col in 0 until 2) GridCellItem(c, GridCell(r, col)) }
            }
        }
        waitForIdle()
        onNodeWithTag("r0c1").assertIsNotEnabled()
        off = setOf(GridCell(1, 0))
        waitForIdle()
        onNodeWithTag("r0c1").assertIsEnabled()
        onNodeWithTag("r1c0").assertIsNotEnabled()
        assertTrue(compositions < 20, "recomposed $compositions times")
    }
}
