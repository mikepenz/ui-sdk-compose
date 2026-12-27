package com.mikepenz.uisdk.components.tokeninput

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.core.token.SubmitShortcut
import com.mikepenz.uisdk.core.token.Token
import com.mikepenz.uisdk.core.token.TokenDeletion
import com.mikepenz.uisdk.core.token.TokenInputItem
import com.mikepenz.uisdk.core.token.TokenInputReason
import com.mikepenz.uisdk.core.token.TokenInputValue
import com.mikepenz.uisdk.core.token.TokenStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val LETTER_KEYS = listOf(
    Key.A, Key.B, Key.C, Key.D, Key.E, Key.F, Key.G, Key.H, Key.I, Key.J, Key.K, Key.L, Key.M,
    Key.N, Key.O, Key.P, Key.Q, Key.R, Key.S, Key.T, Key.U, Key.V, Key.W, Key.X, Key.Y, Key.Z,
)

// `ime = false`: these type with key events, which reach no text field in the iOS test binary. SoftKeyboardTest covers `ime`.
@OptIn(ExperimentalTestApi::class)
class TokenInputTest {
    private val infos = mutableListOf<TokenInputState>()
    private val runs = mutableMapOf<Int, TokenTextRun>()
    private val tokens = mutableListOf<TokenInputTokenState>()

    private val mention = Token("mention", "u1", "Ada", key = "t1")
    private val file = Token("file", "f1", "main.kt", key = "t2")

    @androidx.compose.runtime.Composable
    private fun TokenInputScope.Editor(info: TokenInputState) {
        infos += info
        TokenInputEditor(
            Modifier.size(200.dp, 40.dp),
            placeholder = "Type…",
            renderText = { run ->
                runs[run.startCell] = run
                Box(Modifier.size((run.text.length * 8 + 4).dp, 20.dp).testTag("run-${run.startCell}"))
            },
            renderToken = { t ->
                tokens += t
                TokenInputToken(Modifier.testTag("token-${t.token.key}")) {
                    Row {
                        Box(Modifier.size(30.dp, 20.dp))
                        TokenInputTokenRemove(Modifier.size(10.dp).testTag("remove-${t.token.key}")) { Box(Modifier.size(10.dp)) }
                    }
                }
            },
        )
    }

    private fun ComposeUiTest.editor() = slot("token-input-editor")

    private fun ComposeUiTest.type(vararg chars: Char) {
        chars.forEach { ch ->
            val key = when (ch) {
                ' ' -> Key.Spacebar
                else -> LETTER_KEYS[ch - 'a']
            }
            editor().performKeyInput { pressKey(key) }
        }
    }

    private fun text(vararg parts: Any): TokenInputValue = parts.map {
        when (it) {
            is String -> TokenInputItem.Text(it)
            is Token -> TokenInputItem.Chip(it)
            else -> error("bad part")
        }
    }

    @Test
    fun typingInsertsTextAndReportsInputChange() = runComposeUiTest {
        val calls = mutableListOf<Pair<TokenInputValue, TokenInputReason>>()
        setContent { TokenInput(ime = false, onValueChange = { v, d -> calls += v to d.reason }) { Editor(it) } }
        editor().focus()
        type('h', 'i')
        assertEquals(text("hi"), infos.last().value)
        assertEquals("hi", infos.last().text)
        assertTrue(calls.all { it.second == TokenInputReason.InputChange })
        assertEquals(text("hi"), calls.last().first)
    }

    @Test
    fun caretMovesOverATokenInOneStepAndRunsExposeTheCaret() = runComposeUiTest {
        setContent { TokenInput(ime = false, defaultValue = text("a", mention, "b")) { Editor(it) } }
        editor().focus()
        waitForIdle()
        assertEquals(3, runs.values.maxOf { it.startCell + it.text.length })
        editor().performKeyInput { pressKey(Key.DirectionLeft) }
        waitForIdle()
        // Caret is now between the token and "b": the run after the token holds it at offset 0.
        val withCaret = runs.values.first { it.caret != null }
        assertEquals(2, withCaret.startCell)
        assertEquals(0, withCaret.caret)
        editor().performKeyInput { pressKey(Key.DirectionLeft) }
        waitForIdle()
        assertEquals(1, runs.values.first { it.caret != null }.let { it.startCell + it.caret!! })
    }

    @Test
    fun backspaceRemovesAWholeTokenByDefault() = runComposeUiTest {
        val calls = mutableListOf<Triple<TokenInputValue, Token?, TokenInputReason>>()
        setContent { TokenInput(ime = false, defaultValue = text(mention, "x"), onValueChange = { v, d -> calls += Triple(v, d.change.removed, d.reason) }) { Editor(it) } }
        editor().focus()
        editor().performKeyInput { pressKey(Key.MoveHome) }
        editor().performKeyInput { pressKey(Key.DirectionRight) }
        editor().performKeyInput { pressKey(Key.Backspace) }
        assertEquals(text("x"), infos.last().value)
        assertEquals(mention, calls.last().second)
    }

    @Test
    fun selectModeFirstSelectsThenRemoves() = runComposeUiTest {
        setContent { TokenInput(ime = false, defaultValue = text("a", mention), tokenDeletion = TokenDeletion.Select) { Editor(it) } }
        editor().focus()
        editor().performKeyInput { pressKey(Key.Backspace) }
        waitForIdle()
        assertTrue(tokens.last().selected)
        assertEquals(2, infos.last().value.size)
        editor().performKeyInput { pressKey(Key.Backspace) }
        assertEquals(text("a"), infos.last().value)
    }

    @Test
    fun revertModeTurnsTheTokenBackIntoText() = runComposeUiTest {
        setContent { TokenInput(ime = false, defaultValue = text(mention), tokenDeletion = TokenDeletion.Revert) { Editor(it) } }
        editor().focus()
        editor().performKeyInput { pressKey(Key.Backspace) }
        assertEquals(text("Ada"), infos.last().value)
    }

    @Test
    fun removeButtonRemovesTheTokenWithRemovePressAndKeepsEditorFocus() = runComposeUiTest {
        val reasons = mutableListOf<TokenInputReason>()
        setContent { TokenInput(ime = false, defaultValue = text(mention, file), onValueChange = { _, d -> reasons += d.reason }) { Editor(it) } }
        onNodeWithTag("remove-t1", useUnmergedTree = true).performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf(TokenInputItem.Chip(file)), infos.last().value.filterIsInstance<TokenInputItem.Chip>())
        assertEquals(listOf(TokenInputReason.RemovePress), reasons)
        assertTrue(editor().hasFocus())
    }

    @Test
    fun enterSubmitsAndShiftEnterInsertsANewline() = runComposeUiTest {
        val submitted = mutableListOf<TokenInputValue>()
        setContent { TokenInput(ime = false, defaultValue = text("go"), onSubmit = { submitted += it }) { Editor(it) } }
        editor().focus()
        editor().performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf(text("go")), submitted)
        editor().performKeyInput { keyDown(Key.ShiftLeft); pressKey(Key.Enter); keyUp(Key.ShiftLeft) }
        assertEquals("go\n", infos.last().text)
        assertEquals(1, submitted.size)
    }

    @Test
    fun modEnterShortcutSubmitsOnlyWithTheModifier() = runComposeUiTest {
        val submitted = mutableListOf<TokenInputValue>()
        setContent { TokenInput(ime = false, defaultValue = text("x"), submitShortcut = SubmitShortcut.ModEnter, onSubmit = { submitted += it }) { Editor(it) } }
        editor().focus()
        editor().performKeyInput { pressKey(Key.Enter) }
        assertEquals(emptyList(), submitted)
        editor().performKeyInput { keyDown(Key.CtrlLeft); pressKey(Key.Enter); keyUp(Key.CtrlLeft) }
        assertEquals(1, submitted.size)
    }

    @Test
    fun anOpenMenuOwnsEnter() = runComposeUiTest {
        var submitted = 0
        setContent { TokenInput(ime = false, defaultValue = text("x"), menuOpen = true, onSubmit = { submitted++ }) { Editor(it) } }
        editor().focus()
        editor().performKeyInput { pressKey(Key.Enter) }
        assertEquals(0, submitted)
    }

    @Test
    fun undoAndRedoThroughTheKeyboard() = runComposeUiTest {
        val reasons = mutableListOf<TokenInputReason>()
        setContent { TokenInput(ime = false, defaultValue = text(mention), onValueChange = { _, d -> reasons += d.reason }) { Editor(it) } }
        editor().focus()
        editor().performKeyInput { pressKey(Key.Backspace) }
        assertTrue(infos.last().empty)
        editor().performKeyInput { keyDown(Key.CtrlLeft); pressKey(Key.Z); keyUp(Key.CtrlLeft) }
        assertEquals(text(mention), infos.last().value)
        editor().performKeyInput { keyDown(Key.CtrlLeft); pressKey(Key.Y); keyUp(Key.CtrlLeft) }
        assertTrue(infos.last().empty)
        editor().performKeyInput { keyDown(Key.CtrlLeft); pressKey(Key.Z); keyUp(Key.CtrlLeft) }
        editor().performKeyInput { keyDown(Key.CtrlLeft); keyDown(Key.ShiftLeft); pressKey(Key.Z); keyUp(Key.ShiftLeft); keyUp(Key.CtrlLeft) }
        assertTrue(infos.last().empty)
        assertTrue(TokenInputReason.Undo in reasons && TokenInputReason.Redo in reasons)
    }

    @Test
    fun selectAllThenTypeReplaces() = runComposeUiTest {
        setContent { TokenInput(ime = false, defaultValue = text("abc", mention)) { Editor(it) } }
        editor().focus()
        editor().performKeyInput { keyDown(Key.CtrlLeft); pressKey(Key.A); keyUp(Key.CtrlLeft) }
        type('z')
        assertEquals(text("z"), infos.last().value)
    }

    @Test
    fun pasteCodecTextCreatesTokensViaTheController() = runComposeUiTest {
        val reasons = mutableListOf<TokenInputReason>()
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<TokenInputApi>>()
        setContent {
            val c = rememberTokenInputController()
            apis += c
            TokenInput(ime = false, controller = c, onValueChange = { _, d -> reasons += d.reason }) { Editor(it) }
        }
        waitForIdle()
        val inserted = apis.last().call { it.insertToken(Token("mention", "u9", "Bob")) }
        assertTrue(inserted != null && inserted.key.isNotEmpty())
        assertEquals(true, apis.last().call { it.paste("hello") })
        assertEquals(true, apis.last().call { it.canUndo })
        assertEquals(true, apis.last().call { it.undo() })
        assertEquals(true, apis.last().call { it.redo() })
        assertEquals(true, apis.last().call { it.clear() })
        assertTrue(infos.last().empty)
        runOnIdle { apis.last().call { it.focus() } } // focus moves on the UI thread only
        waitForIdle()
        assertTrue(editor().hasFocus())
        assertTrue(reasons.containsAll(listOf(TokenInputReason.Imperative, TokenInputReason.Paste, TokenInputReason.Undo, TokenInputReason.Redo)))
    }

    @Test
    fun tokenStatusesAreExposedAndResolvable() = runComposeUiTest {
        val apis = mutableListOf<com.mikepenz.uisdk.core.change.Controller<TokenInputApi>>()
        setContent {
            val c = rememberTokenInputController()
            apis += c
            TokenInput(ime = false, controller = c, defaultValue = text(mention.copy(status = TokenStatus.Pending))) { Editor(it) }
        }
        waitForIdle()
        assertTrue(tokens.last().pending)
        assertEquals(true, apis.last().call { it.resolveToken("t1", mention.copy(label = "Ada L.")) })
        waitForIdle()
        assertEquals(false, tokens.last().pending)
        assertEquals("Ada L.", tokens.last().token.label)
        assertEquals(true, apis.last().call { it.updateToken("t1", status = TokenStatus.Unresolved) })
        waitForIdle()
        assertTrue(tokens.last().unresolved)
        assertEquals(true, apis.last().call { it.removeToken("t1") })
    }

    @Test
    fun controlledFollowsTheParentAndCanRefuse() = runComposeUiTest {
        var value by mutableStateOf(text("a"))
        var accept = false
        setContent { TokenInput(ime = false, value = value, onValueChange = { v, _ -> if (accept) value = v }) { Editor(it) } }
        editor().focus()
        type('b')
        waitForIdle()
        assertEquals("a", infos.last().text)
        accept = true
        type('c')
        waitForIdle()
        assertEquals("ac", infos.last().text)
        value = text(mention)
        waitForIdle()
        assertEquals("Ada", infos.last().text)
    }

    @Test
    fun controlledIgnoresALateEchoOfAnEarlierKey() = runComposeUiTest {
        var value by mutableStateOf(text())
        val reports = mutableListOf<TokenInputValue>()
        setContent { TokenInput(ime = false, value = value, onValueChange = { v, _ -> reports += v }) { Editor(it) } }
        editor().focus()
        mainClock.autoAdvance = false
        // No time between the keys: `type` holds each one for longer than the owner has to answer.
        editor().performKeyInput {
            keyDown(Key.A)
            keyUp(Key.A)
            keyDown(Key.B)
            keyUp(Key.B)
        }
        value = reports[0]
        mainClock.advanceTimeByFrame()
        assertEquals("ab", infos.last().text)
        value = reports[1]
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("ab", infos.last().text)
        assertEquals(listOf(text("a"), text("ab")), reports)
    }

    /** An owner that answers many frames later (through a flow) costs no typed text. */
    @Test
    fun controlledKeepsTheTextOfAnOwnerThatAnswersAfterManyFrames() = runComposeUiTest {
        var value by mutableStateOf(text())
        val reports = mutableListOf<TokenInputValue>()
        setContent { TokenInput(ime = false, value = value, onValueChange = { v, _ -> reports += v }) { Editor(it) } }
        editor().focus()
        mainClock.autoAdvance = false
        for (key in listOf(Key.A, Key.B)) {
            editor().performKeyInput {
                keyDown(key)
                keyUp(key)
            }
            repeat(8) { mainClock.advanceTimeByFrame() }
        }
        assertEquals("ab", infos.last().text)
        value = reports.last()
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals("ab", infos.last().text)
        assertEquals(listOf(text("a"), text("ab")), reports)
    }

    @Test
    fun cancelRefusesAChange() = runComposeUiTest {
        setContent { TokenInput(ime = false, onValueChange = { _, d -> d.cancel() }) { Editor(it) } }
        editor().focus()
        type('x')
        assertTrue(infos.last().empty)
    }

    @Test
    fun disabledAndReadOnlyIgnoreTyping() = runComposeUiTest {
        setContent { TokenInput(ime = false, defaultValue = text("a"), readOnly = true) { Editor(it) } }
        editor().focus()
        type('x')
        editor().performKeyInput { pressKey(Key.Backspace) }
        assertEquals("a", infos.last().text)
    }

    @Test
    fun descriptionsAndLabelsAreExposed() = runComposeUiTest {
        setContent { TokenInput(ime = false, defaultValue = text("hi ", mention), getTokenDescription = { "mention of ${it.label}" }) { Editor(it) } }
        assertEquals(listOf("Ada, mention of Ada"), onNodeWithTag("token-t1", useUnmergedTree = true).prop(SemanticsProperties.ContentDescription))
        assertEquals("hi Ada", editor().prop(SemanticsProperties.EditableText)?.text)
        assertEquals("Type…", runs.values.first().placeholder)
        assertTrue(onAllNodes(hasSlot("token-input-text")).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun clickingARunPutsTheCaretAtItsEndAndFocuses() = runComposeUiTest {
        setContent { TokenInput(ime = false, defaultValue = text("abc", mention, "de")) { Editor(it) } }
        onNodeWithTag("run-0").performMouseInput { click() }
        waitForIdle()
        assertTrue(editor().hasFocus())
        assertEquals(3, runs.values.first { it.caret != null }.let { it.startCell + it.caret!! })
    }
}
