@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.components.tokeninput

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.listpopup.act
import com.mikepenz.uisdk.components.listpopup.actions
import com.mikepenz.uisdk.components.listpopup.declarations
import com.mikepenz.uisdk.components.listpopup.item
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenInputItem
import com.mikepenz.uisdk.core.token.TokenInputReason
import com.mikepenz.uisdk.core.token.TokenInputValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val ADA = TokenInputItem.Chip(Token("mention", "u1", "Ada", key = "ada"))
private val BOB = TokenInputItem.Chip(Token("mention", "u2", "Bob", key = "bob"))

class TokenInputActionTest {
    private class Call(val value: TokenInputValue, val removed: String?, val reason: TokenInputReason, val source: ChangeSource)

    private val calls = mutableListOf<Call>()
    private var disabled by mutableStateOf(false)
    private var readOnly by mutableStateOf(false)
    private var cancel = false

    private fun ComposeUiTest.show() {
        setContent {
            TokenInput(
                defaultValue = listOf(ADA, TokenInputItem.Text(" and "), BOB),
                disabled = disabled,
                readOnly = readOnly,
                onValueChange = { v, d ->
                    calls += Call(v, d.change.removed?.key, d.reason, d.source)
                    if (cancel) d.cancel()
                },
            ) {
                TokenInputEditor(Modifier.width(300.dp), renderText = { BasicText(it.text) }, renderToken = { info -> TokenInputToken { BasicText(info.token.label) } })
            }
        }
    }

    private fun ComposeUiTest.run(name: String, vararg args: String): String? {
        val result = act("token-input", name, *args)
        waitForIdle()
        return result
    }

    private fun text(value: TokenInputValue): String = value.joinToString("") {
        when (it) {
            is TokenInputItem.Text -> it.text
            is TokenInputItem.Chip -> "@${it.token.key}"
        }
    }

    @Test
    fun theRootDeclaresItsRow() = runComposeUiTest {
        show()
        val declared = actions("token-input")
        assertEquals(listOf("setValue", "insert", "removeToken", "clear"), declared.map { it.spec.name })
        assertEquals(listOf(item(rest = true)), declared[2].spec.args)
        assertEquals(mapOf("setValue" to 1, "insert" to 1, "removeToken" to 1, "clear" to 1), declarations())
    }

    @Test
    fun itEditsAsTheAgent() = runComposeUiTest {
        show()
        assertNull(run("removeToken", "ada"))
        assertEquals(" and @bob", text(calls.last().value))
        assertEquals("ada", calls.last().removed)
        // The caret stayed where the token was.
        assertNull(run("insert", "!"))
        assertEquals("! and @bob", text(calls.last().value))
        assertNull(run("setValue", "Hi [@Ada](mention:ada)\nthere"))
        assertEquals("Hi @token-1\nthere", text(calls.last().value))
        assertNull(run("clear"))
        val before = calls.size
        assertNull(run("clear"))
        assertEquals(before, calls.size)
        assertEquals(setOf(TokenInputReason.Imperative to ChangeSource.Agent), calls.map { it.reason to it.source }.toSet())
    }

    @Test
    fun severalTokensAreEachReportedAsRemoved() = runComposeUiTest {
        show()
        assertNull(run("removeToken", "bob", "ada"))
        assertEquals(listOf<String?>("bob", "ada"), calls.map { it.removed })
    }

    @Test
    fun whatIsNotThereIsRefused() = runComposeUiTest {
        show()
        assertEquals(AgentRefusal.NO_OPTION, run("removeToken", "eve"))
        assertEquals(AgentRefusal.ARGUMENTS, run("insert", ""))
        assertEquals(AgentRefusal.ARGUMENTS, run("setValue", "a\u0007"))
        assertEquals(0, calls.size)
    }

    @Test
    fun aDisabledReadOnlyOrCanceledInputIsLeftAlone() = runComposeUiTest {
        show()
        val all = listOf("setValue" to listOf("x"), "insert" to listOf("x"), "removeToken" to listOf("ada"), "clear" to emptyList())
        disabled = true
        waitForIdle()
        for ((name, args) in all) assertEquals(AgentRefusal.DISABLED, run(name, *args.toTypedArray()), name)
        disabled = false
        readOnly = true
        waitForIdle()
        for ((name, args) in all) assertEquals(AgentRefusal.READ_ONLY, run(name, *args.toTypedArray()), name)
        assertEquals(0, calls.size)
        readOnly = false
        cancel = true
        waitForIdle()
        for ((name, args) in all) assertEquals(AgentRefusal.CANCELED, run(name, *args.toTypedArray()), name)
    }
}
