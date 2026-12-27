@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.triggermenu

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.performTextInput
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
import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TriggerMenuActionTest {
    private val opens = mutableListOf<Triple<Boolean, TriggerMenuReason, ChangeSource>>()
    private val chosen = mutableListOf<Pair<String, ChangeSource>>()
    private var suppressed by mutableStateOf(false)

    private fun ComposeUiTest.show() {
        val people = listOf(TriggerItem("alice", "Alice"), TriggerItem("bob", "Bob", disabled = true))
        setContent {
            PopupHost(Modifier.fillMaxSize(), suppressed = suppressed) {
                TriggerMenu(
                    triggers = listOf(TriggerDefinition("@", items = people)),
                    textState = rememberTextFieldState(),
                    onOpenChange = { o, d -> opens += Triple(o, d.reason, d.source) },
                    onSelect = { v, d -> chosen += v to d.source },
                ) {
                    TriggerMenuInput(Modifier.size(260.dp, 30.dp))
                    TriggerMenuContent { TriggerMenuList { o -> TriggerMenuItem(o.value) { TriggerMenuItemText() } } }
                }
            }
        }
    }

    private fun ComposeUiTest.text(): String = slot("trigger-menu-input").prop(SemanticsProperties.EditableText)!!.text

    private fun ComposeUiTest.run(name: String, vararg args: String): String? {
        val result = act("trigger-menu-input", name, *args)
        waitForIdle()
        return result
    }

    @Test
    fun theInputDeclaresItsRowAlsoWhileOpen() = runComposeUiTest {
        show()
        val expected = listOf(spec("setOpen", AgentArg("open")), spec("insert", AgentArg("text")), spec("choose", item()))
        assertEquals(expected, actions("trigger-menu-input").map { it.spec })
        assertNull(run("insert", "@"))
        slot("trigger-menu-content").assertExists()
        assertEquals(mapOf("setOpen" to 1, "insert" to 1, "choose" to 1), declarations())
    }

    @Test
    fun itInsertsClosesOpensAndChoosesAsTheAgent() = runComposeUiTest {
        show()
        assertEquals(AgentRefusal.UNAVAILABLE, run("setOpen", "true"))
        assertEquals(AgentRefusal.UNAVAILABLE, run("choose", "alice"))
        assertNull(run("insert", "Hi @"))
        assertEquals("Hi @", text())
        assertNull(run("setOpen", "false"))
        slot("trigger-menu-content").assertDoesNotExist()
        assertNull(run("setOpen", "true"))
        assertEquals(AgentRefusal.NO_OPTION, run("choose", "carol"))
        assertEquals(AgentRefusal.DISABLED_OPTION, run("choose", "bob"))
        assertEquals(emptyList(), chosen)
        assertNull(run("choose", "alice"))
        assertEquals("Hi @Alice ", text())
        assertEquals(listOf("alice" to ChangeSource.Agent), chosen)
        assertEquals(listOf(true, false, true, false), opens.map { it.first })
        assertEquals(List(4) { ChangeSource.Agent }, opens.map { it.third })
    }

    @Test
    fun aPersonTypingAfterwardsIsNotTheAgent() = runComposeUiTest {
        show()
        // Opens nothing, so there is nothing to put on the agent's account.
        assertNull(run("insert", "Hi "))
        slot("trigger-menu-input").performTextInput("@")
        waitForIdle()
        assertEquals(listOf(ChangeSource.Keyboard), opens.map { it.third })
        assertEquals(AgentRefusal.ARGUMENTS, run("insert", "a\nb"))
    }

    @Test
    fun aSuppressedHostOpensAndChoosesNothing() = runComposeUiTest {
        show()
        assertNull(run("insert", "@"))
        assertNull(run("setOpen", "false"))
        suppressed = true
        waitForIdle()
        assertEquals(AgentRefusal.DISABLED, run("setOpen", "true"))
        assertEquals(AgentRefusal.DISABLED, run("choose", "alice"))
        assertEquals(emptyList(), chosen)
    }
}
