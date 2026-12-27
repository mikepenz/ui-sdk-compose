package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.selection.SelectionReason
import com.mikepenz.uisdk.core.selection.SelectionState
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SelectOnFocusTest {
    private val keys = listOf("a", "b", "c", "d")

    @Composable
    private fun Group(
        selection: SelectionState<String>,
        selectOnFocus: Boolean,
        disabled: Set<String> = emptySet(),
        loop: Boolean = false,
    ) {
        val c = rememberRovingFocus(keys, loop = loop, disabled = { it in disabled })
        Column(Modifier.rovingFocusGroup(c, selection, selectOnFocus = selectOnFocus)) {
            keys.forEach { Box(Modifier.testTag(it).size(20.dp).rovingFocusItem(c, it)) }
        }
    }

    @Test
    fun arrowKeysMoveFocusAndSelectTheFocusedItem() = runComposeUiTest {
        lateinit var s: SelectionState<String>
        setContent {
            s = rememberSelection(keys)
            Group(s, selectOnFocus = true)
        }
        onNodeWithTag("a").requestFocus()
        assertEquals(emptyList(), s.selected, "focus alone selects nothing")
        press(Key.DirectionDown)
        onNodeWithTag("b").assertIsFocused()
        assertEquals(listOf("b"), s.selected)
        press(Key.DirectionDown)
        assertEquals(listOf("c"), s.selected)
        press(Key.DirectionUp)
        onNodeWithTag("b").assertIsFocused()
        assertEquals(listOf("b"), s.selected)
    }

    @Test
    fun homeAndEndSelectToo() = runComposeUiTest {
        lateinit var s: SelectionState<String>
        setContent {
            s = rememberSelection(keys)
            Group(s, selectOnFocus = true)
        }
        onNodeWithTag("a").requestFocus()
        press(Key.MoveEnd)
        onNodeWithTag("d").assertIsFocused()
        assertEquals(listOf("d"), s.selected)
        press(Key.MoveHome)
        onNodeWithTag("a").assertIsFocused()
        assertEquals(listOf("a"), s.selected)
    }

    @Test
    fun reasonIsListNavigationAndSourceKeyboard() = runComposeUiTest {
        val seen = mutableListOf<Triple<List<String>, SelectionReason, ChangeSource>>()
        setContent {
            val s = rememberSelection(keys, onValueChange = { v, d -> seen += Triple(v, d.reason, d.source) })
            Group(s, selectOnFocus = true)
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        assertEquals(listOf(Triple(listOf("b"), SelectionReason.ListNavigation, ChangeSource.Keyboard)), seen)
    }

    @Test
    fun disabledItemsAreSkippedByArrowsHomeAndEnd() = runComposeUiTest {
        lateinit var s: SelectionState<String>
        setContent {
            s = rememberSelection(keys, selectable = { it != "b" && it != "d" })
            Group(s, selectOnFocus = true, disabled = setOf("b", "d"))
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("c").assertIsFocused()
        assertEquals(listOf("c"), s.selected)
        press(Key.DirectionDown)
        onNodeWithTag("c").assertIsFocused()
        press(Key.MoveEnd)
        onNodeWithTag("c").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("a").assertIsFocused()
        assertEquals(listOf("a"), s.selected)
    }

    @Test
    fun unselectableItemsAreSkippedEvenIfNotFlaggedDisabled() = runComposeUiTest {
        lateinit var s: SelectionState<String>
        setContent {
            s = rememberSelection(keys, selectable = { it != "b" })
            Group(s, selectOnFocus = true)
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("c").assertIsFocused()
        assertEquals(listOf("c"), s.selected)
    }

    @Test
    fun loopWrapsAndSelects() = runComposeUiTest {
        lateinit var s: SelectionState<String>
        setContent {
            s = rememberSelection(keys)
            Group(s, selectOnFocus = true, loop = true)
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionUp)
        onNodeWithTag("d").assertIsFocused()
        assertEquals(listOf("d"), s.selected)
        press(Key.DirectionDown)
        assertEquals(listOf("a"), s.selected)
    }

    @Test
    fun noWrapAtTheEndKeepsSelectionAndFocus() = runComposeUiTest {
        lateinit var s: SelectionState<String>
        setContent {
            s = rememberSelection(keys, defaultValue = listOf("a"))
            Group(s, selectOnFocus = true)
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionUp)
        onNodeWithTag("a").assertIsFocused()
        assertEquals(listOf("a"), s.selected)
    }

    @Test
    fun withoutTheFlagSelectionStaysIndependentOfFocus() = runComposeUiTest {
        lateinit var s: SelectionState<String>
        setContent {
            s = rememberSelection(keys)
            Group(s, selectOnFocus = false)
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("b").assertIsFocused()
        assertEquals(emptyList(), s.selected)
    }

    @Test
    fun tabbingIntoTheGroupDoesNotSelect() = runComposeUiTest {
        lateinit var s: SelectionState<String>
        setContent {
            s = rememberSelection(keys)
            Column {
                Box(Modifier.testTag("before").size(20.dp).focusable())
                Group(s, selectOnFocus = true)
            }
        }
        onNodeWithTag("before").requestFocus()
        press(Key.Tab)
        onNodeWithTag("a").assertIsFocused()
        assertEquals(emptyList(), s.selected)
    }

    @Test
    fun controlledOwnerThatCancelsKeepsFocusInPlace() = runComposeUiTest {
        var value by mutableStateOf(listOf("a"))
        var allow = false
        lateinit var s: SelectionState<String>
        setContent {
            s = rememberSelection(keys, value = value, onValueChange = { v, d -> if (allow) value = v else d.cancel() })
            Group(s, selectOnFocus = true)
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("a").assertIsFocused()
        assertEquals(listOf("a"), s.selected)
        allow = true
        press(Key.DirectionDown)
        onNodeWithTag("b").assertIsFocused()
        assertEquals(listOf("b"), value)
    }

    @Test
    fun uncontrolledCancelAlsoKeepsFocus() = runComposeUiTest {
        lateinit var s: SelectionState<String>
        setContent {
            s = rememberSelection(keys, defaultValue = listOf("a"), onValueChange = { _, d -> d.cancel() })
            Group(s, selectOnFocus = true)
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        onNodeWithTag("a").assertIsFocused()
        assertEquals(listOf("a"), s.selected)
    }

    @Test
    fun shiftArrowStillExtendsARangeInMultipleMode() = runComposeUiTest {
        lateinit var s: SelectionState<String>
        setContent {
            s = rememberSelection(keys, multiple = true)
            Group(s, selectOnFocus = true)
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        assertEquals(listOf("b"), s.selected)
        press(Key.DirectionDown, shift = true)
        onNodeWithTag("c").assertIsFocused()
        assertEquals(listOf("b", "c"), s.selected)
    }

    @Test
    fun horizontalRadioGroupFollowsLeftAndRight() = runComposeUiTest {
        lateinit var s: SelectionState<String>
        setContent {
            s = rememberSelection(keys)
            val c = rememberRovingFocus(keys, orientation = RovingOrientation.Horizontal)
            Row(Modifier.rovingFocusGroup(c, s, selectOnFocus = true)) {
                keys.forEach { Box(Modifier.testTag(it).size(20.dp).rovingFocusItem(c, it)) }
            }
        }
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionRight)
        assertEquals(listOf("b"), s.selected)
        press(Key.DirectionLeft)
        assertEquals(listOf("a"), s.selected)
    }
}
