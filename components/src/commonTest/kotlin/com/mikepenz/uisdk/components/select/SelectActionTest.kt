@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.select

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.AgentRefusal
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SelectActionTest {
    private val fruit: List<ListEntry<String>> = listOf(
        ListOption("apple", "Apple"),
        ListOption("banana", "Banana"),
        ListOption("cherry", "Cherry", disabled = true),
    )
    private val values = mutableListOf<Triple<Set<String>, SelectReason, ChangeSource>>()
    private val opens = mutableListOf<Pair<Boolean, ChangeSource>>()

    private var disabled by mutableStateOf(false)
    private var readOnly by mutableStateOf(false)
    private var multiple by mutableStateOf(false)
    private var cancel = false
    private var suppressed by mutableStateOf(false)

    private fun ComposeUiTest.show(search: Boolean = false, content: (@Composable () -> Unit)? = null) {
        setContent {
            PopupHost(Modifier.fillMaxSize(), suppressed = suppressed) {
                Column {
                    val change: (Set<String>, ChangeDetails<SelectReason>) -> Unit = { v, d ->
                            values += Triple(v, d.reason, d.source)
                            if (cancel) d.cancel()
                        }
                    content?.invoke() ?: if (multiple) {
                        MultiSelect(
                            items = fruit,
                            defaultValue = emptySet(),
                            onValueChange = change,
                            onOpenChange = { o, d -> opens += o to d.source },
                            disabled = disabled,
                            readOnly = readOnly,
                        ) {
                            SelectTrigger(Modifier.size(120.dp, 30.dp)) { SelectValue() }
                            SelectContent {
                                Column {
                                    if (search) SelectInput(Modifier.size(120.dp, 30.dp))
                                    SelectList { o -> SelectItem(o.value) { BasicText(o.label) } }
                                }
                            }
                        }
                    } else {
                        Select(
                            items = fruit,
                            onValueChange = { key, details -> change(setOfNotNull(key), details) },
                            onOpenChange = { o, d -> opens += o to d.source },
                            disabled = disabled,
                            readOnly = readOnly,
                        ) {
                            SelectTrigger(Modifier.size(120.dp, 30.dp)) { SelectValue() }
                            SelectContent {
                                Column {
                                    if (search) SelectInput(Modifier.size(120.dp, 30.dp))
                                    SelectList { o -> SelectItem(o.value) { BasicText(o.label) } }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.run(name: String, vararg args: String): String? = act("select-trigger", name, *args)

    @Test
    fun theTriggerDeclaresItsRowAndNothingElseDoes() = runComposeUiTest {
        show(search = true)
        val expected = listOf(
            spec("setOpen", AgentArg("open")),
            spec("setValue", item(rest = true)),
            spec("clear"),
            spec("setQuery", AgentArg("query")),
        )
        assertEquals(expected, actions("select-trigger").map { it.spec })
        assertEquals(listOf<String?>(null, null, null, null), actions("select-trigger").map { it.label })
        assertNull(run("setOpen", "true"))
        waitForIdle()
        // The open list adds no second declaration, which the bridge would drop.
        assertEquals(mapOf("setOpen" to 1, "setValue" to 1, "clear" to 1, "setQuery" to 1), declarations())
    }

    @Test
    fun itOpensChoosesAndClearsAsTheAgent() = runComposeUiTest {
        show()
        assertNull(run("setOpen", "true"))
        slot("select-content").assertExists()
        assertNull(run("setOpen", "true"))
        assertNull(run("setOpen", "false"))
        assertEquals(listOf(true to ChangeSource.Agent, false to ChangeSource.Agent), opens)

        assertNull(run("setValue", "banana"))
        // Already so: done, and nobody is told of a change.
        assertNull(run("setValue", "banana"))
        assertNull(run("clear"))
        assertEquals(
            listOf(setOf("banana"), emptySet()).map { Triple(it, SelectReason.Imperative, ChangeSource.Agent) },
            values,
        )
    }

    @Test
    fun itTakesOnlyItsOwnEnabledKeys() = runComposeUiTest {
        show()
        assertEquals(AgentRefusal.NO_OPTION, run("setValue", "mango"))
        assertEquals(AgentRefusal.NO_OPTION, run("setValue", "Apple"))
        assertEquals(AgentRefusal.DISABLED_OPTION, run("setValue", "cherry"))
        assertEquals(AgentRefusal.ONE_OPTION, run("setValue", "apple", "banana"))
        assertEquals(emptyList(), values)
        multiple = true
        waitForIdle()
        assertNull(run("setValue", "banana", "apple", "banana"))
        assertEquals(setOf("banana", "apple"), values.single().first)
    }

    @Test
    fun aDisabledKeyOfAMultipleChoiceStays() = runComposeUiTest {
        val calls = mutableListOf<Set<String>>()
        show {
            MultiSelect(items = fruit, defaultValue = setOf("cherry", "apple"), onValueChange = { v, _ -> calls += v }) {
                SelectTrigger(Modifier.size(120.dp, 30.dp)) { SelectValue() }
            }
        }
        assertNull(run("setValue", "banana"))
        assertNull(run("clear"))
        assertEquals(listOf(setOf("banana", "cherry"), setOf("cherry")), calls)
    }

    @Test
    fun aDisabledOrReadOnlySelectIsLeftAlone() = runComposeUiTest {
        show(search = true)
        val all = listOf("setOpen" to listOf("true"), "setValue" to listOf("apple"), "clear" to emptyList(), "setQuery" to listOf("a"))
        disabled = true
        waitForIdle()
        for ((name, args) in all) assertEquals(AgentRefusal.DISABLED, run(name, *args.toTypedArray()), name)
        disabled = false
        readOnly = true
        waitForIdle()
        for ((name, args) in all) assertEquals(AgentRefusal.READ_ONLY, run(name, *args.toTypedArray()), name)
        assertEquals(emptyList(), values)
        assertEquals(emptyList(), opens)
    }

    @Test
    fun aCanceledChangeFailsAndArgumentsOfAnotherFormDoNothing() = runComposeUiTest {
        show()
        cancel = true
        assertEquals(AgentRefusal.CANCELED, run("setValue", "apple"))
        assertEquals(1, values.size)
        assertEquals(AgentRefusal.ARGUMENTS, run("setOpen", "yes"))
        assertEquals(AgentRefusal.ARGUMENTS, run("setQuery", "a\nb"))
        assertEquals(AgentRefusal.ARGUMENTS, run("clear", "now"))
        assertEquals(1, values.size)
    }

    @Test
    fun theSearchTextNeedsTheOpenListWithASearchField() = runComposeUiTest {
        val queries = mutableListOf<Triple<String, SelectReason, ChangeSource>>()
        show {
            Select(items = fruit, onQueryChange = { q, d -> queries += Triple(q, d.reason, d.source) }) {
                SelectTrigger(Modifier.size(120.dp, 30.dp)) { SelectValue() }
                SelectContent {
                    Column {
                        SelectInput(Modifier.size(120.dp, 30.dp))
                        SelectList { o -> SelectItem(o.value) { BasicText(o.label) } }
                    }
                }
            }
        }
        assertEquals(AgentRefusal.UNAVAILABLE, run("setQuery", "ban"))
        assertNull(run("setOpen", "true"))
        waitForIdle()
        assertNull(run("setQuery", "ban"))
        assertEquals(listOf(Triple("ban", SelectReason.Imperative, ChangeSource.Agent)), queries)
        slot("select-item").assertExists()
    }

    @Test
    fun withoutASearchFieldThereIsNoSearchText() = runComposeUiTest {
        show()
        assertNull(run("setOpen", "true"))
        waitForIdle()
        assertEquals(AgentRefusal.UNAVAILABLE, run("setQuery", "ban"))
    }

    @Test
    fun aSuppressedHostOpensNothing() = runComposeUiTest {
        show(search = true)
        suppressed = true
        waitForIdle()
        assertEquals(AgentRefusal.DISABLED, run("setOpen", "true"))
        assertEquals(AgentRefusal.DISABLED, run("setQuery", "a"))
        assertEquals(emptyList(), opens)
    }
}
