package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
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
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.list.ListSeparator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Callers must not have to memoize the items they pass to `rememberOptionList`: a fresh equal list is not a change. */
@OptIn(ExperimentalTestApi::class)
class OptionListFreshItemsTest {
    @Test
    fun aFreshlyAllocatedEqualItemsListDoesNotLoopRecomposition() = runComposeUiTest {
        var compositions = 0
        lateinit var c: OptionListHandle<String>
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            c = rememberOptionList(listOf(ListOption("a"), ListOption("b", disabled = true), ListOption("c")))
            Column(Modifier.optionList(c)) {
                c.options().forEach { o -> Box(Modifier.testTag(o.value).size(20.dp).optionListItem(c, o.value)) }
            }
        }
        waitForIdle()
        assertTrue(compositions < 5, "recomposed $compositions times with identical items")
        onNodeWithTag("a").requestFocus().assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("c").assertIsFocused()
        assertTrue(compositions < 20, "recomposed $compositions times")
    }

    @Test
    fun freshItemsWithSelectionAndFilterAlsoSettle() = runComposeUiTest {
        var compositions = 0
        lateinit var c: OptionListHandle<String>
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val selection = rememberSelection(keys = listOf("a", "b", "c").map { it })
            c = rememberOptionList(
                listOf(ListOption("a"), ListOption("b"), ListOption("c")),
                query = "",
                selection = selection,
                selectionFollowsFocus = true,
            )
            Column(Modifier.optionList(c)) {
                c.options().forEach { o -> Box(Modifier.testTag(o.value).size(20.dp).optionListItem(c, o.value)) }
            }
        }
        waitForIdle()
        assertTrue(compositions < 5, "recomposed $compositions times")
        onNodeWithTag("a").requestFocus()
        press(Key.DirectionDown)
        runOnIdle { assertEquals("b", c.highlighted) }
        assertTrue(compositions < 30, "recomposed $compositions times")
    }

    @Test
    fun groupsSeparatorsAndRealChangesStillUpdate() = runComposeUiTest {
        var compositions = 0
        var extra by mutableStateOf(false)
        lateinit var c: OptionListHandle<String>
        setContent {
            SideEffect { check(++compositions < 200) { "recomposition loop" } }
            val entries: List<ListEntry<String>> = buildList {
                add(ListGroup("g", listOf(ListOption("a"), ListOption("b", disabled = true))))
                add(ListSeparator)
                add(ListOption("c", keywords = listOf("see")))
                if (extra) add(ListOption("d"))
            }
            c = rememberOptionList(entries)
            Column(Modifier.optionList(c)) {
                c.options().forEach { o -> Box(Modifier.testTag(o.value).size(20.dp).optionListItem(c, o.value)) }
            }
        }
        waitForIdle()
        assertEquals(listOf("a", "b", "c"), c.options().map { it.value })
        extra = true
        waitForIdle()
        assertEquals(listOf("a", "b", "c", "d"), c.options().map { it.value }, "a genuinely different list is picked up")
        onNodeWithTag("d").assertExists()
        assertTrue(compositions < 20, "recomposed $compositions times")
    }
}
