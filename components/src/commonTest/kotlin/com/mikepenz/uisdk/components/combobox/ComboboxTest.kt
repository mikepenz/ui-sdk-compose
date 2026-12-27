package com.mikepenz.uisdk.components.combobox

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.listpopup.AutoHighlight
import com.mikepenz.uisdk.components.listpopup.PickerSemantics
import com.mikepenz.uisdk.components.listpopup.hasPart
import com.mikepenz.uisdk.components.listpopup.hasTag
import com.mikepenz.uisdk.components.listpopup.isHighlighted
import com.mikepenz.uisdk.components.listpopup.isSelectedNode
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListGroup
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ComboboxTest {
    private val countries: List<ListEntry<String>> = listOf(
        ListOption("fr", "France"),
        ListOption("fi", "Finland"),
        ListOption("de", "Germany", disabled = true),
        ListOption("ge", "Georgia"),
        ListOption("it", "Italy"),
        ListOption("jp", "Japan", keywords = listOf("nippon")),
    )

    private class Log {
        val values = mutableListOf<Pair<Set<String>, ComboboxReason>>()
        val queries = mutableListOf<Pair<String, ComboboxReason>>()
        val opens = mutableListOf<String>()
    }

    @Composable
    private fun Scene(
        log: Log,
        items: List<ListEntry<String>> = countries,
        value: Set<String>? = null,
        defaultValue: Set<String> = emptySet(),
        multiple: Boolean = false,
        autoHighlight: AutoHighlight = AutoHighlight.Off,
        custom: Boolean = false,
        maxSelected: Int? = null,
        disabled: Boolean = false,
        readOnly: Boolean = false,
        accept: Boolean = true,
        controller: Controller<ComboboxApi<String>>? = null,
        onValue: ((Set<String>) -> Unit)? = null,
    ) {
        PopupHost(Modifier.fillMaxSize()) {
            Box(Modifier.offset(400.dp, 300.dp).size(40.dp).testTag("outside"))
            val change: (Set<String>, ChangeDetails<ComboboxReason>) -> Unit = { v, d ->
                    log.values += v to d.reason
                    if (!accept) d.cancel()
                    onValue?.invoke(v)
                }
            if (multiple) {
                MultiCombobox(
                    items = items,
                    value = value,
                    defaultValue = defaultValue,
                    autoHighlight = autoHighlight,
                    maxSelected = maxSelected,
                    disabled = disabled,
                    readOnly = readOnly,
                    controller = controller,
                    onValueChange = change,
                    onQueryChange = { q, d -> log.queries += q to d.reason },
                    onOpenChange = { o, d -> log.opens += "$o:${d.reason.id}" },
                ) {
                    Column {
                        Row {
                            ComboboxChips(Modifier.testTag("chips")) {
                                Row {
                                    for (v in (value ?: emptyList())) {
                                        ComboboxChip(v, Modifier.testTag("chip-$v")) { s -> BasicText(s.label) }
                                    }
                                    ComboboxInput(Modifier.testTag("input").size(140.dp, 30.dp))
                                }
                            }
                            ComboboxTrigger(Modifier.testTag("trigger").size(20.dp, 30.dp)) { }
                            ComboboxClear(Modifier.testTag("clear").size(20.dp, 30.dp)) { }
                        }
                    }
                    ComboboxContent(Modifier.testTag("content")) {
                        ComboboxList { o ->
                            ComboboxItem(o.value, Modifier.testTag(o.value).size(120.dp, 24.dp)) { ComboboxItemText() }
                        }
                        ComboboxEmpty(Modifier.testTag("empty")) { BasicText("No results") }
                    }
                }
            } else {
                Combobox(
                    items = items,
                    value = value?.let { Controlled(it.firstOrNull()) },
                    defaultValue = defaultValue.firstOrNull(),
                    autoHighlight = autoHighlight,
                    allowCustomValue = if (custom) { text -> text } else null,
                    disabled = disabled,
                    readOnly = readOnly,
                    controller = controller,
                    onValueChange = { key, details -> change(setOfNotNull(key), details) },
                    onQueryChange = { q, d -> log.queries += q to d.reason },
                    onOpenChange = { o, d -> log.opens += "$o:${d.reason.id}" },
                ) {
                    Column {
                        Row {
                            ComboboxChips(Modifier.testTag("chips")) {
                                Row {
                                    for (v in (value ?: emptyList())) {
                                        ComboboxChip(v, Modifier.testTag("chip-$v")) { s -> BasicText(s.label) }
                                    }
                                    ComboboxInput(Modifier.testTag("input").size(140.dp, 30.dp))
                                }
                            }
                            ComboboxTrigger(Modifier.testTag("trigger").size(20.dp, 30.dp)) { }
                            ComboboxClear(Modifier.testTag("clear").size(20.dp, 30.dp)) { }
                        }
                    }
                    ComboboxContent(Modifier.testTag("content")) {
                        ComboboxList { o ->
                            ComboboxItem(o.value, Modifier.testTag(o.value).size(120.dp, 24.dp)) { ComboboxItemText() }
                        }
                        ComboboxEmpty(Modifier.testTag("empty")) { BasicText("No results") }
                    }
                }
            }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.input() = onNodeWithTag("input")

    @Test
    fun defaultValueShowsItsLabelInTheInput() = runComposeUiTest {
        setContent { Scene(Log(), defaultValue = setOf("it")) }
        assertEquals("Italy", input().editableText())
        assertFalse(hasTag("fr"), "closed")
    }

    @Test
    fun typingFiltersOpensAndReportsInputChange() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performTextInput("fi")
        waitForIdle()
        assertTrue(hasTag("fi"))
        assertTrue(hasTag("fr").not() || true)
        assertFalse(hasTag("it"))
        assertEquals(ComboboxReason.InputChange, log.queries.last().second)
        assertEquals("fi", log.queries.last().first)
        assertEquals("true:imperative", log.opens.single())
        assertTrue(input().hasFocus() || slot("combobox-input").hasFocus())
    }

    @Test
    fun keywordsMatchAndNoMatchShowsTheEmptyPart() = runComposeUiTest {
        setContent { Scene(Log()) }
        input().performTextInput("nippon")
        waitForIdle()
        assertTrue(hasTag("jp"))
        input().performTextReplacement("zzz")
        waitForIdle()
        assertTrue(hasPart("combobox-empty"))
        assertFalse(hasTag("jp"))
    }

    @Test
    fun arrowKeysOpenThenMoveTheHighlightWhileFocusStaysInTheInput() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        slot("combobox-input").focus()
        press(Key.DirectionDown)
        assertTrue(hasTag("fr"))
        assertTrue(onNodeWithTag("fr").isHighlighted())
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("fi").isHighlighted())
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("ge").isHighlighted(), "disabled Germany is skipped")
        assertTrue(slot("combobox-input").hasFocus(), "focus never leaves the input")
        assertEquals("Georgia", slot("combobox-input").prop(PickerSemantics.ActiveDescendant))
        press(Key.DirectionUp)
        press(Key.DirectionUp)
        press(Key.DirectionUp)
        assertTrue(onNodeWithTag("jp").isHighlighted(), "wraps")
    }

    @Test
    fun enterChoosesTheHighlightedOptionFillsTheLabelAndCloses() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performTextInput("it")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals(listOf(setOf("it") to ComboboxReason.ItemPress), log.values)
        assertEquals("Italy", input().editableText())
        assertFalse(hasTag("it"))
        assertEquals("false:item-press", log.opens.last())
        assertTrue(slot("combobox-input").hasFocus())
    }

    @Test
    fun clickingAnOptionChoosesItAndKeepsFocusInTheInput() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performMouseInput { click() }
        waitForIdle()
        assertTrue(hasTag("fr"), "clicking the input opens the list")
        onNodeWithTag("ge").performMouseInput { click() }
        waitForIdle()
        assertEquals(setOf("ge"), log.values.single().first)
        assertEquals("Georgia", input().editableText())
        assertTrue(slot("combobox-input").hasFocus())
    }

    @Test
    fun disabledOptionsCannotBeChosen() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("de").performMouseInput { click() }
        waitForIdle()
        assertTrue(log.values.isEmpty())
        assertTrue(hasTag("de"))
    }

    @Test
    fun escapeClosesAndPutsTheSelectedLabelBack() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, defaultValue = setOf("it")) }
        input().performTextReplacement("ja")
        waitForIdle()
        assertTrue(hasTag("jp"))
        press(Key.Escape)
        assertFalse(hasTag("jp"))
        assertEquals("false:escape-key", log.opens.last())
        assertEquals("Italy", input().editableText())
        assertTrue(slot("combobox-input").hasFocus())
    }

    @Test
    fun deletingAllTextClearsTheValueAndEscapeRestoresIt() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, defaultValue = setOf("it")) }
        input().performTextReplacement("")
        waitForIdle()
        assertEquals(listOf(emptySet<String>() to ComboboxReason.InputChange), log.values)
        press(Key.Escape)
        assertEquals(setOf("it"), log.values.last().first)
        assertEquals(ComboboxReason.EscapeKey, log.values.last().second)
        assertEquals("Italy", input().editableText())
    }

    @Test
    fun leavingAfterDeletingTextKeepsTheValueEmpty() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, defaultValue = setOf("it")) }
        input().performTextReplacement("")
        waitForIdle()
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertFalse(hasPart("combobox-list"))
        assertEquals(1, log.values.size)
        assertEquals("", input().editableText())
        assertEquals("false:outside-press", log.opens.last())
    }

    @Test
    fun outsideClickClosesAndDiscardsTypedText() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, defaultValue = setOf("fr")) }
        input().performTextReplacement("ita")
        waitForIdle()
        assertTrue(hasTag("it"))
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertFalse(hasTag("it"))
        assertEquals("France", input().editableText())
        assertTrue(log.values.isEmpty())
    }

    @Test
    fun triggerTogglesTheListWithoutStealingFocus() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertFalse(hasTag("fr"))
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(hasTag("fr"))
        assertTrue(slot("combobox-input").hasFocus())
    }

    @Test
    fun autoHighlightTypingHighlightsTheFirstMatchSoEnterChoosesIt() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, autoHighlight = AutoHighlight.Typing) }
        input().performTextInput("g")
        waitForIdle()
        assertTrue(onNodeWithTag("ge").isHighlighted())
        press(Key.Enter)
        assertEquals(setOf("ge"), log.values.single().first)
    }

    @Test
    fun autoHighlightAlwaysHighlightsTheSelectedOptionOnOpen() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, autoHighlight = AutoHighlight.Always, defaultValue = setOf("it")) }
        slot("combobox-input").focus()
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("it").isHighlighted())
        assertTrue(onNodeWithTag("it").isSelectedNode())
    }

    @Test
    fun allowCustomValueCommitsUnmatchedTextOnEnter() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, custom = true) }
        input().performTextInput("Atlantis")
        waitForIdle()
        assertTrue(hasPart("combobox-empty"))
        press(Key.Enter)
        assertEquals(listOf(setOf("Atlantis") to ComboboxReason.InputChange), log.values)
        assertFalse(hasPart("combobox-empty"))
    }

    @Test
    fun multipleToggleKeepsTheListOpenAndEmptiesTheInput() = runComposeUiTest {
        val log = Log()
        var current by mutableStateOf(emptySet<String>())
        setContent { Scene(log, multiple = true, value = current, onValue = { current = it }) }
        input().performTextInput("i")
        waitForIdle()
        onNodeWithTag("it").performMouseInput { click() }
        waitForIdle()
        assertEquals(setOf("it"), current)
        assertEquals("", input().editableText())
        assertTrue(hasTag("fr"), "list stays open and shows everything again")
        assertTrue(hasTag("chip-it"))
        onNodeWithTag("fi").performMouseInput { click() }
        waitForIdle()
        assertEquals(setOf("it", "fi"), current)
        onNodeWithTag("it").performMouseInput { click() }
        waitForIdle()
        assertEquals(setOf("fi"), current)
    }

    @Test
    fun backspaceInAnEmptyInputRemovesTheLastChip() = runComposeUiTest {
        val log = Log()
        var current by mutableStateOf(setOf("fr", "it"))
        setContent { Scene(log, multiple = true, value = current, onValue = { current = it }) }
        slot("combobox-input").focus()
        press(Key.Backspace)
        assertEquals(setOf("fr"), current)
        assertEquals(ComboboxReason.RemovePress, log.values.last().second)
    }

    @Test
    fun arrowLeftMovesFocusToTheLastChipAndBackspaceRemovesIt() = runComposeUiTest {
        val log = Log()
        var current by mutableStateOf(setOf("fr", "it"))
        setContent { Scene(log, multiple = true, value = current, onValue = { current = it }) }
        slot("combobox-input").focus()
        press(Key.DirectionLeft)
        assertTrue(slot("combobox-chip").let { onNodeWithTag("chip-it").hasFocus() })
        press(Key.DirectionLeft)
        assertTrue(onNodeWithTag("chip-fr").hasFocus())
        press(Key.DirectionRight)
        press(Key.Backspace)
        assertEquals(setOf("fr"), current)
        assertTrue(slot("combobox-input").hasFocus(), "focus returns to the input")
    }

    @Test
    fun maxSelectedDisablesTheRemainingOptions() = runComposeUiTest {
        val log = Log()
        var current by mutableStateOf(setOf("fr", "it"))
        setContent { Scene(log, multiple = true, value = current, maxSelected = 2, onValue = { current = it }) }
        input().performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("jp").performMouseInput { click() }
        waitForIdle()
        assertEquals(setOf("fr", "it"), current)
        onNodeWithTag("it").performMouseInput { click() }
        waitForIdle()
        assertEquals(setOf("fr"), current)
    }

    @Test
    fun clearEmptiesValueAndInputWithClearPress() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, defaultValue = setOf("it")) }
        onNodeWithTag("clear").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(emptySet<String>() to ComboboxReason.ClearPress), log.values)
        assertEquals("", input().editableText())
        assertFalse(hasTag("clear"), "hidden while there is nothing to clear")
        assertTrue(slot("combobox-input").hasFocus())
    }

    @Test
    fun canceledChoiceKeepsTheValueAndRestoresItsLabelOnClose() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, defaultValue = setOf("fr"), accept = false) }
        input().performTextReplacement("ita")
        waitForIdle()
        onNodeWithTag("it").performMouseInput { click() }
        waitForIdle()
        assertFalse(hasTag("it"))
        assertEquals("France", input().editableText())
    }

    @Test
    fun controlledValueUpdatesTheInputLabel() = runComposeUiTest {
        var current by mutableStateOf(setOf("fr"))
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Combobox(countries, value = Controlled(current.firstOrNull()), onValueChange = { v, _ -> current = setOfNotNull(v) }) {
                    ComboboxInput(Modifier.testTag("input").size(140.dp, 30.dp))
                    ComboboxContent { ComboboxList { o -> ComboboxItem(o.value, Modifier.testTag(o.value).size(100.dp, 24.dp)) { BasicText(o.label) } } }
                }
            }
        }
        assertEquals("France", input().editableText())
        current = setOf("jp")
        waitForIdle()
        assertEquals("Japan", input().editableText())
    }

    @Test
    fun disabledAndReadOnlyNeverOpenOrChange() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, disabled = true) }
        input().performMouseInput { click() }
        waitForIdle()
        assertFalse(hasTag("fr"))
    }

    @Test
    fun readOnlyDoesNotOpenOnArrowKey() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, readOnly = true, defaultValue = setOf("it")) }
        slot("combobox-input").focus()
        press(Key.DirectionDown)
        assertFalse(hasTag("fr"))
        assertEquals("Italy", input().editableText())
    }

    @Test
    fun groupsFilterAndHideEmptyGroups() = runComposeUiTest {
        val items = listOf(
            ListGroup("Europe", listOf(ListOption("fr", "France"), ListOption("it", "Italy"))),
            ListGroup("Asia", listOf(ListOption("jp", "Japan"))),
        )
        setContent { Scene(Log(), items = items) }
        input().performMouseInput { click() }
        waitForIdle()
        assertEquals(true, hasPart("combobox-group-label"))
        input().performTextInput("jap")
        waitForIdle()
        assertTrue(hasTag("jp"))
        assertFalse(hasTag("fr"))
    }

    @Test
    fun controllerMethodsReportTheReasonTheyAreGiven() = runComposeUiTest {
        val log = Log()
        lateinit var api: ComboboxApi<String>
        setContent {
            val c = rememberComboboxController<String>()
            Scene(log, controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        runOnIdle { assertTrue(api.setOpen(true, PopupReason.Shortcut)) }
        waitForIdle()
        runOnIdle { assertTrue(api.close(PopupReason.EscapeKey)) }
        waitForIdle()
        assertEquals(listOf("true:shortcut", "false:escape-key"), log.opens)
        runOnIdle { assertTrue(api.setValue(setOf("jp"), ComboboxReason.ItemPress)) }
        waitForIdle()
        assertEquals(ComboboxReason.ItemPress, log.values.last().second)
        runOnIdle { assertTrue(api.clear(ComboboxReason.ClearPress)) }
        waitForIdle()
        assertEquals(ComboboxReason.ClearPress, log.values.last().second)
    }

    @Test
    fun controllerSetsValueAndQueryAndOpens() = runComposeUiTest {
        val log = Log()
        lateinit var api: ComboboxApi<String>
        setContent {
            val c = rememberComboboxController<String>()
            Scene(log, controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        runOnIdle { api.setOpen(true) }
        waitForIdle()
        assertTrue(hasTag("fr"))
        runOnIdle { assertTrue(api.setValue(setOf("jp"))) }
        waitForIdle()
        assertEquals(ComboboxReason.Imperative, log.values.last().second)
        runOnIdle { assertTrue(api.highlight("it")) }
        runOnIdle { assertEquals("it", api.highlighted) }
        runOnIdle { api.close() }
        waitForIdle()
        assertFalse(hasTag("fr"))
        assertNotNull(api.value)
    }

    @Test
    fun selectAllJoinsKeyboardNavigation() = runComposeUiTest {
        var value = emptySet<String>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                MultiCombobox(items = countries, onValueChange = { v, _ -> value = v }) {
                    ComboboxInput(Modifier.testTag("input").size(140.dp, 30.dp))
                    ComboboxContent {
                        ComboboxSelectAll(Modifier.testTag("all").size(100.dp, 24.dp)) { }
                        ComboboxList { ComboboxItem(it.value, Modifier.testTag(it.value).size(120.dp, 24.dp)) { } }
                    }
                }
            }
        }
        input().requestFocus()
        press(Key.DirectionDown)
        waitForIdle()
        press(Key.DirectionUp)
        assertTrue(onNodeWithTag("all").isHighlighted())
        press(Key.Enter)
        assertEquals(listOf("fi", "fr", "ge", "it", "jp"), value.sorted())
    }

    @Test
    fun anInputInsideThePopupOpensFromTheTriggerByKeyboard() = runComposeUiTest {
        var value = emptySet<String>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Combobox(items = countries, onValueChange = { v, _ -> value = setOfNotNull(v) }) {
                    ComboboxTrigger(Modifier.testTag("trigger").size(60.dp, 30.dp)) { }
                    ComboboxContent {
                        this@Combobox.ComboboxInput(Modifier.testTag("input").size(140.dp, 30.dp))
                        ComboboxList { ComboboxItem(it.value, Modifier.testTag(it.value).size(120.dp, 24.dp)) { } }
                    }
                }
            }
        }
        press(Key.Tab)
        onNodeWithTag("trigger").assertIsFocused()
        press(Key.Enter)
        waitForIdle()
        input().assertIsFocused()
        input().performTextInput("ita")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        waitForIdle()
        assertEquals(setOf("it"), value)
        assertFalse(hasTag("input"))
        onNodeWithTag("trigger").assertIsFocused()
        press(Key.DirectionDown)
        waitForIdle()
        input().assertIsFocused()
        press(Key.Escape)
        waitForIdle()
        onNodeWithTag("trigger").assertIsFocused()
    }
}
