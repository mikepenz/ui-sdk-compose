package com.mikepenz.uisdk.components.listpopup

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals

/** Match counts are spoken by default, unless a Status part speaks them or `announcement` returns `null`. */
@OptIn(ExperimentalTestApi::class)
class ListAnnouncementTest {
    private val fruit: List<ListEntry<String>> = listOf(ListOption("apple", "Apple"), ListOption("banana", "Banana"))
    private val silent: (ListAnnouncement) -> String? = { null }

    /** Opens the list at the input and types [text]; the clock is held, so the pause is the test's to pass. */
    private fun ComposeUiTest.type(text: String) {
        onNodeWithTag("input").performMouseInput { click() }
        waitForIdle()
        mainClock.autoAdvance = false
        onNodeWithTag("input").performTextInput(text)
        mainClock.advanceTimeByFrame()
    }

    private fun ComposeUiTest.pause(millis: Long = 600) {
        mainClock.advanceTimeBy(millis)
    }

    private fun ComposeUiTest.spoken(text: String): Boolean = onAllNodes(hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    /** What the announcement region of [prefix] holds. */
    private fun ComposeUiTest.region(prefix: String = "combobox"): String =
        slot("$prefix-announcement").prop(SemanticsProperties.ContentDescription)!!.single()

    private fun ComposeUiTest.combobox(
        announcement: ((ListAnnouncement) -> String?)? = null,
        status: Boolean = false,
        empty: Boolean = false,
        optionsStatus: () -> OptionsStatus = { OptionsStatus.Idle },
    ) {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Combobox(items = fruit, status = optionsStatus(), announcement = announcement ?: { defaultListAnnouncement(it) }) {
                    ComboboxInput(Modifier.testTag("input").size(200.dp, 30.dp))
                    ComboboxContent {
                        Column {
                            ComboboxList { o -> ComboboxItem(o.value) { ComboboxItemText() } }
                            if (status) ComboboxStatus { BasicText("status") }
                            if (empty) ComboboxEmpty { BasicText("Nothing") }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun comboboxCountsMatchesOnceTypingPauses() = runComposeUiTest {
        combobox()
        type("b")
        pause(300)
        assertEquals("", region(), "still typing")
        onNodeWithTag("input").performTextInput("an")
        pause(300)
        assertEquals("", region(), "the pause starts over at every key")
        pause(300)
        assertEquals("1 result", region())
    }

    @Test
    fun theSameCountIsSaidAgainAfterMoreTyping() = runComposeUiTest {
        combobox()
        type("ba")
        pause()
        assertEquals("1 result", region())
        onNodeWithTag("input").performTextInput("n")
        pause(100)
        assertEquals("", region(), "cleared, so the same words are a change again")
        pause()
        assertEquals("1 result", region())
    }

    @Test
    fun openingAListSaysNothingAndClosingClearsTheCount() = runComposeUiTest {
        combobox()
        onNodeWithTag("input").performMouseInput { click() }
        waitForIdle()
        mainClock.autoAdvance = false
        pause(2_000)
        assertEquals("", region())
        onNodeWithTag("input").performTextInput("ban")
        pause()
        assertEquals("1 result", region())
        press(Key.Escape)
        pause()
        assertEquals("", region())
        press(Key.DirectionDown)
        pause(2_000)
        assertEquals("", region(), "reopened, nothing typed")
    }

    @Test
    fun loadingResultsAreSaidAgainWhenTheyArrive() = runComposeUiTest {
        var status by mutableStateOf(OptionsStatus.Idle)
        combobox(optionsStatus = { status })
        type("ban")
        status = OptionsStatus.Loading
        pause()
        assertEquals("Loading", region())
        status = OptionsStatus.Idle
        mainClock.advanceTimeByFrame()
        pause()
        assertEquals("1 result", region())
    }

    @Test
    fun anEmptyPartSaysNoMatchItself() = runComposeUiTest {
        combobox(empty = true)
        type("zz")
        pause()
        assertEquals("", region())
    }

    @Test
    fun noMatchIsSaidWithoutAnEmptyPart() = runComposeUiTest {
        combobox()
        type("zz")
        pause()
        assertEquals("No results", region())
    }

    @Test
    fun aNullAnnouncementSaysNothing() = runComposeUiTest {
        combobox(announcement = silent)
        type("ban")
        pause()
        check(!spoken("1 result"))
    }

    @Test
    fun aStatusPartSpeaksInstead() = runComposeUiTest {
        combobox(status = true)
        type("ban")
        pause()
        check(!spoken("1 result"))
    }

    @Test
    fun autocompleteCountsMatchesByDefault() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Autocomplete(items = fruit.map { ListOption((it as ListOption<String>).value, it.label) }, defaultValue = "a") {
                    AutocompleteInput(Modifier.testTag("input").size(200.dp, 30.dp))
                    AutocompleteContent { AutocompleteList { o -> AutocompleteItem(o.value) { AutocompleteItemText() } } }
                }
            }
        }
        onNodeWithTag("input").performMouseInput { click() }
        waitForIdle()
        mainClock.autoAdvance = false
        pause(2_000)
        assertEquals("", region("autocomplete"), "opening over text that is already there")
        onNodeWithTag("input").performTextReplacement("ban")
        pause()
        assertEquals("1 result", region("autocomplete"))
    }

    @Test
    fun commandCountsMatchesByDefault() = runComposeUiTest {
        setContent {
            Command(items = listOf(CommandAction("apple", "Apple"), CommandAction("banana", "Banana"))) {
                Column {
                    CommandInput(Modifier.testTag("input").size(200.dp, 30.dp))
                    CommandList { o -> CommandItem(o.value) { CommandItemText() } }
                }
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        pause(2_000)
        assertEquals("", region("command"))
        type("ban")
        pause()
        assertEquals("1 result", region("command"))
    }

    @Test
    fun selectCountsSearchMatchesByDefaultAndSaysNothingWithoutASearch() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Column {
                    Select(items = fruit) {
                        SelectTrigger(Modifier.testTag("searchable").size(120.dp, 30.dp)) { SelectValue(placeholder = "Pick") }
                        SelectContent {
                            Column {
                                SelectInput(Modifier.testTag("input").size(120.dp, 30.dp))
                                SelectList { o -> SelectItem(o.value) { SelectItemText() } }
                            }
                        }
                    }
                }
            }
        }
        onNodeWithTag("searchable").performMouseInput { click() }
        waitForIdle()
        mainClock.autoAdvance = false
        pause(2_000)
        assertEquals("", region("select"), "opening says nothing")
        onNodeWithTag("input").performTextInput("ban")
        pause()
        assertEquals("1 result", region("select"))
    }
}
