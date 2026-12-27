@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.autocomplete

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
import com.mikepenz.uisdk.components.listpopup.spec
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AutocompleteActionTest {
    private val values = mutableListOf<Triple<String, AutocompleteReason, ChangeSource>>()
    private val opens = mutableListOf<Pair<Boolean, ChangeSource>>()
    private var disabled by mutableStateOf(false)
    private var readOnly by mutableStateOf(false)
    private var cancel = false
    private var suppressed by mutableStateOf(false)

    private fun ComposeUiTest.show(trigger: Boolean = false) {
        setContent {
            PopupHost(Modifier.fillMaxSize(), suppressed = suppressed) {
                Column {
                    Autocomplete(
                        items = listOf(ListOption("Apple", "Apple"), ListOption("Banana", "Banana")),
                        onValueChange = { v, d ->
                            values += Triple(v, d.reason, d.source)
                            if (cancel) d.cancel()
                        },
                        onOpenChange = { o, d -> opens += o to d.source },
                        disabled = disabled,
                        readOnly = readOnly,
                    ) {
                        AutocompleteInput(Modifier.size(200.dp, 30.dp))
                        if (trigger) AutocompleteTrigger(Modifier.size(30.dp)) { BasicText("v") }
                        AutocompleteContent { Column { AutocompleteList { o -> AutocompleteItem(o.value) { BasicText(o.label) } } } }
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.text(): String = slot("autocomplete-input").prop(SemanticsProperties.EditableText)!!.text

    private fun ComposeUiTest.run(name: String, vararg args: String): String? = act("autocomplete-input", name, *args)

    private val expected = listOf(spec("setOpen", AgentArg("open")), spec("setValue", AgentArg("text")), spec("clear"))

    @Test
    fun onePartDeclaresItsRowAlsoWhileOpen() = runComposeUiTest {
        show()
        assertEquals(expected, actions("autocomplete-input").map { it.spec })
        assertNull(run("setOpen", "true"))
        waitForIdle()
        assertEquals(mapOf("setOpen" to 1, "setValue" to 1, "clear" to 1), declarations())
    }

    @Test
    fun withATriggerItDeclares() = runComposeUiTest {
        show(trigger = true)
        assertEquals(expected, actions("autocomplete-trigger").map { it.spec })
        assertEquals(emptyList(), actions("autocomplete-input"))
    }

    @Test
    fun itWritesAndClearsTheTextAsTheAgent() = runComposeUiTest {
        show()
        assertNull(run("setValue", "Kiwi"))
        waitForIdle()
        assertEquals("Kiwi", text())
        assertNull(run("setValue", "Kiwi"))
        assertNull(run("clear"))
        waitForIdle()
        assertEquals("", text())
        assertEquals(listOf("Kiwi", "").map { Triple(it, AutocompleteReason.Imperative, ChangeSource.Agent) }, values)
        assertNull(run("setOpen", "true"))
        assertNull(run("setOpen", "false"))
        assertEquals(listOf(true to ChangeSource.Agent, false to ChangeSource.Agent), opens)
    }

    @Test
    fun aDisabledOrReadOnlyAutocompleteIsLeftAlone() = runComposeUiTest {
        show()
        val all = listOf("setOpen" to listOf("true"), "setValue" to listOf("Kiwi"), "clear" to emptyList())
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
    fun aCanceledChangeFailsAndOnlyOneLineIsTaken() = runComposeUiTest {
        show()
        assertEquals(AgentRefusal.ARGUMENTS, run("setValue", "a\nb"))
        assertEquals(AgentRefusal.ARGUMENTS, run("setValue", "x".repeat(201)))
        assertEquals(emptyList(), values)
        cancel = true
        assertEquals(AgentRefusal.CANCELED, run("setValue", "Kiwi"))
        waitForIdle()
        assertEquals("", text())
    }

    @Test
    fun aSuppressedHostOpensNothing() = runComposeUiTest {
        show()
        suppressed = true
        waitForIdle()
        assertEquals(AgentRefusal.DISABLED, run("setOpen", "true"))
        assertEquals(emptyList(), opens)
    }
}
