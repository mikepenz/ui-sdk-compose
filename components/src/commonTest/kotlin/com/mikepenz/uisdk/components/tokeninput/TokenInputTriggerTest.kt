package com.mikepenz.uisdk.components.tokeninput

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.testKeyDown
import com.mikepenz.uisdk.components.listpopup.AutoHighlight
import com.mikepenz.uisdk.components.triggermenu.TriggerDefinition
import com.mikepenz.uisdk.components.triggermenu.TriggerItem
import com.mikepenz.uisdk.components.triggermenu.TriggerMenu
import com.mikepenz.uisdk.components.triggermenu.TriggerSelectDetails
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.token.TokenDeletion
import com.mikepenz.uisdk.core.token.TokenInputItem
import com.mikepenz.uisdk.core.token.TokenInputValue
import com.mikepenz.uisdk.core.token.TokenStatus
import com.mikepenz.uisdk.core.token.toLabel
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals

/** A trigger menu over a token input makes tokens by itself, as ui-sdk's does. */
@OptIn(ExperimentalTestApi::class, androidx.compose.ui.InternalComposeUiApi::class)
class TokenInputTriggerTest {
    private var value: TokenInputValue = emptyList()

    private fun tokens() = value.filterIsInstance<TokenInputItem.Chip>().map { it.token }

    private fun ComposeUiTest.compose(
        definition: TriggerDefinition,
        onSelect: (suspend (String, TriggerSelectDetails) -> Unit)? = null,
    ) {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val editor = rememberTokenInputEditorAdapter()
                TriggerMenu(listOf(definition), editor = editor, onSelect = onSelect, autoHighlight = AutoHighlight.Always) {
                    TokenInput(ime = false, editorAdapter = editor, modifier = keys(), tokenDeletion = TokenDeletion.Revert) {
                        value = it.value
                        TokenInputEditor(
                            Modifier.size(300.dp, 40.dp).testTag("editor"),
                            renderText = { run -> Box(Modifier.size((run.text.length * 8 + 4).dp, 20.dp)) },
                            renderToken = { token -> TokenInputToken { BasicText(token.token.label) } },
                        )
                    }
                    TriggerMenuContent(Modifier.testTag("content")) {
                        TriggerMenuList { o ->
                            TriggerMenuItem(o.value, Modifier.testTag(o.value).size(120.dp, 24.dp)) { TriggerMenuItemText() }
                        }
                    }
                }
            }
        }
        onNodeWithTag("editor").focus()
    }

    /** The test key map has no code point for punctuation. */
    private fun ComposeUiTest.type(char: Char) {
        onNodeWithTag("editor").performKeyPress(testKeyDown(Key.Two, codePoint = char.code, shift = true))
        waitForIdle()
    }

    private fun ComposeUiTest.press(key: Key) {
        onNodeWithTag("editor").performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private val mention = TriggerDefinition("@", items = listOf(TriggerItem("ada", "Ada")))

    @Test
    fun aChosenItemBecomesAToken() = runComposeUiTest {
        compose(mention)
        type('@')
        press(Key.Enter)
        val token = tokens().single()
        assertEquals("mention", token.type)
        assertEquals("ada", token.value)
        assertEquals("Ada", token.label)
        assertEquals<Any?>(mapOf("trigger" to "@"), token.data)
        assertEquals(null, token.status)
        assertEquals("Ada ", toLabel(value))
    }

    @Test
    fun theTriggerNamesTheTypeAndComesBackWhenTheTokenIsReverted() = runComposeUiTest {
        compose(TriggerDefinition("#", type = "tag", items = listOf(TriggerItem("ui", "interface"))))
        type('#')
        press(Key.Enter)
        assertEquals("tag", tokens().single().type)
        press(Key.Backspace) // the space
        press(Key.Backspace)
        assertEquals("#interface", toLabel(value))
        assertEquals(emptyList(), tokens())
    }

    @Test
    fun argumentsGoIntoTheToken() = runComposeUiTest {
        compose(
            TriggerDefinition(
                "/",
                type = "command",
                items = listOf(TriggerItem("assign", arguments = listOf(com.mikepenz.uisdk.components.triggermenu.TriggerArgument("who")))),
            ),
        )
        type('/')
        press(Key.Enter)
        type('b')
        type('o')
        press(Key.Enter)
        val token = tokens().single()
        assertEquals("assign bo", token.label)
        assertEquals<Any?>(mapOf("trigger" to "/", "arguments" to mapOf("who" to "bo")), token.data)
        assertEquals("assign bo ", toLabel(value))
    }

    @Test
    fun theTokenIsPendingUntilOnSelectReturnsWhatItBecomes() = runComposeUiTest {
        val gate = CompletableDeferred<String>()
        compose(mention) { _, details -> details.updateToken(label = gate.await()) }
        type('@')
        press(Key.Enter)
        assertEquals(TokenStatus.Pending, tokens().single().status)
        gate.complete("Ada Lovelace")
        waitForIdle()
        assertEquals(null, tokens().single().status)
        assertEquals("Ada Lovelace", tokens().single().label)
    }

    @Test
    fun aFailingOnSelectTakesTheTokenOutAgain() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        compose(mention) { _, _ -> gate.await() }
        type('@')
        press(Key.Enter)
        assertEquals(1, tokens().size)
        gate.completeExceptionally(IllegalStateException("gone"))
        waitForIdle()
        assertEquals(emptyList(), tokens())
    }

    @Test
    fun preventDefaultLeavesTheTextAsTyped() = runComposeUiTest {
        compose(mention) { _, details -> details.preventDefault() }
        type('@')
        press(Key.Enter)
        assertEquals(emptyList(), tokens())
        assertEquals("@", toLabel(value))
    }
}
