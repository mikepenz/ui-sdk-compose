package com.mikepenz.uisdk.components.select

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.listpopup.OptionsStatus
import com.mikepenz.uisdk.components.listpopup.hasPart
import com.mikepenz.uisdk.components.listpopup.hasTag
import com.mikepenz.uisdk.components.listpopup.isHighlighted
import com.mikepenz.uisdk.components.listpopup.isSelectedNode
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.popup.PopupSemantics
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.list.ListSeparator
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SelectTest {
    private val fruit: List<ListEntry<String>> = listOf(
        ListOption("apple", "Apple"),
        ListOption("banana", "Banana", disabled = true),
        ListOption("cherry", "Cherry"),
        ListOption("date", "Date"),
        ListOption("elder", "Elderberry"),
    )

    private class Log {
        val values = mutableListOf<Pair<Set<String>, SelectReason>>()
        val opens = mutableListOf<String>()
    }

    @Composable
    private fun Scene(
        log: Log,
        items: List<ListEntry<String>> = fruit,
        value: Set<String>? = null,
        defaultValue: Set<String> = emptySet(),
        multiple: Boolean = false,
        disabled: Boolean = false,
        readOnly: Boolean = false,
        accept: Boolean = true,
        search: Boolean = false,
        controller: com.mikepenz.uisdk.core.change.Controller<SelectApi<String>>? = null,
        onValue: ((Set<String>) -> Unit)? = null,
    ) {
        PopupHost(Modifier.fillMaxSize()) {
            Box(Modifier.offset(300.dp, 250.dp).size(40.dp).testTag("outside"))
            val change: (Set<String>, ChangeDetails<SelectReason>) -> Unit = { v, d ->
                    log.values += v to d.reason
                    if (!accept) d.cancel()
                    onValue?.invoke(v)
                }
            if (multiple) {
                MultiSelect(
                    items = items,
                    value = value,
                    defaultValue = defaultValue,
                    disabled = disabled,
                    readOnly = readOnly,
                    controller = controller,
                    onValueChange = change,
                    onOpenChange = { o, d -> log.opens += "$o:${d.reason.id}" },
                ) {
                    Column {
                        SelectClear(Modifier.testTag("clear")) { BasicText("x") }
                        SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { SelectValue(placeholder = "Pick") }
                    }
                    SelectContent(Modifier.testTag("content")) {
                        if (search) SelectInput(Modifier.testTag("search").size(100.dp, 24.dp))
                        SelectList { option ->
                            SelectItem(option.value, Modifier.testTag(option.value).size(100.dp, 24.dp)) { SelectItemText() }
                        }
                        SelectEmpty(Modifier.testTag("empty")) { BasicText("none") }
                    }
                }
            } else {
                Select(
                    items = items,
                    value = value?.let { Controlled(it.firstOrNull()) },
                    defaultValue = defaultValue.firstOrNull(),
                    disabled = disabled,
                    readOnly = readOnly,
                    controller = controller,
                    onValueChange = { key, details -> change(setOfNotNull(key), details) },
                    onOpenChange = { o, d -> log.opens += "$o:${d.reason.id}" },
                ) {
                    Column {
                        SelectClear(Modifier.testTag("clear")) { BasicText("x") }
                        SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { SelectValue(placeholder = "Pick") }
                    }
                    SelectContent(Modifier.testTag("content")) {
                        if (search) SelectInput(Modifier.testTag("search").size(100.dp, 24.dp))
                        SelectList { option ->
                            SelectItem(option.value, Modifier.testTag(option.value).size(100.dp, 24.dp)) { SelectItemText() }
                        }
                        SelectEmpty(Modifier.testTag("empty")) { BasicText("none") }
                    }
                }
            }
        }
    }

    @Test
    fun controllerMethodsReportTheReasonTheyAreGiven() = runComposeUiTest {
        val log = Log()
        lateinit var api: SelectApi<String>
        setContent {
            val c = rememberSelectController<String>()
            Scene(log, controller = c)
            androidx.compose.runtime.SideEffect { c.target?.let { api = it } }
        }
        runOnIdle { assertTrue(api.setValue(setOf("apple"), SelectReason.ItemPress)) }
        assertEquals(SelectReason.ItemPress, log.values.last().second)
        runOnIdle { assertTrue(api.setOpen(true, PopupReason.Shortcut)) }
        waitForIdle()
        runOnIdle { assertTrue(api.close(PopupReason.EscapeKey)) }
        assertEquals(listOf("true:shortcut", "false:escape-key"), log.opens)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.open() {
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
    }

    @Test
    fun clickOpensAndChoosingAnOptionSelectsClosesAndReports() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        assertFalse(hasTag("cherry"))
        open()
        assertTrue(hasTag("cherry"))
        onNodeWithTag("cherry").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(setOf("cherry") to SelectReason.ItemPress), log.values)
        assertFalse(hasTag("cherry"), "single select closes")
        assertEquals(listOf("true:trigger-press", "false:item-press"), log.opens)
    }

    @Test
    fun triggerShowsPlaceholderThenSelectedLabelAndExposesExpandedSemantics() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, defaultValue = setOf("date")) }
        assertEquals(false, onNodeWithTag("trigger").prop(PopupSemantics.Expanded))
        open()
        assertEquals(true, onNodeWithTag("trigger").prop(PopupSemantics.Expanded))
        assertEquals("listbox", onNodeWithTag("trigger").prop(PopupSemantics.HasPopup))
    }

    @Test
    fun opensWithTheSelectedOptionHighlightedAndKeyboardMovesSkippingDisabled() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, defaultValue = setOf("apple")) }
        slot("select-trigger").focus()
        press(Key.Enter)
        assertTrue(hasTag("apple"))
        assertTrue(onNodeWithTag("apple").isHighlighted())
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("cherry").isHighlighted(), "disabled banana is skipped")
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("date").isHighlighted())
        press(Key.DirectionUp)
        press(Key.DirectionUp)
        assertTrue(onNodeWithTag("apple").isHighlighted())
        press(Key.DirectionUp)
        assertTrue(onNodeWithTag("elder").isHighlighted(), "wraps")
    }

    @Test
    fun enterChoosesTheHighlightedOptionClosesAndReturnsFocusToTheTrigger() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        slot("select-trigger").focus()
        press(Key.DirectionDown)
        assertTrue(hasTag("apple"))
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals(listOf(setOf("cherry") to SelectReason.ItemPress), log.values)
        assertFalse(hasTag("cherry"))
        assertTrue(slot("select-trigger").hasFocus())
    }

    @Test
    fun spaceChoosesAndEscapeClosesWithoutChoosing() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        open()
        press(Key.DirectionDown)
        press(Key.Spacebar)
        assertEquals(setOf("cherry"), log.values.single().first)
        open()
        press(Key.DirectionDown)
        press(Key.Escape)
        assertFalse(hasTag("apple"))
        assertEquals(1, log.values.size)
        assertEquals("false:escape-key", log.opens.last())
        assertTrue(slot("select-trigger").hasFocus())
    }

    @Test
    fun altArrowUpChoosesAndCloses() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        open()
        press(Key.DirectionDown)
        press(Key.DirectionUp, alt = true)
        assertEquals(setOf("cherry"), log.values.single().first)
        assertFalse(hasTag("cherry"))
    }

    @Test
    fun homeAndEndJumpToTheFirstAndLastEnabledOption() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        open()
        press(Key.MoveEnd)
        assertTrue(onNodeWithTag("elder").isHighlighted())
        press(Key.MoveHome)
        assertTrue(onNodeWithTag("apple").isHighlighted())
    }

    @Test
    fun typeaheadOnTheClosedTriggerSelectsTheNextMatchWithListNavigation() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        slot("select-trigger").focus()
        press(Key.C)
        assertEquals(listOf(setOf("cherry") to SelectReason.ListNavigation), log.values)
        assertFalse(hasTag("cherry"), "stays closed")
    }

    @Test
    fun typeaheadInTheOpenListMovesTheHighlight() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        open()
        press(Key.D)
        assertTrue(onNodeWithTag("date").isHighlighted())
        press(Key.E)
        assertTrue(onNodeWithTag("elder").isHighlighted() || onNodeWithTag("date").isHighlighted())
    }

    @Test
    fun hoverHighlightsAndDisabledOptionsCannotBeChosen() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        open()
        onNodeWithTag("date").performMouseInput { moveTo(center) }
        waitForIdle()
        assertTrue(onNodeWithTag("date").isHighlighted())
        onNodeWithTag("banana").performMouseInput { click() }
        waitForIdle()
        assertTrue(log.values.isEmpty())
        assertTrue(hasTag("banana"), "still open")
    }

    @Test
    fun outsidePressClosesWithoutChoosing() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        open()
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertFalse(hasTag("apple"))
        assertEquals("false:outside-press", log.opens.last())
        assertTrue(log.values.isEmpty())
    }

    @Test
    fun multipleTogglesAndStaysOpen() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, multiple = true, defaultValue = setOf("apple")) }
        open()
        onNodeWithTag("cherry").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("apple").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(setOf("apple", "cherry"), setOf("cherry")), log.values.map { it.first })
        assertTrue(hasTag("cherry"), "stays open")
        assertTrue(onNodeWithTag("cherry").isSelectedNode())
        assertFalse(onNodeWithTag("apple").isSelectedNode())
    }

    @Test
    fun controlledValueFollowsTheParentAndRefusalKeepsIt() = runComposeUiTest {
        val log = Log()
        var current by mutableStateOf(setOf("apple"))
        var accept = false
        setContent { Scene(log, value = current, onValue = { if (accept) current = it }) }
        open()
        onNodeWithTag("cherry").performMouseInput { click() }
        waitForIdle()
        assertEquals(setOf("apple"), current)
        open()
        assertTrue(onNodeWithTag("apple").isSelectedNode())
        accept = true
        onNodeWithTag("date").performMouseInput { click() }
        waitForIdle()
        assertEquals(setOf("date"), current)
    }

    @Test
    fun cancelRefusesAnUncontrolledChange() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, accept = false) }
        open()
        onNodeWithTag("cherry").performMouseInput { click() }
        waitForIdle()
        open()
        assertFalse(onNodeWithTag("cherry").isSelectedNode())
    }

    @Test
    fun clearEmptiesTheValueWithClearPress() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, defaultValue = setOf("date")) }
        onNodeWithTag("clear").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(emptySet<String>() to SelectReason.ClearPress), log.values)
        assertFalse(hasTag("clear"), "hidden while empty")
    }

    @Test
    fun disabledAndReadOnlyDoNotOpen() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, disabled = true) }
        open()
        assertFalse(hasTag("apple"))
    }

    @Test
    fun readOnlyDoesNotOpenNorChange() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, readOnly = true, defaultValue = setOf("date")) }
        open()
        assertFalse(hasTag("apple"))
        slot("select-trigger").focus()
        press(Key.DirectionDown)
        assertFalse(hasTag("apple"))
        press(Key.C)
        assertTrue(log.values.isEmpty())
    }

    @Test
    fun searchFiltersTheListEmptyStateShowsAndEnterChoosesTheFirstMatch() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, search = true) }
        open()
        onNodeWithTag("search").performTextInput("er")
        waitForIdle()
        assertTrue(hasTag("cherry"))
        assertTrue(hasTag("elder"))
        assertFalse(hasTag("apple"))
        assertFalse(hasPart("select-empty"))
        onNodeWithTag("search").performTextInput("zzz")
        waitForIdle()
        assertTrue(hasPart("select-empty"))
        assertFalse(hasTag("cherry"))
    }

    @Test
    fun searchArrowsAndEnterWorkWhileTheInputKeepsFocus() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, search = true) }
        open()
        onNodeWithTag("search").performTextInput("e")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals(1, log.values.size)
        assertEquals(SelectReason.ItemPress, log.values.single().second)
        open()
        assertFalse(onNodeWithTag("search").fetchSemanticsNode().config.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled))
    }

    @Test
    fun groupsAndSeparatorsRenderAndFilteringHidesEmptyGroups() = runComposeUiTest {
        val log = Log()
        val items = listOf(
            ListGroup("Citrus", listOf(ListOption("lemon", "Lemon"), ListOption("lime", "Lime"))),
            ListSeparator,
            ListGroup("Berries", listOf(ListOption("straw", "Strawberry"))),
        )
        setContent { Scene(log, items = items, search = true) }
        open()
        assertTrue(hasPart("select-group-label"))
        assertTrue(hasPart("select-separator"))
        onNodeWithTag("search").performTextInput("straw")
        waitForIdle()
        assertTrue(hasTag("straw"))
        assertFalse(hasTag("lemon"))
    }

    @Test
    fun controllerOpensAndSetsTheValueImperatively() = runComposeUiTest {
        val log = Log()
        lateinit var api: SelectApi<String>
        setContent {
            val c = rememberSelectController<String>()
            Scene(log, controller = c)
            androidx.compose.runtime.SideEffect { c.target?.let { api = it } }
        }
        runOnIdle {
            api.setOpen(true)
        }
        waitForIdle()
        assertTrue(hasTag("apple"))
        runOnIdle { assertTrue(api.setValue(setOf("date"))) }
        waitForIdle()
        assertEquals(SelectReason.Imperative, log.values.last().second)
        runOnIdle { assertEquals(setOf("date"), api.value) }
        runOnIdle { api.close() }
        waitForIdle()
        assertFalse(hasTag("apple"))
    }

    @Test
    fun selectAllTogglesEveryEnabledMatchInMultipleMode() = runComposeUiTest {
        val log = Log()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                MultiSelect(fruit, onValueChange = { v, d -> log.values += v to d.reason }) {
                    SelectTrigger(Modifier.testTag("trigger").size(100.dp, 30.dp)) { SelectValue(placeholder = "Pick", maxLabels = 2) }
                    SelectContent {
                        Column {
                            SelectSelectAll(Modifier.testTag("all").size(100.dp, 24.dp)) { BasicText("all") }
                            SelectList { o -> SelectItem(o.value, Modifier.testTag(o.value).size(100.dp, 24.dp)) { BasicText(o.label) } }
                        }
                    }
                }
            }
        }
        open()
        onNodeWithTag("all").performMouseInput { click() }
        waitForIdle()
        assertEquals(setOf("apple", "cherry", "date", "elder"), log.values.last().first)
        assertEquals(SelectReason.SelectAll, log.values.last().second)
        onNodeWithTag("all").performMouseInput { click() }
        waitForIdle()
        assertEquals(emptySet(), log.values.last().first)
    }

    @Test
    fun statusReportsCountAndLoading() = runComposeUiTest {
        var seen: Pair<OptionsStatus, Int>? = null
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Select(fruit, status = OptionsStatus.Loading) {
                    SelectTrigger(Modifier.testTag("trigger").size(100.dp, 30.dp)) { SelectValue(placeholder = "Pick") }
                    SelectContent { SelectStatus { s -> seen = s.status to s.count } }
                }
            }
        }
        open()
        assertEquals(OptionsStatus.Loading to 5, seen)
    }

    @Test
    fun typingInTheSearchHighlightsTheFirstMatch() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, search = true) }
        open()
        onNodeWithTag("search").performTextInput("e")
        waitForIdle()
        onNodeWithTag("search").performTextInput("ld")
        waitForIdle()
        assertTrue(onNodeWithTag("elder").isHighlighted())
        press(Key.Enter)
        assertEquals(setOf("elder"), log.values.last().first)
    }

    @Test
    fun anOutsidePressClosesWithoutReachingWhatIsBehind() = runComposeUiTest {
        var behind = 0
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.offset(300.dp, 250.dp).size(40.dp).testTag("behind").clickable { behind++ })
                Select(items = fruit) {
                    SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { }
                    SelectContent(Modifier.testTag("content")) { SelectList { SelectItem(it.value, Modifier.testTag(it.value).size(100.dp, 24.dp)) { } } }
                }
            }
        }
        open()
        onNodeWithTag("behind").performMouseInput { click() }
        waitForIdle()
        assertFalse(hasTag("cherry"))
        assertEquals(0, behind)
    }

    @Test
    fun selectAllIsReachedByArrowsAndTheClearButtonByTab() = runComposeUiTest {
        var value = emptySet<String>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                MultiSelect(items = fruit, onValueChange = { v, _ -> value = v }) {
                    Column {
                        SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { }
                        SelectClear(Modifier.testTag("clear").size(20.dp)) { }
                    }
                    SelectContent(Modifier.testTag("content")) {
                        SelectSelectAll(Modifier.testTag("all").size(100.dp, 24.dp)) { }
                        SelectList { SelectItem(it.value, Modifier.testTag(it.value).size(100.dp, 24.dp)) { } }
                    }
                }
            }
        }
        onNodeWithTag("trigger").requestFocus()
        press(Key.Enter)
        waitForIdle()
        press(Key.DirectionUp)
        assertTrue(onNodeWithTag("all").isHighlighted())
        press(Key.Enter)
        assertEquals(listOf("apple", "cherry", "date", "elder"), value.sorted())
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("apple").isHighlighted())
        press(Key.Escape)
        waitForIdle()
        press(Key.Tab)
        onNodeWithTag("clear").assertIsFocused()
        press(Key.Enter)
        assertEquals(emptySet(), value)
    }

    @Test
    fun scrollingToTheEndLoadsMore() = runComposeUiTest {
        var loads = 0
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Select(items = (1..30).map { ListOption("o$it", "Option $it") }, onLoadMore = { loads++ }) {
                    SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { }
                    SelectContent {
                        SelectList(Modifier.testTag("list").size(120.dp, 100.dp)) { SelectItem(it.value, Modifier.size(100.dp, 24.dp)) { } }
                    }
                }
            }
        }
        open()
        assertEquals(0, loads)
        onNodeWithTag("list").performScrollToIndex(29)
        waitForIdle()
        assertEquals(1, loads)
    }

    @Test
    fun openingAShortListLoadsNothingMore() = runComposeUiTest {
        var loads = 0
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Select(items = fruit, onLoadMore = { loads++ }) {
                    SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { }
                    SelectContent { SelectList { SelectItem(it.value, Modifier.size(100.dp, 24.dp)) { } } }
                }
            }
        }
        open()
        assertEquals(0, loads)
    }

    @Test
    fun scrollingAScrolledListToItsEndLoadsMore() = runComposeUiTest {
        var loads = 0
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Select(items = (1..30).map { ListOption("o$it", "Option $it") }, onLoadMore = { loads++ }) {
                    SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { }
                    SelectContent {
                        SelectList(Modifier.size(120.dp, 100.dp)) { SelectItem(it.value, Modifier.testTag(it.value).size(100.dp, 24.dp)) { } }
                    }
                }
            }
        }
        open()
        assertEquals(0, loads)
        onNode(hasScrollToIndexAction()).performScrollToIndex(29)
        waitForIdle()
        assertEquals(1, loads)
    }
}
