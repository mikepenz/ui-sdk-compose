@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.tokeninput.TokenInput
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenInputItem
import com.mikepenz.uisdk.core.token.TokenInputValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val TOKEN_ACTIONS = listOf("setValue", "insert", "removeToken", "clear").map { "token-input.$it" }.toSet()

/** The named actions of a token input, through the bridge. */
abstract class TokenInputActionsTest(private val via: Via) {
    private var value by mutableStateOf<TokenInputValue>(listOf(TokenInputItem.Chip(Token("mention", "u1", "Ada"))))

    @Test
    fun aTokenIsRemovedByWhatItReads() = agentTest(
        via,
        AgentPolicy(actions = TOKEN_ACTIONS),
        content = {
            TokenInput(Modifier.agentLabel("Message"), value = value, onValueChange = { next, _ -> value = next }) {
                TokenInputEditor(Modifier.width(200.dp), renderText = { BasicText(it.text) }, renderToken = { info -> TokenInputToken { BasicText("@${info.token.label}") } })
            }
        },
    ) {
        assertTrue("run=[setValue(text)|insert(text)|removeToken(item...)|clear]" in snapshot(), snapshot())
        ok(runStep("Message", "removeToken", "Ada"))
        assertEquals(emptyList(), value)
        ok(runStep("Message", "insert", "hello"))
        assertEquals(listOf<TokenInputItem>(TokenInputItem.Text("hello")), value)
        ok(runStep("Message", "clear"))
        assertEquals(emptyList(), value)
    }
}

class SemanticsTokenInputActionsTest : TokenInputActionsTest(Via.Semantics)

class RegistryTokenInputActionsTest : TokenInputActionsTest(Via.Registry)
