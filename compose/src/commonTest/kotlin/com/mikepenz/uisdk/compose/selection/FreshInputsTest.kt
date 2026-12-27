package com.mikepenz.uisdk.compose.selection

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.focus.GridCell
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Callers must not have to memoize the keys, value lists or predicates they pass to `rememberSelection`. */
@OptIn(ExperimentalTestApi::class)
class FreshInputsTest {
    @Test
    fun controlledSelectionWithFreshKeysValueAndPredicateSettles() = runComposeUiTest {
        var compositions = 0
        var selected by mutableStateOf(listOf("b"))
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val locked = setOf("c")
            val keys = listOf("a", "b", "c", "d")
            val state = rememberSelection(
                keys = keys.toList(),
                multiple = true,
                selectable = { it !in locked },
                value = selected.toList(),
                onValueChange = { next, _ -> selected = next },
            )
            Column {
                keys.forEach { k -> Box(Modifier.testTag(k).size(20.dp).selectableItem(state, k, onPress = { })) }
            }
        }
        waitForIdle()
        assertTrue(compositions < 6, "recomposed $compositions times with identical inputs")
        onNodeWithTag("b").assertIsSelected()
        onNodeWithTag("a").performMouseInput { click() }
        runOnIdle { assertEquals(listOf("a"), selected) }
        onNodeWithTag("c").performMouseInput { click() }
        runOnIdle { assertEquals(listOf("a"), selected, "the freshly allocated predicate still locks c") }
        onNodeWithTag("a").assertIsSelected()
        onNodeWithTag("b").assertIsNotSelected()
        assertTrue(compositions < 30, "recomposed $compositions times")
    }

    /** `Set<Cell>` of a type from another module is unstable for the compiler, so capturing lambdas are new on every pass. */
    @Test
    fun selectionOverKeysOfAnUnstableTypeWithCapturingLambdasSettles() = runComposeUiTest {
        var compositions = 0
        var selected by mutableStateOf(listOf(GridCell(0, 1)))
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val locked = setOf(GridCell(0, 2))
            val keys = (0 until 4).map { GridCell(0, it) }
            val state = rememberSelection(
                keys = keys.toList(),
                multiple = true,
                selectable = { it !in locked },
                value = selected.toList(),
                onValueChange = { next, _ -> selected = next },
            )
            Column { keys.forEach { k -> Box(Modifier.testTag("c${k.col}").size(20.dp).selectableItem(state, k)) } }
        }
        waitForIdle()
        assertTrue(compositions < 6, "recomposed $compositions times with identical inputs")
        onNodeWithTag("c1").assertIsSelected()
        onNodeWithTag("c0").performMouseInput { click() }
        runOnIdle { assertEquals(listOf(GridCell(0, 0)), selected) }
        onNodeWithTag("c2").performMouseInput { click() }
        runOnIdle { assertEquals(listOf(GridCell(0, 0)), selected, "the freshly allocated predicate still locks c2") }
        assertTrue(compositions < 30, "recomposed $compositions times")
    }

    @Test
    fun uncontrolledSelectionWithFreshInputsSettles() = runComposeUiTest {
        var compositions = 0
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val keys = listOf("a", "b", "c")
            val state = rememberSelection(keys = listOf("a", "b", "c"), defaultValue = listOf("a"), selectable = { it in keys })
            Column { keys.forEach { k -> Box(Modifier.testTag(k).size(20.dp).selectableItem(state, k)) } }
        }
        waitForIdle()
        assertTrue(compositions < 6, "recomposed $compositions times")
        onNodeWithTag("a").assertIsSelected()
        onNodeWithTag("b").performMouseInput { click() }
        onNodeWithTag("b").assertIsSelected()
        onNodeWithTag("a").assertIsNotSelected()
        assertTrue(compositions < 30, "recomposed $compositions times")
    }

    @Test
    fun theSetOverloadWithAFreshSetSettles() = runComposeUiTest {
        var compositions = 0
        var selected by mutableStateOf(setOf("a"))
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val keys = listOf("a", "b")
            val state = rememberSelection(keys = keys.toList(), value = selected.toList(), multiple = true, onValueChange = { next, _ -> selected = next.toSet() })
            Column { keys.forEach { k -> Box(Modifier.testTag(k).size(20.dp).selectableItem(state, k)) } }
        }
        waitForIdle()
        assertTrue(compositions < 6, "recomposed $compositions times")
        onNodeWithTag("b").performMouseInput { click() }
        runOnIdle { assertEquals(setOf("b"), selected) }
        assertTrue(compositions < 30, "recomposed $compositions times")
    }
}
