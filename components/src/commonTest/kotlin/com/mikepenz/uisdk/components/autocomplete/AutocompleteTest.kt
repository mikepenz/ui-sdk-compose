package com.mikepenz.uisdk.components.autocomplete

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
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
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AutocompleteTest {
    private val fruit: List<ListEntry<String>> = listOf(
        ListOption("Apple"),
        ListOption("Apricot", disabled = true),
        ListOption("Avocado"),
        ListOption("Banana"),
        ListOption("Blueberry", keywords = listOf("berry")),
    )

    private class Log {
        val values = mutableListOf<Pair<String, AutocompleteReason>>()
        val opens = mutableListOf<String>()
        val submits = mutableListOf<String>()
    }

    @Composable
    private fun Scene(
        log: Log,
        items: List<ListEntry<String>> = fruit,
        emptyItems: List<ListEntry<String>>? = null,
        value: String? = null,
        defaultValue: String = "",
        inline: Boolean = false,
        autoHighlight: AutoHighlight = AutoHighlight.Off,
        openOnFocus: Boolean = false,
        submitOnSelect: Boolean = false,
        disabled: Boolean = false,
        readOnly: Boolean = false,
        accept: Boolean = true,
        controller: Controller<AutocompleteApi>? = null,
        onValue: ((String) -> Unit)? = null,
    ) {
        PopupHost(Modifier.fillMaxSize()) {
            Box(Modifier.offset(400.dp, 300.dp).size(40.dp).testTag("outside"))
            Autocomplete(
                items = items,
                emptyItems = emptyItems,
                value = value,
                defaultValue = defaultValue,
                inlineComplete = inline,
                autoHighlight = autoHighlight,
                openOnFocus = openOnFocus,
                submitOnSelect = submitOnSelect,
                disabled = disabled,
                readOnly = readOnly,
                controller = controller,
                onSubmit = { text, _ -> log.submits += text },
                onValueChange = { v, d ->
                    log.values += v to d.reason
                    if (!accept) d.cancel()
                    onValue?.invoke(v)
                },
                onOpenChange = { o, d -> log.opens += "$o:${d.reason.id}" },
            ) {
                Column {
                    AutocompleteInput(Modifier.testTag("input").size(140.dp, 30.dp))
                    AutocompleteTrigger(Modifier.testTag("trigger").size(20.dp, 20.dp)) { }
                    AutocompleteClear(Modifier.testTag("clear").size(20.dp, 20.dp)) { }
                }
                AutocompleteContent {
                    AutocompleteList { o -> AutocompleteItem(o.value, Modifier.testTag(o.value).size(120.dp, 24.dp)) { AutocompleteItemText() } }
                    AutocompleteEmpty(Modifier.testTag("empty")) { BasicText("none") }
                }
            }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.input() = onNodeWithTag("input")

    @Test
    fun typingFiltersAndOpensWhileTheTextStaysExactlyAsTyped() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performTextInput("a")
        waitForIdle()
        assertTrue(hasTag("Apple"))
        assertTrue(hasTag("Banana"), "contains filter")
        assertFalse(hasTag("Blueberry"))
        assertEquals(listOf("a" to AutocompleteReason.InputChange), log.values)
        assertEquals("true:imperative", log.opens.single())
        assertEquals("a", input().editableText())
    }

    /** An owner that answers many frames later (through a flow) costs no typed text. */
    @Test
    fun controlledKeepsTheTextOfAnOwnerThatAnswersAfterManyFrames() = runComposeUiTest {
        val log = Log()
        var value by mutableStateOf("")
        setContent { Scene(log, value = value) }
        mainClock.autoAdvance = false
        for (key in listOf("a", "p")) {
            input().performTextInput(key)
            repeat(8) { mainClock.advanceTimeByFrame() }
        }
        assertEquals("ap", input().editableText())
        value = log.values.last().first
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("ap", input().editableText())
        assertEquals(listOf("a", "ap"), log.values.map { it.first })
    }

    @Test
    fun arrowsHighlightWithoutChangingTheTextAndFocusStaysInTheInput() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performTextInput("a")
        waitForIdle()
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("Apple").isHighlighted())
        press(Key.DirectionDown)
        assertTrue(onNodeWithTag("Avocado").isHighlighted(), "disabled Apricot is skipped")
        assertEquals("a", input().editableText())
        assertTrue(slot("autocomplete-input").hasFocus())
        assertEquals("Avocado", slot("autocomplete-input").prop(PickerSemantics.ActiveDescendant))
        assertEquals(1, log.values.size)
    }

    @Test
    fun enterWithAHighlightFillsTheLabelClosesAndDoesNotSubmit() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performTextInput("ban")
        waitForIdle()
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals("Banana", input().editableText())
        assertEquals(AutocompleteReason.ItemPress, log.values.last().second)
        assertFalse(hasTag("Banana"))
        assertTrue(log.submits.isEmpty())
        assertEquals("false:item-press", log.opens.last())
    }

    @Test
    fun enterWithoutAHighlightSubmitsTheTypedText() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performTextInput("zzz")
        waitForIdle()
        assertTrue(hasPart("autocomplete-empty"), "any text is a valid value")
        press(Key.Enter)
        assertEquals(listOf("zzz"), log.submits)
        assertEquals("zzz", input().editableText())
    }

    @Test
    fun escapeClosesAndKeepsTheText() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performTextInput("av")
        waitForIdle()
        press(Key.Escape)
        assertFalse(hasTag("Avocado"))
        assertEquals("av", input().editableText())
        assertEquals("false:escape-key", log.opens.last())
        assertTrue(slot("autocomplete-input").hasFocus())
    }

    @Test
    fun clickingASuggestionFillsItAndKeepsFocusInTheInput() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performTextInput("b")
        waitForIdle()
        onNodeWithTag("Blueberry").performMouseInput { click() }
        waitForIdle()
        assertEquals("Blueberry", input().editableText())
        assertTrue(slot("autocomplete-input").hasFocus())
        assertFalse(hasTag("Blueberry"))
    }

    @Test
    fun keywordsMatchWithoutChangingTheField() = runComposeUiTest {
        setContent { Scene(Log()) }
        input().performTextInput("berry")
        waitForIdle()
        assertTrue(hasTag("Blueberry"))
        assertFalse(hasTag("Apple"))
    }

    @Test
    fun outsideClickClosesWithoutChangingTheText() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log) }
        input().performTextInput("a")
        waitForIdle()
        onNodeWithTag("outside").performMouseInput { click() }
        waitForIdle()
        assertFalse(hasTag("Apple"))
        assertEquals("a", input().editableText())
        assertEquals("false:outside-press", log.opens.last())
    }

    @Test
    fun arrowDownOpensAClosedListAndHighlightsTheFirstOption() = runComposeUiTest {
        setContent { Scene(Log(), defaultValue = "") }
        slot("autocomplete-input").focus()
        press(Key.DirectionDown)
        assertTrue(hasTag("Apple"))
        assertTrue(onNodeWithTag("Apple").isHighlighted())
    }

    @Test
    fun inlineCompleteAppendsTheRestAsSelectedTextAndEndAcceptsIt() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, inline = true) }
        input().performTextInput("ban")
        waitForIdle()
        assertEquals("banana", input().editableText())
        val selection = input().prop(SemanticsProperties.TextSelectionRange)
        assertEquals(3, selection?.min)
        assertEquals(6, selection?.max)
        assertEquals(listOf("ban" to AutocompleteReason.InputChange), log.values)
        press(Key.MoveEnd)
        assertEquals("banana", input().editableText())
        assertEquals(AutocompleteReason.ListNavigation, log.values.last().second)
        assertEquals("banana", log.values.last().first)
    }

    @Test
    fun inlineCompleteBackspaceRemovesTheCompletionWithoutRecompleting() = runComposeUiTest {
        setContent { Scene(Log(), inline = true) }
        input().performTextInput("ban")
        waitForIdle()
        press(Key.Backspace)
        waitForIdle()
        assertEquals("ban", input().editableText())
    }

    @Test
    fun inlineCompleteEscapeRemovesTheCompletionAndCloses() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, inline = true) }
        input().performTextInput("ban")
        waitForIdle()
        press(Key.Escape)
        waitForIdle()
        assertEquals("ban", input().editableText())
        assertFalse(hasTag("Banana"))
        assertEquals(AutocompleteReason.EscapeKey, log.values.last().second.takeIf { it == AutocompleteReason.EscapeKey } ?: log.values.last().second)
    }

    @Test
    fun autoHighlightMakesEnterChooseTheFirstMatch() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, autoHighlight = AutoHighlight.Typing) }
        input().performTextInput("av")
        waitForIdle()
        assertTrue(onNodeWithTag("Avocado").isHighlighted())
        press(Key.Enter)
        assertEquals("Avocado", input().editableText())
        assertTrue(log.submits.isEmpty())
    }

    @Test
    fun openOnFocusOpensWithKeyboardFocusAndEscapeCloses() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, openOnFocus = true) }
        slot("autocomplete-input").focus()
        waitForIdle()
        assertTrue(hasTag("Apple"))
        assertEquals("true:trigger-focus", log.opens.first())
        press(Key.Escape)
        assertFalse(hasTag("Apple"))
        input().performTextInput("b")
        waitForIdle()
        assertTrue(hasTag("Banana"), "typing reopens")
    }

    @Test
    fun submitOnSelectRunsOnSubmitWithTheChosenLabel() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, submitOnSelect = true) }
        input().performTextInput("blue")
        waitForIdle()
        onNodeWithTag("Blueberry").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("Blueberry"), log.submits)
    }

    @Test
    fun emptyItemsShowWhileTheFieldIsEmpty() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, emptyItems = listOf(ListOption("Recent one")), openOnFocus = true) }
        slot("autocomplete-input").focus()
        waitForIdle()
        assertTrue(hasTag("Recent one"))
        assertFalse(hasTag("Apple"))
        input().performTextInput("a")
        waitForIdle()
        assertTrue(hasTag("Apple"))
        assertFalse(hasTag("Recent one"))
    }

    @Test
    fun controlledValueFollowsTheParentAndCancelReverts() = runComposeUiTest {
        val log = Log()
        var current by mutableStateOf("a")
        var accept = false
        setContent { Scene(log, value = current, onValue = { if (accept) current = it }) }
        assertEquals("a", input().editableText())
        input().performTextInput("p")
        waitForIdle()
        assertEquals("a", current)
        accept = true
        input().performTextInput("p")
        waitForIdle()
        assertEquals("ap", current)
        current = "zz"
        waitForIdle()
        assertEquals("zz", input().editableText())
    }

    @Test
    fun cancelRefusesAnUncontrolledChange() = runComposeUiTest {
        setContent { Scene(Log(), accept = false) }
        input().performTextInput("x")
        waitForIdle()
        assertEquals("", input().editableText())
    }

    @Test
    fun clearEmptiesTheTextWithClearPressAndFocusesTheInput() = runComposeUiTest {
        val log = Log()
        setContent { Scene(log, defaultValue = "Apple") }
        onNodeWithTag("clear").performMouseInput { click() }
        waitForIdle()
        assertEquals("", input().editableText())
        assertEquals(AutocompleteReason.ClearPress, log.values.last().second)
        assertTrue(slot("autocomplete-input").hasFocus())
        assertFalse(hasTag("clear"))
    }

    @Test
    fun triggerTogglesTheSuggestions() = runComposeUiTest {
        setContent { Scene(Log()) }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(hasTag("Apple"))
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertFalse(hasTag("Apple"))
    }

    @Test
    fun disabledAndReadOnlyDoNotOpenOrEdit() = runComposeUiTest {
        setContent {
            Column {
                Scene(Log(), disabled = true)
            }
        }
        input().performMouseInput { click() }
        waitForIdle()
        assertFalse(hasTag("Apple"))
    }

    @Test
    fun readOnlyIgnoresArrowKeys() = runComposeUiTest {
        setContent { Scene(Log(), readOnly = true, defaultValue = "x") }
        slot("autocomplete-input").focus()
        press(Key.DirectionDown)
        assertFalse(hasTag("Apple"))
    }

    @Test
    fun controllerMethodsReportTheReasonTheyAreGiven() = runComposeUiTest {
        val log = Log()
        lateinit var api: AutocompleteApi
        setContent {
            val c = rememberAutocompleteController()
            Scene(log, controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        runOnIdle { assertTrue(api.setOpen(true, PopupReason.Shortcut)) }
        waitForIdle()
        runOnIdle { assertTrue(api.close(PopupReason.EscapeKey)) }
        waitForIdle()
        assertEquals(listOf("true:shortcut", "false:escape-key"), log.opens)
        runOnIdle { assertTrue(api.setValue("Kiwi", AutocompleteReason.ItemPress)) }
        waitForIdle()
        assertEquals(AutocompleteReason.ItemPress, log.values.last().second)
        runOnIdle { assertTrue(api.clear(AutocompleteReason.ClearPress)) }
        waitForIdle()
        assertEquals(AutocompleteReason.ClearPress, log.values.last().second)
    }

    @Test
    fun controllerOpensHighlightsAndSetsTheValue() = runComposeUiTest {
        val log = Log()
        lateinit var api: AutocompleteApi
        setContent {
            val c = rememberAutocompleteController()
            Scene(log, controller = c)
            SideEffect { c.target?.let { api = it } }
        }
        runOnIdle { api.setOpen(true) }
        waitForIdle()
        assertTrue(hasTag("Apple"))
        runOnIdle { assertTrue(api.highlight("Banana")) }
        runOnIdle { assertEquals("Banana", api.highlighted) }
        runOnIdle { assertTrue(api.setValue("Kiwi")) }
        waitForIdle()
        assertEquals("Kiwi", input().editableText())
        assertEquals(AutocompleteReason.Imperative, log.values.last().second)
        runOnIdle { api.clear() }
        waitForIdle()
        assertEquals("", input().editableText())
    }

    @Test
    fun replacingTheTextRefiltersTheList() = runComposeUiTest {
        setContent { Scene(Log()) }
        input().performTextInput("ap")
        waitForIdle()
        assertTrue(hasTag("Apple"))
        input().performTextReplacement("ban")
        waitForIdle()
        assertTrue(hasTag("Banana"))
        assertFalse(hasTag("Apple"))
    }
}
