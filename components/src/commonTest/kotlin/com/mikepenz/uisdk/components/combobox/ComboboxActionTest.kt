@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.combobox

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.listpopup.act
import com.mikepenz.uisdk.components.listpopup.actions
import com.mikepenz.uisdk.components.listpopup.declarations
import com.mikepenz.uisdk.components.listpopup.item
import com.mikepenz.uisdk.components.listpopup.spec
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.popup.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ComboboxActionTest {
    private val fruit: List<ListEntry<String>> = listOf(
        ListOption("apple", "Apple"),
        ListOption("banana", "Banana"),
        ListOption("cherry", "Cherry", disabled = true),
    )
    private val values = mutableListOf<Triple<Set<String>, ComboboxReason, ChangeSource>>()
    private val queries = mutableListOf<Triple<String, ComboboxReason, ChangeSource>>()
    private val opens = mutableListOf<Pair<Boolean, ChangeSource>>()

    private var disabled by mutableStateOf(false)
    private var readOnly by mutableStateOf(false)
    private var cancel = false
    private var suppressed by mutableStateOf(false)

    private fun ComposeUiTest.show(
        trigger: Boolean = false,
        multiple: Boolean = false,
        maxSelected: Int? = null,
        defaultValue: Set<String> = emptySet(),
        presentation: Presentation = Presentation.Popover,
    ) {
        setContent {
            PopupHost(Modifier.fillMaxSize(), suppressed = suppressed) {
                Column {
                    val change: (Set<String>, ChangeDetails<ComboboxReason>) -> Unit = { v, d ->
                            values += Triple(v, d.reason, d.source)
                            if (cancel) d.cancel()
                        }
                    if (multiple) {
                        MultiCombobox(
                            items = fruit,
                            maxSelected = maxSelected,
                            defaultValue = defaultValue,
                            onValueChange = change,
                            onQueryChange = { q, d -> queries += Triple(q, d.reason, d.source) },
                            onOpenChange = { o, d -> opens += o to d.source },
                            disabled = disabled,
                            readOnly = readOnly,
                            presentation = presentation,
                        ) {
                            ComboboxInput(Modifier.size(200.dp, 30.dp))
                            if (trigger) ComboboxTrigger(Modifier.size(30.dp)) { BasicText("v") }
                            ComboboxContent { Column { ComboboxList { o -> ComboboxItem(o.value) { ComboboxItemText() } } } }
                        }
                    } else {
                        Combobox(
                            items = fruit,
                            defaultValue = defaultValue.firstOrNull(),
                            onValueChange = { key, details -> change(setOfNotNull(key), details) },
                            onQueryChange = { q, d -> queries += Triple(q, d.reason, d.source) },
                            onOpenChange = { o, d -> opens += o to d.source },
                            disabled = disabled,
                            readOnly = readOnly,
                            presentation = presentation,
                        ) {
                            ComboboxInput(Modifier.size(200.dp, 30.dp))
                            if (trigger) ComboboxTrigger(Modifier.size(30.dp)) { BasicText("v") }
                            ComboboxContent { Column { ComboboxList { o -> ComboboxItem(o.value) { ComboboxItemText() } } } }
                        }
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.text(): String = slot("combobox-input").prop(SemanticsProperties.EditableText)!!.text

    private fun ComposeUiTest.run(name: String, vararg args: String, on: String = "combobox-input"): String? = act(on, name, *args)

    private val expected = listOf(
        spec("setOpen", AgentArg("open")),
        spec("setValue", item(rest = true)),
        spec("clear"),
        spec("setQuery", AgentArg("query")),
    )
    private val once = mapOf("setOpen" to 1, "setValue" to 1, "clear" to 1, "setQuery" to 1)

    @Test
    fun theInputDeclaresItsRowAlsoWhileOpen() = runComposeUiTest {
        show()
        assertEquals(expected, actions("combobox-input").map { it.spec })
        assertNull(run("setOpen", "true"))
        waitForIdle()
        assertEquals(once, declarations())
    }

    @Test
    fun withATriggerItDeclaresAndTheInputDoesNot() = runComposeUiTest {
        show(trigger = true)
        assertEquals(expected, actions("combobox-trigger").map { it.spec })
        assertEquals(emptyList(), actions("combobox-input"))
        assertNull(run("setOpen", "true", on = "combobox-trigger"))
        waitForIdle()
        assertEquals(once, declarations())
    }

    @Test
    fun theInputOfASheetDeclaresWhileItIsShown() = runComposeUiTest {
        show(trigger = true, presentation = Presentation.Sheet)
        assertNull(run("setOpen", "true", on = "combobox-trigger"))
        waitForIdle()
        assertEquals(once, declarations())
        assertEquals(expected, actions("combobox-sheet-input").map { it.spec })
        assertNull(run("setOpen", "false", on = "combobox-sheet-input"))
        waitForIdle()
        assertEquals(once, declarations())
    }

    @Test
    fun itChoosesAndClearsAsTheAgentAndTheInputFollows() = runComposeUiTest {
        show()
        assertNull(run("setValue", "banana"))
        waitForIdle()
        assertEquals("Banana", text())
        assertNull(run("setValue", "banana"))
        assertNull(run("clear"))
        waitForIdle()
        assertEquals("", text())
        assertEquals(
            listOf(setOf("banana"), emptySet()).map { Triple(it, ComboboxReason.Imperative, ChangeSource.Agent) },
            values,
        )
    }

    @Test
    fun itTakesOnlyItsOwnEnabledKeysUpToTheLimit() = runComposeUiTest {
        show(multiple = true, maxSelected = 1, defaultValue = setOf("apple"))
        assertEquals(AgentRefusal.NO_OPTION, run("setValue", "mango"))
        assertEquals(AgentRefusal.DISABLED_OPTION, run("setValue", "cherry"))
        assertEquals(AgentRefusal.OUT_OF_RANGE, run("setValue", "apple", "banana"))
        assertEquals(emptyList(), values)
        // At the limit the other options are disabled for a press, but a replacement may still name them.
        assertNull(run("setValue", "banana"))
        assertEquals(setOf("banana"), values.single().first)
    }

    @Test
    fun aQueryFiltersAndOpensAsTheAgent() = runComposeUiTest {
        show(defaultValue = setOf("apple"))
        assertNull(run("setQuery", "ban"))
        waitForIdle()
        assertEquals("ban", text())
        slot("combobox-item").assertExists()
        assertEquals(listOf(true to ChangeSource.Agent), opens)
        assertEquals(Triple("ban", ComboboxReason.Imperative, ChangeSource.Agent), queries.last())
        // Searching empties nothing; closing puts the selection's label back.
        assertEquals(emptyList(), values)
        assertNull(run("setOpen", "false"))
        waitForIdle()
        assertEquals("Apple", text())
    }

    @Test
    fun aDisabledOrReadOnlyComboboxIsLeftAlone() = runComposeUiTest {
        show()
        val all = listOf("setOpen" to listOf("true"), "setValue" to listOf("apple"), "clear" to emptyList(), "setQuery" to listOf("a"))
        disabled = true
        waitForIdle()
        for ((name, args) in all) assertEquals(AgentRefusal.DISABLED, run(name, *args.toTypedArray()), name)
        disabled = false
        readOnly = true
        waitForIdle()
        for ((name, args) in all) assertEquals(AgentRefusal.READ_ONLY, run(name, *args.toTypedArray()), name)
        assertEquals(emptyList(), values)
        assertEquals(emptyList(), queries)
        assertEquals(emptyList(), opens)
    }

    @Test
    fun aCanceledChangeFailsAndLeavesTheText() = runComposeUiTest {
        show(defaultValue = setOf("apple"))
        cancel = true
        assertEquals(AgentRefusal.CANCELED, run("setValue", "banana"))
        assertEquals(AgentRefusal.CANCELED, run("clear"))
        waitForIdle()
        assertEquals("Apple", text())
        assertEquals(2, values.size)
    }

    @Test
    fun aSuppressedHostOpensNothing() = runComposeUiTest {
        show()
        suppressed = true
        waitForIdle()
        assertEquals(AgentRefusal.DISABLED, run("setOpen", "true"))
        assertEquals(AgentRefusal.DISABLED, run("setQuery", "a"))
        assertEquals(emptyList(), opens)
        assertEquals(emptyList(), queries)
    }
}
