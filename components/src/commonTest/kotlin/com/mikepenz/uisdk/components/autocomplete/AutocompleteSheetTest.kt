package com.mikepenz.uisdk.components.autocomplete

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.editableText
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.listpopup.hasPart
import com.mikepenz.uisdk.components.listpopup.hasTag
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.popup.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** An autocomplete shown as a sheet puts its input in the sheet's header by itself, as a autocomplete does. */
@OptIn(ExperimentalTestApi::class)
class AutocompleteSheetTest {
    private val items: List<ListEntry<String>> = listOf(ListOption("bug", "Bug"), ListOption("docs", "Docs"))

    private fun ComposeUiTest.scene(presentation: Presentation = Presentation.Sheet, openOnFocus: Boolean = false) {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Autocomplete(items = items, presentation = presentation, openOnFocus = openOnFocus) {
                    Column {
                        AutocompleteInput(Modifier.testTag("input").size(200.dp, 30.dp))
                        AutocompleteTrigger(Modifier.testTag("trigger").size(30.dp)) { }
                    }
                    AutocompleteContent {
                        AutocompleteList { o -> AutocompleteItem(o.value, Modifier.testTag(o.value).size(200.dp, 30.dp)) { AutocompleteItemText() } }
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.pageInput() = slot("autocomplete-input")

    private fun ComposeUiTest.headerInput() = slot("autocomplete-sheet-input")

    @Test
    fun theInputMovesIntoTheSheetHeaderAndBack() = runComposeUiTest {
        scene()
        assertFalse(hasPart("autocomplete-sheet-input"))
        pageInput().performMouseInput { click() }
        waitForIdle()
        // One input for tests, agents and screen readers, with the page input's own modifier.
        assertFalse(hasPart("autocomplete-input"))
        headerInput().assertExists()
        onNodeWithTag("input").assertExists()
        assertTrue(headerInput().hasFocus())
        headerInput().performTextInput("do")
        waitForIdle()
        assertTrue(hasTag("docs") && !hasTag("bug"))
        press(Key.DirectionDown)
        press(Key.Enter)
        waitForIdle()
        assertFalse(hasPart("autocomplete-content"))
        assertFalse(hasPart("autocomplete-sheet-input"))
        assertEquals("Docs", pageInput().editableText())
        assertTrue(pageInput().hasFocus())
    }

    @Test
    fun aKeyboardOpeningKeepsFocusInTheInput() = runComposeUiTest {
        scene()
        pageInput().focus()
        press(Key.DirectionDown)
        waitForIdle()
        assertTrue(headerInput().hasFocus())
        press(Key.Escape)
        waitForIdle()
        assertFalse(hasPart("autocomplete-content"))
        assertTrue(pageInput().hasFocus())
    }

    @Test
    fun aTouchOpeningLeavesTheKeyboardClosedUntilTheHeaderInputIsTapped() = runComposeUiTest {
        scene()
        pageInput().performTouchInput { click() }
        waitForIdle()
        assertTrue(hasPart("autocomplete-content"))
        assertFalse(headerInput().hasFocus())
        headerInput().performTouchInput { click() }
        waitForIdle()
        assertTrue(headerInput().hasFocus())
        assertTrue(hasPart("autocomplete-content"))
        onNodeWithTag("docs").performTouchInput { click() }
        waitForIdle()
        assertFalse(hasPart("autocomplete-content"))
        assertEquals("Docs", pageInput().editableText())
        assertFalse(pageInput().hasFocus())
    }

    @Test
    fun aTouchOnTheTriggerDoesNotFocusTheInput() = runComposeUiTest {
        scene()
        onNodeWithTag("trigger").performTouchInput { click() }
        waitForIdle()
        assertTrue(hasPart("autocomplete-content"))
        assertFalse(headerInput().hasFocus())
    }

    @Test
    fun aPopoverKeepsTheInputInThePage() = runComposeUiTest {
        scene(Presentation.Popover)
        pageInput().performMouseInput { click() }
        waitForIdle()
        assertTrue(hasPart("autocomplete-content"))
        assertFalse(hasPart("autocomplete-sheet-input"))
        assertTrue(pageInput().hasFocus())
    }

    @Test
    fun anInputComposedInTheContentStaysWhereItIs() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Autocomplete(items = items, presentation = Presentation.Sheet) {
                    val root = this
                    AutocompleteTrigger(Modifier.testTag("trigger").size(30.dp)) { }
                    AutocompleteContent {
                        Column {
                            root.AutocompleteInput(Modifier.size(200.dp, 30.dp))
                            AutocompleteList { o -> AutocompleteItem(o.value) { AutocompleteItemText() } }
                        }
                    }
                }
            }
        }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(hasPart("autocomplete-input"))
        assertFalse(hasPart("autocomplete-sheet-input"))
    }

    @Test
    fun focusComingBackFromTheSheetDoesNotOpenItAgain() = runComposeUiTest {
        scene(openOnFocus = true)
        pageInput().focus()
        waitForIdle()
        assertTrue(hasPart("autocomplete-content"))
        assertTrue(headerInput().hasFocus())
        press(Key.Escape)
        waitForIdle()
        assertTrue(pageInput().hasFocus())
        assertFalse(hasPart("autocomplete-content"))
    }
}
