package com.mikepenz.uisdk.components.combobox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.mainRoot
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.listpopup.hasPart
import com.mikepenz.uisdk.components.listpopup.hasTag
import com.mikepenz.uisdk.components.listpopup.press
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.popup.Presentation
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ComboboxExtrasTest {
    private val labels: List<ListEntry<String>> = listOf(ListOption("bug", "Bug"), ListOption("docs", "Docs"))

    @Test
    fun createRowRunsTheHandlerAndShowsPendingAndError() = runComposeUiTest {
        val items = mutableStateListOf<ListOption<String>>(ListOption("bug", "Bug"), ListOption("docs", "Docs"))
        var value by mutableStateOf(setOf<String>())
        var gate = CompletableDeferred<Unit>()
        var state: ComboboxCreateState? = null
        val created = mutableListOf<String>()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Combobox(items = items.toList(), value = Controlled(value.firstOrNull()), onValueChange = { v, _ -> value = setOfNotNull(v) }) {
                    ComboboxInput(Modifier.testTag("input").size(200.dp, 30.dp))
                    ComboboxContent {
                        Column {
                            ComboboxList { o -> ComboboxItem(o.value, Modifier.testTag(o.value)) { ComboboxItemText() } }
                            ComboboxCreate(
                                value = "__new__",
                                onCreate = { query ->
                                    created += query
                                    gate.await()
                                    items += ListOption(query, query)
                                    value = setOf(query)
                                },
                                modifier = Modifier.testTag("create"),
                                minLength = 2,
                            ) {
                                state = it
                                BasicText("Create ${it.query}")
                            }
                            ComboboxEmpty { BasicText("Nothing") }
                        }
                    }
                }
            }
        }
        onNodeWithTag("input").performMouseInput { click() }
        onNodeWithTag("input").performTextInput("B")
        waitForIdle()
        assertTrue(!hasTag("create"), "below minLength")
        onNodeWithTag("input").performTextInput("ug")
        waitForIdle()
        assertTrue(!hasTag("create"), "an option is named like the query")
        onNodeWithTag("input").performTextInput("fix")
        waitForIdle()
        assertTrue(hasTag("create"))
        assertTrue(!hasTag("bug"))
        onNodeWithText("Nothing").assertExists()
        press(Key.DirectionDown)
        assertEquals(true, state?.highlighted)
        press(Key.Enter)
        assertEquals(listOf("Bugfix"), created)
        assertEquals(true, state?.pending)
        press(Key.Enter)
        assertEquals(1, created.size, "a pending creation is not started twice")
        gate.completeExceptionally(IllegalStateException("offline"))
        waitForIdle()
        assertEquals("offline", state?.error?.message)
        assertEquals(false, state?.pending)
        gate = CompletableDeferred()
        press(Key.DirectionDown)
        press(Key.Enter)
        gate.complete(Unit)
        waitForIdle()
        assertEquals(setOf("Bugfix"), value)
        assertTrue(!hasPart("combobox-content"), "closes once the handler selected it")
        onNodeWithTag("input").assertExists()
        onNodeWithText("Bugfix").assertExists()
    }

    @Test
    fun chipsThatDoNotFitAreCounted() = runComposeUiTest {
        var overflow: ComboboxOverflowState? = null
        val value = mutableStateOf(setOf("a", "b", "c", "d", "e"))
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                MultiCombobox(
                    items = value.value.map { ListOption(it, it) },
                    value = value.value,
                    onValueChange = { v, _ -> value.value = v },
                ) {
                    Row {
                        ComboboxChipsOverflow(
                            chip = { v -> ComboboxChip(v, Modifier.testTag("chip-$v").size(40.dp, 20.dp)) { BasicText(it.label) } },
                            modifier = Modifier.width(110.dp),
                        ) {
                            overflow = it
                            BasicText("+${it.count}", Modifier.testTag("more").size(20.dp, 20.dp))
                        }
                        ComboboxInput(Modifier.testTag("input").size(80.dp, 20.dp))
                    }
                }
            }
        }
        assertTrue(hasTag("chip-a") && hasTag("chip-b"))
        assertTrue(!hasTag("chip-c"), "does not fit beside the indicator")
        assertEquals(ComboboxOverflowState(3, listOf("c", "d", "e")), overflow)
        // Everything fits: no indicator.
        value.value = setOf("a", "b")
        waitForIdle()
        assertTrue(!hasTag("more"))
    }

    @Test
    fun sheetInputTypesIntoTheSameQueryAndRemovedChipsAreAnnounced() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                MultiCombobox(items = labels, presentation = Presentation.Sheet,) {
                    ComboboxInput(Modifier.testTag("input").size(200.dp, 30.dp))
                    ComboboxValue { s -> Column { s.value.forEach { v -> ComboboxChipRemove(v, Modifier.testTag("x-$v").size(20.dp)) { } } } }
                    ComboboxContent {
                        Column {
                            ComboboxList { o -> ComboboxItem(o.value, Modifier.testTag(o.value).size(200.dp, 30.dp)) { ComboboxItemText() } }
                        }
                    }
                }
            }
        }
        onNodeWithTag("input").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input").performMouseInput { click() }
        onNodeWithTag("input").performTextInput("do")
        waitForIdle()
        assertTrue(hasTag("docs") && !hasTag("bug"))
        mainClock.advanceTimeBy(600)
        onNode(hasContentDescription("1 result")).assertExists()
        press(Key.DirectionDown)
        press(Key.Enter)
        assertTrue(hasPart("combobox-content"))
        press(Key.Escape)
        assertTrue(!hasPart("combobox-content"))
        onNodeWithTag("x-docs").performMouseInput { click() }
        waitForIdle()
        onNode(hasContentDescription("Docs removed")).assertExists()
    }

    @Test
    fun modalOnlyClosesOnAPressOutsideAndKeepsTheInputUsable() = runComposeUiTest {
        var behind = 0
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Box(Modifier.offset(300.dp, 0.dp).size(60.dp).testTag("behind").clickable { behind++ })
                Combobox(items = labels, modal = OverlayModal.True) {
                    ComboboxInput(Modifier.testTag("input").size(200.dp, 30.dp))
                    ComboboxValueIcon(Modifier.testTag("icon")) { BasicText("icon") }
                    ComboboxContent {
                        ComboboxList { o -> ComboboxItem(o.value, Modifier.testTag(o.value).size(200.dp, 30.dp)) { ComboboxItemText() } }
                    }
                }
            }
        }
        onNodeWithTag("input").performMouseInput { click() }
        onNodeWithTag("input").performTextInput("d")
        waitForIdle()
        assertTrue(hasTag("docs"))
        mainRoot().performMouseInput { click(Offset(330f, 30f)) }
        waitForIdle()
        assertEquals(0, behind)
        assertTrue(!hasTag("docs"))
        onNodeWithTag("input").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("docs").performMouseInput { click() }
        waitForIdle()
        onNodeWithText("icon").assertExists()
        slot("combobox-value-icon").assertExists()
    }

    @Test
    fun selectAllAndFilteredItemsLeaveTheCreateRowOut() = runComposeUiTest {
        var value by mutableStateOf(setOf<String>())
        var filtered = -1
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                MultiCombobox(items = labels, value = value, onValueChange = { v, _ -> value = v }) {
                    ComboboxInput(Modifier.testTag("input").size(200.dp, 30.dp))
                    ComboboxContent {
                        filtered = filteredItems.size
                        Column {
                            ComboboxSelectAll(Modifier.testTag("all").size(200.dp, 30.dp)) {}
                            ComboboxList { o -> ComboboxItem(o.value) { ComboboxItemText() } }
                            ComboboxCreate(value = "__new__", onCreate = {}) { BasicText("Create") }
                        }
                    }
                }
            }
        }
        onNodeWithTag("input").performMouseInput { click() }
        onNodeWithTag("input").performTextInput("o")
        waitForIdle()
        assertEquals(1, filtered)
        onNodeWithTag("all").performMouseInput { click() }
        waitForIdle()
        assertEquals(setOf("docs"), value)
    }
}
