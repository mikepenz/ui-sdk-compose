package com.mikepenz.uisdk.core.token

import com.mikepenz.uisdk.core.change.ChangeDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

private fun text(s: String) = TokenInputItem.Text(s)
private fun chip(label: String, type: String = "file", value: String = label) = TokenInputItem.Chip(Token(type, value, label, key = "id-$label"))

class TokenCodecTest {
    private val routes = Token("file", "src/routes.ts", "routes.ts")

    @Test fun defaultFormat() {
        assertEquals("[@routes.ts](file:src/routes.ts)", TokenCodec.Default.format(routes))
        assertEquals("Explain [@routes.ts](file:src/routes.ts) now", toText(listOf(text("Explain "), TokenInputItem.Chip(routes), text(" now"))))
    }

    @Test fun parseDefault() {
        val value = fromText("Explain [@routes.ts](file:src/routes.ts) and [@Ada](mention:u_1)!")
        assertEquals(5, value.size)
        assertEquals(text("Explain "), value[0])
        assertEquals(TokenInputItem.Chip(routes), value[1])
        assertEquals(Token("mention", "u_1", "Ada"), (value[3] as TokenInputItem.Chip).token)
        assertEquals(text("!"), value[4])
    }

    @Test fun parseIgnoresMalformedTokens() {
        for (s in listOf("[@x](nocolon)", "[@x](:v)", "[@x](bad type:v)", "[@x]( file:v", "[@x(file:v)", "[plain](file:v)")) {
            assertEquals(listOf<TokenInputItem>(text(s)), fromText(s), s)
        }
        assertEquals(emptyList(), fromText(""))
    }

    @Test fun roundTrip() {
        val value = listOf(text("a "), TokenInputItem.Chip(routes), text("\nb"))
        assertEquals(value, fromText(toText(value)))
    }

    @Test fun labels() {
        assertEquals("Explain routes.ts now", toLabel(listOf(text("Explain "), TokenInputItem.Chip(routes), text(" now"))))
    }

    @Test fun customCodecWithEscape() {
        val codec = TokenCodec(
            format = { "<@${it.value}>" },
            parse = { s ->
                val out = ArrayList<TokenInputItem>()
                var rest = s
                while (rest.isNotEmpty()) {
                    val start = rest.indexOf("<@")
                    val end = if (start >= 0) rest.indexOf('>', start) else -1
                    if (start < 0 || end < 0) {
                        out += text(rest)
                        break
                    }
                    if (start > 0) out += text(rest.substring(0, start))
                    val id = rest.substring(start + 2, end)
                    out += TokenInputItem.Chip(Token("mention", id, id))
                    rest = rest.substring(end + 1)
                }
                out
            },
            escape = { t, next -> if (next != null && t.endsWith("<")) t + " " else t },
        )
        assertEquals("hi <@ada>", toText(listOf(text("hi "), TokenInputItem.Chip(Token("mention", "ada", "Ada"))), codec))
        assertEquals("a< <@x>", toText(listOf(text("a<"), TokenInputItem.Chip(Token("mention", "x", "x"))), codec))
        assertEquals(3, fromText("a <@b> c", codec).size)
    }
}

class TokenInputStateTest {
    private class Log {
        val changes = mutableListOf<Triple<TokenInputValue, TokenChange, TokenInputReason>>()
        val submits = mutableListOf<TokenInputValue>()
        var cancel = false
    }

    private fun input(
        initial: TokenInputValue = emptyList(),
        log: Log = Log(),
        deletion: TokenDeletion = TokenDeletion.Whole,
        shortcut: SubmitShortcut = SubmitShortcut.Enter,
        copy: TokenCopy = TokenCopy.Codec,
        withSubmit: Boolean = true,
        disabled: Boolean = false,
        readOnly: Boolean = false,
        groupDelay: Long = 500,
    ) = TokenInputMachine(
        initial, deletion, shortcut, copy, groupDelay = groupDelay.milliseconds, disabled = disabled, readOnly = readOnly,
        onSubmit = if (withSubmit) { v -> log.submits += v } else null,
        onValueChange = { v, c, d: ChangeDetails<TokenInputReason> ->
            log.changes += Triple(v, c, d.reason)
            if (log.cancel) d.cancel()
        },
    )

    private val abc = listOf(text("ab "), chip("T"), text(" cd"))

    @Test fun cellsAndIds() {
        val s = input(listOf(text("hi"), TokenInputItem.Chip(Token("file", "v", "L"))))
        assertEquals(3, s.cellCount)
        assertTrue(s.tokens.single().key.isNotEmpty())
        assertEquals("L", s.label().drop(2))
        assertFalse(s.empty)
        assertTrue(input().empty)
        assertEquals(s.cellCount, s.selectionStart)
    }

    @Test fun typingMergesIntoTextRuns() {
        val log = Log()
        val s = input(log = log)
        s.typeText("a")
        s.typeText("b")
        assertEquals(listOf<TokenInputItem>(text("ab")), s.value)
        assertEquals(TokenInputReason.InputChange, log.changes.last().third)
        assertEquals("insertText", log.changes.last().second.inputType)
    }

    @Test fun typingAfterTrailingTokenGoesAfterIt() {
        val s = input(listOf(chip("T")))
        s.typeText("x")
        assertEquals(listOf(chip("T"), text("x")), s.value)
    }

    @Test fun typingReplacesSelection() {
        val s = input(listOf(text("hello")))
        s.setSelection(1, 4)
        s.typeText("X")
        assertEquals(listOf<TokenInputItem>(text("hXo")), s.value)
        assertEquals(2, s.selectionStart)
    }

    @Test fun caretCrossesTokenInOnePress() {
        val s = input(abc)
        s.setSelection(0)
        repeat(3) { s.moveCaret(1) }
        assertEquals(3, s.selectionStart)
        s.moveCaret(1)
        assertEquals(4, s.selectionStart, "crossed the token in one press")
        s.moveCaret(-1)
        s.moveCaret(-1)
        assertEquals(2, s.selectionStart)
        s.setSelection(0)
        s.moveCaret(-1)
        assertEquals(0, s.selectionStart)
    }

    @Test fun shiftExtendsAndArrowCollapses() {
        val s = input(abc)
        s.setSelection(2)
        s.moveCaret(1, extend = true)
        s.moveCaret(1, extend = true)
        assertEquals(2 to 4, s.selectionStart to s.selectionEnd)
        s.moveCaret(-1)
        assertEquals(2 to 2, s.selectionStart to s.selectionEnd)
        s.setSelection(1, 4)
        s.moveCaret(1)
        assertEquals(4, s.selectionStart)
        assertEquals(4, s.selectionEnd)
    }

    @Test fun backspaceWholeRemovesTokenInOnePress() {
        val log = Log()
        val s = input(abc, log)
        s.setSelection(4)
        assertTrue(s.backspace())
        assertEquals(listOf<TokenInputItem>(text("ab  cd")), s.value)
        assertEquals("T", log.changes.last().second.removed?.label)
        assertEquals("deleteContentBackward", log.changes.last().second.inputType)
        assertEquals(3, s.selectionStart)
    }

    @Test fun deleteWholeRemovesTokenAfterCaret() {
        val s = input(abc)
        s.setSelection(3)
        assertTrue(s.delete())
        assertEquals(listOf<TokenInputItem>(text("ab  cd")), s.value)
        assertFalse(input(abc).also { it.setSelection(abc.size + 99) }.delete())
    }

    @Test fun backspaceSelectModeSelectsThenRemoves() {
        val log = Log()
        val s = input(abc, log, deletion = TokenDeletion.Select)
        s.setSelection(4)
        assertFalse(s.backspace(), "first press only selects")
        assertEquals(3 to 4, s.selectionStart to s.selectionEnd)
        assertEquals("T", s.selectedToken?.label)
        assertTrue(log.changes.isEmpty())
        assertTrue(s.backspace())
        assertEquals(listOf<TokenInputItem>(text("ab  cd")), s.value)
        assertNull(s.selectedToken)
    }

    @Test fun backspaceRevertTurnsTokenBackIntoText() {
        val log = Log()
        val s = input(abc, log, deletion = TokenDeletion.Revert)
        s.setSelection(4)
        assertTrue(s.backspace())
        assertEquals(listOf<TokenInputItem>(text("ab T cd")), s.value)
        assertEquals(4, s.selectionStart, "caret after the reverted text")
        assertEquals("T", log.changes.last().second.removed?.label)
        assertTrue(s.tokens.isEmpty())
    }

    @Test fun backspaceDeletesCharsAndSelections() {
        val s = input(listOf(text("hello")))
        s.backspace()
        assertEquals("hell", s.label())
        s.setSelection(1, 3)
        s.backspace()
        assertEquals("hl", s.label())
        s.setSelection(0)
        assertFalse(s.backspace())
    }

    @Test fun deletingSelectionWithTokenReportsRemoved() {
        val log = Log()
        val s = input(abc, log)
        s.setSelection(2, 5)
        s.backspace()
        assertEquals("T", log.changes.last().second.removed?.label)
    }

    @Test fun wordDeletionStopsAtTokenBoundary() {
        val s = input(listOf(chip("T"), text("foo bar")))
        s.deleteWordBackward()
        assertEquals("Tfoo ", s.label())
        s.deleteWordBackward()
        assertEquals("T", s.label(), "stops at the token boundary")
        s.deleteWordBackward()
        assertEquals("", s.label(), "next press removes the token")
    }

    @Test fun wordDeletionForward() {
        val s = input(listOf(text("foo bar "), chip("T")))
        s.setSelection(0)
        s.deleteWordForward()
        assertEquals(" bar T", s.label())
        s.deleteWordForward()
        assertEquals(" T", s.label())
        s.deleteWordForward()
        assertEquals("T", s.label(), "stops at the token boundary")
        assertEquals(1, s.tokens.size)
    }

    @Test fun insertTokenAddsTrailingSpace() {
        val s = input(listOf(text("hi ")))
        val stored = s.insertToken(Token("mention", "u1", "Ada"))
        assertNotEquals("", stored?.key)
        assertEquals("hi Ada ", s.label())
        assertEquals(5, s.selectionStart)
    }

    @Test fun insertTokenNoExtraSpaceBeforeWhitespace() {
        val s = input(listOf(text("a b")))
        s.setSelection(1)
        s.insertToken(Token("mention", "u1", "Ada"))
        assertEquals("aAda b", s.label())
        assertEquals(listOf<TokenInputItem>(text("a"), TokenInputItem.Chip(s.tokens[0]), text(" b")), s.value)
    }

    @Test fun insertTokenReplacesSelectionAndReportsReason() {
        val log = Log()
        val s = input(listOf(text("@ad")), log)
        s.setSelection(0, 3)
        s.insertToken(Token("mention", "u1", "Ada"), TokenInputReason.ItemPress)
        assertEquals(TokenInputReason.ItemPress, log.changes.last().third)
        assertEquals("Ada ", s.label())
    }

    @Test fun pasteCodecTextCreatesTokens() {
        val log = Log()
        val s = input(log = log)
        assertTrue(s.paste("see [@routes.ts](file:src/routes.ts)"))
        assertEquals(1, s.tokens.size)
        assertEquals("routes.ts", s.tokens[0].label)
        assertEquals(TokenInputReason.Paste, log.changes.last().third)
        assertEquals("insertFromPaste", log.changes.last().second.inputType)
        assertFalse(s.paste(""))
    }

    @Test fun dropAndCut() {
        val log = Log()
        val s = input(abc, log)
        s.setSelection(0)
        s.drop("[@Z](file:z)")
        assertEquals(TokenInputReason.Drop, log.changes.last().third)
        s.selectAll()
        val copied = s.cut()
        assertTrue(copied.contains("[@T](file:T)"))
        assertTrue(s.empty)
        assertEquals(TokenInputReason.Cut, log.changes.last().third)
    }

    @Test fun copyModes() {
        val codec = input(abc)
        codec.selectAll()
        assertEquals("ab [@T](file:T) cd", codec.copy())
        val label = input(abc, copy = TokenCopy.Label)
        label.selectAll()
        assertEquals("ab T cd", label.copy())
        label.setSelection(1)
        assertEquals("", label.copy())
    }

    @Test fun copyPasteRoundTrip() {
        val a = input(abc)
        a.selectAll()
        val b = input()
        b.paste(a.copy())
        assertEquals(a.value.map { if (it is TokenInputItem.Chip) it.token.label else it }, b.value.map { if (it is TokenInputItem.Chip) it.token.label else it })
    }

    @Test fun removeTokenButtonKeepsCaret() {
        val log = Log()
        val s = input(abc, log)
        s.setSelection(0)
        assertTrue(s.removeToken("id-T"))
        assertEquals(TokenInputReason.RemovePress, log.changes.last().third)
        assertEquals("ab  cd", s.label())
        assertFalse(s.removeToken("id-T"))
    }

    @Test fun undoRedoRestoresRemovedToken() {
        val s = input(abc)
        s.setSelection(4)
        s.backspace()
        assertTrue(s.tokens.isEmpty())
        assertTrue(s.undo())
        assertEquals(1, s.tokens.size)
        assertEquals(4, s.selectionStart)
        assertTrue(s.redo())
        assertTrue(s.tokens.isEmpty())
        assertFalse(s.redo())
    }

    @Test fun typingIsGroupedWithinDelay() {
        val s = input(groupDelay = 500)
        s.typeText("a", nowMs = 0)
        s.typeText("b", nowMs = 100)
        s.typeText("c", nowMs = 200)
        s.typeText("d", nowMs = 1000)
        assertEquals("abcd", s.label())
        s.undo()
        assertEquals("abc", s.label())
        s.undo()
        assertEquals("", s.label())
        assertFalse(s.canUndo())
        assertTrue(s.canRedo())
    }

    @Test fun pasteAndTokensBreakTypingGroups() {
        val s = input()
        s.typeText("a", 0)
        s.paste("b")
        s.typeText("c", 10)
        s.undo()
        assertEquals("ab", s.label())
        s.undo()
        assertEquals("a", s.label())
    }

    @Test fun newEditClearsRedo() {
        val s = input()
        s.typeText("a", 0)
        s.undo()
        assertTrue(s.canRedo())
        s.typeText("b", 0)
        assertFalse(s.canRedo())
    }

    @Test fun historyLimitDropsOldest() {
        val s = TokenInputMachine(historyLimit = 2, groupDelay = 0.milliseconds)
        s.paste("a")
        s.paste("b")
        s.paste("c")
        s.undo()
        s.undo()
        assertFalse(s.undo())
        assertEquals("a", s.label())
    }

    @Test fun updateTokenIsNotUndoable() {
        val log = Log()
        val s = input(listOf(TokenInputItem.Chip(Token("m", "1", "Ada", key = "x", status = TokenStatus.Pending))), log)
        assertTrue(s.updateToken("x", status = TokenStatus.Unresolved, label = "Ada L."))
        assertEquals(TokenStatus.Unresolved, s.tokens[0].status)
        assertEquals("Ada L.", s.tokens[0].label)
        assertFalse(s.canUndo())
        assertTrue(log.changes.isEmpty())
        assertFalse(s.updateToken("x", status = TokenStatus.Unresolved))
        assertFalse(s.updateToken("missing", label = "x"))
        assertTrue(s.updateToken("x", clearStatus = true))
        assertNull(s.tokens[0].status)
    }

    @Test fun resolvePendingToken() {
        val s = input()
        val t = s.insertToken(Token("mention", "ada", "Ada", status = TokenStatus.Pending))!!
        assertEquals(TokenStatus.Pending, s.tokens[0].status)
        assertTrue(s.resolveToken(t.key, Token("mention", "u1", "Ada Lovelace")))
        assertEquals("Ada Lovelace", s.tokens[0].label)
        assertNull(s.tokens[0].status)
        assertEquals(t.key, s.tokens[0].key)
        val failed = s.insertToken(Token("mention", "bob", "Bob", status = TokenStatus.Pending))!!
        assertTrue(s.resolveToken(failed.key, null))
        assertEquals(1, s.tokens.size)
        assertFalse(s.resolveToken("nope", null))
    }

    @Test fun setValueClearResetRestore() {
        val log = Log()
        val s = input(abc, log)
        assertTrue(s.setValue(listOf(text("x"))))
        assertEquals(TokenInputReason.Imperative, log.changes.last().third)
        assertEquals("T", log.changes.last().second.removed?.label)
        assertTrue(s.clear())
        assertTrue(s.reset(abc))
        assertTrue(s.restore(emptyList()))
        assertEquals(
            listOf(TokenInputReason.Imperative, TokenInputReason.Imperative, TokenInputReason.Reset, TokenInputReason.Restore),
            log.changes.map { it.third },
        )
        assertFalse(s.clear(), "already empty")
    }

    @Test fun enterSubmitShortcutEnter() {
        val log = Log()
        val s = input(listOf(text("hi")), log)
        assertEquals(EnterAction.Submitted, s.onEnter())
        assertEquals(1, log.submits.size)
        assertEquals(EnterAction.Newline, s.onEnter(shift = true))
        assertEquals("hi\n", s.label())
        assertEquals(1, log.submits.size)
        assertEquals(EnterAction.Ignored, s.onEnter(composing = true))
        assertEquals(EnterAction.Ignored, s.onEnter(menuOpen = true))
        assertEquals(1, log.submits.size)
    }

    @Test fun enterSubmitShortcutModEnter() {
        val log = Log()
        val s = input(log = log, shortcut = SubmitShortcut.ModEnter)
        assertEquals(EnterAction.Newline, s.onEnter())
        assertEquals(0, log.submits.size)
        assertEquals(EnterAction.Submitted, s.onEnter(mod = true))
        assertEquals(1, log.submits.size)
        assertEquals("\n", s.label())
    }

    @Test fun enterWithoutHandlerSubmitsFormOrNewline() {
        val s = input(withSubmit = false)
        assertEquals(EnterAction.SubmitForm, s.onEnter(insideForm = true))
        assertTrue(s.empty)
        assertEquals(EnterAction.Newline, s.onEnter())
        assertEquals("\n", s.label())
    }

    @Test fun cancelRefusesChange() {
        val log = Log().also { it.cancel = true }
        val s = input(listOf(text("a")), log)
        assertFalse(s.typeText("b"))
        assertFalse(s.backspace())
        assertFalse(s.paste("c"))
        assertEquals("a", s.label())
        assertFalse(s.canUndo())
    }

    @Test fun disabledAndReadOnly() {
        for (s in listOf(input(abc, disabled = true), input(abc, readOnly = true))) {
            assertFalse(s.typeText("x"))
            assertFalse(s.backspace())
            assertFalse(s.delete())
            assertFalse(s.paste("x"))
            assertNull(s.insertToken(Token("a", "b", "c")))
            assertFalse(s.removeToken("id-T"))
            assertFalse(s.setValue(emptyList()))
            assertFalse(s.undo())
            assertEquals("ab T cd", s.label())
        }
    }

    @Test fun textExposesCodecAndLabel() {
        val s = input(abc)
        assertEquals("ab [@T](file:T) cd", s.text())
        assertEquals("ab T cd", s.label())
    }
}
