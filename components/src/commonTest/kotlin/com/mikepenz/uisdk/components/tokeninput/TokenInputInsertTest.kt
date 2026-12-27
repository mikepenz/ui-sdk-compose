package com.mikepenz.uisdk.components.tokeninput

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.controlsupport.testKeyDown
import com.mikepenz.uisdk.components.triggermenu.TriggerDefinition
import com.mikepenz.uisdk.components.triggermenu.TriggerItem
import com.mikepenz.uisdk.components.triggermenu.TriggerMenu
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenInputItem
import com.mikepenz.uisdk.core.token.TokenInputReason
import com.mikepenz.uisdk.core.token.TokenInputValue
import com.mikepenz.uisdk.core.token.TokenStatus
import com.mikepenz.uisdk.core.token.toLabel
import com.mikepenz.uisdk.core.token.toText
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class TokenInputInsertTest {
    private val file = Token("file", "f1", "main.kt")

    @androidx.compose.runtime.Composable
    private fun TokenInputScope.Editor(composing: MutableList<String?> = mutableListOf()) {
        TokenInputEditor(
            Modifier.size(200.dp, 40.dp).testTag("editor"),
            renderText = { run ->
                if (run.composing != null) composing += run.composing
                Box(Modifier.size((run.text.length * 8 + 4).dp, 20.dp))
            },
            renderToken = { token -> TokenInputToken { BasicText(token.token.label) } },
        )
    }

    private fun tokens(value: TokenInputValue) = value.filterIsInstance<TokenInputItem.Chip>().map { it.token }

    private fun ComposeUiTest.api(controller: Controller<TokenInputApi>, block: (TokenInputApi) -> Unit) {
        runOnIdle { controller.call(block) }
        waitForIdle()
    }

    @Test
    fun insertAtAPosition() = runComposeUiTest {
        lateinit var controller: Controller<TokenInputApi>
        var label = ""
        setContent {
            controller = rememberTokenInputController()
            TokenInput(ime = false, defaultValue = listOf(TokenInputItem.Text("bc")), controller = controller) {
                label = it.text
                Editor()
            }
        }
        api(controller) { it.insert(listOf(TokenInputItem.Text("a")), TokenPosition.Start) }
        api(controller) { it.insert(listOf(TokenInputItem.Text("d")), TokenPosition.End) }
        api(controller) { it.insert(listOf(TokenInputItem.Text("X")), TokenPosition.Range(1, 3)) }
        assertEquals("aXd", label)
        api(controller) { it.drop("!") }
        assertEquals("aX!d", label)
        api(controller) { assertEquals("aX!d", it.text(com.mikepenz.uisdk.core.token.TokenCodec.Default)) }
    }

    private fun resolveScenario(controlled: Boolean, fail: Boolean) = runComposeUiTest {
        lateinit var controller: Controller<TokenInputApi>
        var owned by mutableStateOf<TokenInputValue>(emptyList())
        var latest: TokenInputValue = emptyList()
        val gate = CompletableDeferred<Unit>()
        setContent {
            controller = rememberTokenInputController()
            TokenInput(
                ime = false,
                value = if (controlled) owned else null,
                onValueChange = { v, _ -> owned = v },
                controller = controller,
            ) {
                latest = it.value
                Editor()
            }
        }
        api(controller) {
            it.insertToken(file, TokenPosition.Caret) { token ->
                gate.await()
                if (fail) error("no such file")
                token.copy(label = "resolved.kt")
            }
        }
        assertEquals(listOf<TokenStatus?>(TokenStatus.Pending), tokens(latest).map { it.status })
        gate.complete(Unit)
        waitForIdle()
        if (fail) {
            assertEquals(emptyList(), tokens(latest))
        } else {
            assertEquals(listOf("resolved.kt"), tokens(latest).map { it.label })
            assertNull(tokens(latest).single().status)
        }
        if (controlled) assertEquals(latest, owned)
    }

    @Test
    fun aPendingTokenSettlesWithItsResult() = resolveScenario(controlled = false, fail = false)

    @Test
    fun aPendingTokenIsRemovedWhenItFails() = resolveScenario(controlled = false, fail = true)

    @Test
    fun aControlledOwnerHearsAboutTheSettledToken() = resolveScenario(controlled = true, fail = false)

    @Test
    fun inputMethodTextIsCommittedAndDeletionIsBackspace() = runComposeUiTest {
        var label = ""
        val reasons = mutableListOf<TokenInputReason>()
        var submitted: String? = null
        setContent {
            TokenInput(
                ime = true,
                onSubmit = { submitted = toLabel(it) },
                onValueChange = { _, d -> reasons += d.reason },
            ) {
                label = it.text
                Editor()
            }
        }
        onNodeWithTag("editor").performMouseInput { click(center.copy(x = width - 2f)) }
        waitForIdle()
        slot("token-input-ime").performTextInput("héllo 漢字")
        waitForIdle()
        assertEquals("héllo 漢字", label)
        assertEquals(listOf(TokenInputReason.InputChange), reasons.distinct())
        // Deleting the sentinel is how a soft keyboard reports Backspace.
        slot("token-input-ime").performTextReplacement("")
        waitForIdle()
        assertEquals("héllo 漢", label)
        slot("token-input-ime").performTextInput("\n")
        waitForIdle()
        assertEquals("héllo 漢", submitted)
        slot("token-input-ime").performKeyInput { pressKey(Key.Backspace) }
        waitForIdle()
        assertEquals("héllo ", label)
    }

    @OptIn(androidx.compose.ui.InternalComposeUiApi::class)
    @Test
    fun aTriggerMenuSuggestsAndInsertsATokenIntoTheEditor() = runComposeUiTest {
        var value: TokenInputValue = emptyList()
        val mention = TriggerDefinition(
            "@",
            items = listOf(TriggerItem("ada", "Ada"), TriggerItem("grace", "Grace")),
            insert = { item, _ -> "[@${item.label}](mention:${item.value}) " },
        )
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                val editor = rememberTokenInputEditorAdapter()
                TriggerMenu(listOf(mention), editor = editor) {
                    TokenInput(ime = false, editorAdapter = editor, modifier = keys()) {
                        value = it.value
                        Editor()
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
        listOf(Key.H, Key.I, Key.Spacebar).forEach { key -> onNodeWithTag("editor").performKeyInput { pressKey(key) } }
        // The test key map has no code point for "@".
        val at = testKeyDown(Key.Two, codePoint = '@'.code, shift = true)
        onNodeWithTag("editor").performKeyPress(at)
        onNodeWithTag("editor").performKeyInput { pressKey(Key.A) }
        waitForIdle()
        onNodeWithTag("ada").assertExists()
        onNodeWithTag("editor").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("hi [@Ada](mention:ada) ", toText(value))
    }
}
