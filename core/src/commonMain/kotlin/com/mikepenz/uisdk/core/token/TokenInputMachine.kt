package com.mikepenz.uisdk.core.token

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.reasonIdOfName
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** What Backspace/Delete do next to a token. */
public enum class TokenDeletion {
    /** Remove the token in one press. */
    Whole,

    /** First press selects the token, the second removes it. */
    Select,

    /** Turn the token back into editable text. */
    Revert,
}

/** Which key combination submits. */
public enum class SubmitShortcut {
    /** Enter submits, Shift+Enter inserts a newline. */
    Enter,

    /** Enter inserts a newline, Cmd/Ctrl+Enter submits. */
    ModEnter,
}

/** What copy and cut write to the clipboard. */
public enum class TokenCopy {
    /** Codec text (tokens survive pasting anywhere). */
    Codec,

    /** The labels people read; pasting back into a token input still restores tokens when the codec text is present. */
    Label,
}

/** Why a [TokenInputMachine] value changed. */
public enum class TokenInputReason : ChangeReason {
    InputChange,
    Paste,
    Drop,
    Cut,
    Undo,
    Redo,
    RemovePress,
    ItemPress,
    Reset,
    Restore,
    Imperative,
    ;

    override val id: String get() = reasonIdOfName(name)
}

/** Extra details of a change: the [removed] token, if one was removed, and the DOM-style [inputType]. */
public data class TokenChange(val removed: Token? = null, val inputType: String? = null)

/** Result of [TokenInputMachine.onEnter]. */
public enum class EnterAction {
    /** `onSubmit` ran. */
    Submitted,

    /** No handler but a surrounding form: let the form submit natively. */
    SubmitForm,

    /** A newline was inserted. */
    Newline,

    /** Composing text or an open suggestion menu owns the key. */
    Ignored,
}

private sealed interface Cell {
    class Ch(val char: Char) : Cell

    class Tok(val token: Token) : Cell
}

private class Snapshot(val cells: List<Cell>, val anchor: Int, val focus: Int)

/**
 * Pure model of the Token Input: a rich text editor whose content is plain text interleaved with atomic tokens.
 *
 * The caret never stops inside a token: every cell (a character or a whole token) is one caret step. Rules:
 * - Backspace/Delete next to a token follow [tokenDeletion]; word deletion stops at token boundaries.
 * - Typing is grouped into one undo step while the pause stays within [groupDelay]; pastes, drops, cuts and token
 *   changes are separate steps. [updateToken] and settling a pending token are not undoable.
 * - Enter/Shift+Enter/Mod+Enter follow [submitShortcut] ([onEnter]); composing text or an open menu owns Enter.
 * - Copy/paste round-trip through [codec]; pasting codec text creates tokens.
 *
 * Callback first, then state; `cancel()` refuses the change.
 */
public class TokenInputMachine internal constructor(
    initialValue: TokenInputValue = emptyList(),
    public val tokenDeletion: TokenDeletion = TokenDeletion.Whole,
    public val submitShortcut: SubmitShortcut = SubmitShortcut.Enter,
    public val copyMode: TokenCopy = TokenCopy.Codec,
    public val codec: TokenCodec = TokenCodec.Default,
    public val historyLimit: Int = 100,
    public val groupDelay: Duration = 500.milliseconds,
    public val disabled: Boolean = false,
    public val readOnly: Boolean = false,
    /** Text a token turns into for [TokenDeletion.Revert]: its label, after the trigger in `data["trigger"]` if it has one. */
    public val revertText: (Token) -> String = { (it.data as? Map<*, *>)?.get("trigger")?.toString().orEmpty() + it.label },
    private val onSubmit: ((TokenInputValue) -> Unit)? = null,
    private val onValueChange: (TokenInputValue, TokenChange, ChangeDetails<TokenInputReason>) -> Unit = { _, _, _ -> },
) {
    private var nextId = 1
    private val usedIds = HashSet<String>()
    private var cells: List<Cell> = toCells(initialValue)
    private var anchor: Int = cells.size
    private var focus: Int = cells.size
    private var undoStack: List<Snapshot> = emptyList()
    private var redoStack: List<Snapshot> = emptyList()
    private var typingEndedAt: Long = Long.MIN_VALUE
    private var lastWasTyping: Boolean = false

    private fun toCells(value: TokenInputValue): List<Cell> {
        val out = ArrayList<Cell>()
        for (item in value) {
            when (item) {
                is TokenInputItem.Text -> item.text.forEach { out += Cell.Ch(it) }
                is TokenInputItem.Chip -> out += Cell.Tok(ensureId(item.token))
            }
        }
        return out
    }

    private fun ensureId(token: Token): Token {
        if (token.key.isNotEmpty()) {
            usedIds += token.key
            return token
        }
        while (true) {
            val candidate = "token-${nextId++}"
            if (usedIds.add(candidate)) return token.copy(key = candidate)
        }
    }

    private fun toValue(list: List<Cell>): TokenInputValue {
        val out = ArrayList<TokenInputItem>()
        val run = StringBuilder()
        fun flush() {
            if (run.isNotEmpty()) {
                out += TokenInputItem.Text(run.toString())
                run.clear()
            }
        }
        for (c in list) {
            when (c) {
                is Cell.Ch -> run.append(c.char)
                is Cell.Tok -> {
                    flush()
                    out += TokenInputItem.Chip(c.token)
                }
            }
        }
        flush()
        return out
    }

    /** Current value: runs of text and tokens. */
    public val value: TokenInputValue get() = toValue(cells)

    /** Value as codec text (`getText`). */
    public fun text(codec: TokenCodec = this.codec): String = toText(value, codec)

    /** Value as people read it (`getLabel`). */
    public fun label(): String = toLabel(value)

    /** No text and no tokens. */
    public val empty: Boolean get() = cells.isEmpty()

    /** Number of caret cells (characters plus tokens). */
    public val cellCount: Int get() = cells.size

    /** All tokens in order. */
    public val tokens: List<Token> get() = cells.filterIsInstance<Cell.Tok>().map { it.token }

    /** Selection start cell index. */
    public val selectionStart: Int get() = minOf(anchor, focus)

    /** Selection end cell index (exclusive). */
    public val selectionEnd: Int get() = maxOf(anchor, focus)

    /** The token exactly selected, if any (`data-selected`). */
    public val selectedToken: Token?
        get() = if (selectionEnd - selectionStart == 1) (cells[selectionStart] as? Cell.Tok)?.token else null

    private val editable: Boolean get() = !disabled && !readOnly

    /** Whether undo has a step. */
    public fun canUndo(): Boolean = undoStack.isNotEmpty()

    /** Whether redo has a step. */
    public fun canRedo(): Boolean = redoStack.isNotEmpty()

    // ---- selection ----------------------------------------------------------------------------------------------

    /** Sets anchor and focus (clamped). */
    public fun setSelection(anchorIndex: Int, focusIndex: Int = anchorIndex) {
        anchor = anchorIndex.coerceIn(0, cells.size)
        focus = focusIndex.coerceIn(0, cells.size)
    }

    /** Selects everything. */
    public fun selectAll() {
        setSelection(0, cells.size)
    }

    /**
     * Arrow Left/Right: moves the caret by one cell ([delta] -1 or 1), crossing a whole token per press; with [extend]
     * the selection grows (Shift). A range without [extend] collapses to its start/end.
     */
    public fun moveCaret(delta: Int, extend: Boolean = false) {
        if (!extend && selectionStart != selectionEnd) {
            val edge = if (delta < 0) selectionStart else selectionEnd
            setSelection(edge)
            return
        }
        val next = (focus + delta).coerceIn(0, cells.size)
        if (extend) setSelection(anchor, next) else setSelection(next)
    }

    // ---- editing core -------------------------------------------------------------------------------------------

    private fun write(
        from: Int,
        to: Int,
        insert: List<Cell>,
        reason: TokenInputReason,
        inputType: String,
        removed: Token?,
        source: ChangeSource,
        typing: Boolean = false,
        nowMs: Long = 0L,
        caretAt: Int? = null,
    ): Boolean {
        val next = cells.subList(0, from) + insert + cells.subList(to, cells.size)
        val newValue = toValue(next)
        if (newValue == value && removed == null) {
            setSelection(caretAt ?: (from + insert.size))
            return false
        }
        val details = ChangeDetails(reason, source)
        onValueChange(newValue, TokenChange(removed, inputType), details)
        if (details.canceled) return false
        val groupedWithPrevious = typing && lastWasTyping && undoStack.isNotEmpty() && nowMs - typingEndedAt <= groupDelay.inWholeMilliseconds
        if (!groupedWithPrevious) {
            undoStack = (undoStack + Snapshot(cells, anchor, focus)).takeLast(historyLimit)
        }
        redoStack = emptyList()
        lastWasTyping = typing
        typingEndedAt = nowMs
        cells = next
        setSelection(caretAt ?: (from + insert.size))
        return true
    }

    private fun replaceSelection(
        insert: List<Cell>,
        reason: TokenInputReason,
        inputType: String,
        source: ChangeSource,
        typing: Boolean = false,
        nowMs: Long = 0L,
    ): Boolean {
        val removedCells = cells.subList(selectionStart, selectionEnd).filterIsInstance<Cell.Tok>()
        return write(selectionStart, selectionEnd, insert, reason, inputType, removedCells.singleOrNull()?.token, source, typing, nowMs)
    }

    // ---- typing & insertion ---------------------------------------------------------------------------------------

    /** Types plain [text] (literal, never parsed as codec) at the caret, replacing the selection. */
    public fun typeText(text: String, nowMs: Long = 0L, source: ChangeSource = ChangeSource.Keyboard): Boolean {
        if (!editable || text.isEmpty()) return false
        val type = if (text == "\n") "insertLineBreak" else "insertText"
        return replaceSelection(text.map { Cell.Ch(it) }, TokenInputReason.InputChange, type, source, typing = true, nowMs = nowMs)
    }

    /**
     * Inserts [token] at the selection (reason [reason]); a lone token gets a trailing space unless whitespace
     * already follows. Returns the stored token (with its generated id).
     */
    public fun insertToken(token: Token, reason: TokenInputReason = TokenInputReason.Imperative): Token? {
        if (!editable) return null
        val stored = ensureId(token)
        val after = cells.getOrNull(selectionEnd)
        val needsSpace = after !is Cell.Ch || !after.char.isWhitespace()
        val insert = listOf<Cell>(Cell.Tok(stored)) + if (needsSpace) listOf(Cell.Ch(' ')) else emptyList()
        return if (replaceSelection(insert, reason, "insertText", ChangeSource.Programmatic)) stored else null
    }

    /** Inserts text and tokens ([content]) at the selection as one undoable step. */
    public fun insert(content: TokenInputValue, reason: TokenInputReason = TokenInputReason.Imperative): Boolean {
        if (!editable) return false
        return replaceSelection(toCells(content), reason, "insertText", ChangeSource.Programmatic)
    }

    /** Pastes [text]: codec text creates tokens, everything else is literal text. */
    public fun paste(text: String, reason: TokenInputReason = TokenInputReason.Paste): Boolean {
        if (!editable || text.isEmpty()) return false
        return replaceSelection(toCells(fromText(text, codec)), reason, "insertFromPaste", ChangeSource.Keyboard)
    }

    /** Drops [text] at the selection (reason `Drop`). */
    public fun drop(text: String): Boolean {
        if (!editable || text.isEmpty()) return false
        return replaceSelection(toCells(fromText(text, codec)), TokenInputReason.Drop, "insertFromDrop", ChangeSource.Mouse)
    }

    /** Text for the clipboard for the current selection (empty for a caret), per [copyMode]. */
    public fun copy(): String {
        val selected = toValue(cells.subList(selectionStart, selectionEnd))
        return if (copyMode == TokenCopy.Codec) toText(selected, codec) else toLabel(selected)
    }

    /** Cut: returns the copied text and removes the selection (reason `Cut`). */
    public fun cut(): String {
        val copied = copy()
        if (editable && selectionStart != selectionEnd) replaceSelection(emptyList(), TokenInputReason.Cut, "deleteByCut", ChangeSource.Keyboard)
        return copied
    }

    // ---- deletion -------------------------------------------------------------------------------------------------

    private fun deleteRange(from: Int, to: Int, inputType: String, reason: TokenInputReason = TokenInputReason.InputChange): Boolean {
        val removedTokens = cells.subList(from, to).filterIsInstance<Cell.Tok>()
        return write(from, to, emptyList(), reason, inputType, removedTokens.singleOrNull()?.token, ChangeSource.Keyboard)
    }

    private fun handleToken(index: Int, backward: Boolean): Boolean {
        val token = (cells[index] as Cell.Tok).token
        return when (tokenDeletion) {
            TokenDeletion.Whole -> deleteRange(index, index + 1, if (backward) "deleteContentBackward" else "deleteContentForward")
            TokenDeletion.Select -> {
                setSelection(index, index + 1)
                false
            }
            TokenDeletion.Revert -> {
                val text = revertText(token).map { Cell.Ch(it) }
                write(index, index + 1, text, TokenInputReason.InputChange, if (backward) "deleteContentBackward" else "deleteContentForward", token, ChangeSource.Keyboard, caretAt = index + text.size)
            }
        }
    }

    /** Backspace: deletes the selection, else the cell before the caret (a token per [tokenDeletion]). */
    public fun backspace(): Boolean {
        if (!editable) return false
        if (selectionStart != selectionEnd) return deleteRange(selectionStart, selectionEnd, "deleteContentBackward")
        val at = selectionStart
        if (at == 0) return false
        return if (cells[at - 1] is Cell.Tok) handleToken(at - 1, backward = true) else deleteRange(at - 1, at, "deleteContentBackward")
    }

    /** Delete: deletes the selection, else the cell after the caret. */
    public fun delete(): Boolean {
        if (!editable) return false
        if (selectionStart != selectionEnd) return deleteRange(selectionStart, selectionEnd, "deleteContentForward")
        val at = selectionStart
        if (at >= cells.size) return false
        return if (cells[at] is Cell.Tok) handleToken(at, backward = false) else deleteRange(at, at + 1, "deleteContentForward")
    }

    /** Alt/Ctrl+Backspace: deletes back to the start of the word, stopping at a token boundary. */
    public fun deleteWordBackward(): Boolean {
        if (!editable) return false
        if (selectionStart != selectionEnd) return backspace()
        var i = selectionStart
        if (i == 0) return false
        if (cells[i - 1] is Cell.Tok) return backspace()
        while (i > 0 && (cells[i - 1] as? Cell.Ch)?.char?.isWhitespace() == true) i--
        while (i > 0 && (cells[i - 1] as? Cell.Ch)?.char?.isWhitespace() == false) i--
        return deleteRange(i, selectionStart, "deleteWordBackward")
    }

    /** Alt/Ctrl+Delete: deletes forward to the end of the word, stopping at a token boundary. */
    public fun deleteWordForward(): Boolean {
        if (!editable) return false
        if (selectionStart != selectionEnd) return delete()
        var i = selectionStart
        if (i >= cells.size) return false
        if (cells[i] is Cell.Tok) return delete()
        while (i < cells.size && (cells[i] as? Cell.Ch)?.char?.isWhitespace() == true) i++
        while (i < cells.size && (cells[i] as? Cell.Ch)?.char?.isWhitespace() == false) i++
        return deleteRange(selectionStart, i, "deleteWordForward")
    }

    /** The token's remove button: removes it and keeps the caret where the token was. */
    public fun removeToken(id: String, reason: TokenInputReason = TokenInputReason.RemovePress): Boolean {
        if (!editable) return false
        val index = cells.indexOfFirst { it is Cell.Tok && it.token.key == id }
        if (index < 0) return false
        return write(index, index + 1, emptyList(), reason, "deleteContent", (cells[index] as Cell.Tok).token, ChangeSource.Mouse)
    }

    // ---- tokens: status updates ------------------------------------------------------------------------------------

    /**
     * Changes status, label or data of a token without an undo step or caret move (not undoable, no change callback).
     * Returns false if the token is missing or nothing changed.
     */
    public fun updateToken(id: String, status: TokenStatus? = null, label: String? = null, data: Any? = null, clearStatus: Boolean = false): Boolean {
        val index = cells.indexOfFirst { it is Cell.Tok && it.token.key == id }
        if (index < 0) return false
        val old = (cells[index] as Cell.Tok).token
        val updated = old.copy(
            status = if (clearStatus) null else status ?: old.status,
            label = label ?: old.label,
            data = data ?: old.data,
        )
        if (updated == old) return false
        cells = cells.toMutableList().also { it[index] = Cell.Tok(updated) }
        return true
    }

    /** Settles a pending token: [resolved] replaces it (status cleared); `null` (load failed) removes it. Not undoable. */
    public fun resolveToken(id: String, resolved: Token?): Boolean {
        val index = cells.indexOfFirst { it is Cell.Tok && it.token.key == id }
        if (index < 0) return false
        val next = cells.toMutableList()
        var shift = 0
        if (resolved == null) {
            next.removeAt(index)
            shift = 1
        } else {
            next[index] = Cell.Tok(resolved.copy(key = id, status = resolved.status))
        }
        cells = next
        if (shift > 0) setSelection(anchor.let { if (it > index) it - 1 else it }, focus.let { if (it > index) it - 1 else it })
        undoStack = undoStack.filter { s -> s.cells.any { it is Cell.Tok && it.token.key == id }.not() || resolved != null }
        return true
    }

    // ---- value control ---------------------------------------------------------------------------------------------

    /** Replaces the whole value (reason `Imperative`); the caret goes to the end. */
    public fun setValue(newValue: TokenInputValue, reason: TokenInputReason = TokenInputReason.Imperative): Boolean {
        if (!editable && reason == TokenInputReason.Imperative) return false
        val newCells = toCells(newValue)
        val removed = tokens.firstOrNull { t -> newCells.none { it is Cell.Tok && it.token.key == t.key } }
        return write(0, cells.size, newCells, reason, "insertReplacementText", removed, ChangeSource.Programmatic)
    }

    /** Empties the editor (one undoable step). */
    public fun clear(reason: TokenInputReason = TokenInputReason.Imperative): Boolean = setValue(emptyList(), reason)

    /** Form reset. */
    public fun reset(default: TokenInputValue): Boolean = setValue(default, TokenInputReason.Reset)

    /** Browser restore. */
    public fun restore(restored: TokenInputValue): Boolean = setValue(restored, TokenInputReason.Restore)

    // ---- history ---------------------------------------------------------------------------------------------------

    /** Cmd/Ctrl+Z. Can bring back a removed token. */
    public fun undo(): Boolean {
        if (!editable || undoStack.isEmpty()) return false
        val snap = undoStack.last()
        return travel(snap, TokenInputReason.Undo, "historyUndo") { undoStack = undoStack.dropLast(1); redoStack = redoStack + Snapshot(cells, anchor, focus) }
    }

    /** Shift+Cmd/Ctrl+Z or Ctrl+Y. */
    public fun redo(): Boolean {
        if (!editable || redoStack.isEmpty()) return false
        val snap = redoStack.last()
        return travel(snap, TokenInputReason.Redo, "historyRedo") { redoStack = redoStack.dropLast(1); undoStack = undoStack + Snapshot(cells, anchor, focus) }
    }

    private fun travel(snap: Snapshot, reason: TokenInputReason, inputType: String, bookkeeping: () -> Unit): Boolean {
        val details = ChangeDetails(reason, ChangeSource.Keyboard)
        onValueChange(toValue(snap.cells), TokenChange(null, inputType), details)
        if (details.canceled) return false
        bookkeeping()
        cells = snap.cells
        anchor = snap.anchor.coerceIn(0, cells.size)
        focus = snap.focus.coerceIn(0, cells.size)
        lastWasTyping = false
        return true
    }

    // ---- enter -------------------------------------------------------------------------------------------------------

    /**
     * Enter pressed. [submitShortcut] `Enter`: Enter submits, Shift+Enter newline; `ModEnter`: Enter newline,
     * [mod] (Cmd/Ctrl)+Enter submits. Does nothing while [composing] or when a suggestion [menuOpen] owns the key.
     * Without an `onSubmit` handler the key submits the surrounding form ([insideForm]); with neither a newline is
     * inserted.
     */
    public fun onEnter(shift: Boolean = false, mod: Boolean = false, composing: Boolean = false, menuOpen: Boolean = false, insideForm: Boolean = false): EnterAction {
        if (composing || menuOpen) return EnterAction.Ignored
        val submits = when (submitShortcut) {
            SubmitShortcut.Enter -> !shift && !mod
            SubmitShortcut.ModEnter -> mod
        }
        if (submits) {
            if (onSubmit != null) {
                onSubmit.invoke(value)
                return EnterAction.Submitted
            }
            if (insideForm) return EnterAction.SubmitForm
        }
        typeText("\n")
        return EnterAction.Newline
    }
}

/** A new [TokenInputMachine]; the parameters are those it documents. */
public fun createTokenInput(
    initialValue: TokenInputValue = emptyList(),
    tokenDeletion: TokenDeletion = TokenDeletion.Whole,
    submitShortcut: SubmitShortcut = SubmitShortcut.Enter,
    copyMode: TokenCopy = TokenCopy.Codec,
    codec: TokenCodec = TokenCodec.Default,
    historyLimit: Int = 100,
    groupDelay: Duration = 500.milliseconds,
    disabled: Boolean = false,
    readOnly: Boolean = false,
    revertText: (Token) -> String = { (it.data as? Map<*, *>)?.get("trigger")?.toString().orEmpty() + it.label },
    onSubmit: ((TokenInputValue) -> Unit)? = null,
    onValueChange: (TokenInputValue, TokenChange, ChangeDetails<TokenInputReason>) -> Unit = { _, _, _ -> },
): TokenInputMachine = TokenInputMachine(initialValue, tokenDeletion, submitShortcut, copyMode, codec, historyLimit, groupDelay, disabled, readOnly, revertText, onSubmit, onValueChange)
