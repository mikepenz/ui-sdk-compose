package com.mikepenz.uisdk.components.listpopup

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.list.ListOption
import kotlinx.coroutines.awaitCancellation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Keys pressed while an input method composes belong to the input method (`isComposing`). */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class PickerCompositionTest {
    private val items = listOf(ListOption("a", "nia"), ListOption("b", "nib"))
    private var request: PlatformTextInputMethodRequest? = null
    private val events = mutableListOf<String>()

    @Composable
    private fun Intercept(content: @Composable () -> Unit) {
        InterceptPlatformTextInput({ r, _ ->
            request = r
            awaitCancellation()
        }) { PopupHost(Modifier.fillMaxSize()) { content() } }
    }

    /** Arrows, Enter and [ignored] do nothing while composing; [keys] act once composition ends. */
    private fun ComposeUiTest.composingIgnoresKeys(
        input: String,
        keys: List<Key> = listOf(Key.DirectionDown, Key.Enter),
        ignored: List<Key> = emptyList(),
    ) {
        slot(input).focus()
        waitForIdle()
        runOnIdle { request!!.editText { setComposingText("ni", 1) } }
        waitForIdle()
        val before = events.toList()
        for (key in listOf(Key.DirectionDown, Key.DirectionUp, Key.Enter) + ignored) press(key)
        assertEquals(before, events)
        runOnIdle { request!!.editText { finishComposingText() } }
        waitForIdle()
        events.clear()
        for (key in keys) press(key)
        assertTrue(events.any { it.startsWith("chosen") }, "$events")
    }

    @Test
    fun command() = runComposeUiTest {
        setContent {
            Intercept {
                Command(
                    items = items.map { CommandAction(it.value, it.label) },
                    onValueChange = { v, _ -> events += "highlight:$v" },
                    onAction = { v, _ -> events += "chosen:$v" },
                    onQueryChange = { q, _ -> events += "query:$q" },
                ) {
                    Column {
                        CommandInput(Modifier.size(160.dp, 28.dp))
                        CommandList { o -> CommandItem(o.value, Modifier.size(160.dp, 24.dp)) { CommandItemText() } }
                    }
                }
            }
        }
        composingIgnoresKeys("command-input", ignored = listOf(Key.Escape))
    }

    @Test
    fun autocomplete() = runComposeUiTest {
        setContent {
            Intercept {
                Autocomplete(
                    items = items,
                    onHighlight = { k, _ -> if (k != null) events += "highlight:$k" },
                    onSubmit = { text, _ -> events += "submit:$text" },
                    onValueChange = { v, _ -> if (v == "nib") events += "chosen:b" },
                    onOpenChange = { o, _ -> events += "open:$o" },
                ) {
                    AutocompleteInput(Modifier.size(160.dp, 28.dp))
                    AutocompleteContent {
                        AutocompleteList { o -> AutocompleteItem(o.value, Modifier.size(160.dp, 24.dp)) { AutocompleteItemText() } }
                    }
                }
            }
        }
        composingIgnoresKeys("autocomplete-input", listOf(Key.DirectionDown, Key.DirectionDown, Key.Enter))
    }

    @Test
    fun combobox() = runComposeUiTest {
        setContent {
            Intercept {
                Combobox(
                    items = items,
                    onValueChange = { v, _ -> events += "chosen:$v" },
                    onHighlight = { k, _ -> if (k != null) events += "highlight:$k" },
                    onOpenChange = { o, _ -> events += "open:$o" },
                ) {
                    ComboboxInput(Modifier.size(160.dp, 28.dp))
                    ComboboxContent {
                        ComboboxList { o -> ComboboxItem(o.value, Modifier.size(160.dp, 24.dp)) { ComboboxItemText() } }
                    }
                }
            }
        }
        composingIgnoresKeys("combobox-input", listOf(Key.DirectionDown, Key.DirectionDown, Key.Enter))
    }

    @Test
    fun selectSearch() = runComposeUiTest {
        setContent {
            Intercept {
                Select(
                    items = items,
                    defaultOpen = true,
                    onValueChange = { v, _ -> events += "chosen:$v" },
                    onHighlight = { k, _ -> if (k != null) events += "highlight:$k" },
                    onOpenChange = { o, _ -> events += "open:$o" },
                ) {
                    SelectTrigger(Modifier.size(160.dp, 28.dp)) { }
                    SelectContent {
                        SelectInput(Modifier.size(160.dp, 28.dp))
                        SelectList { o -> SelectItem(o.value, Modifier.size(160.dp, 24.dp)) { SelectItemText() } }
                    }
                }
            }
        }
        waitForIdle()
        composingIgnoresKeys("select-input")
    }
}
