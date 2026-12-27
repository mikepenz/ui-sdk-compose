package com.mikepenz.uisdk.compose.list

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.nav.press
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListFocus
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.list.ListSeparator
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class OptionListTest {
    private val fruit: List<ListEntry<String>> = listOf(
        ListOption("apple"),
        ListOption("banana", disabled = true),
        ListOption("cherry"),
        ListOption("date"),
    )

    private val highlightedOption = SemanticsMatcher.expectValue(OptionListSemantics.Highlighted, true)

    @Composable
    private fun Options(c: OptionListHandle<String>) {
        Column(Modifier.optionList(c)) {
            c.options().forEach { o -> Box(Modifier.testTag(o.value).size(20.dp).optionListItem(c, o.value)) }
        }
    }

    @Test
    fun arrowKeysMoveHighlightAndRealFocusSkippingDisabledOptions() = runComposeUiTest {
        lateinit var c: OptionListHandle<String>
        setContent {
            c = rememberOptionList(fruit)
            Options(c)
        }
        onNodeWithTag("apple").requestFocus().assertIsFocused()
        runOnIdle { assertEquals("apple", c.highlighted, "focus entering an option highlights it") }
        press(Key.DirectionDown)
        onNodeWithTag("cherry").assertIsFocused().assert(highlightedOption)
        press(Key.DirectionDown)
        onNodeWithTag("date").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("cherry").assertIsFocused()
        runOnIdle { assertEquals("cherry", c.highlighted) }
    }

    @Test
    fun loopWrapsAndNoLoopStops() = runComposeUiTest {
        setContent {
            val c = rememberOptionList(fruit, loop = true)
            Options(c)
        }
        onNodeWithTag("apple").requestFocus()
        press(Key.DirectionUp)
        onNodeWithTag("date").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("apple").assertIsFocused()
    }

    @Test
    fun withoutLoopTheHighlightStopsAtTheEnds() = runComposeUiTest {
        setContent {
            val c = rememberOptionList(fruit, loop = false)
            Options(c)
        }
        onNodeWithTag("apple").requestFocus()
        press(Key.DirectionUp)
        onNodeWithTag("apple").assertIsFocused()
        press(Key.MoveEnd)
        onNodeWithTag("date").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("date").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("apple").assertIsFocused()
    }

    @Test
    fun disabledOptionsAreExposedAsDisabledAndIgnorePresses() = runComposeUiTest {
        var sel: List<String> = emptyList()
        lateinit var c: OptionListHandle<String>
        setContent {
            val s = rememberSelection(fruit.filterIsInstance<ListOption<String>>().map { it.value }, selectable = { it != "banana" }, onValueChange = { v, _ -> sel = v })
            c = rememberOptionList(fruit, selection = s)
            Options(c)
        }
        onNodeWithTag("banana").assertIsNotEnabled()
        onNodeWithTag("banana").performMouseInput { click() }
        runOnIdle { assertEquals(null, c.highlighted) }
        assertEquals(emptyList(), sel)
    }

    @Test
    fun enterChoosesTheHighlightedOptionAndRunsOnAction() = runComposeUiTest {
        var sel: List<String> = emptyList()
        val acted = mutableListOf<String>()
        setContent {
            val s = rememberSelection(listOf("apple", "banana", "cherry", "date"), onValueChange = { v, _ -> sel = v })
            Options(rememberOptionList(fruit, selection = s, onAction = { acted += it }))
        }
        onNodeWithTag("apple").requestFocus()
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals(listOf("cherry"), sel)
        assertEquals(listOf("cherry"), acted)
        onNodeWithTag("cherry").assertIsSelected()
    }

    @Test
    fun spaceTogglesAndSelectAllAndEscapeWorkInMultipleMode() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent {
            val s = rememberSelection(listOf("apple", "banana", "cherry", "date"), multiple = true, selectable = { it != "banana" }, onValueChange = { v, _ -> sel = v })
            Options(rememberOptionList(fruit, selection = s))
        }
        onNodeWithTag("apple").requestFocus()
        press(Key.Spacebar)
        press(Key.DirectionDown)
        press(Key.Spacebar)
        assertEquals(listOf("apple", "cherry"), sel)
        press(Key.A, ctrl = true)
        assertEquals(setOf("apple", "cherry", "date"), sel.toSet())
        press(Key.Escape)
        assertEquals(emptyList(), sel)
    }

    @Test
    fun selectionFollowsFocusInSingleMode() = runComposeUiTest {
        var single: List<String> = emptyList()
        setContent {
            val one = rememberSelection(listOf("apple", "banana", "cherry", "date"), onValueChange = { v, _ -> single = v })
            Options(rememberOptionList(fruit, selection = one, selectionFollowsFocus = true))
        }
        onNodeWithTag("apple").requestFocus()
        press(Key.DirectionDown)
        assertEquals(listOf("cherry"), single)
        press(Key.DirectionDown)
        assertEquals(listOf("date"), single)
        press(Key.DirectionDown, shift = true)
        assertEquals(listOf("apple"), single, "Shift does not extend a single selection")
    }

    @Test
    fun shiftArrowExtendsTheRangeWhenSelectionFollowsFocus() = runComposeUiTest {
        var sel: List<String> = emptyList()
        setContent {
            val s = rememberSelection(listOf("apple", "banana", "cherry", "date"), multiple = true, selectable = { it != "banana" }, onValueChange = { v, _ -> sel = v })
            Options(rememberOptionList(fruit, selection = s, selectionFollowsFocus = true))
        }
        onNodeWithTag("apple").requestFocus()
        press(Key.DirectionDown)
        assertEquals(listOf("cherry"), sel)
        press(Key.DirectionDown, shift = true)
        assertEquals(listOf("cherry", "date"), sel)
    }

    @Test
    fun clickHighlightsFocusesAndSelects() = runComposeUiTest {
        var sel: List<String> = emptyList()
        lateinit var c: OptionListHandle<String>
        setContent {
            val s = rememberSelection(listOf("apple", "banana", "cherry", "date"), onValueChange = { v, _ -> sel = v })
            c = rememberOptionList(fruit, selection = s)
            Options(c)
        }
        onNodeWithTag("date").performMouseInput { click() }
        onNodeWithTag("date").assertIsFocused().assertIsSelected()
        assertEquals(listOf("date"), sel)
        runOnIdle { assertEquals("date", c.highlighted) }
        press(Key.DirectionUp)
        onNodeWithTag("cherry").assertIsFocused()
    }

    @Test
    fun clickWithoutSelectionOnlyHighlights() = runComposeUiTest {
        lateinit var c: OptionListHandle<String>
        setContent {
            c = rememberOptionList(fruit)
            Options(c)
        }
        onNodeWithTag("cherry").performMouseInput { click() }
        onNodeWithTag("cherry").assertIsFocused()
        runOnIdle { assertEquals("cherry", c.highlighted) }
    }

    @Test
    fun theQueryFiltersOptionsAndMoveToFirstHighlightsTheBestMatch() = runComposeUiTest {
        var query by mutableStateOf("")
        lateinit var c: OptionListHandle<String>
        setContent {
            c = rememberOptionList(fruit, query = query)
            Options(c)
        }
        onNodeWithTag("cherry").assertExists()
        query = "e"
        waitForIdle()
        onNodeWithTag("banana").assertDoesNotExist()
        onNodeWithTag("apple").assertExists()
        runOnIdle {
            c.moveToFirst()
            assertEquals("apple", c.highlighted)
            assertEquals(3, c.count)
        }
        query = "zzz"
        waitForIdle()
        runOnIdle {
            c.moveToFirst()
            assertEquals(null, c.highlighted)
            assertEquals(0, c.count)
        }
    }

    @Test
    fun containerAndOptionsExposeCollectionSemantics() = runComposeUiTest {
        setContent {
            val c = rememberOptionList(fruit)
            Column(Modifier.testTag("lb").optionList(c)) {
                c.options().forEach { o -> Box(Modifier.testTag(o.value).size(20.dp).optionListItem(c, o.value)) }
            }
        }
        onNodeWithTag("lb").assert(SemanticsMatcher("4 rows") { it.config[SemanticsProperties.CollectionInfo].rowCount == 4 })
        onNodeWithTag("date").assert(SemanticsMatcher("row 3") { it.config[SemanticsProperties.CollectionItemInfo].rowIndex == 3 })
    }

    @Test
    fun virtualFocusKeepsFocusOnTheInputWhileTheHighlightMoves() = runComposeUiTest {
        var sel: List<String> = emptyList()
        lateinit var c: OptionListHandle<String>
        setContent {
            val s = rememberSelection(listOf("apple", "banana", "cherry", "date"), onValueChange = { v, _ -> sel = v })
            c = rememberOptionList(fruit, focus = ListFocus.Virtual, selection = s)
            Column {
                Box(Modifier.testTag("input").size(20.dp).optionListKeyboard(c).focusable())
                Column { c.options().forEach { o -> Box(Modifier.testTag(o.value).size(20.dp).optionListItem(c, o.value)) } }
            }
        }
        onNodeWithTag("input").requestFocus()
        press(Key.DirectionDown)
        runOnIdle { assertEquals("apple", c.highlighted) }
        press(Key.DirectionDown)
        onNodeWithTag("cherry").assert(highlightedOption)
        onNodeWithTag("input").assertIsFocused()
        press(Key.Enter)
        assertEquals(listOf("cherry"), sel)
        press(Key.Spacebar)
        assertEquals(listOf("cherry"), sel, "space is typed text in virtual mode, not a toggle")
    }

    @Test
    fun typedCharactersHighlightTheOptionTheySpell() = runComposeUiTest {
        lateinit var c: OptionListHandle<String>
        setContent {
            c = rememberOptionList(fruit)
            Options(c)
        }
        onNodeWithTag("apple").requestFocus()
        press(Key.D)
        onNodeWithTag("date").assertIsFocused()
        runOnIdle { assertEquals("date", c.highlighted) }
    }

    @Test
    fun withoutATypeaheadTypingMovesNothing() = runComposeUiTest {
        setContent { Options(rememberOptionList(fruit, typeahead = null)) }
        onNodeWithTag("apple").requestFocus()
        press(Key.D)
        onNodeWithTag("apple").assertIsFocused()
    }

    @Test
    fun highlightAndEndCallbacksFire() = runComposeUiTest {
        val highlights = mutableListOf<String?>()
        var ended = 0
        setContent {
            Options(rememberOptionList(fruit, onHighlight = { k, _ -> highlights += k }, onEnd = { ended++ }))
        }
        onNodeWithTag("apple").requestFocus()
        press(Key.MoveEnd)
        assertEquals(listOf<String?>("apple", "date"), highlights)
        assertEquals(1, ended)
    }

    @Test
    fun theHighlightedOptionIsTheSingleTabStop() = runComposeUiTest {
        setContent {
            val c = rememberOptionList(fruit)
            Column {
                Options(c)
                Box(Modifier.testTag("after").size(20.dp).focusable())
            }
        }
        onNodeWithTag("apple").requestFocus()
        press(Key.DirectionDown)
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("cherry").assertIsFocused()
    }

    @Test
    fun aLongLazyListScrollsToTheHighlightAndPagesByWhatIsVisible() = runComposeUiTest {
        val many: List<ListEntry<String>> = (0 until 200).map { ListOption("o$it") }
        lateinit var c: OptionListHandle<String>
        setContent {
            c = rememberOptionList(many)
            LazyColumn(Modifier.height(100.dp).optionList(c), c.listState) {
                optionListItems(c) { o -> Box(Modifier.testTag(o.value).fillMaxWidth().height(20.dp).optionListItem(c, o.value)) }
            }
        }
        onNodeWithTag("o0").requestFocus()
        press(Key.MoveEnd)
        onNodeWithTag("o199").assertIsFocused()
        press(Key.MoveHome)
        onNodeWithTag("o0").assertIsFocused()
        // Five rows are visible.
        press(Key.PageDown)
        onNodeWithTag("o4").assertIsFocused()
        runOnIdle { c.highlight("o120") }
        onNodeWithTag("o120").assertIsDisplayed()
    }

    @Test
    fun groupHeadersAndSeparatorsAreRowsAndKeysFindThem() = runComposeUiTest {
        val entries = listOf(ListGroup("g", listOf(ListOption("a"), ListOption("b"))), ListSeparator, ListOption("c"))
        lateinit var c: OptionListHandle<String>
        setContent {
            c = rememberOptionList(entries)
            LazyColumn(Modifier.height(200.dp).optionList(c), c.listState) {
                optionListItems(c, header = { BasicText(it.label, Modifier.testTag("header")) }) { o ->
                    Box(Modifier.testTag(o.value).size(20.dp).optionListItem(c, o.value))
                }
            }
        }
        onNodeWithTag("header").assertIsDisplayed()
        runOnIdle {
            assertEquals(listOf(1, 2, 4), listOf("a", "b", "c").map { c.rowIndexOf(it) })
            assertEquals(5, c.rows.size)
        }
    }

    @Test
    fun dpadCenterChoosesTheHighlightedOptionLikeEnter() = runComposeUiTest {
        val chosen = mutableListOf<String>()
        setContent { Options(rememberOptionList(fruit, onAction = { chosen += it })) }
        onNodeWithTag("apple").requestFocus()
        press(Key.DirectionCenter)
        assertEquals(listOf("apple"), chosen)
    }
}
